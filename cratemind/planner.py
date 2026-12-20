"""Push-space planning. Coordinates use a padded, stride-8 grid."""
from collections import deque
from functools import lru_cache
from heapq import heappop, heappush
from itertools import count, permutations
from random import Random

DIR = (1, -1, 8, -8)
INF = 1000


def layout(seed):
    rng = Random(seed)
    cells = [8*y+x for y in range(1, 7) for x in range(1, 7)]
    while True:
        floor = set(cells) - set(rng.sample(cells, 5))
        if len(flood(floor, min(floor))) == len(floor):
            return Board(floor, tuple(sorted(rng.sample(sorted(floor), 3))))


def flood(floor, start):
    seen, queue = {start}, [start]
    for p in queue:
        for d in DIR:
            if p+d in floor and p+d not in seen:
                seen.add(p+d)
                queue.append(p+d)
    return seen


def distances(floor, goal):
    # A push needs a walkable square behind the crate as well.
    cost, queue = {goal: 0}, [goal]
    for p in queue:
        for d in DIR:
            if p+d in floor and p+2*d in floor and p+d not in cost:
                cost[p+d] = cost[p]+1
                queue.append(p+d)
    return cost


class Board:
    def __init__(self, floor, goals):
        self.floor, self.goals = floor, goals
        self.cost = [distances(floor, g) for g in goals]
        self.live = set().union(*self.cost)
        self.match = lru_cache(maxsize=20000)(self._match)

    def state(self, boxes, player):
        return tuple(sorted(boxes)), min(flood(self.floor-set(boxes), player))

    def moves(self, state, reverse=False):
        boxes, player = state
        free = self.floor-set(boxes)
        reachable = flood(free, player)
        for b in boxes:
            for d in DIR:
                dest = b+d
                if reverse:
                    if dest not in reachable or dest+d not in free:
                        continue
                    after = dest+d
                else:
                    if b-d not in reachable or dest not in free or dest not in self.live:
                        continue
                    after = b
                yield self.state((set(boxes)-{b}) | {dest}, after), (b, dest)

    def oracle(self):
        """Multi-source reverse BFS includes every solved player component."""
        remaining = self.floor-set(self.goals)
        depth = {}
        while remaining:
            p = min(remaining)
            depth[self.goals, p] = 0
            remaining -= flood(remaining, p)
        queue = deque(depth)
        while queue:
            s = queue.popleft()
            for prev, _ in self.moves(s, reverse=True):
                if prev not in depth:
                    depth[prev] = depth[s]+1
                    queue.append(prev)
        return depth

    def _match(self, boxes):
        return min(sum(t.get(b, INF) for t, b in zip(self.cost, assignment))
                   for assignment in permutations(boxes))

    def features(self, s):
        boxes, p = s
        free = self.floor-set(boxes)
        reach = flood(free, p)
        neighbors = [(b, d) for b in boxes for d in DIR]
        legal = [(b, d) for b, d in neighbors if b-d in reach and b+d in free and b+d in self.live]
        bound = self.match(boxes)
        return [bound, len(reach), len(legal), len(set(b for b, _ in legal)),
                sum(b in self.goals for b in boxes),
                sum(b+d in boxes for b, d in neighbors),
                sum(b+d not in self.floor for b, d in neighbors),
                sum(b+d in reach for b, d in neighbors),
                sum(self.match(tuple(sorted((set(boxes)-{b}) | {b+d}))) < bound for b, d in legal),
                sum(all(b+d not in reach or b-d not in free for d in DIR)
                    for b in boxes if b not in self.goals),
                sum(b in t for b in boxes for t in self.cost)]


def solve(board, initial, rank=None, budget=80, trace=None):
    """Greedy graph search. Both variants share pruning and tie-breaking."""
    serial = count()
    queue = [(0, next(serial), initial)]
    parent = {initial: None}
    expanded = 0
    while queue:
        _, _, s = heappop(queue)
        if s[0] == board.goals:
            path = []
            while parent[s]:
                s, move = parent[s]
                path.append(move)
            return path[::-1], expanded
        if expanded >= budget:
            break
        expanded += 1
        if trace is not None:
            trace.append(s[0])
        children = []
        for child, move in board.moves(s):
            if child in parent or board.match(child[0]) >= INF:
                continue
            parent[child] = (s, move)
            children.append(child)
        if not children:
            continue
        scores = rank(board, children) if rank else [board.match(c[0]) for c in children]
        for score, child in zip(scores, children):
            heappush(queue, (round(float(score), 10), next(serial), child))
    return None, expanded


class PairGuide:
    """Combine disjoint two-crate and single-crate relaxations with an optional neural tie break."""

    def __init__(self, board, network=None):
        self.network = network
        self.tables = []
        for goal, single in zip(board.goals, board.cost):
            pair = Board(board.floor, tuple(g for g in board.goals if g != goal))
            self.tables.append((pair.oracle(), single))

    def bound(self, board, state):
        boxes, player = state
        strongest = 0
        for single in boxes:
            key = board.state(set(boxes)-{single}, player)
            best = min(table.get(key, INF) + dist.get(single, INF)
                       for table, dist in self.tables)
            strongest = max(strongest, best)
        return strongest

    def __call__(self, board, children):
        estimates = self.network(board, children) if self.network else [0]*len(children)
        return [self.bound(board, child) + 0.25*min(3, max(0, v-board.match(child[0])))
                for child, v in zip(children, estimates)]
