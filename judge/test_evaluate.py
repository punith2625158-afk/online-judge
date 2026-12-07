import unittest
from evaluate import evaluate, CASES

class EvaluationTests(unittest.TestCase):
    def test_accepted(self):
        answers = dict(CASES["sum"])
        self.assertEqual(evaluate("sum","class Main {}",lambda s,i:("OK",answers[i]+"\n")),
                         {"verdict":"ACCEPTED","passed":5,"total":5})
    def test_wrong_answer(self):
        self.assertEqual(evaluate("sum","x",lambda s,i:("OK","wrong"))["verdict"],"WRONG_ANSWER")
    def test_preserves_spaces(self):
        self.assertEqual(evaluate("sum","x",lambda s,i:("OK","5 "))["verdict"],"WRONG_ANSWER")
    def test_failure_verdicts(self):
        for verdict in ["COMPILE_ERROR","RUNTIME_ERROR","TIME_LIMIT_EXCEEDED","OUTPUT_LIMIT_EXCEEDED","JUDGE_ERROR"]:
            with self.subTest(verdict=verdict):
                self.assertEqual(evaluate("sum","x",lambda s,i:(verdict,""))["verdict"],verdict)
    def test_invalid(self):
        for problem,source in [("bad","x"),("sum",""),("sum","x"*16001)]:
            with self.assertRaises(ValueError):
                evaluate(problem,source)
if __name__=="__main__":
    unittest.main()
