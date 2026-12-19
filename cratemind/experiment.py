"""Train a residual value network and evaluate by held-out layout."""
import json
import random
import statistics
from pathlib import Path

import numpy as np
from sklearn.neural_network import MLPRegressor
from sklearn.preprocessing import StandardScaler

from planner import INF, layout, solve

ROOT = Path(__file__).resolve().parent
TRAIN = range(120)
TEST = range(1000, 1080)
BUDGET = 40


def examples(seed):
    rng = random.Random(seed)
    board = layout(seed)
    oracle = board.oracle()
    samples = rng.sample(list(oracle), min(len(oracle), 220))
    negatives = set()
    for s in samples:
        for child, _ in board.moves(s):
            if child not in oracle and board.match(child[0]) < INF:
                negatives.add(child)
    for s in samples:
        yield board.features(s), oracle[s] - board.match(s[0])
    for s in rng.sample(sorted(negatives), min(len(negatives), 110)):
        yield board.features(s), 12


def train():
    x, y = zip(*(pair for seed in TRAIN for pair in examples(seed)))
    scaler = StandardScaler()
    model = MLPRegressor(hidden_layer_sizes=(48, 24), random_state=42,
                         max_iter=120, early_stopping=True, batch_size=128)
    model.fit(scaler.fit_transform(x), y)
    params = dict(mean=scaler.mean_.tolist(), scale=scaler.scale_.tolist(),
                  weights=[w.tolist() for w in model.coefs_],
                  biases=[b.tolist() for b in model.intercepts_],
                  samples=len(y), epochs=model.n_iter_)
    (ROOT/'model.json').write_text(json.dumps(params, separators=(',', ':'))+'\n')
    predict = load_model()
    np.testing.assert_allclose(predict(np.array(x[:100])),
                               model.predict(scaler.transform(x[:100])), atol=1e-8)
    print(len(y), 'states,', model.n_iter_, 'epochs', flush=True)


def load_model():
    params = json.loads((ROOT/'model.json').read_text())
    layers = list(zip(map(np.array, params['weights']), map(np.array, params['biases'])))

    def predict(x):
        z = (x - params['mean']) / params['scale']
        for w, b in layers[:-1]:
            z = np.maximum(0, z @ w + b)
        w, b = layers[-1]
        return (z @ w + b).ravel()
    return predict


def guided(predict):
    def rank(board, children):
        x = np.array([board.features(c) for c in children])
        return x[:, 0] + np.maximum(0, predict(x))
    return rank


def case(seed, rank):
    board = layout(seed)
    oracle = board.oracle()
    initial = max(oracle, key=oracle.get)
    result = dict(seed=seed, floor=sorted(board.floor), goals=board.goals,
                  boxes=initial[0], player=initial[1], optimal=oracle[initial])
    for name, scorer in [('baseline', None), ('neural', rank)]:
        path, expanded = solve(board, initial, scorer, BUDGET)
        result[name] = dict(path=path, expanded=expanded)
    return result


def evaluate():
    rank = guided(load_model())
    rows = [case(i, rank) for i in TEST]
    summary = {}
    for name in ['baseline', 'neural']:
        solved = [r for r in rows if r[name]['path'] is not None]
        summary[name] = dict(solved=len(solved),
            optimal=sum(len(r[name]['path']) == r['optimal'] for r in solved),
            mean_expanded=round(statistics.mean(r[name]['expanded'] for r in rows), 2))
    report = dict(budget=BUDGET, summary=summary, cases=rows)
    (ROOT/'results.json').write_text(json.dumps(report, indent=1)+'\n')
    print(summary)


if __name__ == '__main__':
    train()
    evaluate()
