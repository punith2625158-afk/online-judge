"""Exercise real HTTP, PostgreSQL and Docker worker together on a disposable CI runner."""
import json, time, urllib.request, urllib.error, http.cookiejar, pathlib
BASE="http://127.0.0.1:8080"
client=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
def call(path,body=None,csrf=None):
    headers={"Content-Type":"application/json"} if body is not None else {}
    if csrf: headers["X-CSRF-Token"]=csrf
    with client.open(urllib.request.Request(BASE+path,data=json.dumps(body).encode() if body is not None else None,headers=headers),timeout=10) as r:
        return json.load(r) if r.status!=204 else None
def main():
    catalog=call("/api/problems")
    fixtures=json.loads((pathlib.Path(__file__).resolve().parents[1]/"judge"/"cases.json").read_text())
    assert len(catalog)==12 and {p["id"] for p in catalog}==set(fixtures)
    for problem in catalog:
        pid=problem["id"]
        assert len(fixtures[pid])==5
        assert call("/api/reference",{"problemId":pid,"input":problem["exampleInput"]})["output"]==problem["exampleOutput"]
        for input_,output in fixtures[pid]:
            actual=call("/api/reference",{"problemId":pid,"input":input_})
            assert actual=={"output":output,"mode":"REFERENCE_ONLY"},(pid,input_,actual)
    print("All 60 reference fixtures and catalog examples agree")
    session=call("/api/v2/register",{"username":"integration_user","password":"local-test-pass-2026"})
    assert session["executionEnabled"]
    job=call("/api/v2/jobs",{"problemId":"sum","source":"import java.util.Scanner; public class Main {public static void main(String[] args){Scanner s=new Scanner(System.in);System.out.println(s.nextLong()+s.nextLong());}}"},session["csrf"])
    deadline=time.monotonic()+180
    while time.monotonic()<deadline:
        actual=call("/api/v2/jobs/"+job["id"])
        if actual["status"] not in ("QUEUED","RUNNING"):
            assert actual["status"]=="ACCEPTED" and actual["passed"]==5,actual
            assert any(x["username"]=="integration_user" and x["solved"]==1 for x in call("/api/v2/leaderboard"))
            print("HTTP + PostgreSQL + Docker judge: passed")
            return
        time.sleep(2)
    raise AssertionError("Judge did not complete")
if __name__=="__main__":main()
