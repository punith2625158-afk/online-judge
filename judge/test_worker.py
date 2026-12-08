import unittest
import urllib.error
from worker import validate_base, deliver, sandbox_config

class WorkerTests(unittest.TestCase):
    def test_public_requires_pinned_image(self):
        with self.assertRaises(ValueError):
            sandbox_config(True,"online-judge-runner:local")
    def test_public_runtime_missing_fails_closed(self):
        with self.assertRaises(ValueError):
            sandbox_config(True,"sha256:"+"a"*64,lambda *a,**kw:b'{"runc":{}}')
    def test_public_runtime_and_image(self):
        image="sha256:"+"a"*64
        responses=iter([b'{"runsc":{}}',image.encode()])
        self.assertEqual(sandbox_config(True,image,lambda *a,**kw:next(responses)),"runsc")
        self.assertEqual(sandbox_config(False,"local"),"runc")
    def test_urls(self):
        self.assertEqual(validate_base("http://127.0.0.1:8080"),"http://127.0.0.1:8080/api/v2/worker")
        self.assertEqual(validate_base("https://example.org/"),"https://example.org/api/v2/worker")
        for value in ["http://example.org","http://127.0.0.1:8080@example.org","https://user:secret@example.org","https://example.org?x=1"]:
            with self.subTest(value=value),self.assertRaises(ValueError):
                validate_base(value)
    def test_retry_transient(self):
        calls=[]
        def request(path,body):
            calls.append((path,body))
            if len(calls)==1: raise OSError("connection reset")
        self.assertTrue(deliver(request,{"id":"job","claimToken":"token"},{"verdict":"ACCEPTED"},lambda _:None))
        self.assertEqual(len(calls),2)
        self.assertEqual(calls[0],calls[1])
    def test_conflict_stops_retries(self):
        calls=[]
        def request(path,body):
            calls.append(path)
            raise urllib.error.HTTPError(path,409,"stale",{},None)
        self.assertFalse(deliver(request,{"id":"job","claimToken":"token"},{},lambda _:None))
        self.assertEqual(len(calls),1)
    def test_auth_failure_propagates(self):
        def request(path,body): raise urllib.error.HTTPError(path,401,"auth",{},None)
        with self.assertRaises(urllib.error.HTTPError):
            deliver(request,{"id":"job","claimToken":"token"},{},lambda _:None)
if __name__=="__main__":
    unittest.main()
