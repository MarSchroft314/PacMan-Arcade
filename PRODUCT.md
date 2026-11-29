# Pac-Man classroom game

<!-- impeccable:product-schema 1 -->

## Platform

Windows desktop: a native Java Swing window. This platform is outside the skill's web/iOS/Android enum; do not treat this game as a website.

## Stack

Java 17+; the current machine has JDK 25. Swing, Java2D, and `javax.sound.sampled` are bundled with the JDK. No web wrapper, external game engine, or package manager.

## Users

The student's group and classmates playing and demonstrating their Algorithm and Complexity assignment.

## Product Purpose

A polished neo-arcade Pac-Man game and interactive algorithm lab. Classic gameplay (collect pellets while avoiding 4 ghosts using distinct search algorithms, eat bonus fruits, then reach the unlocked exit) paired with live search races, 5×5–50×50 benchmarks, multi-series graphs, and built-in complexity explanations.

## Capabilities and Constraints

- Keyboard controls, Pac-Man, 4 moving ghosts (`Blinky=BFS`, `Pinky=A*`, `Inky=Bi-BFS`, `Clyde=Greedy`), power pellets, bonus fruits, three lives, scoring, pause, restart, selectable hints (`H`), ghost path overlay (`G`), safe A* autopilot (`T`), synthesized sound (`M`), and win/game-over states.
- User-confirmed map rotation happens after clearing each level and reaching its exit across three color-themed 21×21 mazes (`Circuit`, `Crossroads`, `Switchback`). Score and remaining lives carry forward.
- Eight algorithms: suggested baselines (**BFS**, **A\* Search**) plus six algorithms outside BFS & A\* (**DFS**, **Greedy Best-First**, **Bidirectional BFS**, **Backtracking + Branch & Bound**, **Held-Karp DP**, **Greedy Nearest Neighbour**).
- Five benchmark sizes: 5, 10, 20, 30, 50; five measured runs per algorithm and size (200 total trials).
- Display visited cells, path length, execution time, memory allocation measurement, result tables, multi-series charts (Time, Memory, Visited, Path), and CSV/SVG exports.
- Built-in **Guide** tab explaining algorithm choice and Big-O complexity.
- Keep the project in `C:\Users\ASUS TUF\OnlyforOOP\PacMan` and preserve unrelated Java activities in the parent folder.
