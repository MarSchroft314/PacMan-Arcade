import java.util.Arrays;

/** Authored arcade mazes. The catalogue cycles; benchmark maps stay independent. */
final class ArcadeMaps {
    static final int SIZE = 21;
    private static final Maze[] MAZES = {
        new Maze("Circuit", "Classic loops and tight corners.", 0x315EFF, new String[] {
            "#####################",
            "#o........#........o#",
            "#.###.###.#.###.###.#",
            "#.#...#.......#...#.#",
            "#.#.#.#.#####.#.#.#.#",
            "#...#...........#...#",
            "###.###.##.##.###.###",
            "#...#...#...#...#...#",
            "#.###.#.#...#.#.###.#",
            "#.....#.......#.....#",
            "#.###.#.##.##.#.###.#",
            "#...#...#...#...#...#",
            "###.#.#.#...#.#.#.###",
            "#.....#.......#.....#",
            "#.###.###.#.###.###.#",
            "#...#.....#.....#...#",
            "###.#.#.#####.#.#.###",
            "#.....#...#...#.....#",
            "#.#######.#.#######.#",
            "#o.................o#",
            "#####################"
        }),
        new Maze("Crossroads", "Long lanes. More ways to escape.", 0x14B8A6, crossroads()),
        new Maze("Switchback", "Zigzag routes and sharp reversals.", 0xA855F7, switchback())
    };

    private ArcadeMaps() { }

    static int count() { return MAZES.length; }

    static Maze forLevel(int level) {
        if (level < 1) throw new IllegalArgumentException("Level must be positive");
        return MAZES[(level - 1) % MAZES.length];
    }

    static int indexForLevel(int level) {
        forLevel(level); // Apply the same validation as catalogue lookup.
        return (level - 1) % MAZES.length;
    }

    private static String[] crossroads() {
        char[][] cells = base();
        for (int row : new int[] {5, 9, 13, 15, 17}) horizontal(cells, row, 1, 19);
        for (int col : new int[] {5, 9, 11, 15}) vertical(cells, col, 1, 19);
        for (int row : new int[] {3, 11}) {
            horizontal(cells, row, 1, 7);
            horizontal(cells, row, 13, 19);
        }
        horizontal(cells, 7, 1, 5);
        horizontal(cells, 7, 15, 19);
        for (int col : new int[] {3, 17}) {
            vertical(cells, col, 3, 7);
            vertical(cells, col, 13, 17);
        }
        return finish(cells);
    }

    private static String[] switchback() {
        char[][] cells = base();
        for (int row : new int[] {3, 7, 13, 17}) horizontal(cells, row, 1, 19);
        for (int col : new int[] {7, 13}) vertical(cells, col, 1, 19);
        for (int row : new int[] {5, 9, 11}) {
            horizontal(cells, row, 1, row == 5 ? 5 : 7);
            horizontal(cells, row, row == 5 ? 15 : 13, 19);
        }
        horizontal(cells, 15, 7, 13);
        for (int col : new int[] {3, 17}) {
            vertical(cells, col, 5, 9);
            vertical(cells, col, 11, 17);
        }
        for (int col : new int[] {5, 15}) {
            vertical(cells, col, 3, 7);
            vertical(cells, col, 9, 13);
            vertical(cells, col, 15, 19);
        }
        return finish(cells);
    }

    private static char[][] base() {
        char[][] cells = new char[SIZE][SIZE];
        for (char[] row : cells) Arrays.fill(row, '#');
        horizontal(cells, 1, 1, 19);
        horizontal(cells, 19, 1, 19);
        vertical(cells, 1, 1, 19);
        vertical(cells, 19, 1, 19);
        return cells;
    }

    private static void horizontal(char[][] cells, int row, int from, int to) {
        for (int col = from; col <= to; col++) cells[row][col] = '.';
    }

    private static void vertical(char[][] cells, int col, int from, int to) {
        for (int row = from; row <= to; row++) cells[row][col] = '.';
    }

    private static String[] finish(char[][] cells) {
        // Every authored maze shares a clear central ghost house and four power corners.
        for (int row = 7; row <= 13; row++) horizontal(cells, row, 9, 11);
        cells[1][1] = cells[1][19] = cells[19][1] = cells[19][19] = 'o';
        String[] rows = new String[SIZE];
        for (int row = 0; row < SIZE; row++) rows[row] = new String(cells[row]);
        return rows;
    }

    static final class Maze {
        final String name;
        final String description;
        final int accentRgb;
        private final String[] rows;

        private Maze(String name, String description, int accentRgb, String[] rows) {
            if (rows.length != SIZE) throw new IllegalArgumentException("Invalid maze height");
            this.name = name;
            this.description = description;
            this.accentRgb = accentRgb;
            this.rows = rows.clone();
            for (String row : rows) {
                if (row.length() != SIZE) throw new IllegalArgumentException("Invalid maze width");
            }
        }

        char cellAt(int row, int col) { return rows[row].charAt(col); }
    }
}
