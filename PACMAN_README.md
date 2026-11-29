# Pac-Man Arcade — Java Group Activity (Neo-Arcade Remake)

An **actual graphical Pac-Man game**, built with Java Swing, Java2D, and pure-JDK `javax.sound.sampled` retro audio. It opens a native desktop game window—not a console prompt—and requires **no external libraries, browser, Maven, or Gradle**.

## Run in Visual Studio Code

1. In VS Code, choose **File → Open Folder** and open **`C:\Users\ASUS TUF\OnlyforOOP\PacMan`**, not the parent `OnlyforOOP` folder.
2. Trust the workspace if prompted, and ensure **Extension Pack for Java** (`vscjava.vscode-java-pack`) is installed (JDK 17+ is required; JDK 25 is installed on this machine).
3. Wait for the Java extension to finish loading, open **Run and Debug** (`Ctrl+Shift+D`), and select **Play Pac-Man**.
4. Press **F5** to build and launch the game (`Ctrl+F5` runs without debugging).

## Other Ways to Launch

- Double-click **`PlayPacMan.vbs`** for a no-console launch of `PacManArcade.jar`.
- Run **`RunPacMan.bat`** to rebuild from source and open the GUI.
- Run **`BuildPacMan.bat`** to compile with `--release 17 -Xlint:all` and rebuild `PacManArcade.jar`.

Terminal alternative:

```powershell
Set-Location 'C:\Users\ASUS TUF\OnlyforOOP\PacMan'
.\BuildPacMan.bat
java -jar PacManArcade.jar
```

## Gameplay & Controls (`Play` Tab)

| Control | Action |
|---|---|
| Arrow keys / WASD | Move Pac-Man. Turns buffer cleanly until the next junction; reversals respond immediately. |
| Space / P | Start, pause, resume, or advance to the next maze after clearing a level. |
| H | Compute and draw a live shortest/heuristic hint route using the selected hint algorithm (`A*`, `BFS`, `Bi-BFS`, `Greedy`, `DFS`). |
| G | Toggle the **Ghost AI Path Overlay** showing each active ghost's live pathfinding route and target. |
| T | Toggle **Safe A\* Autopilot** (collects pellets and bonus fruits while penalizing ghost proximity). Manual directional keys resume human control. |
| M | Mute / unmute synthesized retro arcade sound effects. |
| R | Reset to a fresh Level 1 run. |
| 1 / 2 / 3 / 4 | Switch between **Play**, **Algorithms**, **Results**, and **Guide** tabs. |
| Escape | Pause gameplay. |

### Rotating Mazes & Scoring

The game cycles continuously through three distinct **21×21** neon-themed mazes:

| Maze | Theme Accent | Pellets (incl. 4 power pellets) | Character |
|---|---|---|---|
| **Circuit** | Cobalt Blue | 209 | Classic loops and tight corners |
| **Crossroads** | Electric Teal | 225 | Long lanes and open junctions |
| **Switchback** | Neon Violet | 221 | Zigzag corridors and sharp reversals |

- **Regular pellet:** 10 points
- **Power pellet:** 50 points + 8 seconds of frightened ghosts
- **Ghost eaten:** 200, 400, 800, 1,600 points (escalating per power-up)
- **Bonus fruit** (spawns below the ghost house at 1/3 and 2/3 pellets cleared): 100 – 5,000 points depending on level (`Cherry`, `Strawberry`, `Orange`, `Apple`, `Melon`, `Galaxian`, `Bell`, `Key`)
- **Exit bonus:** 1,000 points upon clearing all pellets and reaching the unlocked top-center `EXIT`

Score and remaining lives (3 at start) carry across levels.

## Algorithms Implemented (8 Total)

This project implements the two suggested baseline algorithms (**BFS** and **A\* Search**) **plus six algorithms outside BFS and A\***:

### Point-to-Point Solvers (`Start → Goal`)

| Algorithm | Paradigm | Data Structure | Worst-Case Time | Auxiliary Space | Optimal? | Role in Game |
|---|---|---|---|---|---|---|
| **BFS** (Baseline) | Iterative · Uninformed | FIFO `ArrayDeque` | O(V + E) = O(N²) | O(V) = O(N²) | Yes | **Blinky** chase AI, selectable hint, nearest-pellet finder |
| **A\*** (Baseline) | Informed Heuristic (`f = g + h`) | Binary `PriorityQueue` | O(V log V) = O(N² log N) | O(V) = O(N²) | Yes | **Pinky** ambush AI, default hint, safe autopilot |
| **DFS** *(Outside BFS/A\*)* | Iterative Stack · Uninformed | LIFO `ArrayDeque` | O(V + E) = O(N²) | O(V) = O(N²) | No | Selectable hint; demonstrates depth-first non-optimality |
| **Greedy Best-First** *(Outside BFS/A\*)* | Pure Greedy Heuristic (`h`) | Binary `PriorityQueue` | O(V log V) = O(N² log N) | O(V) = O(N²) | No | **Clyde** ambush AI, selectable hint; speed vs. detour trade-off |
| **Bidirectional BFS** *(Outside BFS/A\*)* | Bidirectional Search | Two FIFO queues | O(V + E) = O(N²) | O(V) = O(N²) | Yes | **Inky** meet-in-the-middle AI, selectable hint |

### Collect-All-Fruits Planners (`Start → Every Fruit → Goal`, Outside BFS/A\*)

| Algorithm | Paradigm | Data Structure | Worst-Case Time | Auxiliary Space | Optimal? |
|---|---|---|---|---|---|
| **Backtracking + Branch & Bound** | Recursive Backtracking + Lower-Bound Pruning | Call stack + BFS distance matrix | O(K!) worst, pruned | O(K + K² + K·V) | Yes |
| **Held-Karp DP** | Bitmask Dynamic Programming | 2D DP table `dp[mask][last]` | O(2^K · K²) | O(2^K · K) | Yes |
| **Greedy Nearest Neighbour** | Iterative Greedy Heuristic | Repeated early-exit BFS | O(K · (V + E)) | O(V) | No |

## `Algorithms`, `Results`, and `Guide` Tabs

- **`Algorithms` tab:**
  - Switch between **`Start → Goal (5)`** and **`Collect Fruits → Goal (3)`**.
  - View all algorithms simultaneously in **`Race All`** or inspect any pair side-by-side in **`Compare 2`**.
  - Test on **`Arcade · 21×21`** (live player-to-exit / tour targets) or generated benchmark boards (**`5×5`, `10×10`, `20×20`, `30×30`, `50×50`**) with **`New maze`**, **`Animate`**, **`Step`**, **`Show paths`**, **`Reset`**, and **`Cells/frame`** controls.
- **`Results` tab:**
  - Runs **`200` measured trials** in a background `SwingWorker`: 5 sizes × (5 path algorithms + 3 tour planners) × 5 measured runs after warm-up (`200` warm-up runs per path algorithm, `40` per tour planner per size).
  - Toggle tables between **`Start → Goal (5)`** (25 rows) and **`Collect Fruits → Goal (3)`** (15 rows).
  - Toggle the two side-by-side multi-series graphs between **`Time & Memory`** and **`Visited & Path`**.
  - **Export CSV + SVG** writes `pacman_raw_runs.csv` (200 trials), `pacman_performance.csv` (40 average rows), metric CSVs, and dark-themed SVG graphs for all metrics.
- **`Guide` tab (`4`):**
  - Built-in presentation reference summarizing Big-O complexity, how each algorithm works, why it was selected, where it operates in the game, and measurement notes.

## Measurement Method

- **Time (`System.nanoTime()`):** Measures search setup, exploration, path reconstruction, and trace capture; excludes map generation, rendering, and exports.
- **Memory (`com.sun.management.ThreadMXBean`):** Measures heap bytes allocated by the searching thread during the search (`1 KiB = 1024 bytes`). This represents thread allocation, not peak live retained heap. Unsupported JVMs display `N/A`.

## Terminal Modes & Tests

```powershell
# Headless benchmark + CSV/SVG export
java -jar PacManArcade.jar --benchmark

# Legacy terminal interactive mode
java -jar PacManArcade.jar --console

# Automated verification suites
java -cp PacManArcade.jar PacManGameTest
java -cp PacManArcade.jar ArcadeModelTest
java -cp PacManArcade.jar PacManArcadeUiTest
```

## File Structure

| File | Responsibility |
|---|---|
| `PacManGame.java` | All 8 pathfinding & tour engines, seeded map generation, warm-ups, timing/allocation meters, CSV/SVG export |
| `ArcadeMaps.java` | Three 21×21 authored maze layouts (`Circuit`, `Crossroads`, `Switchback`) and accent themes |
| `ArcadeModel.java` | Game rules, sub-tile player/ghost movement, 4-algorithm ghost AI, bonus fruits, power-ups, selectable hints, safe A* autopilot |
| `ArcadeSound.java` | Pure-JDK `javax.sound.sampled` retro arcade wave synthesizer on a non-blocking daemon thread |
| `PacManArcade.java` | Native Swing / Java2D neo-arcade window (`Play`, `Algorithms`, `Results`, `Guide`), particles, multi-series charts |
| `PacManGameTest.java` / `ArcadeModelTest.java` / `PacManArcadeUiTest.java` | Algorithmic correctness, gameplay rules, and Swing UI/layout verification |
