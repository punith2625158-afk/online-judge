# CrateMind

[Open the live demo](https://cratemind-lab.vercel.app/) · Press **Play** on layout 1004 to see pair search recover a puzzle the neural planner misses.

**Can a neural network identify promising warehouse puzzle moves that a distance heuristic misses?** CrateMind combines supervised learning with graph search. It learns from exact solutions to generated three-crate Sokoban layouts. No LLM, API key or remote inference service is needed.

## Validation on 200 new layouts

| Planner | Solved in 40 expansions | Minimum pushes | Median planner time |
|---|---:|---:|---:|
| Assignment | 160 | 146 | 1.38 ms |
| Neural | 194 | 173 | 13.78 ms |
| Pair search | 198 | 192 | 20.85 ms |
| Hybrid | 197 | 191 | 34.57 ms |

The original 80 cases informed development. After defining both new planners, we evaluated seeds 5000–5199 with 200 distinct floor plans disjoint from training and the original benchmark. Run `python compare.py` to regenerate [validation.json](validation.json). Single-run local timings include planner setup and search, excluding model loading, layout generation, exact labeling and network latency. Timing varies with machine load. The one-case difference between pair and hybrid is too small to establish a general winner.

**Pair search** builds three reverse distance tables for two crates on two targets. For each choice of isolated crate, try each possible target for it. Add its single-crate distance to the remaining pair's table distance and take the cheapest assignment. The maximum over the three splits is a lower bound. Any complete plan projects to valid plans for the two disjoint groups after removing the other crates, so their combined minimum cannot exceed the original cost. The tables use only the floor and targets. No three-crate solution labels enter this calculation.

**Hybrid** adds a bounded neural residual below one push to break integer ties. Extra preprocessing is outside the forward expansion budget. The new methods reuse the existing network where applicable. No retraining took place.

**Inspect failures.** Use the buttons below the demo to load 5174 (pair beats hybrid), 5194 (neural alone succeeds), or 5023 (all fail at 40). Increase the limit to examine recovery.

## Original 80 layouts

| Planner | Solved within 40 expansions | Minimum-push solutions | Mean states expanded, including failures |
| --- | ---: | ---: | ---: |
| Wall-aware minimum assignment | 62/80 (77.5%) | 55 | 22.05 |
| Assignment + learned residual | 76/80 (95%) | 66 | 17.52 |
| Pair search | 79/80 | 79 | 14.70 |
| Hybrid | 80/80 | 78 | 14.51 |

The neural planner solved 16 cases the baseline missed and lost two the baseline solved. Both solved 60 and both failed two. This is a **17.5 percentage point** gain on this fixed benchmark. Search expansions measure work in the graph. Model inference adds per-node cost, so these results do not establish a wall-clock speedup.

## Search budget sensitivity

| Allowed expansions | Baseline solved | Neural solved |
|---:|---:|---:|
| 16 | 39 | 47 |
| 24 | 56 | 68 |
| 40 | 62 | 76 |
| 80 | 68 | 79 |
| 160 | 76 | 80 |

The neural advantage shrinks to four extra solutions at 160 expansions. These are repeated measurements on the same 80 layouts. The 40-expansion benchmark remains the primary comparison.

Try layout 1001 at 40 expansions. Select **Search heatmap** to see where crates appeared during search, then move the slider. Each square counts the fraction of expanded states containing a crate there. The orange intensity uses a square-root scale. This shows search occupancy, not model attention. Switch back to play the solution.

The planner uses the budget only as a stopping condition. The console truncates deterministic traces recorded at 160 expansions to show smaller budgets immediately. The test suite independently reruns all four planners for every layout at each budget and checks the paths, counts and recorded positions. Run `python lab.py` after changing the saved model to regenerate lab.json. Live API results include up to 160 expansions and the full trace for each planner.

## Run the comparison

Use Python 3.12. From the repository root on the cratemind branch run the following in a virtual environment.

```sh
cd cratemind
python -m pip install -r requirements.txt
python app.py
```

Open [the local console](http://127.0.0.1:8090). Use the planner menus and the **Left only** and **Right only** filters to examine disagreements. Scrub the push slider or play the two paths together. **Solve a new layout** runs all four planners on a fresh seed outside the benchmark. To reproduce a live case, request a URL such as [/solve/2378](http://127.0.0.1:8090/solve/2378).

## Reproduce the experiment

```sh
python -m unittest -v
python experiment.py
python lab.py
python -m unittest -v
```

The first run checks the committed weights and results. Training overwrites model.json and results.json. Set OPENBLAS_NUM_THREADS and OMP_NUM_THREADS to 1 before training for the reference configuration. Numerical differences across platforms can affect rankings. The serialized model uses plain JSON and NumPy inference. Training checks the exported network against scikit-learn predictions.

### 1. Build the teacher

Each 6×6 floor has five interior obstacles and three destinations. A state stores sorted crate positions and the smallest cell accessible to the pusher without moving a crate. This merges equivalent walking routes. Multi-source reverse BFS starts at every solved pusher component and enumerates valid predecessor pushes. Its labels measure minimum pushes, ignoring walking distance.

### 2. Learn the extra cost

Training uses seeds 0–119 and 30,652 labeled examples. The baseline assigns crates to distinct targets by trying all six permutations of reverse-push distances, ignoring other crates. The target for solvable states is the exact cost minus that lower bound. Sampled unreachable neighbors with finite assignment cost receive a penalty of 12. This finite penalty is a modeling choice, so the planner never prunes a state based on the network.

The standardized 11 inputs capture assignment cost, reachable area, push count, movable crates, filled goals, crate adjacency, wall contacts, reachable crate sides, improving pushes, blocked off-target crates and crate-to-goal connectivity. A 48 → 24 ReLU network uses Adam, early stopping and seed 42. Training stopped at epoch 86. The internal early-stopping split is by example. The external evaluation is by layout.

### 3. Plan and verify

All four greedy best-first planners share legal moves, static dead-square pruning, duplicate suppression, insertion-order tie breaking and a 40-expansion limit. The neural score adds the nonnegative predicted residual to the assignment bound. No planner guarantees optimality.

For each test seed 1000–1079 the benchmark takes one farthest solvable state from reverse BFS. The oracle selects the task and supplies the reference answer. The planner receives only the board and initial state. The live generator uses the same procedure, so request latency includes oracle generation.

[test_planner.py](test_planner.py) checks all 200 floor layouts are distinct, reproduces the saved predictions and searches, independently computes optima using cell-level 0–1 BFS, and verifies every successful path including the walk to each pushing position. [test_app.py](test_app.py) exercises the HTTP server. [results.json](results.json) stores the 80 cases and paths. Cell IDs use 8 × row + column with a one-cell wall border.

## Limits

The benchmark covers one synthetic generator, a fixed crate count, known-solvable starts and one training seed. It does not measure real robot navigation, arbitrary warehouse layouts or unsolvable-start detection. Stronger follow-up comparisons would include A* without a tight budget, several model seeds and larger boards. The console binds to loopback for local demos.

## Hosted inference

[Live solver example](https://cratemind-lab.vercel.app/api/solve?seed=2378)

The Vercel project uses index.html, lab.json, model.json, planner.py, api/solve.py and vercel.json from this directory. Upload only these six files with paths preserved. The hosted function uses standard-library inference from the trained weights. Search rounds scores to ten decimal places before tie-breaking to avoid divergent floating-point rankings. The model parity test compares all paths and expansion counts on the 80 reference layouts. Local training dependencies are separate from hosting. Deployments are manual.
