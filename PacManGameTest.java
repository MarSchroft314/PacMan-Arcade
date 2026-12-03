import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/** No testing libraries required: java PacManGameTest */
public class PacManGameTest {
    private static int checks;
    private static final int[][] DIRECTIONS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
    private final PacManGame game = new PacManGame();

    public static void main(String[] args) {
        PacManGameTest test = new PacManGameTest();
        test.testKnownMaps();
        test.testInvalidInputs();
        test.testGeneratedMaps();
        test.testRandomMapsAgainstIndependentOracle();
        test.testGameplay();
        test.testMeasurements();
        test.testExtraSearchAlgorithms();
        System.out.println("PASS: " + checks + " checks (paths, metrics, connectivity, gameplay, allocation, "
                + "BFS/A*/DFS/Greedy, benchmarks).");
    }

    // ---------------------------------------------------------------------
    // BFS, A*, DFS, and Greedy Best-First
    // ---------------------------------------------------------------------

    private void testExtraSearchAlgorithms() {
        Random random = new Random(90210L);
        for (int run = 0; run < 400; run++) {
            int size = 5 + random.nextInt(12);
            char[][] cells = new char[size][size];
            for (int row = 0; row < size; row++) {
                for (int col = 0; col < size; col++) {
                    cells[row][col] = row == 0 || col == 0 || row == size - 1 || col == size - 1
                            || random.nextDouble() < 0.33 ? '#' : '.';
                }
            }
            PacManGame.Position start = new PacManGame.Position(1, 1);
            PacManGame.Position goal = new PacManGame.Position(size - 2, size - 2);
            cells[start.row][start.col] = ' ';
            cells[goal.row][goal.col] = ' ';
            PacManGame.GameMap map = new PacManGame.GameMap(size, cells, start, goal, 0);
            checkAllAlgorithms(map, start, goal, relaxationDistance(map));
        }
        for (int size : new int[]{5, 10, 20, 30, 50}) {
            for (long seed = 0; seed < 25; seed++) {
                PacManGame.GameMap map = game.generateMap(size, seed);
                checkAllAlgorithms(map, map.start, map.goal, game.bfs(map, map.start, map.goal).pathLength());
            }
        }
        PacManGame.GameMap open = map("#####", "#   #", "#   #", "#   #", "#####");
        check(Arrays.asList(PacManGame.PATH_ALGORITHMS).equals(Arrays.asList("BFS", "A*", "DFS", "Greedy")),
                "Path algorithms are BFS, A*, DFS, Greedy");
        for (String algorithm : PacManGame.PATH_ALGORITHMS) {
            PacManGame.AlgorithmInfo info = PacManGame.info(algorithm);
            check(info.paradigm != null && !info.paradigm.isEmpty(), algorithm + " has paradigm");
            check(info.whySelected != null && !info.whySelected.isEmpty(), algorithm + " has selection rationale");
            PacManGame.SearchResult same = game.search(algorithm, open, open.start, open.start);
            check(same.found && same.pathLength() == 0, algorithm + " handles start == goal");
        }
        expectInvalid(() -> game.search("Dijkstra?", open, open.start, open.goal));

        // A map where the greedy heuristic is lured into a long dead-end corridor.
        PacManGame.GameMap trap = map(
                "#########",
                "#       #",
                "# ##### #",
                "# #   # #",
                "# # # # #",
                "# # #   #",
                "# ##### #",
                "#       #",
                "#########");
        PacManGame.SearchResult bfs = game.bfs(trap, trap.start, trap.goal);
        PacManGame.SearchResult greedy = game.greedyBestFirst(trap, trap.start, trap.goal);
        check(greedy.found && greedy.pathLength() >= bfs.pathLength(), "Greedy is never shorter than BFS");

        PacManGame.BenchmarkReport report = game.benchmark(progress -> { });
        check(report.rows.size() == 5 * PacManGame.PATH_ALGORITHMS.length, "Benchmark has 20 average rows");
        check(report.trialCount() == 5 * 5 * PacManGame.PATH_ALGORITHMS.length, "Benchmark keeps all 100 measured trials");
    }

    private void checkAllAlgorithms(PacManGame.GameMap map, PacManGame.Position start,
            PacManGame.Position goal, int expected) {
        char[][] original = Arrays.stream(map.cells).map(char[]::clone).toArray(char[][]::new);
        for (String algorithm : PacManGame.PATH_ALGORITHMS) {
            PacManGame.SearchResult result = game.search(algorithm, map, start, goal);
            check(result.algorithm.equals(algorithm), "Result is labelled with its algorithm");
            check(result.found == (expected >= 0), algorithm + " found flag matches reachability");
            check(result.expansionOrder.size() == result.visitedCells, algorithm + " trace matches counter");
            Set<PacManGame.Position> unique = new HashSet<>(result.expansionOrder);
            check(unique.size() == result.visitedCells, algorithm + " expands each cell at most once");
            int painted = 0;
            for (boolean[] row : result.visitedGrid) for (boolean cell : row) if (cell) painted++;
            check(painted == result.visitedCells, algorithm + " visited grid matches count");
            if (expected < 0) {
                check(result.path.isEmpty(), algorithm + " returns no path when unreachable");
                continue;
            }
            if (PacManGame.info(algorithm).optimal) {
                check(result.pathLength() == expected, algorithm + " is optimal: expected " + expected);
            } else {
                check(result.pathLength() >= expected, algorithm + " cannot beat the optimum");
            }
            validateWalk(map, result.path, start, goal, true);
        }
        check(Arrays.deepEquals(original, map.cells), "Searches never modify the map");
    }

    private void validateWalk(PacManGame.GameMap map, java.util.List<PacManGame.Position> path,
            PacManGame.Position start, PacManGame.Position goal, boolean simple) {
        check(!path.isEmpty() && path.get(0).equals(start), "Walk starts at start");
        check(path.get(path.size() - 1).equals(goal), "Walk ends at goal");
        if (simple) check(new HashSet<>(path).size() == path.size(), "Simple path has no cycles");
        for (int index = 0; index < path.size(); index++) {
            PacManGame.Position cell = path.get(index);
            check(map.isWalkable(cell.row, cell.col), "Walk never crosses a wall");
            if (index > 0) {
                PacManGame.Position previous = path.get(index - 1);
                check(Math.abs(cell.row - previous.row) + Math.abs(cell.col - previous.col) == 1, "Walk uses adjacent steps");
            }
        }
    }

    private void testKnownMaps() {
        PacManGame.GameMap detour = map(
                "#######",
                "# #   #",
                "# # # #",
                "#   # #",
                "##### #",
                "#     #",
                "#######");
        compareSearches(detour, 12);

        PacManGame.GameMap unreachable = map(
                "#####",
                "# # #",
                "#####",
                "# # #",
                "#####");
        compareSearches(unreachable, -1);

        PacManGame.GameMap open = map(
                "#####",
                "#   #",
                "#   #",
                "#   #",
                "#####");
        compareSearches(open, 4);
        validateResult(open, game.bfs(open, open.start, open.start), open.start, open.start, 0);
        validateResult(open, game.aStar(open, open.start, open.start), open.start, open.start, 0);
    }

    private void testInvalidInputs() {
        expectInvalid(() -> game.generateMap(4, 0));
        expectInvalid(() -> game.generateMap(51, 0));
        PacManGame.GameMap map = game.generateMap(5, 10);
        expectInvalid(() -> game.bfs(map, new PacManGame.Position(0, 0), map.goal));
        expectInvalid(() -> game.aStar(map, map.start, new PacManGame.Position(100, 100)));
        expectInvalid(() -> game.measureSearch("Unknown", map, map.start, map.goal));
        expectInvalid(() -> PacManGame.commandForStep(map.start, map.start));
    }

    private void testGeneratedMaps() {
        boolean foundDetour = false;
        for (int size = 5; size <= 50; size++) {
            for (long seed = 0; seed < 20; seed++) {
                PacManGame.GameMap map = game.generateMap(size, seed);
                check(Arrays.deepEquals(map.cells, game.generateMap(size, seed).cells), "Seed reproducibility");
                for (int edge = 0; edge < size; edge++) {
                    check(map.cells[0][edge] == '#' && map.cells[size - 1][edge] == '#'
                            && map.cells[edge][0] == '#' && map.cells[edge][size - 1] == '#', "Closed border");
                }
                verifyConnectivityAndPellets(map);
                PacManGame.SearchResult bfs = game.bfs(map, map.start, map.goal);
                compareSearches(map, bfs.pathLength());
                check(bfs.found, "Generated goal is reachable");
                int manhattan = Math.abs(map.goal.row - map.start.row) + Math.abs(map.goal.col - map.start.col);
                foundDetour |= bfs.pathLength() > manhattan;
            }
        }
        check(foundDetour, "Generator creates real detours, not only monotone routes");
    }

    private void verifyConnectivityAndPellets(PacManGame.GameMap map) {
        boolean[][] reached = new boolean[map.size][map.size];
        ArrayDeque<PacManGame.Position> pending = new ArrayDeque<>();
        pending.push(map.start);
        reached[map.start.row][map.start.col] = true;
        while (!pending.isEmpty()) {
            PacManGame.Position current = pending.pop();
            for (int[] direction : DIRECTIONS) {
                int row = current.row + direction[0];
                int col = current.col + direction[1];
                if (map.isWalkable(row, col) && !reached[row][col]) {
                    reached[row][col] = true;
                    pending.push(new PacManGame.Position(row, col));
                }
            }
        }
        int pellets = 0;
        for (int row = 0; row < map.size; row++) {
            for (int col = 0; col < map.size; col++) {
                if (map.isWalkable(row, col)) check(reached[row][col], "All walkable cells reachable");
                if (map.cells[row][col] == '.') pellets++;
            }
        }
        check(pellets == map.pelletCount, "Pellet count matches board");
    }

    private void testRandomMapsAgainstIndependentOracle() {
        Random random = new Random(481516L);
        for (int run = 0; run < 120; run++) {
            int size = 5 + random.nextInt(6);
            char[][] cells = new char[size][size];
            for (int row = 0; row < size; row++) {
                for (int col = 0; col < size; col++) {
                    cells[row][col] = row == 0 || col == 0 || row == size - 1 || col == size - 1
                            || random.nextDouble() < 0.4 ? '#' : '.';
                }
            }
            PacManGame.Position start = new PacManGame.Position(1, 1);
            PacManGame.Position goal = new PacManGame.Position(size - 2, size - 2);
            cells[start.row][start.col] = ' ';
            cells[goal.row][goal.col] = ' ';
            PacManGame.GameMap map = new PacManGame.GameMap(size, cells, start, goal, 0);
            compareSearches(map, relaxationDistance(map));
        }
    }

    // Bellman-Ford-style repeated relaxation: an independent shortest-path oracle.
    // Intentionally uses neither a BFS queue nor an A* priority queue.
    private int relaxationDistance(PacManGame.GameMap map) {
        int infinity = map.size * map.size + 1;
        int[][] distance = new int[map.size][map.size];
        for (int[] row : distance) Arrays.fill(row, infinity);
        distance[map.start.row][map.start.col] = 0;
        boolean changed;
        do {
            changed = false;
            for (int row = 0; row < map.size; row++) {
                for (int col = 0; col < map.size; col++) {
                    if (!map.isWalkable(row, col) || distance[row][col] == infinity) continue;
                    for (int[] direction : DIRECTIONS) {
                        int nextRow = row + direction[0];
                        int nextCol = col + direction[1];
                        if (map.isWalkable(nextRow, nextCol)
                                && distance[nextRow][nextCol] > distance[row][col] + 1) {
                            distance[nextRow][nextCol] = distance[row][col] + 1;
                            changed = true;
                        }
                    }
                }
            }
        } while (changed);
        int result = distance[map.goal.row][map.goal.col];
        return result == infinity ? -1 : result;
    }

    private void compareSearches(PacManGame.GameMap map, int expected) {
        char[][] original = Arrays.stream(map.cells).map(char[]::clone).toArray(char[][]::new);
        PacManGame.SearchResult bfs = game.bfs(map, map.start, map.goal);
        PacManGame.SearchResult aStar = game.aStar(map, map.start, map.goal);
        validateResult(map, bfs, map.start, map.goal, expected);
        validateResult(map, aStar, map.start, map.goal, expected);
        check(Arrays.deepEquals(original, map.cells), "Search does not change walls or pellets");
    }

    private void validateResult(PacManGame.GameMap map, PacManGame.SearchResult result,
            PacManGame.Position start, PacManGame.Position goal, int expected) {
        check(result.pathLength() == expected, result.algorithm + " shortest distance expected " + expected);
        check(result.found == (expected >= 0), "Found flag");
        check(result.expansionOrder.size() == result.visitedCells, "Trace size matches expansion counter");
        Set<PacManGame.Position> unique = new HashSet<>(result.expansionOrder);
        check(unique.size() == result.visitedCells, "Each cell expanded at most once");
        int painted = 0;
        for (int row = 0; row < map.size; row++) {
            for (int col = 0; col < map.size; col++) {
                if (result.visitedGrid[row][col]) {
                    painted++;
                    check(unique.contains(new PacManGame.Position(row, col)), "Visited grid matches trace");
                }
            }
        }
        check(painted == result.visitedCells, "Visualized cells match reported count");
        if (expected < 0) {
            check(result.path.isEmpty(), "No route means no path");
            return;
        }
        check(result.path.get(0).equals(start), "Path starts at requested cell");
        check(result.path.get(result.path.size() - 1).equals(goal), "Path ends at goal");
        check(result.expansionOrder.get(result.expansionOrder.size() - 1).equals(goal), "Goal expanded last");
        Set<PacManGame.Position> pathUnique = new HashSet<>(result.path);
        check(pathUnique.size() == result.path.size(), "No path cycles");
        for (int index = 0; index < result.path.size(); index++) {
            PacManGame.Position cell = result.path.get(index);
            check(map.isWalkable(cell.row, cell.col), "Path never crosses a wall");
            if (index > 0) {
                PacManGame.Position previous = result.path.get(index - 1);
                check(Math.abs(cell.row - previous.row) + Math.abs(cell.col - previous.col) == 1,
                        "Path consists of adjacent steps");
            }
        }
    }

    private void testGameplay() {
        PacManGame.GameMap map = map("#####", "#...#", "#...#", "#...#", "#####");
        PacManGame.GameSession session = new PacManGame.GameSession(map);
        check(!session.move('W'), "Cannot move into a wall");
        check(!session.move('?'), "Invalid movement rejected");
        check(session.moves == 0 && session.score == 0, "Blocked commands do not change score/moves");
        check(session.move('d') && session.score == 1, "Lowercase command collects pellet");
        check(session.move('A') && session.score == 1, "Returning to start adds no pellet");
        check(session.move('D') && session.score == 1, "Pellet cannot be scored twice");
        PacManGame.SearchResult hint = game.aStar(map, session.player, map.goal);
        check(hint.path.get(0).equals(session.player), "Hint starts at current player position");
        check(session.moves == 3 && session.score == 1, "Hint does not move player or consume pellets");

        for (int size : new int[]{5, 10, 20, 30, 50}) {
            PacManGame.GameMap generated = game.generateMap(size, 2026);
            PacManGame.SearchResult route = game.bfs(generated, generated.start, generated.goal);
            PacManGame.GameSession replay = new PacManGame.GameSession(generated);
            for (int step = 1; step < route.path.size(); step++) {
                check(replay.move(PacManGame.commandForStep(replay.player, route.path.get(step))), "Route is playable");
            }
            check(replay.hasWon(), "Following route reaches goal");
            check(replay.moves == route.pathLength(), "Move count equals path length");
            check(replay.score == route.pathLength() - 1, "Correct pellet score on shortest route");
            check(!replay.move('W'), "Completed game does not accept more moves");
        }
    }

    private void testMeasurements() {
        PacManGame.GameMap map = game.generateMap(20, 2026);
        for (String algorithm : new String[]{"BFS", "A*"}) {
            PacManGame.SearchResult result = game.measureSearch(algorithm, map, map.start, map.goal);
            check(result.elapsedNanos > 0, "Measured execution time is positive");
            check(result.allocatedBytes == -1 || result.allocatedBytes > 0, "Allocation is measured or explicitly unavailable");
        }
    }

    private PacManGame.GameMap map(String... rows) {
        int size = rows.length;
        char[][] cells = new char[size][size];
        PacManGame.Position start = new PacManGame.Position(1, 1);
        PacManGame.Position goal = new PacManGame.Position(size - 2, size - 2);
        int pellets = 0;
        for (int row = 0; row < size; row++) {
            if (rows[row].length() != size) throw new IllegalArgumentException("Test map must be square");
            cells[row] = rows[row].toCharArray();
        }
        cells[start.row][start.col] = ' ';
        cells[goal.row][goal.col] = ' ';
        for (char[] row : cells) for (char cell : row) if (cell == '.') pellets++;
        return new PacManGame.GameMap(size, cells, start, goal, pellets);
    }

    private static void expectInvalid(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            checks++;
        }
    }

    private static void check(boolean condition, String description) {
        checks++;
        if (!condition) throw new AssertionError(description);
    }
}
