"""Standard library inference for the hosted demo."""
import json
import re
from http.server import BaseHTTPRequestHandler
from pathlib import Path
from urllib.parse import urlsplit

from planner import layout, solve

MODEL = json.loads((Path(__file__).resolve().parents[1] / 'model.json').read_text())
LAYERS = [(list(zip(*w)), b) for w, b in zip(MODEL['weights'], MODEL['biases'])]


def score(x):
    z = [(v-m)/s for v, m, s in zip(x, MODEL['mean'], MODEL['scale'])]
    for columns, biases in LAYERS:
        z = [max(0, bias + sum(a*b for a, b in zip(z, column)))
             for column, bias in zip(columns, biases)]
    return x[0] + z[0]


def rank(board, children):
    return [score(board.features(child)) for child in children]


def run(seed):
    board = layout(seed)
    oracle = board.oracle()
    state = max(oracle, key=oracle.get)
    data = dict(seed=seed, floor=sorted(board.floor), goals=board.goals,
                boxes=state[0], player=state[1], optimal=oracle[state])
    for name, scorer in [('baseline', None), ('neural', rank)]:
        path, expanded = solve(board, state, scorer, 40)
        data[name] = dict(path=path, expanded=expanded)
    return data


class handler(BaseHTTPRequestHandler):
    def do_GET(self):
        match = re.fullmatch(r'seed=([0-9]{4,6})', urlsplit(self.path).query)
        if not match or int(match[1]) < 2000:
            return self.send_error(400)
        body = json.dumps(run(int(match[1]))).encode()
        self.send_response(200)
        self.send_header('Content-Type', 'application/json')
        self.send_header('Cache-Control', 'public, max-age=3600, s-maxage=86400')
        self.send_header('Content-Length', str(len(body)))
        self.end_headers()
        self.wfile.write(body)
