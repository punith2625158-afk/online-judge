from http.client import HTTPConnection
import json
import threading
import unittest

from app import Console, HTTPServer
from test_planner import exact


class ConsoleTest(unittest.TestCase):
    def test_live(self):
        with HTTPServer(('127.0.0.1', 0), Console) as http:
            threading.Thread(target=http.serve_forever, daemon=True).start()
            try:
                for url, expected in [('/', 200), ('/results.json', 200),
                                      ('/solve/1001', 400), ('/solve/abc', 400),
                                      ('/../model.json', 404), ('/solve/2378', 200)]:
                    client = HTTPConnection(*http.server_address, timeout=10)
                    client.request('GET', url)
                    res = client.getresponse()
                    body = res.read()
                    client.close()
                    self.assertEqual(expected, res.status)
                    if url == '/solve/2378':
                        row = json.loads(body)
                        self.assertEqual(exact(row), row['optimal'])
            finally:
                http.shutdown()
