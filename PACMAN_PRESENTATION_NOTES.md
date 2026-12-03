# Pac-Man — Project Explanation and Presentation Notes

## 1. Java Game Implementation and Functionality

The project is a graphical neo-arcade Pac-Man game built in **Java using Swing, Java2D, and pure-JDK audio synthesis (`javax.sound.sampled`)**.

- The player moves using **arrow keys or WASD**, collects pellets and timed bonus fruits, uses power pellets, and avoids four moving ghosts.
- **Three lives** start each run; catching ghosts while powered awards escalating bonuses (`200 → 400 → 800 → 1,600`).
- Collecting every pellet unlocks the top-center exit; reaching it awards `+1,000` points and opens the next maze while keeping score and remaining lives.
- Three **21×21** mazes rotate continuously: **Circuit (Cobalt Blue, 209 pellets), Crossroads (Electric Teal, 225), and Switchback (Neon Violet, 221)**.
- Interactive tools include **selectable-algorithm Hints (`H`)**, toggleable **Ghost AI Path Overlays (`G`)**, **Safe A\* Autopilot (`T`)**, **retro sound effects (`M`)**, and pause/restart (`Space` / `R`).
- Modular OOP design: `ArcadeModel` handles game rules, `ArcadeMaps` defines mazes and themes, `ArcadeSound` synthesizes PCM audio off the EDT, `PacManGame` houses the 4 shared algorithms and benchmark suite, and `PacManArcade` renders the 4-tab GUI.

## 2. Algorithm Selection: Clean 2×2 Matrix (BFS, A\*, DFS, Greedy)

The assignment suggests **BFS** and **A\* Search**, and encourages exploring beyond them. We chose **DFS** and **Greedy Best-First Search** because they are intuitive, easy to explain in under a minute each, and form a clean **2×2 matrix** with BFS and A\*:

| | **Optimal (Shortest Path)** | **Non-Optimal (Trade-off Contrast)** |
|---|---|---|
| **Uninformed (No Goal Distance)** | **BFS** — FIFO Queue (`ArrayDeque`) · *Blinky* | **DFS** — LIFO Stack (`ArrayDeque`) · *Inky* |
| **Informed (Uses Manhattan `h`)** | **A\*** — `PriorityQueue` on `f = g + h` · *Pinky* | **Greedy** — `PriorityQueue` on `h` only · *Clyde* |

1. **BFS (Suggested Baseline):** Explores one ring/layer at a time using a FIFO queue; first time reaching `G` is guaranteed shortest.
2. **A\* Search (Suggested Baseline):** Ranks cells by `f(n) = g(n) + h(n)` where `g` is steps walked so far and `h` is Manhattan distance `|dr| + |dc|`. Aims toward `G` while staying optimal.
3. **DFS (Added Easy Algorithm #1):** Uses a LIFO stack instead of BFS's queue—dives down one corridor until hitting a dead-end, then backtracks. Easy to implement, but can take very long detours.
4. **Greedy Best-First Search (Added Easy Algorithm #2):** Simply A\* without `g(n)`—orders solely by `h(n)`. Very fast and visits very few cells, but dead-ends can trap it into suboptimal paths.

## 3. Performance Testing and Data Collection

The **Results** tab (and `--benchmark` CLI flag) measures all **4 algorithms** across **5×5, 10×10, 20×20, 30×30, and 50×50** seeded maps:

- **100 total measured trials** (5 runs × 4 algorithms × 5 sizes), preceded by `200` JVM warm-up searches per algorithm per size with rotating execution order.
- Displays **visited cells, path length (moves), average execution time (ms), allocated heap memory (KiB), and peak frontier**.
- Two multi-series charts toggle between **Time & Memory** and **Visited & Path**.
- **Export CSV + SVG** generates `pacman_raw_runs.csv` (100 trials), `pacman_performance.csv` (20 average rows), metric CSVs, and dark-themed SVG graphs.

## 4. Time and Space Complexity Analysis

Let **N** be the maze width, **V = N²** cells, and **E ≤ 4V** edges:

| Algorithm | Worst-Case Time | Auxiliary Space | Optimal? |
|---|---|---|---|
| BFS | O(V + E) = **O(N²)** | O(V) = **O(N²)** | Yes |
| A\* Search | O(V log V) = **O(N² log N)** | O(V) = **O(N²)** | Yes |
| DFS | O(V + E) = **O(N²)** | O(V) = **O(N²)** | No |
| Greedy Best-First | O(V log V) = **O(N² log N)** | O(V) = **O(N²)** | No |

**Key takeaway:** Expanding fewer cells (e.g., A\* vs BFS) does not always yield faster millisecond runtime on small/medium mazes because `PriorityQueue` heap operations cost `O(log V)` per push/pop compared to `ArrayDeque`'s `O(1)` operations.

## 5. Presentation Flow & Companion Deck

Use **`PacMan_Presentation.pptx`** alongside live app switching:
1. **`Play` tab:** Move with WASD/Arrows, press **`G`** to show all 4 ghosts using **BFS, A\*, DFS, and Greedy** live on the board, press **`H`** with different hint algorithms, show power pellets / **`T`** autopilot.
2. **`Algorithms` tab:** Run **`Race All (4)`** at `20×20` and `50×50` to show the 2×2 matrix live; use **`Compare 2`** for focused 1-on-1 comparisons.
3. **`Results` tab:** Run the 100-trial benchmark, toggle **`Time & Memory`** and **`Visited & Path`** charts.
4. **`Guide` tab:** Walk through the Big-O table and scaling notes.
