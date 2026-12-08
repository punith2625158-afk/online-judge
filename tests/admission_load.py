"""Bounded admission test, only against a disposable loopback CI API with no worker."""
import concurrent.futures
import http.cookiejar
import json
import statistics
import time
import urllib.error
import urllib.request

BASE="http://127.0.0.1:8080"
def setup(n):
    client=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
    request=urllib.request.Request(BASE+"/api/v2/register",data=json.dumps({"username":f"load_user_{n}","password":"ci-test-password-2026"}).encode(),headers={"Content-Type":"application/json"})
    with client.open(request,timeout=15) as res:
        session=json.load(res)
        assert session["executionEnabled"]
    cookie="; ".join(c.name+"="+c.value for handler in client.handlers if isinstance(handler,urllib.request.HTTPCookieProcessor) for c in handler.cookiejar)
    return cookie,session["csrf"]

def submit(credentials):
    cookie,csrf=credentials
    req=urllib.request.Request(BASE+"/api/v2/jobs",data=b'{"problemId":"sum","source":"class Main {}"}',headers={"Content-Type":"application/json","Cookie":cookie,"X-CSRF-Token":csrf})
    start=time.monotonic()
    try:
        with urllib.request.urlopen(req,timeout=15) as response:
            code=response.status
    except urllib.error.HTTPError as error:
        code=error.code
    return code,round((time.monotonic()-start)*1000,2)

if __name__=="__main__":
    users=[setup(n) for n in range(10)]
    with concurrent.futures.ThreadPoolExecutor(max_workers=20) as pool:
        results=list(pool.map(submit,[u for u in users for _ in range(10)]))
    for i in range(10):
        codes=[x[0] for x in results[i*10:(i+1)*10]]
        assert codes.count(202)==5 and codes.count(429)==5,codes
    durations=sorted(x[1] for x in results)
    print(json.dumps({"requests":100,"accepted":50,"rate_limited":50,"concurrency":20,"median_ms":statistics.median(durations),"p95_ms":durations[94],"max_ms":max(durations)}))
