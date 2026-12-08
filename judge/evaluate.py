"""Local evaluation CLI. Run only on a disposable worker VM, never the API host."""
import argparse
import base64
import json
import os
import pathlib
import selectors
import subprocess
import time
import uuid

CASES = json.loads(pathlib.Path(__file__).with_name("cases.json").read_text())
IMAGE = "online-judge-runner:local"
MAX_OUTPUT = 65536
VERDICTS = {20: "COMPILE_ERROR", 21: "TIME_LIMIT_EXCEEDED", 22: "RUNTIME_ERROR"}

def run_case(source, stdin, *, runtime="runc", image=IMAGE):
    if runtime not in ("runc", "runsc"):
        raise ValueError("Unsupported sandbox runtime")
    name = "oj-" + uuid.uuid4().hex
    payload = base64.b64encode(source.encode()) + b"\n" + base64.b64encode(stdin.encode()) + b"\n"
    cmd = ["docker", "run", "--rm", "-i", "--name", name, "--pull=never",
           "--runtime="+runtime,
           "--network=none", "--read-only", "--cap-drop=ALL",
           "--security-opt=no-new-privileges", "--user=65532:65532",
           "--memory=256m", "--memory-swap=256m", "--cpus=1", "--pids-limit=64",
           "--ulimit=nofile=128:128", "--log-driver=none",
           "--tmpfs=/work:rw,nosuid,nodev,noexec,size=32m,mode=1777",
           "--tmpfs=/tmp:rw,nosuid,nodev,noexec,size=16m,mode=1777", image]
    proc = None
    try:
        proc = subprocess.Popen(cmd, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
        # Bounded output and nonblocking input, including Docker startup.
        import os
        selector = selectors.DefaultSelector()
        streams = {proc.stdout: bytearray(), proc.stderr: bytearray()}
        with selector:
            for stream in streams:
                os.set_blocking(stream.fileno(), False)
                selector.register(stream, selectors.EVENT_READ)
            os.set_blocking(proc.stdin.fileno(), False)
            selector.register(proc.stdin, selectors.EVENT_WRITE)
            offset = 0
            deadline = time.monotonic() + 25
            while selector.get_map():
                remaining = deadline - time.monotonic()
                if remaining <= 0:
                    return "TIME_LIMIT_EXCEEDED", ""
                for key, event in selector.select(remaining):
                    stream = key.fileobj
                    if event == selectors.EVENT_WRITE:
                        try:
                            offset += os.write(stream.fileno(), payload[offset:])
                        except BrokenPipeError:
                            offset = len(payload)
                        except BlockingIOError:
                            continue
                        if offset == len(payload):
                            selector.unregister(stream)
                            stream.close()
                    else:
                        try:
                            chunk = os.read(stream.fileno(), 8192)
                        except BlockingIOError:
                            continue
                        if not chunk:
                            selector.unregister(stream)
                        else:
                            streams[stream].extend(chunk)
                            if sum(map(len, streams.values())) > MAX_OUTPUT:
                                return "OUTPUT_LIMIT_EXCEEDED", ""
            try:
                rc = proc.wait(timeout=max(0.1, deadline-time.monotonic()))
            except subprocess.TimeoutExpired:
                return "TIME_LIMIT_EXCEEDED", ""
            if rc == 0:
                return "OK", streams[proc.stdout].decode("utf-8", errors="replace")
            return VERDICTS.get(rc, "JUDGE_ERROR"), ""
    except OSError:
        return "JUDGE_ERROR", ""
    finally:
        if proc is not None:
            if proc.poll() is None:
                proc.kill()
            for stream in (proc.stdin, proc.stdout, proc.stderr):
                if stream is not None and not stream.closed:
                    stream.close()
            try:
                proc.wait(timeout=3)
            except subprocess.TimeoutExpired:
                pass
            try:
                subprocess.run(["docker","rm","-f",name],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL,timeout=10)
            except (OSError, subprocess.TimeoutExpired):
                pass

def evaluate(problem, source, runner=run_case):
    if problem not in CASES or not isinstance(source,str) or not source.strip() or len(source)>16000 or "\x00" in source:
        raise ValueError("Invalid problem or source")
    cases = CASES[problem]
    passed = 0
    verdict = "ACCEPTED"
    for stdin, expected in cases:
        verdict, actual = runner(source,stdin)
        if verdict != "OK":
            break
        # Preserve interior spaces; allow only terminal line ending differences.
        normalized = actual[:-2] if actual.endswith("\r\n") else actual[:-1] if actual.endswith("\n") else actual
        if normalized != expected:
            verdict = "WRONG_ANSWER"
            break
        passed += 1
    else:
        verdict = "ACCEPTED"
    return {"verdict":verdict,"passed":passed,"total":len(cases)}

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("problem",choices=sorted(CASES))
    parser.add_argument("source",type=pathlib.Path)
    args=parser.parse_args()
    if args.source.stat().st_size > 64000:
        parser.error("Source too large")
    print(json.dumps(evaluate(args.problem,args.source.read_text(encoding="utf-8"))))
