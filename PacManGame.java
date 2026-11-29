import java.io.IOException;
import java.io.PrintWriter;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Scanner;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * Pac-Man pathfinding engine.
 *
 * <p>Point-to-point solvers (player to goal):
 * BFS, DFS, A*, Greedy Best-First Search and Bidirectional BFS.
 *
 * <p>Collect-all-items planners (player, every fruit, then goal):
 * Backtracking with branch-and-bound, Held-Karp dynamic programming, and a
 * greedy nearest-neighbour heuristic.
 *
 * Requires JDK 17 or newer. No external libraries.
 */
public class PacManGame {
    static final char WALL = '#';
    static final char PELLET = '.';
    static final char EMPTY = ' ';
    static final int MIN_SIZE = 5;
    static final int MAX_SIZE = 50;
    static final int TEST_RUNS = 5;
    static final int WARMUP_RUNS = 200;
    static final int TOUR_WARMUP_RUNS = 40;
    static final int[] TEST_SIZES = {5, 10, 20, 30, 50};
    static final String MODE_PATH = "Path";
    static final String MODE_TOUR = "Tour";
    /** Point-to-point algorithms, in display order: two baselines followed by three extra algorithms. */
    static final String[] PATH_ALGORITHMS = {"BFS", "A*", "DFS", "Greedy", "Bi-BFS"};
    /** Collect-every-fruit planners, in display order. */
    static final String[] TOUR_ALGORITHMS = {"Backtracking", "Held-Karp", "Greedy NN"};
    private static final int[][] DIRECTIONS = {
        {-1, 0}, {1, 0}, {0, -1}, {0, 1}
    };

    private final Scanner scanner = new Scanner(System.in);
    private final AllocationMeter allocationMeter = new AllocationMeter();

    public static void main(String[] args) {
        Locale.setDefault(Locale.US);
        PacManGame game = new PacManGame();
        if (args.length == 1 && args[0].equals("--benchmark")) {
            game.runPerformanceTests();
        } else if (args.length == 0) {
            PacManArcade.main(args);
        } else if (args.length == 1 && args[0].equals("--console")) {
            try {
                game.run();
            } catch (NoSuchElementException exception) {
                System.out.println("\nInput closed. Goodbye!");
            }
        } else {
            System.out.println("Usage: java PacManGame [--benchmark | --console]");
        }
    }

    // ---------------------------------------------------------------------
    // Algorithm catalogue (shared by the console, the GUI and the exports)
    // ---------------------------------------------------------------------

    static AlgorithmInfo info(String algorithm) {
        switch (algorithm) {
            case "BFS": return new AlgorithmInfo("BFS", "Breadth-First Search",
                    "Iterative \u00b7 Uninformed", "FIFO queue",
                    "O(V + E)", "O(V)", true,
                    "Explores the maze one distance layer at a time. The first time it reaches G is a shortest route.",
                    "Baseline unweighted shortest-path solver; guarantees minimum moves and drives Blinky's direct chase.");
            case "A*": return new AlgorithmInfo("A*", "A* Search",
                    "Informed Heuristic", "Priority queue on f = g + h",
                    "O(V log V)", "O(V)", true,
                    "Ranks cells by steps so far plus Manhattan distance to G. Goal-directed and still optimal.",
                    "Uses an admissible Manhattan heuristic to prune away-from-goal branches while keeping shortest paths.");
            case "DFS": return new AlgorithmInfo("DFS", "Depth-First Search",
                    "Iterative Stack \u00b7 Uninformed", "LIFO stack",
                    "O(V + E)", "O(V)", false,
                    "Dives down one corridor until it dead-ends, then backtracks. Finds A route, rarely the shortest.",
                    "Contrasts uninformed depth-first exploration against BFS's level-order waves and A*'s goal guidance.");
            case "Greedy": return new AlgorithmInfo("Greedy", "Greedy Best-First Search",
                    "Pure Greedy Heuristic", "Priority queue on h",
                    "O(V log V)", "O(V)", false,
                    "Always chases the cell that looks closest to G. Very few expansions, but can take detours.",
                    "Demonstrates speed vs. optimality: drops g(n) so Clyde expands fewer cells at the cost of detours.");
            case "Bi-BFS": return new AlgorithmInfo("Bi-BFS", "Bidirectional BFS",
                    "Bidirectional Search", "Two FIFO queues",
                    "O(V + E)", "O(V)", true,
                    "Searches from S and from G at the same time and stops where the frontiers meet. Optimal.",
                    "Halves the search radius by meeting in the middle without needing any heuristic; powers Inky.");
            case "Backtracking": return new AlgorithmInfo("Backtracking", "Backtracking + Branch & Bound",
                    "Recursive Backtracking + B&B", "Recursion over fruit orders",
                    "O(K!) worst, pruned", "O(K + K\u00b2 + K\u00b7V)", true,
                    "Tries fruit orders depth-first, abandoning any partial route that cannot beat the best so far.",
                    "Shows classic recursive backtracking improved with lower-bound pruning for exact multi-fruit collection.");
            case "Held-Karp": return new AlgorithmInfo("Held-Karp", "Held-Karp Dynamic Programming",
                    "Dynamic Programming (Bitmask)", "Bitmask DP table",
                    "O(2^K \u00b7 K\u00b2)", "O(2^K \u00b7 K)", true,
                    "Solves every subset of fruits once and reuses the answers. Optimal and predictable.",
                    "Turns O(K!) permutation search into O(2^K \u00b7 K\u00b2) subset memoization for guaranteed optimal tours.");
            case "Greedy NN": return new AlgorithmInfo("Greedy NN", "Greedy Nearest Neighbour",
                    "Iterative Greedy Heuristic", "Repeated early-exit BFS",
                    "O(K \u00b7 (V + E))", "O(V)", false,
                    "Always walks to the nearest uneaten fruit next. Fast and simple, but not always optimal.",
                    "Fast polynomial heuristic for collecting every item, illustrating local-optimum pitfalls vs. Held-Karp.");
            default: throw new IllegalArgumentException("Unknown search algorithm: " + algorithm);
        }
    }

    static boolean isTourAlgorithm(String algorithm) {
        return Arrays.asList(TOUR_ALGORITHMS).contains(algorithm);
    }

    // ---------------------------------------------------------------------
    // Console mode
    // ---------------------------------------------------------------------

    private void run() {
        printTitle();
        while (true) {
            System.out.println("\nMAIN MENU");
            System.out.println("1. Play Pac-Man (console)");
            System.out.println("2. Visualize point-to-point searches (BFS, A*, DFS, Greedy, Bi-BFS)");
            System.out.println("3. Visualize collect-all-fruits planners (Backtracking, Held-Karp, Greedy NN)");
            System.out.println("4. Run performance tests");
            System.out.println("5. Show algorithm and complexity guide");
            System.out.println("0. Exit");

            int choice = readInt("Choose an option: ", 0, 5);
            switch (choice) {
                case 1: playGame(); break;
                case 2: visualizeAlgorithms(); break;
                case 3: visualizeTours(); break;
                case 4: runPerformanceTests(); break;
                case 5: showComplexityGuide(); break;
                case 0:
                    System.out.println("Thanks for playing!");
                    return;
                default: break;
            }
        }
    }

    private void printTitle() {
        System.out.println("===============================================");
        System.out.println("       PAC-MAN PATHFINDING PROJECT");
        System.out.println("  BFS | A* | DFS | Greedy | Bidirectional BFS");
        System.out.println("  Backtracking | Held-Karp DP | Nearest Neighbour");
        System.out.println("===============================================");
    }

    private void playGame() {
        System.out.println("\nPLAY PAC-MAN");
        System.out.println("Reach G. Eat the fruits (F) and as many pellets as possible on the way.");
        int size = readInt("Map size (5-30 recommended): ", MIN_SIZE, MAX_SIZE);
        long seed = readLongOrDefault("Map seed (Enter for a new random map): ", System.nanoTime());
        GameMap map = generateMap(size, seed);
        GameSession session = new GameSession(map);
        System.out.println("Map seed: " + seed + " (reuse it in options 2 and 3 to compare routes)");

        while (true) {
            System.out.println();
            printGameMap(map, session);
            System.out.printf("Score: %d/%d | Fruits: %d/%d | Moves: %d%n",
                    session.score, map.pelletCount, session.fruits, map.items.size(), session.moves);
            System.out.println("W/A/S/D = move, H = A* hint, Q = quit");
            System.out.print("Command: ");
            String input = scanner.nextLine().trim().toUpperCase(Locale.ROOT);
            if (input.isEmpty()) continue;
            if (input.length() != 1) {
                System.out.println("Enter one command at a time.");
                continue;
            }
            char command = input.charAt(0);
            if (command == 'Q') {
                System.out.println("Game ended. Final score: " + session.score);
                return;
            }
            if (command == 'H') {
                Position current = session.player;
                SearchResult hint = aStar(map, current, map.goal);
                if (hint.path.size() > 1) {
                    Position next = hint.path.get(1);
                    System.out.printf("A* hint: press %s to move to row %d, column %d (%d moves left).%n",
                            commandForStep(current, next), next.row, next.col, hint.pathLength());
                } else {
                    System.out.println("No route to the goal was found.");
                }
                continue;
            }
            if ("WASD".indexOf(command) < 0) {
                System.out.println("Invalid command.");
                continue;
            }
            if (!session.move(command)) {
                System.out.println("A wall blocks that move!");
                continue;
            }
            if (session.hasWon()) {
                System.out.println();
                printGameMap(map, session);
                System.out.println("You reached the goal!");
                System.out.printf("Final score: %d/%d pellets, %d/%d fruits in %d moves.%n",
                        session.score, map.pelletCount, session.fruits, map.items.size(), session.moves);
                return;
            }
        }
    }

    static char commandForStep(Position current, Position next) {
        if (next.row == current.row - 1 && next.col == current.col) return 'W';
        if (next.row == current.row + 1 && next.col == current.col) return 'S';
        if (next.col == current.col - 1 && next.row == current.row) return 'A';
        if (next.col == current.col + 1 && next.row == current.row) return 'D';
        throw new IllegalArgumentException("Positions must be adjacent.");
    }

    private void printGameMap(GameMap map, GameSession session) {
        for (int row = 0; row < map.size; row++) {
            StringBuilder line = new StringBuilder();
            for (int col = 0; col < map.size; col++) {
                Position here = new Position(row, col);
                if (here.equals(session.player)) line.append('P');
                else if (here.equals(map.goal)) line.append('G');
                else if (map.items.contains(here) && !session.eaten.contains(here)) line.append('F');
                else line.append(map.cells[row][col]);
            }
            System.out.println(line);
        }
    }

    private void visualizeAlgorithms() {
        System.out.println("\nPOINT-TO-POINT SEARCH VISUALIZATION");
        int size = readInt("Map size (5-50): ", MIN_SIZE, MAX_SIZE);
        long seed = readLongOrDefault("Map seed (press Enter for 2026): ", 2026L);
        GameMap map = generateMap(size, seed);
        warmUp(map);
        for (String algorithm : PATH_ALGORITHMS) {
            SearchResult result = measureSearch(algorithm, map, map.start, map.goal);
            System.out.println("\n" + info(algorithm).title.toUpperCase(Locale.ROOT));
            printSearchMap(map, result, false);
            printSearchSummary(result);
            if (size <= 20) System.out.println("Path: " + formatPath(result.path));
        }
        System.out.println("\nLegend: # wall, S start, G goal, + visited, * final path");
        System.out.println("Visited means removed from the frontier and expanded (including S and G).");
    }

    private void visualizeTours() {
        System.out.println("\nCOLLECT-ALL-FRUITS PLANNERS");
        int size = readInt("Map size (5-50): ", MIN_SIZE, MAX_SIZE);
        long seed = readLongOrDefault("Map seed (press Enter for 2026): ", 2026L);
        GameMap map = generateMap(size, seed);
        System.out.println("Fruits: " + formatPath(map.items));
        for (String algorithm : TOUR_ALGORITHMS) {
            for (int i = 0; i < 5; i++) tour(algorithm, map);
            SearchResult result = measureTour(algorithm, map);
            System.out.println("\n" + info(algorithm).title.toUpperCase(Locale.ROOT));
            printSearchMap(map, result, true);
            printSearchSummary(result);
            System.out.println("Fruit order: " + formatPath(result.itemOrder));
            System.out.printf("Search states explored: %,d%n", result.searchStates);
        }
        System.out.println("\nLegend: # wall, S start, G goal, F fruit, + cell expanded by BFS, * route");
    }

    private void printSearchMap(GameMap map, SearchResult result, boolean showItems) {
        boolean[][] onPath = new boolean[map.size][map.size];
        for (Position position : result.path) onPath[position.row][position.col] = true;
        for (int row = 0; row < map.size; row++) {
            StringBuilder line = new StringBuilder();
            for (int col = 0; col < map.size; col++) {
                Position here = new Position(row, col);
                char symbol;
                if (here.equals(map.start)) symbol = 'S';
                else if (here.equals(map.goal)) symbol = 'G';
                else if (showItems && map.items.contains(here)) symbol = 'F';
                else if (map.cells[row][col] == WALL) symbol = WALL;
                else if (onPath[row][col]) symbol = '*';
                else if (result.visitedGrid[row][col]) symbol = '+';
                else symbol = EMPTY;
                line.append(symbol);
            }
            System.out.println(line);
        }
    }

    private void printSearchSummary(SearchResult result) {
        if (!result.found) System.out.println("No path found.");
        else System.out.printf("Path length: %d moves%n", result.pathLength());
        System.out.printf("Visited cells: %,d%n", result.visitedCells);
        System.out.printf("Peak frontier: %,d nodes%n", result.peakFrontier);
        System.out.printf("Execution time: %.4f ms%n", result.elapsedNanos / 1_000_000.0);
        System.out.println("Memory allocated during search: " + memoryText(
                result.allocatedBytes < 0 ? Double.NaN : result.allocatedBytes / 1024.0) + " KiB");
    }

    private String formatPath(List<Position> path) {
        if (path.isEmpty()) return "No path";
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < path.size(); i++) {
            if (i > 0) text.append(" -> ");
            text.append(path.get(i));
        }
        return text.toString();
    }

    // ---------------------------------------------------------------------
    // Performance testing and output files
    // ---------------------------------------------------------------------

    private void runPerformanceTests() {
        System.out.println("\nPERFORMANCE TESTING");
        System.out.println("Sizes: 5, 10, 20, 30, 50 | Five measured runs per algorithm");
        System.out.println("Point-to-point: " + String.join(", ", PATH_ALGORITHMS));
        System.out.println("Collect-all-fruits: " + String.join(", ", TOUR_ALGORITHMS));
        System.out.println("Same seeded map for every algorithm; execution order rotates every run.");

        BenchmarkReport report = benchmark(progress -> { });
        System.out.println("\nPOINT-TO-POINT (start -> goal)");
        printBenchmarkTable(report.rows, "Frontier");
        System.out.println("\nCOLLECT EVERY FRUIT, THEN GOAL");
        printBenchmarkTable(report.tourRows, "States");
        try {
            List<String> files = exportReport(report);
            System.out.println("\nFiles created in: " + Paths.get(".").toAbsolutePath().normalize());
            for (String file : files) System.out.println("- " + file);
        } catch (IOException exception) {
            System.out.println("Could not write result files: " + exception.getMessage());
        }
        System.out.println("\nMemory = heap bytes allocated by the searching thread, measured by the JVM.");
        System.out.println("This is allocation, not peak live memory. Units: 1 KiB = 1024 bytes.");
        System.out.println("Small timings fluctuate with JIT compilation, OS scheduling, and GC.");
    }

    BenchmarkReport benchmark(IntConsumer progress) {
        List<BenchmarkRow> rows = new ArrayList<BenchmarkRow>();
        List<BenchmarkRow> tourRows = new ArrayList<BenchmarkRow>();
        List<BenchmarkTrial> trials = new ArrayList<BenchmarkTrial>();
        int completed = 0;
        for (int size : TEST_SIZES) {
            long seed = 10_000L + size;
            GameMap map = generateMap(size, seed);
            warmUp(map);
            for (int run = 1; run <= TEST_RUNS; run++) {
                SearchResult[] paths = new SearchResult[PATH_ALGORITHMS.length];
                for (int i = 0; i < PATH_ALGORITHMS.length; i++) {
                    int index = (i + run - 1) % PATH_ALGORITHMS.length; // rotate execution order
                    paths[index] = measureSearch(PATH_ALGORITHMS[index], map, map.start, map.goal);
                }
                verifyPathTrial(paths);
                for (SearchResult result : paths) trials.add(new BenchmarkTrial(MODE_PATH, size, seed, run, result));

                SearchResult[] tours = new SearchResult[TOUR_ALGORITHMS.length];
                for (int i = 0; i < TOUR_ALGORITHMS.length; i++) {
                    int index = (i + run - 1) % TOUR_ALGORITHMS.length;
                    tours[index] = measureTour(TOUR_ALGORITHMS[index], map);
                }
                verifyTourTrial(tours);
                for (SearchResult result : tours) trials.add(new BenchmarkTrial(MODE_TOUR, size, seed, run, result));
            }
            for (String algorithm : PATH_ALGORITHMS) rows.add(summarizeTrials(MODE_PATH, algorithm, size, trials));
            for (String algorithm : TOUR_ALGORITHMS) tourRows.add(summarizeTrials(MODE_TOUR, algorithm, size, trials));
            progress.accept(++completed * 100 / TEST_SIZES.length);
        }
        return new BenchmarkReport(rows, tourRows, trials);
    }

    private static void verifyPathTrial(SearchResult[] results) {
        int optimal = -1;
        for (SearchResult result : results) {
            if (!result.found) throw new IllegalStateException(result.algorithm + " failed to reach the goal.");
            if (info(result.algorithm).optimal) {
                if (optimal >= 0 && optimal != result.pathLength()) {
                    throw new IllegalStateException("The optimal algorithms disagree about the shortest path.");
                }
                optimal = result.pathLength();
            }
        }
        for (SearchResult result : results) {
            if (result.pathLength() < optimal) throw new IllegalStateException(result.algorithm + " beat a proven optimum.");
        }
    }

    private static void verifyTourTrial(SearchResult[] results) {
        int optimal = -1;
        for (SearchResult result : results) {
            if (!result.found) throw new IllegalStateException(result.algorithm + " failed to plan a route.");
            if (info(result.algorithm).optimal) {
                if (optimal >= 0 && optimal != result.pathLength()) {
                    throw new IllegalStateException("The exact tour planners disagree.");
                }
                optimal = result.pathLength();
            }
        }
        for (SearchResult result : results) {
            if (result.pathLength() < optimal) throw new IllegalStateException(result.algorithm + " beat a proven optimum.");
        }
    }

    /** Writes every CSV and SVG and returns the file names. */
    List<String> exportReport(BenchmarkReport report) throws IOException {
        List<String> files = new ArrayList<String>();
        writeCsvFiles(report, files);
        writeRawTrials(report.trials);
        files.add("pacman_raw_runs.csv");
        boolean memory = allocationMeter.isSupported();
        writeSvgGraph(report.rows, PATH_ALGORITHMS, Metric.TIME, "pacman_execution_time.svg", files);
        if (memory) writeSvgGraph(report.rows, PATH_ALGORITHMS, Metric.MEMORY, "pacman_memory_usage.svg", files);
        writeSvgGraph(report.rows, PATH_ALGORITHMS, Metric.VISITED, "pacman_visited_cells.svg", files);
        writeSvgGraph(report.rows, PATH_ALGORITHMS, Metric.PATH, "pacman_path_length.svg", files);
        writeSvgGraph(report.tourRows, TOUR_ALGORITHMS, Metric.TIME, "pacman_tour_time.svg", files);
        if (memory) writeSvgGraph(report.tourRows, TOUR_ALGORITHMS, Metric.MEMORY, "pacman_tour_memory.svg", files);
        writeSvgGraph(report.tourRows, TOUR_ALGORITHMS, Metric.EXTRA, "pacman_tour_states.svg", files);
        writeSvgGraph(report.tourRows, TOUR_ALGORITHMS, Metric.PATH, "pacman_tour_length.svg", files);
        return files;
    }

    private void warmUp(GameMap map) {
        for (int run = 0; run < WARMUP_RUNS; run++) {
            for (String algorithm : PATH_ALGORITHMS) measureSearch(algorithm, map, map.start, map.goal);
        }
        for (int run = 0; run < TOUR_WARMUP_RUNS; run++) {
            for (String algorithm : TOUR_ALGORITHMS) measureTour(algorithm, map);
        }
    }

    private BenchmarkRow summarizeTrials(String mode, String algorithm, int size, List<BenchmarkTrial> trials) {
        long totalNanos = 0L;
        long totalVisited = 0L;
        long totalMemory = 0L;
        long totalPeakFrontier = 0L;
        long totalStates = 0L;
        int pathLength = -1;
        int count = 0;
        boolean memoryAvailable = true;
        for (BenchmarkTrial trial : trials) {
            if (trial.size != size || !trial.mode.equals(mode) || !trial.algorithm.equals(algorithm)) continue;
            count++;
            totalNanos += trial.elapsedNanos;
            totalVisited += trial.visitedCells;
            if (trial.allocatedBytes < 0) memoryAvailable = false;
            else totalMemory += trial.allocatedBytes;
            totalPeakFrontier += trial.peakFrontier;
            totalStates += trial.searchStates;
            pathLength = trial.pathLength;
        }
        if (count != TEST_RUNS) throw new IllegalStateException("Expected five measured trials.");
        return new BenchmarkRow(mode, size, algorithm,
                totalNanos / (double) TEST_RUNS / 1_000_000.0,
                memoryAvailable ? totalMemory / (double) TEST_RUNS / 1024.0 : Double.NaN,
                totalVisited / (double) TEST_RUNS,
                totalPeakFrontier / (double) TEST_RUNS,
                totalStates / (double) TEST_RUNS,
                pathLength);
    }

    private void printBenchmarkTable(List<BenchmarkRow> rows, String extraName) {
        String border = "+------+--------------+---------------+-------------+----------+----------+--------+";
        System.out.println(border);
        System.out.printf("| Size | Algorithm    | Avg Time (ms) | Alloc (KiB) | Visited  | %-8s | Path   |%n", extraName);
        System.out.println(border);
        for (BenchmarkRow row : rows) {
            System.out.printf("| %4d | %-12s | %13.6f | %11s | %8.0f | %8.0f | %6d |%n",
                    row.size, row.algorithm, row.averageTimeMs, memoryText(row.averageMemoryKb),
                    row.averageVisited, row.extraValue(), row.pathLength);
        }
        System.out.println(border);
    }

    private void writeCsvFiles(BenchmarkReport report, List<String> files) throws IOException {
        try (PrintWriter writer = new PrintWriter(Files.newBufferedWriter(
                Paths.get("pacman_performance.csv"), StandardCharsets.UTF_8))) {
            writer.println("mode,size,algorithm,runs,average_time_ms,average_allocated_kib,"
                    + "average_visited_cells,average_peak_frontier,average_search_states,path_length,optimal");
            List<BenchmarkRow> all = new ArrayList<BenchmarkRow>(report.rows);
            all.addAll(report.tourRows);
            for (BenchmarkRow row : all) {
                writer.printf(Locale.US, "%s,%d,%s,%d,%.6f,%s,%.2f,%.2f,%.2f,%d,%s%n",
                        row.mode, row.size, row.algorithm, TEST_RUNS, row.averageTimeMs,
                        memoryCsv(row.averageMemoryKb), row.averageVisited,
                        row.averagePeakFrontier, row.averageStates, row.pathLength, info(row.algorithm).optimal);
            }
        }
        files.add("pacman_performance.csv");
        writeMetricCsv(report.rows, PATH_ALGORITHMS, Metric.TIME, "pacman_time_graph.csv", files);
        writeMetricCsv(report.rows, PATH_ALGORITHMS, Metric.MEMORY, "pacman_memory_graph.csv", files);
        writeMetricCsv(report.rows, PATH_ALGORITHMS, Metric.VISITED, "pacman_visited_graph.csv", files);
        writeMetricCsv(report.rows, PATH_ALGORITHMS, Metric.PATH, "pacman_path_graph.csv", files);
        writeMetricCsv(report.tourRows, TOUR_ALGORITHMS, Metric.TIME, "pacman_tour_time_graph.csv", files);
        writeMetricCsv(report.tourRows, TOUR_ALGORITHMS, Metric.PATH, "pacman_tour_length_graph.csv", files);
    }

    private void writeMetricCsv(List<BenchmarkRow> rows, String[] algorithms, Metric metric,
            String fileName, List<String> files) throws IOException {
        try (PrintWriter writer = new PrintWriter(Files.newBufferedWriter(Paths.get(fileName), StandardCharsets.UTF_8))) {
            StringBuilder header = new StringBuilder("input_size");
            for (String algorithm : algorithms) header.append(',').append(csvName(algorithm)).append('_').append(metric.csvSuffix);
            writer.println(header);
            for (int size : TEST_SIZES) {
                StringBuilder line = new StringBuilder(Integer.toString(size));
                for (String algorithm : algorithms) {
                    double value = metric.of(findRow(rows, size, algorithm));
                    line.append(',').append(Double.isNaN(value) ? "" : String.format(Locale.US, "%.6f", value));
                }
                writer.println(line);
            }
        }
        files.add(fileName);
    }

    private static String csvName(String algorithm) {
        return algorithm.toLowerCase(Locale.ROOT).replace("*", "_star").replace("-", "_").replace(" ", "_");
    }

    private String memoryText(double kibibytes) {
        return Double.isNaN(kibibytes) ? "N/A" : String.format(Locale.US, "%.3f", kibibytes);
    }

    private String memoryCsv(double kibibytes) {
        return Double.isNaN(kibibytes) ? "" : String.format(Locale.US, "%.6f", kibibytes);
    }

    private void writeRawTrials(List<BenchmarkTrial> trials) throws IOException {
        try (PrintWriter writer = new PrintWriter(Files.newBufferedWriter(
                Paths.get("pacman_raw_runs.csv"), StandardCharsets.UTF_8))) {
            writer.println("mode,size,seed,run,algorithm,elapsed_ns,allocated_bytes,visited_cells,peak_frontier,search_states,path_length");
            for (BenchmarkTrial trial : trials) {
                writer.printf(Locale.US, "%s,%d,%d,%d,%s,%d,%s,%d,%d,%d,%d%n",
                        trial.mode, trial.size, trial.seed, trial.run, trial.algorithm, trial.elapsedNanos,
                        trial.allocatedBytes < 0 ? "" : Long.toString(trial.allocatedBytes),
                        trial.visitedCells, trial.peakFrontier, trial.searchStates, trial.pathLength);
            }
        }
    }

    static BenchmarkRow findRow(List<BenchmarkRow> rows, int size, String algorithm) {
        for (BenchmarkRow row : rows) {
            if (row.size == size && row.algorithm.equals(algorithm)) return row;
        }
        throw new IllegalArgumentException("Benchmark row not found");
    }

    /** Hex colours shared with the GUI so charts and exports match. */
    static String hexColor(String algorithm) {
        switch (algorithm) {
            case "BFS": return "#6DDCEC";
            case "A*": return "#FFDD37";
            case "DFS": return "#FF6EC7";
            case "Greedy": return "#FF9F43";
            case "Bi-BFS": return "#4ADE80";
            case "Backtracking": return "#FF535B";
            case "Held-Karp": return "#C084FC";
            case "Greedy NN": return "#FF9F43";
            default: return "#FFFFFF";
        }
    }

    private void writeSvgGraph(List<BenchmarkRow> rows, String[] algorithms, Metric metric,
            String fileName, List<String> files) throws IOException {
        final int width = 960;
        final int height = 580;
        final int left = 100;
        final int right = 190;
        final int top = 80;
        final int bottom = 85;
        final int graphWidth = width - left - right;
        final int graphHeight = height - top - bottom;
        boolean tour = isTourAlgorithm(algorithms[0]);

        double maximum = 0.0;
        for (BenchmarkRow row : rows) maximum = Math.max(maximum, metric.of(row));
        maximum = maximum <= 0.0 || Double.isNaN(maximum) ? 1.0 : maximum * 1.15;

        StringBuilder svg = new StringBuilder();
        svg.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        svg.append(String.format(Locale.US,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%d\" height=\"%d\" viewBox=\"0 0 %d %d\">%n",
                width, height, width, height));
        svg.append("<rect width=\"100%\" height=\"100%\" fill=\"#05060f\"/>\n");
        svg.append("<style>text{font-family:Consolas,Menlo,monospace;fill:#f5f5f5}.muted{fill:#b7b7b7}"
                + ".grid{stroke:#23263a;stroke-width:1}.axis{stroke:#315eff;stroke-width:2}</style>\n");
        String title = (tour ? "Collect all fruits: " : "Start to goal: ") + "Input Size vs. " + metric.title;
        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"38\" text-anchor=\"middle\" font-size=\"22\" font-weight=\"bold\" fill=\"#FFDD37\">%s</text>%n",
                (left + graphWidth / 2), title));
        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"62\" text-anchor=\"middle\" font-size=\"12\" class=\"muted\">Average of %d measured runs after warm-up; same seeded map per size.%s</text>%n",
                (left + graphWidth / 2), TEST_RUNS, metric == Metric.MEMORY ? " JVM thread allocation, not peak live heap." : ""));

        for (int tick = 0; tick <= 5; tick++) {
            double fraction = tick / 5.0;
            int y = top + graphHeight - (int) Math.round(fraction * graphHeight);
            svg.append(String.format(Locale.US, "<line class=\"grid\" x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\"/>%n",
                    left, y, left + graphWidth, y));
            svg.append(String.format(Locale.US, "<text x=\"%d\" y=\"%d\" text-anchor=\"end\" font-size=\"12\" class=\"muted\">%s</text>%n",
                    left - 10, y + 4, metric.tick(fraction * maximum)));
        }
        svg.append(String.format(Locale.US, "<line class=\"axis\" x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\"/>%n",
                left, top, left, top + graphHeight));
        svg.append(String.format(Locale.US, "<line class=\"axis\" x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\"/>%n",
                left, top + graphHeight, left + graphWidth, top + graphHeight));
        for (int size : TEST_SIZES) {
            int x = xForSize(size, left, graphWidth);
            svg.append(String.format(Locale.US, "<text x=\"%d\" y=\"%d\" text-anchor=\"middle\" font-size=\"13\">%d</text>%n",
                    x, top + graphHeight + 25, size));
        }
        svg.append(String.format(Locale.US,
                "<text x=\"%d\" y=\"%d\" text-anchor=\"middle\" font-size=\"15\">Map Size (N for an N x N map)</text>%n",
                left + graphWidth / 2, height - 22));
        svg.append(String.format(Locale.US,
                "<text x=\"24\" y=\"%d\" text-anchor=\"middle\" font-size=\"15\" transform=\"rotate(-90 24 %d)\">%s</text>%n",
                top + graphHeight / 2, top + graphHeight / 2, metric.axis));

        int legendY = top + 10;
        for (String algorithm : algorithms) {
            String color = hexColor(algorithm);
            StringBuilder points = new StringBuilder();
            List<int[]> coordinates = new ArrayList<int[]>();
            for (int size : TEST_SIZES) {
                double value = metric.of(findRow(rows, size, algorithm));
                int x = xForSize(size, left, graphWidth);
                int y = top + graphHeight - (int) Math.round((value / maximum) * graphHeight);
                points.append(x).append(',').append(y).append(' ');
                coordinates.add(new int[]{x, y});
            }
            String dash = info(algorithm).optimal ? "" : " stroke-dasharray=\"8 5\"";
            svg.append(String.format("<polyline fill=\"none\" stroke=\"%s\" stroke-width=\"3\"%s points=\"%s\"/>%n",
                    color, dash, points.toString().trim()));
            for (int[] point : coordinates) {
                svg.append(String.format(Locale.US, "<circle cx=\"%d\" cy=\"%d\" r=\"5\" fill=\"#05060f\" stroke=\"%s\" stroke-width=\"3\"/>%n",
                        point[0], point[1], color));
            }
            int lx = left + graphWidth + 24;
            svg.append(String.format(Locale.US, "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"%s\" stroke-width=\"3\"%s/>%n",
                    lx, legendY, lx + 30, legendY, color, dash));
            svg.append(String.format(Locale.US, "<text x=\"%d\" y=\"%d\" font-size=\"14\">%s</text>%n",
                    lx + 38, legendY + 5, algorithm));
            legendY += 26;
        }
        svg.append(String.format(Locale.US, "<text x=\"%d\" y=\"%d\" font-size=\"11\" class=\"muted\">dashed = not optimal</text>%n",
                left + graphWidth + 24, legendY + 8));
        svg.append("</svg>\n");
        Files.write(Paths.get(fileName), svg.toString().getBytes(StandardCharsets.UTF_8));
        files.add(fileName);
    }

    private int xForSize(int size, int left, int graphWidth) {
        return left + (int) Math.round((size - TEST_SIZES[0])
                / (double) (TEST_SIZES[TEST_SIZES.length - 1] - TEST_SIZES[0]) * graphWidth);
    }

    // ---------------------------------------------------------------------
    // Measurement
    // ---------------------------------------------------------------------

    SearchResult measureSearch(String algorithm, GameMap map, Position start, Position goal) {
        if (isTourAlgorithm(algorithm)) throw new IllegalArgumentException("Use measureTour for " + algorithm);
        info(algorithm); // validates the name before any timing starts
        return measure(() -> search(algorithm, map, start, goal));
    }

    SearchResult measureTour(String algorithm, GameMap map) {
        return measureTour(algorithm, map, map.start, map.goal, map.items);
    }

    SearchResult measureTour(String algorithm, GameMap map, Position start, Position goal, List<Position> items) {
        if (!isTourAlgorithm(algorithm)) throw new IllegalArgumentException("Unknown tour planner: " + algorithm);
        return measure(() -> tour(algorithm, map, start, goal, items));
    }

    private SearchResult measure(Supplier<SearchResult> work) {
        long allocatedBefore = allocationMeter.readBytes();
        long startTime = System.nanoTime();
        SearchResult result = work.get();
        result.elapsedNanos = Math.max(1L, System.nanoTime() - startTime);
        long allocatedAfter = allocationMeter.readBytes();
        result.allocatedBytes = allocatedBefore >= 0 && allocatedAfter >= allocatedBefore
                ? allocatedAfter - allocatedBefore : -1L;
        return result;
    }

    SearchResult search(String algorithm, GameMap map, Position start, Position goal) {
        switch (algorithm) {
            case "BFS": return bfs(map, start, goal);
            case "DFS": return dfs(map, start, goal);
            case "A*": return aStar(map, start, goal);
            case "Greedy": return greedyBestFirst(map, start, goal);
            case "Bi-BFS": return bidirectionalBfs(map, start, goal);
            default: throw new IllegalArgumentException("Unknown search algorithm: " + algorithm);
        }
    }

    // ---------------------------------------------------------------------
    // Point-to-point searches
    // ---------------------------------------------------------------------

    /**
     * BFS explores cells one level at a time. On an unweighted grid, the first
     * route it finds is guaranteed to have the fewest moves.
     */
    SearchResult bfs(GameMap map, Position start, Position goal) {
        validateEndpoints(map, start, goal);
        int size = map.size;
        boolean[][] discovered = new boolean[size][size];
        boolean[][] visited = new boolean[size][size];
        Position[][] parent = new Position[size][size];
        ArrayDeque<Position> queue = new ArrayDeque<Position>();
        List<Position> expansionOrder = new ArrayList<Position>();

        queue.add(start);
        discovered[start.row][start.col] = true;
        int visitedCells = 0;
        int peakFrontier = 1;

        while (!queue.isEmpty()) {
            Position current = queue.removeFirst();
            visited[current.row][current.col] = true;
            expansionOrder.add(current);
            visitedCells++;
            if (current.equals(goal)) {
                return new SearchResult("BFS", true, reconstructPath(parent, start, goal), visited,
                        expansionOrder, visitedCells, peakFrontier);
            }
            for (int[] direction : DIRECTIONS) {
                int nextRow = current.row + direction[0];
                int nextCol = current.col + direction[1];
                if (map.isWalkable(nextRow, nextCol) && !discovered[nextRow][nextCol]) {
                    discovered[nextRow][nextCol] = true;
                    parent[nextRow][nextCol] = current;
                    queue.addLast(new Position(nextRow, nextCol));
                }
            }
            peakFrontier = Math.max(peakFrontier, queue.size());
        }
        return new SearchResult("BFS", false, Collections.<Position>emptyList(),
                visited, expansionOrder, visitedCells, peakFrontier);
    }

    /**
     * DFS follows one corridor as deep as possible before backtracking. It is
     * complete on a finite maze but gives no shortest-path guarantee.
     */
    SearchResult dfs(GameMap map, Position start, Position goal) {
        validateEndpoints(map, start, goal);
        int size = map.size;
        boolean[][] visited = new boolean[size][size];
        Position[][] parent = new Position[size][size];
        ArrayDeque<Position> stack = new ArrayDeque<Position>();
        List<Position> expansionOrder = new ArrayList<Position>();
        stack.push(start);
        int visitedCells = 0;
        int peakFrontier = 1;

        while (!stack.isEmpty()) {
            Position current = stack.pop();
            if (visited[current.row][current.col]) continue; // stale duplicate entry
            visited[current.row][current.col] = true;
            expansionOrder.add(current);
            visitedCells++;
            if (current.equals(goal)) {
                return new SearchResult("DFS", true, reconstructPath(parent, start, goal), visited,
                        expansionOrder, visitedCells, peakFrontier);
            }
            // Push in reverse so the first direction (up, down, left, right) is explored first.
            for (int d = DIRECTIONS.length - 1; d >= 0; d--) {
                int nextRow = current.row + DIRECTIONS[d][0];
                int nextCol = current.col + DIRECTIONS[d][1];
                if (map.isWalkable(nextRow, nextCol) && !visited[nextRow][nextCol]) {
                    // The latest push is popped first, so it becomes the tree parent.
                    parent[nextRow][nextCol] = current;
                    stack.push(new Position(nextRow, nextCol));
                }
            }
            peakFrontier = Math.max(peakFrontier, stack.size());
        }
        return new SearchResult("DFS", false, Collections.<Position>emptyList(),
                visited, expansionOrder, visitedCells, peakFrontier);
    }

    /**
     * A* prioritizes f(n) = g(n) + h(n), where g is distance traveled and h
     * is Manhattan distance to the goal. This heuristic is admissible for
     * four-direction movement, so A* also returns a shortest route.
     */
    SearchResult aStar(GameMap map, Position start, Position goal) {
        validateEndpoints(map, start, goal);
        int size = map.size;
        int[][] gScore = new int[size][size];
        for (int[] row : gScore) Arrays.fill(row, Integer.MAX_VALUE);
        boolean[][] closed = new boolean[size][size];
        Position[][] parent = new Position[size][size];
        List<Position> expansionOrder = new ArrayList<Position>();
        PriorityQueue<Node> open = new PriorityQueue<Node>(
                Comparator.comparingInt((Node node) -> node.fScore)
                        .thenComparingInt(node -> node.hScore)
                        .thenComparingLong(node -> node.order));

        long insertionOrder = 0L;
        gScore[start.row][start.col] = 0;
        open.add(new Node(start, 0, manhattan(start, goal), insertionOrder++));
        int visitedCells = 0;
        int peakFrontier = 1;

        while (!open.isEmpty()) {
            Node node = open.poll();
            Position current = node.position;
            if (closed[current.row][current.col] || node.gScore != gScore[current.row][current.col]) continue;
            closed[current.row][current.col] = true;
            expansionOrder.add(current);
            visitedCells++;
            if (current.equals(goal)) {
                return new SearchResult("A*", true, reconstructPath(parent, start, goal), closed,
                        expansionOrder, visitedCells, peakFrontier);
            }
            for (int[] direction : DIRECTIONS) {
                int nextRow = current.row + direction[0];
                int nextCol = current.col + direction[1];
                if (!map.isWalkable(nextRow, nextCol) || closed[nextRow][nextCol]) continue;
                int tentativeG = gScore[current.row][current.col] + 1;
                if (tentativeG < gScore[nextRow][nextCol]) {
                    Position next = new Position(nextRow, nextCol);
                    parent[nextRow][nextCol] = current;
                    gScore[nextRow][nextCol] = tentativeG;
                    open.add(new Node(next, tentativeG, manhattan(next, goal), insertionOrder++));
                }
            }
            peakFrontier = Math.max(peakFrontier, open.size());
        }
        return new SearchResult("A*", false, Collections.<Position>emptyList(),
                closed, expansionOrder, visitedCells, peakFrontier);
    }

    /**
     * Greedy Best-First Search orders the frontier by h(n) only. It ignores the
     * cost already paid, so it usually expands very few cells but can commit to
     * a corridor that leads away from the goal, returning a longer route.
     */
    SearchResult greedyBestFirst(GameMap map, Position start, Position goal) {
        validateEndpoints(map, start, goal);
        int size = map.size;
        boolean[][] discovered = new boolean[size][size];
        boolean[][] closed = new boolean[size][size];
        Position[][] parent = new Position[size][size];
        List<Position> expansionOrder = new ArrayList<Position>();
        PriorityQueue<Node> open = new PriorityQueue<Node>(
                Comparator.comparingInt((Node node) -> node.hScore).thenComparingLong(node -> node.order));
        long insertionOrder = 0L;
        open.add(new Node(start, 0, manhattan(start, goal), insertionOrder++));
        discovered[start.row][start.col] = true;
        int visitedCells = 0;
        int peakFrontier = 1;

        while (!open.isEmpty()) {
            Position current = open.poll().position;
            closed[current.row][current.col] = true;
            expansionOrder.add(current);
            visitedCells++;
            if (current.equals(goal)) {
                return new SearchResult("Greedy", true, reconstructPath(parent, start, goal), closed,
                        expansionOrder, visitedCells, peakFrontier);
            }
            for (int[] direction : DIRECTIONS) {
                int nextRow = current.row + direction[0];
                int nextCol = current.col + direction[1];
                if (!map.isWalkable(nextRow, nextCol) || discovered[nextRow][nextCol]) continue;
                discovered[nextRow][nextCol] = true;
                parent[nextRow][nextCol] = current;
                Position next = new Position(nextRow, nextCol);
                open.add(new Node(next, 0, manhattan(next, goal), insertionOrder++));
            }
            peakFrontier = Math.max(peakFrontier, open.size());
        }
        return new SearchResult("Greedy", false, Collections.<Position>emptyList(),
                closed, expansionOrder, visitedCells, peakFrontier);
    }

    /**
     * Bidirectional BFS grows one BFS tree from the start and one from the goal,
     * always expanding a whole layer of the smaller frontier. When a layer
     * touches the other tree, the cheapest meeting found in that layer is a
     * shortest route, so the search stops after finishing that layer.
     */
    SearchResult bidirectionalBfs(GameMap map, Position start, Position goal) {
        validateEndpoints(map, start, goal);
        int size = map.size;
        boolean[][] visited = new boolean[size][size];
        List<Position> expansionOrder = new ArrayList<Position>();
        if (start.equals(goal)) {
            visited[start.row][start.col] = true;
            expansionOrder.add(start);
            return new SearchResult("Bi-BFS", true, Collections.singletonList(start), visited, expansionOrder, 1, 1);
        }
        int[][] distF = new int[size][size];
        int[][] distB = new int[size][size];
        for (int r = 0; r < size; r++) {
            Arrays.fill(distF[r], -1);
            Arrays.fill(distB[r], -1);
        }
        Position[][] parentF = new Position[size][size];
        Position[][] parentB = new Position[size][size];
        ArrayDeque<Position> frontF = new ArrayDeque<Position>();
        ArrayDeque<Position> frontB = new ArrayDeque<Position>();
        frontF.add(start);
        frontB.add(goal);
        distF[start.row][start.col] = 0;
        distB[goal.row][goal.col] = 0;
        int visitedCells = 0;
        int peakFrontier = 2;
        int best = Integer.MAX_VALUE;
        Position meetFrom = null; // expanded cell on the side that found the meeting
        Position meetTo = null;   // neighbour already owned by the other side
        boolean meetForward = true;

        while (!frontF.isEmpty() && !frontB.isEmpty() && meetFrom == null) {
            boolean forward = frontF.size() <= frontB.size();
            ArrayDeque<Position> front = forward ? frontF : frontB;
            int[][] mine = forward ? distF : distB;
            int[][] other = forward ? distB : distF;
            Position[][] parent = forward ? parentF : parentB;
            int layer = front.size();
            for (int i = 0; i < layer; i++) {
                Position current = front.removeFirst();
                visited[current.row][current.col] = true;
                expansionOrder.add(current);
                visitedCells++;
                for (int[] direction : DIRECTIONS) {
                    int nextRow = current.row + direction[0];
                    int nextCol = current.col + direction[1];
                    if (!map.isWalkable(nextRow, nextCol) || mine[nextRow][nextCol] >= 0) continue;
                    if (other[nextRow][nextCol] >= 0) {
                        int length = mine[current.row][current.col] + 1 + other[nextRow][nextCol];
                        if (length < best) {
                            best = length;
                            meetFrom = current;
                            meetTo = new Position(nextRow, nextCol);
                            meetForward = forward;
                        }
                        continue;
                    }
                    mine[nextRow][nextCol] = mine[current.row][current.col] + 1;
                    parent[nextRow][nextCol] = current;
                    front.addLast(new Position(nextRow, nextCol));
                }
            }
            peakFrontier = Math.max(peakFrontier, frontF.size() + frontB.size());
        }
        if (meetFrom == null) {
            return new SearchResult("Bi-BFS", false, Collections.<Position>emptyList(),
                    visited, expansionOrder, visitedCells, peakFrontier);
        }
        Position forwardEnd = meetForward ? meetFrom : meetTo;
        Position backwardEnd = meetForward ? meetTo : meetFrom;
        List<Position> path = new ArrayList<Position>();
        for (Position p = forwardEnd; p != null; p = parentF[p.row][p.col]) path.add(p);
        Collections.reverse(path);
        for (Position p = backwardEnd; p != null; p = parentB[p.row][p.col]) path.add(p);
        return new SearchResult("Bi-BFS", true, path, visited, expansionOrder, visitedCells, peakFrontier);
    }

    private void validateEndpoints(GameMap map, Position start, Position goal) {
        if (!map.isWalkable(start.row, start.col) || !map.isWalkable(goal.row, goal.col)) {
            throw new IllegalArgumentException("Start and goal must be walkable cells.");
        }
    }

    private List<Position> reconstructPath(Position[][] parent, Position start, Position goal) {
        List<Position> path = new ArrayList<Position>();
        Position current = goal;
        while (current != null) {
            path.add(current);
            if (current.equals(start)) {
                Collections.reverse(path);
                return path;
            }
            current = parent[current.row][current.col];
        }
        return Collections.emptyList();
    }

    static int manhattan(Position first, Position second) {
        return Math.abs(first.row - second.row) + Math.abs(first.col - second.col);
    }

    // ---------------------------------------------------------------------
    // Collect-every-fruit planners
    // ---------------------------------------------------------------------

    SearchResult tour(String algorithm, GameMap map) {
        return tour(algorithm, map, map.start, map.goal, map.items);
    }

    /**
     * Plans a route that starts at {@code start}, eats every item, and ends at
     * {@code goal}. Backtracking and Held-Karp are exact; Greedy NN is a fast
     * heuristic. Visited cells count every BFS expansion the planner needed.
     */
    SearchResult tour(String algorithm, GameMap map, Position start, Position goal, List<Position> items) {
        validateEndpoints(map, start, goal);
        for (Position item : items) {
            if (!map.isWalkable(item.row, item.col)) throw new IllegalArgumentException("Items must be on walkable cells.");
        }
        switch (algorithm) {
            case "Backtracking": return exactTour(algorithm, map, start, goal, items, false);
            case "Held-Karp": return exactTour(algorithm, map, start, goal, items, true);
            case "Greedy NN": return greedyTour(map, start, goal, items);
            default: throw new IllegalArgumentException("Unknown tour planner: " + algorithm);
        }
    }

    private SearchResult exactTour(String name, GameMap map, Position start, Position goal,
            List<Position> items, boolean dynamicProgramming) {
        Trace trace = new Trace(map.size);
        int k = items.size();
        Position[] keys = new Position[k + 2];
        keys[0] = start;
        for (int i = 0; i < k; i++) keys[i + 1] = items.get(i);
        keys[k + 1] = goal;
        Field[] fields = new Field[k + 1];
        for (int i = 0; i <= k; i++) fields[i] = bfsField(map, keys[i], null, trace);
        int[][] d = new int[k + 2][k + 2];
        for (int i = 0; i <= k; i++) {
            for (int j = 0; j <= k + 1; j++) {
                d[i][j] = fields[i].dist[keys[j].row * map.size + keys[j].col];
                if (d[i][j] < 0) return trace.result(name, false, Collections.<Position>emptyList(),
                        Collections.<Position>emptyList(), 0);
            }
        }
        int[] order;
        long states;
        if (dynamicProgramming) {
            HeldKarp solver = new HeldKarp(d, k);
            order = solver.order;
            states = solver.states;
        } else {
            BranchAndBound solver = new BranchAndBound(d, k);
            order = solver.bestOrder;
            states = solver.states;
        }
        List<Position> path = new ArrayList<Position>();
        path.add(start);
        List<Position> itemOrder = new ArrayList<Position>();
        int from = 0;
        for (int step = 0; step <= k; step++) {
            int to = step < k ? order[step] + 1 : k + 1;
            appendSegment(path, fields[from], map.size, keys[to]);
            if (step < k) itemOrder.add(keys[to]);
            from = to;
        }
        return trace.result(name, true, path, itemOrder, states);
    }

    /** Repeated early-exit BFS: walk to whichever uneaten fruit is nearest. */
    private SearchResult greedyTour(GameMap map, Position start, Position goal, List<Position> items) {
        Trace trace = new Trace(map.size);
        int size = map.size;
        boolean[] targets = new boolean[size * size];
        int remaining = 0;
        for (Position item : items) {
            int index = item.row * size + item.col;
            if (!targets[index]) { targets[index] = true; remaining++; }
        }
        List<Position> path = new ArrayList<Position>();
        path.add(start);
        List<Position> itemOrder = new ArrayList<Position>();
        Position current = start;
        long states = 0;
        while (remaining > 0) {
            states += remaining; // every uneaten fruit is a candidate at this decision
            Field field = bfsField(map, current, targets, trace);
            if (field.found < 0) return trace.result("Greedy NN", false, Collections.<Position>emptyList(), itemOrder, states);
            Position next = new Position(field.found / size, field.found % size);
            appendSegment(path, field, size, next);
            targets[field.found] = false;
            remaining--;
            itemOrder.add(next);
            current = next;
        }
        boolean[] goalOnly = new boolean[size * size];
        goalOnly[goal.row * size + goal.col] = true;
        Field toGoal = bfsField(map, current, goalOnly, trace);
        states++;
        if (toGoal.found < 0) return trace.result("Greedy NN", false, Collections.<Position>emptyList(), itemOrder, states);
        appendSegment(path, toGoal, size, goal);
        return trace.result("Greedy NN", true, path, itemOrder, states);
    }

    /** BFS over flat indexes. With {@code stopAt}, it exits when it pops a marked cell. */
    private Field bfsField(GameMap map, Position source, boolean[] stopAt, Trace trace) {
        int size = map.size;
        int cells = size * size;
        int[] dist = new int[cells];
        int[] parent = new int[cells];
        Arrays.fill(dist, -1);
        int[] queue = new int[cells];
        int head = 0;
        int tail = 0;
        int origin = source.row * size + source.col;
        queue[tail++] = origin;
        dist[origin] = 0;
        parent[origin] = -1;
        while (head < tail) {
            int current = queue[head++];
            int row = current / size;
            int col = current % size;
            trace.expand(row, col);
            if (stopAt != null && stopAt[current]) return new Field(dist, parent, current);
            for (int[] direction : DIRECTIONS) {
                int nextRow = row + direction[0];
                int nextCol = col + direction[1];
                if (!map.isWalkable(nextRow, nextCol)) continue;
                int next = nextRow * size + nextCol;
                if (dist[next] >= 0) continue;
                dist[next] = dist[current] + 1;
                parent[next] = current;
                queue[tail++] = next;
            }
            trace.frontier(tail - head);
        }
        return new Field(dist, parent, -1);
    }

    private static void appendSegment(List<Position> path, Field field, int size, Position target) {
        List<Position> segment = new ArrayList<Position>();
        for (int index = target.row * size + target.col; index >= 0; index = field.parent[index]) {
            segment.add(new Position(index / size, index % size));
        }
        Collections.reverse(segment);
        for (int i = 1; i < segment.size(); i++) path.add(segment.get(i));
    }

    /** Depth-first search over fruit orders, pruned with a triangle-inequality bound. */
    private static final class BranchAndBound {
        final int[][] d;
        final int k;
        final int[] current;
        final boolean[] used;
        int[] bestOrder;
        int best = Integer.MAX_VALUE;
        long states;

        BranchAndBound(int[][] d, int k) {
            this.d = d;
            this.k = k;
            current = new int[k];
            used = new boolean[k];
            bestOrder = new int[k];
            search(0, 0, 0);
        }

        private void search(int depth, int at, int cost) {
            states++;
            // Lower bound: whatever fruits remain, the route still has to reach the goal.
            if (cost + d[at][k + 1] >= best) return;
            if (depth == k) {
                best = cost + d[at][k + 1];
                bestOrder = current.clone();
                return;
            }
            // Try nearer fruits first so a good bound is found early.
            int[] candidates = new int[k - depth];
            int count = 0;
            for (int j = 0; j < k; j++) if (!used[j]) candidates[count++] = j;
            for (int i = 1; i < count; i++) {
                int value = candidates[i];
                int position = i - 1;
                while (position >= 0 && d[at][candidates[position] + 1] > d[at][value + 1]) {
                    candidates[position + 1] = candidates[position];
                    position--;
                }
                candidates[position + 1] = value;
            }
            for (int i = 0; i < count; i++) {
                int j = candidates[i];
                used[j] = true;
                current[depth] = j;
                search(depth + 1, j + 1, cost + d[at][j + 1]);
                used[j] = false;
            }
        }
    }

    /** Held-Karp: dp[mask][i] is the cheapest walk from start that eats exactly mask and ends on fruit i. */
    private static final class HeldKarp {
        final int[] order;
        long states;

        HeldKarp(int[][] d, int k) {
            order = new int[k];
            if (k == 0) return;
            int full = 1 << k;
            int infinity = Integer.MAX_VALUE / 4;
            int[][] dp = new int[full][k];
            int[][] previous = new int[full][k];
            for (int[] row : dp) Arrays.fill(row, infinity);
            for (int i = 0; i < k; i++) {
                dp[1 << i][i] = d[0][i + 1];
                previous[1 << i][i] = -1;
                states++;
            }
            for (int mask = 1; mask < full; mask++) {
                for (int i = 0; i < k; i++) {
                    if ((mask & (1 << i)) == 0 || dp[mask][i] >= infinity) continue;
                    for (int j = 0; j < k; j++) {
                        if ((mask & (1 << j)) != 0) continue;
                        int next = mask | (1 << j);
                        int cost = dp[mask][i] + d[i + 1][j + 1];
                        states++;
                        if (cost < dp[next][j]) {
                            dp[next][j] = cost;
                            previous[next][j] = i;
                        }
                    }
                }
            }
            int bestEnd = 0;
            int best = infinity;
            for (int i = 0; i < k; i++) {
                int cost = dp[full - 1][i] + d[i + 1][k + 1];
                states++;
                if (cost < best) { best = cost; bestEnd = i; }
            }
            int mask = full - 1;
            int at = bestEnd;
            for (int step = k - 1; step >= 0; step--) {
                order[step] = at;
                int before = previous[mask][at];
                mask &= ~(1 << at);
                at = before;
            }
        }
    }

    private static final class Field {
        final int[] dist;
        final int[] parent;
        final int found;
        Field(int[] dist, int[] parent, int found) { this.dist = dist; this.parent = parent; this.found = found; }
    }

    /** Collects every expansion across all BFS runs for the visualizer and metrics. */
    private static final class Trace {
        final boolean[][] grid;
        final List<Position> order = new ArrayList<Position>();
        int peakFrontier;
        Trace(int size) { grid = new boolean[size][size]; }
        void expand(int row, int col) {
            grid[row][col] = true;
            order.add(new Position(row, col));
        }
        void frontier(int value) { peakFrontier = Math.max(peakFrontier, value); }
        SearchResult result(String name, boolean found, List<Position> path, List<Position> items, long states) {
            SearchResult result = new SearchResult(name, found, path, grid, order, order.size(), peakFrontier);
            result.itemOrder = Collections.unmodifiableList(items);
            result.searchStates = states;
            return result;
        }
    }

    // ---------------------------------------------------------------------
    // Map creation
    // ---------------------------------------------------------------------

    GameMap generateMap(int size, long seed) {
        if (size < MIN_SIZE || size > MAX_SIZE) {
            throw new IllegalArgumentException("Map size must be between 5 and 50.");
        }
        Random random = new Random(seed);
        char[][] cells = new char[size][size];
        for (char[] row : cells) Arrays.fill(row, WALL);

        Position start = new Position(1, 1);
        Position goal = new Position(size - 2, size - 2);

        // Iterative randomized DFS (a backtracking maze generator) creates
        // connected corridors with real detours.
        ArrayDeque<Position> stack = new ArrayDeque<Position>();
        stack.push(start);
        cells[start.row][start.col] = PELLET;
        while (!stack.isEmpty()) {
            Position current = stack.peek();
            List<Position> neighbors = new ArrayList<Position>(4);
            for (int[] direction : DIRECTIONS) {
                int row = current.row + direction[0] * 2;
                int col = current.col + direction[1] * 2;
                if (row > 0 && row < size - 1 && col > 0 && col < size - 1 && cells[row][col] == WALL) {
                    neighbors.add(new Position(row, col));
                }
            }
            if (neighbors.isEmpty()) {
                stack.pop();
            } else {
                Position next = neighbors.get(random.nextInt(neighbors.size()));
                cells[(current.row + next.row) / 2][(current.col + next.col) / 2] = PELLET;
                cells[next.row][next.col] = PELLET;
                stack.push(next);
            }
        }

        // Add some loops without ever creating an isolated pellet.
        for (int row = 1; row < size - 1; row++) {
            for (int col = 1; col < size - 1; col++) {
                if (cells[row][col] != WALL) continue;
                boolean horizontal = cells[row][col - 1] != WALL && cells[row][col + 1] != WALL;
                boolean vertical = cells[row - 1][col] != WALL && cells[row + 1][col] != WALL;
                if ((horizontal || vertical) && random.nextDouble() < 0.12) cells[row][col] = PELLET;
            }
        }

        // An even-sized map has an even goal coordinate outside the DFS lattice.
        int lastOdd = (size - 2) % 2 == 1 ? size - 2 : size - 3;
        for (int col = lastOdd; col <= goal.col; col++) cells[lastOdd][col] = PELLET;
        for (int row = lastOdd; row <= goal.row; row++) cells[row][goal.col] = PELLET;
        cells[start.row][start.col] = EMPTY;
        cells[goal.row][goal.col] = EMPTY;

        int pelletCount = 0;
        for (char[] mapRow : cells) for (char cell : mapRow) if (cell == PELLET) pelletCount++;
        return new GameMap(size, cells, start, goal, pelletCount, placeItems(cells, size, start, goal, seed));
    }

    static int itemCountFor(int size) {
        if (size <= 5) return 2;
        if (size <= 10) return 3;
        if (size <= 20) return 5;
        if (size <= 30) return 6;
        return 8;
    }

    /** Spreads fruits over the maze with an independent RNG so walls never depend on items. */
    private static List<Position> placeItems(char[][] cells, int size, Position start, Position goal, long seed) {
        List<Position> candidates = new ArrayList<Position>();
        for (int row = 1; row < size - 1; row++) {
            for (int col = 1; col < size - 1; col++) {
                Position here = new Position(row, col);
                if (cells[row][col] != WALL && !here.equals(start) && !here.equals(goal)) candidates.add(here);
            }
        }
        Collections.shuffle(candidates, new Random(seed * 0x9E3779B97F4A7C15L + size));
        int wanted = Math.min(itemCountFor(size), candidates.size());
        List<Position> items = new ArrayList<Position>();
        for (int spacing = Math.max(2, size / 4); items.size() < wanted && spacing >= 0; spacing--) {
            for (Position candidate : candidates) {
                if (items.size() >= wanted) break;
                if (items.contains(candidate)) continue;
                boolean spread = manhattan(candidate, start) >= spacing && manhattan(candidate, goal) >= spacing;
                for (Position item : items) spread &= manhattan(candidate, item) >= spacing;
                if (spread) items.add(candidate);
            }
        }
        return items;
    }

    // ---------------------------------------------------------------------
    // Explanations and input helpers
    // ---------------------------------------------------------------------

    private void showComplexityGuide() {
        System.out.println("\nALGORITHM SELECTION AND COMPLEXITY (V = cells, E <= 4V, K = fruits)");
        for (String algorithm : PATH_ALGORITHMS) printInfo(algorithm);
        for (String algorithm : TOUR_ALGORITHMS) printInfo(algorithm);
        System.out.println("\nNotes");
        System.out.println("- Manhattan distance is admissible AND consistent for unit-cost moves, so A* stays optimal.");
        System.out.println("- Greedy uses only h(n): fewer expansions, no optimality guarantee.");
        System.out.println("- Bi-BFS explores two balls of radius ~L/2 instead of one of radius L.");
        System.out.println("- Exact fruit planners first run one BFS per key point to build a distance matrix.");
        System.out.println("- Fewer visited cells do not always mean lower time: queue overhead matters.");
        System.out.println("Measurement: nanoTime for time; ThreadMXBean for allocated heap bytes.");
    }

    private void printInfo(String algorithm) {
        AlgorithmInfo info = info(algorithm);
        System.out.printf("%n%s (%s) [%s]%n", info.title, info.name, info.paradigm);
        System.out.println("- How it works: " + info.summary);
        System.out.println("- Why selected: " + info.whySelected);
        System.out.println("- Data structure: " + info.structure);
        System.out.println("- Time: " + info.time + " | Space: " + info.space + " | Optimal: " + (info.optimal ? "yes" : "no"));
    }

    private int readInt(String prompt, int minimum, int maximum) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                int value = Integer.parseInt(input);
                if (value >= minimum && value <= maximum) return value;
            } catch (NumberFormatException ignored) {
                // The common error message below is sufficient.
            }
            System.out.printf("Enter a whole number from %d to %d.%n", minimum, maximum);
        }
    }

    private long readLongOrDefault(String prompt, long defaultValue) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            if (input.isEmpty()) return defaultValue;
            try {
                return Long.parseLong(input);
            } catch (NumberFormatException ignored) {
                System.out.println("Enter a whole number or press Enter for the default.");
            }
        }
    }

    // ---------------------------------------------------------------------
    // Data classes
    // ---------------------------------------------------------------------

    static final class AlgorithmInfo {
        final String name;
        final String title;
        final String paradigm;
        final String structure;
        final String time;
        final String space;
        final boolean optimal;
        final String summary;
        final String whySelected;

        AlgorithmInfo(String name, String title, String paradigm, String structure, String time, String space,
                boolean optimal, String summary, String whySelected) {
            this.name = name;
            this.title = title;
            this.paradigm = paradigm;
            this.structure = structure;
            this.time = time;
            this.space = space;
            this.optimal = optimal;
            this.summary = summary;
            this.whySelected = whySelected;
        }
    }

    static final class GameMap {
        final int size;
        final char[][] cells;
        final Position start;
        final Position goal;
        final int pelletCount;
        /** Collectible fruits. Kept apart from {@link #cells} so pellet rules never change. */
        final List<Position> items;

        GameMap(int size, char[][] cells, Position start, Position goal, int pelletCount) {
            this(size, cells, start, goal, pelletCount, Collections.<Position>emptyList());
        }

        GameMap(int size, char[][] cells, Position start, Position goal, int pelletCount, List<Position> items) {
            this.size = size;
            this.cells = cells;
            this.start = start;
            this.goal = goal;
            this.pelletCount = pelletCount;
            this.items = Collections.unmodifiableList(new ArrayList<Position>(items));
        }

        boolean isWalkable(int row, int col) {
            return row >= 0 && row < size && col >= 0 && col < size && cells[row][col] != WALL;
        }
    }

    static final class GameSession {
        final GameMap map;
        final java.util.Set<Position> eaten = new java.util.HashSet<Position>();
        Position player;
        int score;
        int fruits;
        int moves;

        GameSession(GameMap map) {
            this.map = map;
            this.player = map.start;
        }

        boolean move(char command) {
            if (hasWon()) return false;
            int row = player.row;
            int col = player.col;
            switch (Character.toUpperCase(command)) {
                case 'W': row--; break;
                case 'S': row++; break;
                case 'A': col--; break;
                case 'D': col++; break;
                default: return false;
            }
            if (!map.isWalkable(row, col)) return false;
            player = new Position(row, col);
            moves++;
            if (map.cells[row][col] == PELLET) {
                score++;
                map.cells[row][col] = EMPTY;
            }
            if (map.items.contains(player) && eaten.add(player)) fruits++;
            return true;
        }

        boolean hasWon() {
            return player.equals(map.goal);
        }
    }

    static final class Position {
        final int row;
        final int col;

        Position(int row, int col) {
            this.row = row;
            this.col = col;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Position)) return false;
            Position position = (Position) other;
            return row == position.row && col == position.col;
        }

        @Override
        public int hashCode() {
            return 31 * row + col;
        }

        @Override
        public String toString() {
            return "(" + row + "," + col + ")";
        }
    }

    private static final class Node {
        final Position position;
        final int gScore;
        final int hScore;
        final int fScore;
        final long order;

        Node(Position position, int gScore, int hScore, long order) {
            this.position = position;
            this.gScore = gScore;
            this.hScore = hScore;
            this.fScore = gScore + hScore;
            this.order = order;
        }
    }

    static final class SearchResult {
        final String algorithm;
        final boolean found;
        final List<Position> path;
        final boolean[][] visitedGrid;
        final List<Position> expansionOrder;
        final int visitedCells;
        final int peakFrontier;
        long allocatedBytes = -1L;
        long elapsedNanos;
        /** Tour planners only: fruit visiting order and search states explored. */
        List<Position> itemOrder = Collections.emptyList();
        long searchStates;

        SearchResult(String algorithm, boolean found, List<Position> path,
                boolean[][] visitedGrid, List<Position> expansionOrder,
                int visitedCells, int peakFrontier) {
            this.algorithm = algorithm;
            this.found = found;
            this.path = path;
            this.visitedGrid = visitedGrid;
            this.expansionOrder = expansionOrder;
            this.visitedCells = visitedCells;
            this.peakFrontier = peakFrontier;
        }

        int pathLength() {
            return found ? path.size() - 1 : -1;
        }
    }

    /** Stores each actual measured run without retaining its search arrays. */
    private static final class BenchmarkTrial {
        final String mode;
        final int size;
        final long seed;
        final int run;
        final String algorithm;
        final long elapsedNanos;
        final long allocatedBytes;
        final int visitedCells;
        final int peakFrontier;
        final long searchStates;
        final int pathLength;

        BenchmarkTrial(String mode, int size, long seed, int run, SearchResult result) {
            this.mode = mode;
            this.size = size;
            this.seed = seed;
            this.run = run;
            this.algorithm = result.algorithm;
            this.elapsedNanos = result.elapsedNanos;
            this.allocatedBytes = result.allocatedBytes;
            this.visitedCells = result.visitedCells;
            this.peakFrontier = result.peakFrontier;
            this.searchStates = result.searchStates;
            this.pathLength = result.pathLength();
        }
    }

    /**
     * The HotSpot/OpenJDK counter approximates actual thread heap allocation.
     * A difference excludes earlier allocations, including map generation.
     * Unsupported JVMs report N/A rather than a fabricated memory estimate.
     */
    private static final class AllocationMeter {
        private final com.sun.management.ThreadMXBean bean;

        AllocationMeter() {
            com.sun.management.ThreadMXBean supportedBean = null;
            java.lang.management.ThreadMXBean platformBean = ManagementFactory.getThreadMXBean();
            if (platformBean instanceof com.sun.management.ThreadMXBean) {
                com.sun.management.ThreadMXBean candidate = (com.sun.management.ThreadMXBean) platformBean;
                try {
                    if (candidate.isThreadAllocatedMemorySupported()) {
                        if (!candidate.isThreadAllocatedMemoryEnabled()) candidate.setThreadAllocatedMemoryEnabled(true);
                        if (candidate.getCurrentThreadAllocatedBytes() >= 0) supportedBean = candidate;
                    }
                } catch (UnsupportedOperationException | SecurityException exception) {
                    // Gameplay and timing still work without allocation measurement.
                }
            }
            bean = supportedBean;
        }

        boolean isSupported() {
            return bean != null;
        }

        long readBytes() {
            return bean == null ? -1L : bean.getCurrentThreadAllocatedBytes();
        }
    }

    /** Chartable metrics, shared by CSV/SVG exports and the in-game charts. */
    enum Metric {
        TIME("Average Execution Time", "Average time (ms)", "time_ms"),
        MEMORY("Memory Allocated", "Average allocated memory (KiB)", "allocated_kib"),
        VISITED("Visited Cells", "Average cells expanded", "visited_cells"),
        PATH("Path Length", "Route length (moves)", "path_moves"),
        EXTRA("Search States", "Search states explored", "search_states");

        final String title;
        final String axis;
        final String csvSuffix;

        Metric(String title, String axis, String csvSuffix) {
            this.title = title;
            this.axis = axis;
            this.csvSuffix = csvSuffix;
        }

        double of(BenchmarkRow row) {
            switch (this) {
                case TIME: return row.averageTimeMs;
                case MEMORY: return row.averageMemoryKb;
                case VISITED: return row.averageVisited;
                case PATH: return row.pathLength;
                default: return row.extraValue();
            }
        }

        String tick(double value) {
            if (this == TIME) return String.format(Locale.US, "%.3f", value);
            if (this == MEMORY) return String.format(Locale.US, "%.1f", value);
            return String.format(Locale.US, "%.0f", value);
        }
    }

    static final class BenchmarkReport {
        /** Point-to-point rows: one per size and path algorithm. */
        final List<BenchmarkRow> rows;
        /** Collect-every-fruit rows: one per size and tour planner. */
        final List<BenchmarkRow> tourRows;
        private final List<BenchmarkTrial> trials;

        BenchmarkReport(List<BenchmarkRow> rows, List<BenchmarkRow> tourRows, List<BenchmarkTrial> trials) {
            this.rows = Collections.unmodifiableList(rows);
            this.tourRows = Collections.unmodifiableList(tourRows);
            this.trials = trials;
        }

        int trialCount() { return trials.size(); }
    }

    static final class BenchmarkRow {
        final String mode;
        final int size;
        final String algorithm;
        final double averageTimeMs;
        final double averageMemoryKb;
        final double averageVisited;
        final double averagePeakFrontier;
        final double averageStates;
        final int pathLength;

        BenchmarkRow(String mode, int size, String algorithm, double averageTimeMs,
                double averageMemoryKb, double averageVisited,
                double averagePeakFrontier, double averageStates, int pathLength) {
            this.mode = mode;
            this.size = size;
            this.algorithm = algorithm;
            this.averageTimeMs = averageTimeMs;
            this.averageMemoryKb = averageMemoryKb;
            this.averageVisited = averageVisited;
            this.averagePeakFrontier = averagePeakFrontier;
            this.averageStates = averageStates;
            this.pathLength = pathLength;
        }

        /** Peak frontier for point-to-point rows; search states for tour rows. */
        double extraValue() {
            return MODE_TOUR.equals(mode) ? averageStates : averagePeakFrontier;
        }
    }
}
