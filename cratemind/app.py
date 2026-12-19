"""Local evaluation console. Only explicit assets and bounded seed IDs are served."""
import json
from http.server import BaseHTTPRequestHandler, HTTPServer

from pathlib import Path
from api.solve import run
ROOT = Path(__file__).resolve().parent



class Console(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path.startswith('/api/solve?seed='):
            self.path = '/solve/' + self.path.split('=', 1)[1]
        if self.path == '/':
            body, mime = (ROOT/'index.html').read_bytes(), 'text/html'
        elif self.path in ("/results.json", "/lab.json"):
            body, mime = (ROOT/self.path[1:]).read_bytes(), 'application/json'
        elif self.path.startswith('/solve/'):
            seed = self.path[7:]
            if not seed.isascii() or not seed.isdecimal() or len(seed) > 6 or int(seed) < 2000:
                return self.send_error(400)
            body = json.dumps(run(int(seed), 160, True)).encode()
            mime = 'application/json'
        else:
            return self.send_error(404)
        self.send_response(200)
        self.send_header('Content-Type', mime + '; charset=utf-8')
        self.send_header('Content-Length', str(len(body)))
        self.end_headers()
        self.wfile.write(body)


if __name__ == '__main__':
    print('CrateMind at http://127.0.0.1:8090')
    HTTPServer(('127.0.0.1', 8090), Console).serve_forever()
