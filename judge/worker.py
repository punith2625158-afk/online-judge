"""Experimental worker for a dedicated disposable Linux VM."""
import json
import os
import time
import subprocess
import re
from functools import partial
import urllib.request
import urllib.error
import urllib.parse
from evaluate import evaluate, run_case, IMAGE

def validate_base(value):
    parsed = urllib.parse.urlsplit(value)
    if (parsed.username is not None or parsed.password is not None
            or parsed.query or parsed.fragment or not parsed.hostname
            or not (parsed.scheme == "https" or
                    (parsed.scheme == "http" and parsed.hostname == "127.0.0.1"))):
        raise ValueError("Require HTTPS or an HTTP loopback API without credentials")
    # Accessing port rejects malformed values.
    _ = parsed.port
    return value.rstrip("/") + "/api/v2/worker"

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None

def make_client(base, key, runtime='runc'):
    # Do not send bearer credentials through ambient proxy configuration.
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect())
    def request(path, body=None):
        req = urllib.request.Request(
            base + path, data=json.dumps(body).encode() if body is not None else b"",
            method="POST", headers={"Authorization": "Bearer " + key,
                                    "Content-Type": "application/json", "X-Judge-Runtime": runtime})
        with opener.open(req, timeout=10) as response:
            if response.status == 204:
                return None
            payload = response.read(131073)
            if len(payload) > 131072:
                raise ValueError("Oversized worker response")
            return json.loads(payload)
    return request

def deliver(request, job, result, sleeper=time.sleep):
    path = "/jobs/" + job["id"] + "/result"
    payload = {**result, "claimToken": job["claimToken"]}
    for attempt in range(3):
        try:
            request(path, payload)
            return True
        except urllib.error.HTTPError as exc:
            if exc.code == 409:
                # Claim expired, replaced, or previous result already committed.
                return False
            if exc.code in (401, 403):
                raise
            if exc.code < 500:
                raise
        except OSError:
            pass
        if attempt < 2:
            sleeper(2 ** attempt)
    return False

def sandbox_config(public, image, check=subprocess.check_output):
    runtime = "runsc" if public else "runc"
    if public and not re.fullmatch(r"sha256:[a-f0-9]{64}", image):
        raise ValueError("Public worker requires a pinned local image ID")
    if public:
        # Runtime presence is a preflight, not remote attestation.
        runtimes = json.loads(check(["docker","info","--format","{{json .Runtimes}}"], timeout=10))
        if "runsc" not in runtimes:
            raise ValueError("gVisor runsc missing; refusing to claim public jobs")
        actual = check(["docker","image","inspect","--format","{{.Id}}",image], timeout=10).decode().strip()
        if actual != image:
            raise ValueError("Runner image ID mismatch")
    return runtime

def main():
    key = os.environ.get("JUDGE_WORKER_KEY", "")
    if len(key) < 32:
        raise SystemExit("Set a worker key of at least 32 characters")
    try:
        base = validate_base(os.getenv("JUDGE_API", "http://127.0.0.1:8080"))
    except ValueError as exc:
        raise SystemExit(str(exc))
    public = os.getenv("JUDGE_PUBLIC_MODE", "false").lower() == "true"
    image = os.getenv("JUDGE_RUNNER_IMAGE", IMAGE)
    try:
        runtime = sandbox_config(public, image)
        runner = partial(run_case, runtime=runtime, image=image)
        if public:
            verdict, output = runner('public class Main { public static void main(String[] a){System.out.println("ready");}}', "")
            if verdict != "OK" or output.strip() != "ready":
                raise ValueError("gVisor smoke test failed; refusing public jobs")
    except (ValueError, OSError, subprocess.SubprocessError) as exc:
        raise SystemExit("Sandbox preflight failed: " + str(exc))
    request = make_client(base, key, runtime)
    while True:
        try:
            job = request("/claim")
            if not job:
                time.sleep(1)
                continue
            try:
                result = evaluate(job["problemId"], job["source"], runner=runner)
            except Exception:
                result = {"verdict": "JUDGE_ERROR", "passed": 0, "total": 5}
            if not deliver(request, job, result):
                print("Result not confirmed; lease recovery will handle unfinished work", flush=True)
        except urllib.error.HTTPError as exc:
            if exc.code in (401, 403):
                raise SystemExit("Worker authentication rejected; check API configuration")
            print("Worker HTTP request failed; retrying", flush=True)
            time.sleep(3)
        except (OSError, ValueError):
            print("Worker request failed; retrying", flush=True)
            time.sleep(3)

if __name__ == "__main__":
    main()
