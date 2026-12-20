import json
from time import perf_counter
from statistics import median

from api.solve import rank
from planner import PairGuide, layout, solve


def measure(seed):
    board = layout(seed)
    depths = board.oracle()
    initial = max(depths, key=depths.get)
    result = dict(seed=seed, optimal=depths[initial])
    for name in ['baseline', 'neural', 'pair', 'hybrid']:
        b = layout(seed)
        start = perf_counter()
        scorer = rank if name in ('neural', 'hybrid') else None
        if name in ('pair', 'hybrid'):
            scorer = PairGuide(b, scorer)
        path, expanded = solve(b, initial, scorer, 40)
        ms = round((perf_counter()-start)*1000, 3)
        result[name] = dict(pushes=None if path is None else len(path), expanded=expanded, ms=ms)
    return result


def report(rows):
    for key in ['baseline', 'neural', 'pair', 'hybrid']:
        print(key, sum(r[key]['pushes'] is not None for r in rows),
              sum(r[key]['pushes']==r['optimal'] for r in rows),
              median(r[key]['ms'] for r in rows))


if __name__ == '__main__':
    rows = [measure(seed) for seed in range(5000, 5200)]
    report(rows)
    with open('validation.json', 'w') as f:
        json.dump(rows, f, indent=1)
