"""Record a deterministic search prefix for interactive budget comparisons."""
import json
from pathlib import Path
from api.solve import run

ROOT = Path(__file__).resolve().parent
BUDGETS = (16, 24, 40, 80, 160)


def cutoff(result, limit):
    return dict(expanded=min(limit, result['expanded']),
                path=result['path'] if result['expanded'] <= limit else None)


if __name__ == '__main__':
    rows = [run(seed, 160, True) for seed in range(1000, 1080)]
    for limit in BUDGETS:
        print(limit, [sum(cutoff(r[k], limit)['path'] is not None for r in rows)
                      for k in ('baseline', 'neural', 'pair', 'hybrid')])
    (ROOT/'lab.json').write_text(json.dumps(rows, separators=(',', ':'))+'\n')
