"""Independent cell-by-cell verification without reverse moves or heuristic pruning."""
import json
import unittest
from collections import deque

from experiment import ROOT, TRAIN, TEST, case, guided, layout, load_model


def exact(row):
    floor, targets = set(row['floor']), frozenset(row['goals'])
    initial = (row['player'], frozenset(row['boxes']))
    queue = deque([(0, initial)])
    visited = set()
    while queue:
        cost, state = queue.popleft()
        if state in visited:
            continue
        visited.add(state)
        player, boxes = state
        if boxes == targets:
            return cost
        for step in (-8, 8, -1, 1):
            p = player + step
            if p not in floor:
                continue
            if p not in boxes:
                queue.appendleft((cost, (p, boxes)))
            elif p+step in floor and p+step not in boxes:
                queue.append((cost+1, (p, boxes-{p} | {p+step})))


class Audit(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.rows = json.loads((ROOT/'results.json').read_text())['cases']

    def test_split(self):
        self.assertEqual([r['seed'] for r in self.rows], list(TEST))
        floors = [tuple(sorted(layout(s).floor)) for s in [*TRAIN, *TEST]]
        self.assertEqual(len(floors), len(set(floors)))

    def test_reproduce(self):
        rank = guided(load_model())
        for r in self.rows:
            self.assertEqual(r, json.loads(json.dumps(case(r['seed'], rank))))

    def test_hosted_model(self):
        from api.solve import run
        for r in self.rows:
            self.assertEqual(r, json.loads(json.dumps(run(r['seed']))))

    def test_optimum(self):
        for r in self.rows:
            self.assertEqual(exact(r), r['optimal'], r['seed'])

    def test_replay(self):
        for r in self.rows:
            for strategy in ("baseline", "neural", "pair", "hybrid"):
                if strategy not in r:
                    continue
                path = r[strategy]['path']
                if path is None:
                    continue
                boxes, p = set(r['boxes']), r['player']
                for src, dest in path:
                    self.assertIn(src, boxes)
                    self.assertIn(dest-src, [-1, 1, -8, 8])
                    free = set(r['floor'])-boxes
                    self.assertIn(dest, free)
                    seen, stack = {p}, [p]
                    while stack:
                        cell = stack.pop()
                        for nxt in [cell-1, cell+1, cell+8, cell-8]:
                            if nxt in free and nxt not in seen:
                                seen.add(nxt)
                                stack.append(nxt)
                    self.assertIn(2*src-dest, seen)
                    boxes.remove(src)
                    boxes.add(dest)
                    p = src
                self.assertEqual(boxes, set(r['goals']))

    def test_budget_replays(self):
        from lab import BUDGETS, cutoff
        from planner import PairGuide, solve
        from api.solve import rank
        rows = json.loads((ROOT/'lab.json').read_text())
        self.assertEqual([r['seed'] for r in rows], list(TEST))
        for row, original in zip(rows, self.rows):
            board = layout(row['seed'])
            initial = (tuple(row['boxes']), row['player'])
            for name, scorer in [("baseline", None), ("neural", rank), ("pair", PairGuide(board)), ("hybrid", PairGuide(board, rank))]:
                data = row[name]
                if name in original:
                    self.assertEqual(cutoff(data, 40), original[name])
                for budget in BUDGETS:
                    trace = []
                    path, count = solve(board, initial, scorer, budget, trace)
                    self.assertEqual(cutoff(data, budget),
                                     json.loads(json.dumps(dict(path=path, expanded=count))))
                    self.assertEqual(data['trace'][:budget], list(map(list, trace)))
        self.rows = rows
        self.test_replay()

    def test_pair_bound(self):
        from planner import PairGuide
        for seed in range(1000, 1010):
            board = layout(seed)
            guide = PairGuide(board)
            for state, optimum in board.oracle().items():
                bound = guide.bound(board, state)
                self.assertLessEqual(bound, optimum)
                self.assertGreaterEqual(bound, board.match(state[0]))
