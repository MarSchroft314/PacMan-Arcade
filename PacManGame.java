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
 * <p>Implements the two suggested baselines (BFS and A* Search) plus two easy,
 * contrasting algorithms outside BFS and A* (DFS and Greedy Best-First Search):
 * <ul>
 *   <li>BFS — uninformed, optimal (FIFO queue)</li>
 *   <li>A* Search — informed heuristic (f = g + h), optimal (priority queue)</li>
 *   <li>DFS — uninformed, non-optimal (LIFO stack)</li>
 *   <li>Greedy Best-First — pure heuristic (h only), non-optimal (priority queue)</li>
 * </ul>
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
    static final int[] TEST_SIZES = {5, 10, 20, 30, 50};
    /** Point-to-point algorithms: two suggested baselines + two easy contrasting algorithms. */
    static final String[] PATH_ALGORITHMS = {"BFS", "A*", "DFS", "Greedy"};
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
                    "Iterative \u00b7 Uninformed", "FIFO queue (ArrayDeque)",
                    "O(V + E)", "O(V)", true,
                    "Explores the maze one ring/layer at a time. The first time it touches the goal is guaranteed shortest.",
                    "Suggested baseline: guarantees minimum moves on unweighted grids and drives Blinky's direct chase.");
            case "A*": return new AlgorithmInfo("A*", "A* Search",
                    "Informed Heuristic", "Priority queue on f = g + h",
                    "O(V log V)", "O(V)", true,
                    "Combines steps walked so far (g) plus Manhattan distance to goal (h) so it aims toward G and stays shortest.",
                    "Suggested baseline: cuts wasted exploration compared to BFS while still guaranteeing the shortest path.");
            case "DFS": return new AlgorithmInfo("DFS", "Depth-First Search",
                    "Iterative Stack \u00b7 Uninformed", "LIFO stack (ArrayDeque)",
                    "O(V + E)", "O(V)", false,
                    "Follows one corridor all the way to a dead-end before backtracking. Easy to build, but often takes long detours.",
                    "Added easy contrast (uninformed, non-optimal): swaps BFS's queue for a stack to show why FIFO gives shortest paths.");
            case "Greedy": return new AlgorithmInfo("Greedy", "Greedy Best-First Search",
                    "Pure Greedy Heuristic", "Priority queue on h only",
                    "O(V log V)", "O(V)", false,
                    "Always chases whichever cell looks closest to the goal (h only, ignoring g). Very fast, but dead-ends can trap it into detours.",
                    "Added easy contrast (informed, non-optimal): A* without g(n), showing speed vs. optimality trade-off for Clyde.");
            default: throw new IllegalArgumentException("Unknown search algorithm: " + algorithm);
        }
    }

    // ---------------------------------------------------------------------
    // Console mode
    // ---------------------------------------------------------------------

    private void run() {
        printTitle();
        while (true) {
            System.out.println("\nMAIN MENU");
            System.out.println("1. Play Pac-Man (console)");
            System.out.println("2. Visualize searches (BFS, A*, DFS, Greedy)");
            System.out.println("3. Run performance tests");
            System.out.println("4. Show algorithm and complexity guide");
            System.out.println("0. Exit");

            int choice = readInt("Choose an option: ", 0, 4);
            switch (choice) {
                case 1: playGame(); break;
                case 2: visualizeAlgorithms(); break;
                case 3: runPerformanceTests(); break;
                case 4: showComplexityGuide(); break;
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
        System.out.println("     BFS | A* Search | DFS | Greedy Best-First");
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
        System.out.println("Sizes: 5, 10, 20, 30, 50 | Five measured runs per algorithm (100 runs total)");
        System.out.println("Algorithms: " + String.join(", ", PATH_ALGORITHMS));
        System.out.println("Same seeded map for every algorithm; execution order rotates every run.");

        BenchmarkReport report = benchmark(progress -> { });
        System.out.println("\nBENCHMARK AVERAGES (start -> goal)");
        printBenchmarkTable(report.rows);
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
                for (SearchResult result : paths) trials.add(new BenchmarkTrial(size, seed, run, result));
            }
            for (String algorithm : PATH_ALGORITHMS) rows.add(summarizeTrials(algorithm, size, trials));
            progress.accept(++completed * 100 / TEST_SIZES.length);
        }
        return new BenchmarkReport(rows, trials);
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
        return files;
    }

    private void warmUp(GameMap map) {
        for (int run = 0; run < WARMUP_RUNS; run++) {
            for (String algorithm : PATH_ALGORITHMS) measureSearch(algorithm, map, map.start, map.goal);
        }
    }

    private BenchmarkRow summarizeTrials(String algorithm, int size, List<BenchmarkTrial> trials) {
        long totalNanos = 0L;
        long totalVisited = 0L;
        long totalMemory = 0L;
        long totalPeakFrontier = 0L;
        int pathLength = -1;
        int count = 0;
        boolean memoryAvailable = true;
        for (BenchmarkTrial trial : trials) {
            if (trial.size != size || !trial.algorithm.equals(algorithm)) continue;
            count++;
            totalNanos += trial.elapsedNanos;
            totalVisited += trial.visitedCells;
            if (trial.allocatedBytes < 0) memoryAvailable = false;
            else totalMemory += trial.allocatedBytes;
            totalPeakFrontier += trial.peakFrontier;
            pathLength = trial.pathLength;
        }
        if (count != TEST_RUNS) throw new IllegalStateException("Expected five measured trials.");
        return new BenchmarkRow(size, algorithm,
                totalNanos / (double) TEST_RUNS / 1_000_000.0,
                memoryAvailable ? totalMemory / (double) TEST_RUNS / 1024.0 : Double.NaN,
                totalVisited / (double) TEST_RUNS,
                totalPeakFrontier / (double) TEST_RUNS,
                pathLength);
    }

    private void printBenchmarkTable(List<BenchmarkRow> rows) {
        String border = "+------+--------------+---------------+-------------+----------+----------+--------+";
        System.out.println(border);
        System.out.println("| Size | Algorithm    | Avg Time (ms) | Alloc (KiB) | Visited  | Frontier | Path   |");
        System.out.println(border);
        for (BenchmarkRow row : rows) {
            System.out.printf("| %4d | %-12s | %13.6f | %11s | %8.0f | %8.0f | %6d |%n",
                    row.size, row.algorithm, row.averageTimeMs, memoryText(row.averageMemoryKb),
                    row.averageVisited, row.averagePeakFrontier, row.pathLength);
        }
        System.out.println(border);
    }

    private void writeCsvFiles(BenchmarkReport report, List<String> files) throws IOException {
        try (PrintWriter writer = new PrintWriter(Files.newBufferedWriter(
                Paths.get("pacman_performance.csv"), StandardCharsets.UTF_8))) {
            writer.println("size,algorithm,runs,average_time_ms,average_allocated_kib,"
                    + "average_visited_cells,average_peak_frontier,path_length,optimal");
            for (BenchmarkRow row : report.rows) {
                writer.printf(Locale.US, "%d,%s,%d,%.6f,%s,%.2f,%.2f,%d,%s%n",
                        row.size, row.algorithm, TEST_RUNS, row.averageTimeMs,
                        memoryCsv(row.averageMemoryKb), row.averageVisited,
                        row.averagePeakFrontier, row.pathLength, info(row.algorithm).optimal);
            }
        }
        files.add("pacman_performance.csv");
        writeMetricCsv(report.rows, PATH_ALGORITHMS, Metric.TIME, "pacman_time_graph.csv", files);
        writeMetricCsv(report.rows, PATH_ALGORITHMS, Metric.MEMORY, "pacman_memory_graph.csv", files);
        writeMetricCsv(report.rows, PATH_ALGORITHMS, Metric.VISITED, "pacman_visited_graph.csv", files);
        writeMetricCsv(report.rows, PATH_ALGORITHMS, Metric.PATH, "pacman_path_graph.csv", files);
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
            writer.println("size,seed,run,algorithm,elapsed_ns,allocated_bytes,visited_cells,peak_frontier,path_length");
            for (BenchmarkTrial trial : trials) {
                writer.printf(Locale.US, "%d,%d,%d,%s,%d,%s,%d,%d,%d%n",
                        trial.size, trial.seed, trial.run, trial.algorithm, trial.elapsedNanos,
                        trial.allocatedBytes < 0 ? "" : Long.toString(trial.allocatedBytes),
                        trial.visitedCells, trial.peakFrontier, trial.pathLength);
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
        String title = "Pac-Man Search: Input Size vs. " + metric.title;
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
        info(algorithm); // validates the name before any timing starts
        return measure(() -> search(algorithm, map, start, goal));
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
            case "A*": return aStar(map, start, goal);
            case "DFS": return dfs(map, start, goal);
            case "Greedy": return greedyBestFirst(map, start, goal);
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
        System.out.println("\nALGORITHM SELECTION AND COMPLEXITY (V = cells, E <= 4V)");
        for (String algorithm : PATH_ALGORITHMS) printInfo(algorithm);
        System.out.println("\nNotes");
        System.out.println("- BFS and A* are optimal on unit-cost grids; Manhattan distance is admissible and consistent.");
        System.out.println("- DFS uses a LIFO stack instead of BFS's FIFO queue, so it finds a path without guaranteeing shortest length.");
        System.out.println("- Greedy uses h(n) only (A* without g), often expanding fewer cells but risking detours.");
        System.out.println("- Fewer visited cells do not always mean lower time: PriorityQueue overhead matters.");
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
        final int size;
        final long seed;
        final int run;
        final String algorithm;
        final long elapsedNanos;
        final long allocatedBytes;
        final int visitedCells;
        final int peakFrontier;
        final int pathLength;

        BenchmarkTrial(int size, long seed, int run, SearchResult result) {
            this.size = size;
            this.seed = seed;
            this.run = run;
            this.algorithm = result.algorithm;
            this.elapsedNanos = result.elapsedNanos;
            this.allocatedBytes = result.allocatedBytes;
            this.visitedCells = result.visitedCells;
            this.peakFrontier = result.peakFrontier;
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
        PATH("Path Length", "Route length (moves)", "path_moves");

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
                default: return row.pathLength;
            }
        }

        String tick(double value) {
            if (this == TIME) return String.format(Locale.US, "%.3f", value);
            if (this == MEMORY) return String.format(Locale.US, "%.1f", value);
            return String.format(Locale.US, "%.0f", value);
        }
    }

    static final class BenchmarkReport {
        final List<BenchmarkRow> rows;
        private final List<BenchmarkTrial> trials;

        BenchmarkReport(List<BenchmarkRow> rows, List<BenchmarkTrial> trials) {
            this.rows = Collections.unmodifiableList(rows);
            this.trials = trials;
        }

        int trialCount() { return trials.size(); }
    }

    static final class BenchmarkRow {
        final int size;
        final String algorithm;
        final double averageTimeMs;
        final double averageMemoryKb;
        final double averageVisited;
        final double averagePeakFrontier;
        final int pathLength;

        BenchmarkRow(int size, String algorithm, double averageTimeMs,
                double averageMemoryKb, double averageVisited,
                double averagePeakFrontier, int pathLength) {
            this.size = size;
            this.algorithm = algorithm;
            this.averageTimeMs = averageTimeMs;
            this.averageMemoryKb = averageMemoryKb;
            this.averageVisited = averageVisited;
            this.averagePeakFrontier = averagePeakFrontier;
            this.pathLength = pathLength;
        }
    }
}
