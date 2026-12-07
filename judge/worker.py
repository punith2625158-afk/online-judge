"""Experimental worker for a dedicated disposable Linux VM."""
import json, os, time, urllib.request, urllib.error
from evaluate import evaluate
BASE=os.getenv("JUDGE_API","http://127.0.0.1:8080").rstrip("/")+"/api/v2/worker"
KEY=os.environ["JUDGE_WORKER_KEY"]
if len(KEY)<32 or not BASE.startswith(("http://127.0.0.1:","https://")):
    raise SystemExit("Require a strong key and loopback or HTTPS")
class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self,*args,**kwargs):
        return None
opener=urllib.request.build_opener(NoRedirect())
def request(path,body=None):
    req=urllib.request.Request(BASE+path,data=json.dumps(body).encode() if body is not None else b"",method="POST",headers={"Authorization":"Bearer "+KEY,"Content-Type":"application/json"})
    with opener.open(req,timeout=10) as r:
        return json.load(r) if r.status!=204 else None
def main():
    while True:
        try:
            job=request("/claim")
            if not job:
                time.sleep(1)
                continue
            try:
                result=evaluate(job["problemId"],job["source"])
            except Exception:
                result={"verdict":"JUDGE_ERROR","passed":0,"total":5}
            result["claimToken"]=job["claimToken"]
            request("/jobs/"+job["id"]+"/result",result)
        except (OSError,ValueError):
            print("Worker request failed; retrying",flush=True)
            time.sleep(3)
if __name__=="__main__":
    main()
