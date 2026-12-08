"""Experimental worker for a dedicated disposable Linux VM."""
import json
import os
import time
import urllib.request
import urllib.error
import urllib.parse
from evaluate import evaluate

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

def make_client(base, key):
    # Do not send bearer credentials through ambient proxy configuration.
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect())
    def request(path, body=None):
        req = urllib.request.Request(
            base + path, data=json.dumps(body).encode() if body is not None else b"",
            method="POST", headers={"Authorization": "Bearer " + key,
                                    "Content-Type": "application/json"})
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

def main():
    key = os.environ.get("JUDGE_WORKER_KEY", "")
    if len(key) < 32:
        raise SystemExit("Set a worker key of at least 32 characters")
    try:
        base = validate_base(os.getenv("JUDGE_API", "http://127.0.0.1:8080"))
    except ValueError as exc:
        raise SystemExit(str(exc))
    request = make_client(base, key)
    while True:
        try:
            job = request("/claim")
            if not job:
                time.sleep(1)
                continue
            try:
                result = evaluate(job["problemId"], job["source"])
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
