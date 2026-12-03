# Pac-Man Arcade — Java Group Project (4-Algorithm Neo-Arcade)

An **actual graphical Pac-Man game**, built with Java Swing, Java2D, and pure-JDK `javax.sound.sampled` retro audio. It opens a native desktop game window—not a console prompt—and requires **no external libraries, browser, Maven, or Gradle**.

## Run in Visual Studio Code

1. In VS Code, choose **File → Open Folder** and open **`C:\Users\ASUS TUF\OnlyforOOP\PacMan`** (or your cloned `PacMan-Arcade` folder), not a parent folder.
2. Trust the workspace if prompted, and ensure **Extension Pack for Java** (`vscjava.vscode-java-pack`) is installed (JDK 17+ is required).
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
| H | Compute and draw a live hint route using the selected algorithm (`A*`, `BFS`, `DFS`, `Greedy`). |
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

## Algorithms Implemented (2×2 Comparison Matrix)

This project implements the two suggested baseline algorithms (**BFS** and **A\* Search**) **plus two easy-to-present contrasting algorithms outside BFS and A\*** (**DFS** and **Greedy Best-First Search**):

| Algorithm | Role | Paradigm | Data Structure | Worst-Case Time | Auxiliary Space | Optimal? | Ghost AI |
|---|---|---|---|---|---|---|---|
| **BFS** | Suggested Baseline | Iterative · Uninformed | FIFO `ArrayDeque` | O(V + E) = O(N²) | O(V) = O(N²) | Yes | **Blinky** |
| **A\*** | Suggested Baseline | Informed Heuristic (`f = g + h`) | Binary `PriorityQueue` | O(V log V) = O(N² log N) | O(V) = O(N²) | Yes | **Pinky** |
| **DFS** | Added Easy Contrast | Iterative Stack · Uninformed | LIFO `ArrayDeque` | O(V + E) = O(N²) | O(V) = O(N²) | No | **Inky** |
| **Greedy** | Added Easy Contrast | Pure Greedy Heuristic (`h` only) | Binary `PriorityQueue` | O(V log V) = O(N² log N) | O(V) = O(N²) | No | **Clyde** |

## `Algorithms`, `Results`, and `Guide` Tabs

- **`Algorithms` tab (`2`):**
  - View all 4 algorithms simultaneously in a **2×2 `Race All (4)` grid** (`BFS` & `A*` on top; `DFS` & `Greedy` on bottom) or inspect any pair side-by-side in **`Compare 2`**.
  - Test on **`Arcade · 21×21`** or generated benchmark boards (**`5×5`, `10×10`, `20×20`, `30×30`, `50×50`**) with **`New maze`**, **`Animate`**, **`Step`**, **`Show paths`**, **`Reset`**, and **`Cells/frame`** controls.
- **`Results` tab (`3`):**
  - Runs **`100` measured trials** in a background `SwingWorker`: 5 sizes × 4 algorithms × 5 measured runs after `200` warm-up runs per algorithm per size.
  - Displays all **20 five-run average rows** (visited cells, path length, execution time, memory allocated, peak frontier).
  - Toggle the two side-by-side multi-series graphs between **`Time & Memory`** and **`Visited & Path`**.
  - **Export CSV + SVG** writes `pacman_raw_runs.csv` (100 trials), `pacman_performance.csv` (20 average rows), metric CSVs, and dark-themed SVG graphs for all 4 metrics.
- **`Guide` tab (`4`):**
  - Built-in presentation reference summarizing the 2×2 matrix, Big-O complexity table, plain-English algorithm cards, and scaling/defense notes.

## Measurement Method

- **Time (`System.nanoTime()`):** Measures search setup, exploration, path reconstruction, and trace capture; excludes map generation, rendering, and exports.
- **Memory (`com.sun.management.ThreadMXBean`):** Measures heap bytes allocated by the searching thread during the search (`1 KiB = 1024 bytes`). This represents thread allocation, not peak live retained heap. Unsupported JVMs display `N/A`.

## Terminal Modes, Tests & Presentation Deck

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

- **`PacMan_Presentation.pptx`:** 12-slide widescreen presentation covering gameplay, OOP design, the 4 algorithms, live visual comparison, measured tables and graphs, Big-O analysis, and Q&A defense notes.

## File Structure

| File | Responsibility |
|---|---|
| `PacManGame.java` | BFS, A*, DFS, and Greedy engines, seeded map generation, warm-ups, timing/allocation meters, CSV/SVG export |
| `ArcadeMaps.java` | Three 21×21 authored maze layouts (`Circuit`, `Crossroads`, `Switchback`) and accent themes |
| `ArcadeModel.java` | Game rules, sub-tile player/ghost movement, 4-algorithm ghost AI, bonus fruits, power-ups, selectable hints, safe A* autopilot |
| `ArcadeSound.java` | Pure-JDK `javax.sound.sampled` retro arcade wave synthesizer on a non-blocking daemon thread |
| `PacManArcade.java` | Native Swing / Java2D neo-arcade window (`Play`, `Algorithms`, `Results`, `Guide`), particles, multi-series charts |
| `PacManGameTest.java` / `ArcadeModelTest.java` / `PacManArcadeUiTest.java` | Algorithmic correctness, gameplay rules, and Swing UI/layout verification |
| `PacMan_Presentation.pptx` | 12-slide group presentation deck with real benchmark charts, screenshots, and speaker notes |
