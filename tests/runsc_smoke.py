"""Run exclusively on an isolated CI runner or disposable worker VM."""
import pathlib
import subprocess
import sys
from functools import partial
sys.path.insert(0,str(pathlib.Path(__file__).resolve().parents[1]/"judge"))
from evaluate import evaluate,run_case
from worker import sandbox_config
image=subprocess.check_output(["docker","image","inspect","--format","{{.Id}}","online-judge-runner:local"],text=True).strip()
runtime=sandbox_config(True,image)
runner=partial(run_case,runtime=runtime,image=image)
sample=pathlib.Path(__file__).resolve().parents[1]/"judge"/"samples"/"Main.java"
assert evaluate("sum",sample.read_text(),runner)=={"verdict":"ACCEPTED","passed":5,"total":5}
checks=[
 ("public class Main {public static void main(String[] args){throw new RuntimeException();}}","RUNTIME_ERROR"),
 ("public class Main {public static void main(String[] args){while(true){}}}","TIME_LIMIT_EXCEEDED"),
 ("public class Main {public static void main(String[] args){System.out.print(\"x\".repeat(100000));}}","OUTPUT_LIMIT_EXCEEDED"),
]
for source,expected in checks:
    actual=runner(source,"")
    assert actual[0]==expected,actual
print("gVisor accepted, runtime error, timeout and output cap checks passed")
