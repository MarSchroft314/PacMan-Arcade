# Pac-Man — Project Explanation and Presentation Notes

## 1. Java Game Implementation and Functionality

The project is a graphical neo-arcade Pac-Man game built in **Java using Swing, Java2D, and pure-JDK audio synthesis (`javax.sound.sampled`)**.

- The player moves using **arrow keys or WASD**, collects pellets and timed bonus fruits, uses power pellets, and avoids four moving ghosts.
- **Three lives** start each run; catching ghosts while powered awards escalating bonuses (`200 → 400 → 800 → 1,600`).
- Collecting every pellet unlocks the top-center exit; reaching it awards `+1,000` points and opens the next maze while keeping score and remaining lives.
- Three **21×21** mazes rotate continuously: **Circuit (Cobalt Blue, 209 pellets), Crossroads (Electric Teal, 225), and Switchback (Neon Violet, 221)**.
- Interactive tools include **selectable-algorithm Hints (`H`)**, toggleable **Ghost AI Path Overlays (`G`)**, **Safe A\* Autopilot (`T`)**, **retro sound effects (`M`)**, and pause/restart (`Space` / `R`).
- Modular OOP design: `ArcadeModel` handles game rules, `ArcadeMaps` defines mazes and themes, `ArcadeSound` synthesizes PCM audio off the EDT, `PacManGame` houses the 8 shared algorithms and benchmark suite, and `PacManArcade` renders the 4-tab GUI.

## 2. Algorithm Selection and Implementation (BFS, A\*, + 6 Outside BFS/A\*)

The assignment suggests **BFS** and **A\* Search** and encourages exploring additional algorithms beyond the core paradigms:

### Point-to-Point Algorithms (`Start → Goal`)
1. **BFS (Suggested Baseline):** FIFO `ArrayDeque` explores equal-distance layers; guaranteed shortest path on unweighted grids. Drives **Blinky**.
2. **A\* Search (Suggested Baseline):** `PriorityQueue` ordered by `f(n) = g(n) + h(n)` with admissible & consistent Manhattan distance `|dr| + |dc|`. Goal-directed and optimal. Drives **Pinky**, default Hints, and Safe Autopilot.
3. **DFS (Outside BFS/A\*):** LIFO stack dives down corridors before backtracking. Complete on finite graphs, **non-optimal** — demonstrates why uninformed depth-first search produces long detours compared to BFS/A\*.
4. **Greedy Best-First Search (Outside BFS/A\*):** `PriorityQueue` ordered solely by `h(n)`. Expands very few cells but can commit to suboptimal corridors. Drives **Clyde**.
5. **Bidirectional BFS (Outside BFS/A\*):** Two alternating BFS frontiers expanding from `S` and `G` until they meet in the middle. Optimal without needing a heuristic. Drives **Inky**.

### Collect-All-Fruits Tour Planners (`Start → All Items → Goal`, Outside BFS/A\*)
6. **Backtracking + Branch & Bound:** Precomputes pairwise BFS distances, then searches fruit permutations recursively while pruning any branch whose lower bound exceeds the best complete tour found so far. **Optimal**.
7. **Held-Karp Dynamic Programming:** Bitmask DP (`dp[mask][last]`) avoids recomputing subproblems across permutations in `O(2^K · K²)`. **Optimal**.
8. **Greedy Nearest Neighbour:** Repeated early-exit BFS always grabs the closest remaining fruit next. Fast (`O(K · (V + E))`) but **non-optimal** on clustered layouts.

## 3. Performance Testing and Data Collection

The **Results** tab (and `--benchmark` CLI flag) measures all **8 algorithms** across **5×5, 10×10, 20×20, 30×30, and 50×50** seeded maps:

- **200 total measured trials** (5 runs × 8 algorithms × 5 sizes), preceded by JVM warm-up runs (`200` per path algorithm, `40` per tour planner per size) with alternating execution order.
- Displays **visited cells, path length (moves), average execution time (ms), allocated heap memory (KiB), and peak frontier / search states**.
- Two multi-series charts toggle between **Time & Memory** and **Visited & Path**.
- **Export CSV + SVG** generates `pacman_raw_runs.csv` (200 trials), `pacman_performance.csv` (40 average rows), metric CSVs, and dark-themed SVG graphs for presentation slides.

## 4. Time and Space Complexity Analysis

Let **N** be the maze width, **V = N²** cells, **E ≤ 4V** edges, and **K** collectible fruits:

| Algorithm | Worst-Case Time | Auxiliary Space | Optimal? |
|---|---|---|---|
| BFS | O(V + E) = **O(N²)** | O(V) = **O(N²)** | Yes |
| A\* Search | O(V log V) = **O(N² log N)** | O(V) = **O(N²)** | Yes |
| DFS | O(V + E) = **O(N²)** | O(V) = **O(N²)** | No |
| Greedy Best-First | O(V log V) = **O(N² log N)** | O(V) = **O(N²)** | No |
| Bidirectional BFS | O(V + E) = **O(N²)** | O(V) = **O(N²)** | Yes |
| Backtracking + B&B | O(K!) worst, pruned | O(K + K² + K·V) | Yes |
| Held-Karp DP | O(2^K · K²) | O(2^K · K) | Yes |
| Greedy Nearest Neighbour | O(K · (V + E)) | O(V) | No |

**Key takeaway:** Expanding fewer cells (e.g., A\* or Greedy) does not automatically yield lower millisecond runtime on small/medium mazes because `PriorityQueue` heap operations have logarithmic overhead compared to `ArrayDeque`'s O(1) operations.

## 5. Presentation Flow

1. **`Play` tab:** Move with WASD/Arrows, press **`G`** to show all 4 ghosts using **BFS, A\*, Bi-BFS, and Greedy** live on the board, press **`H`** with different hint algorithms, demonstrate power pellets / bonus fruit / **`T`** autopilot.
2. **`Algorithms` tab:** Run **`Race All`** at `20×20` and `50×50` to show BFS, A\*, Bi-BFS, DFS, and Greedy side-by-side; switch to **`Collect Fruits → Goal (3)`** to compare Backtracking, Held-Karp, and Greedy NN; use **`Compare 2`** for focused comparisons.
3. **`Results` tab:** Run the 200-trial benchmark, toggle **`Time & Memory`** and **`Visited & Path`** charts, and show **`Collect Fruits`** results.
4. **`Guide` tab:** Walk through the Big-O summary table and algorithm selection rationales.
