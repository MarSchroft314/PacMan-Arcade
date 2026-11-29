/** Game rules independent of Swing, so movement and collisions can be tested. */
final class ArcadeModel {
    enum State { READY, RUNNING, PAUSED, LIFE_LOST, WON, GAME_OVER }
    enum Direction {
        NONE(0, 0), UP(-1, 0), LEFT(0, -1), DOWN(1, 0), RIGHT(0, 1);
        final int dr;
        final int dc;
        Direction(int dr, int dc) { this.dr = dr; this.dc = dc; }
        Direction opposite() {
            switch (this) {
                case UP: return DOWN;
                case DOWN: return UP;
                case LEFT: return RIGHT;
                case RIGHT: return LEFT;
                default: return NONE;
            }
        }
    }

    static final double PLAYER_SPEED = 6.0;
    static final double POWER_SECONDS = 8.0;
    static final double FRUIT_SECONDS = 9.5;
    /** The bonus fruit appears just below the ghost house, like the arcade original. */
    static final PacManGame.Position FRUIT_SPOT = new PacManGame.Position(13, 10);
    static final String[] FRUIT_NAMES = {"Cherry", "Strawberry", "Orange", "Apple", "Melon", "Galaxian", "Bell", "Key"};
    static final int[] FRUIT_POINTS = {100, 300, 500, 700, 1000, 2000, 3000, 5000};

    /** Things that happened this frame, drained by the UI for sound and particles. */
    enum Sound { CHOMP, POWER, GHOST, FRUIT, FRUIT_SPAWN, DEATH, CLEAR }
    static final class Event {
        final Sound sound;
        final double row;
        final double col;
        Event(Sound sound, double row, double col) { this.sound = sound; this.row = row; this.col = col; }
    }

    final java.util.ArrayDeque<Event> events = new java.util.ArrayDeque<>();
    final int level;
    final ArcadeMaps.Maze maze;
    final PacManGame engine = new PacManGame();
    final PacManGame.GameMap map;
    final boolean[][] pellets;
    final boolean[][] powerPellets;
    final Actor player;
    final Ghost[] ghosts;
    final PacManGame.Position exit = new PacManGame.Position(1, 10);
    State state = State.READY;
    Direction wanted = Direction.NONE;
    int score;
    int lives = 3;
    int remaining;
    int totalPellets;
    int ghostsEaten;
    double powerLeft;
    double immunityLeft;
    double elapsed;
    double stateTime;
    double accumulator;
    String rewardText = "";
    PacManGame.Position rewardAt;
    double rewardLeft;
    double fruitLeft;
    int fruitsEaten;
    /** Points from bonus fruit only, so pellet/ghost/exit scoring stays independently checkable. */
    int bonusScore;
    /** When on, A* steers Pac-Man toward the nearest pellet while routing around ghosts. */
    boolean autopilot;
    java.util.List<PacManGame.Position> autoRoute = java.util.Collections.emptyList();
    String notice = "Collect every pellet. Then find the exit.";

    ArcadeModel() { this(1, 0, 0, 3, 0); }

    ArcadeModel(int level) { this(level, 0, 0, 3, 0); }

    private ArcadeModel(int level, int score, int bonusScore, int lives, int fruitsEaten) {
        this.level = level;
        this.maze = ArcadeMaps.forLevel(level);
        this.score = score;
        this.bonusScore = bonusScore;
        this.lives = lives;
        this.fruitsEaten = fruitsEaten;
        int size = ArcadeMaps.SIZE;
        char[][] cells = new char[size][size];
        pellets = new boolean[size][size];
        powerPellets = new boolean[size][size];
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                char cell = maze.cellAt(r, c);
                cells[r][c] = cell == '#' ? '#' : ' ';
                pellets[r][c] = cell == '.' || cell == 'o';
                powerPellets[r][c] = cell == 'o';
            }
        }
        // The top gate is a visible exit; the center is the ghosts' starting area.
        cells[exit.row][exit.col] = ' ';
        PacManGame.Position start = new PacManGame.Position(15, 10);
        cells[start.row][start.col] = ' ';
        player = new Actor(start);
        ghosts = new Ghost[] {
            new Ghost("Blinky", "BFS", 0, new PacManGame.Position(9, 10), new PacManGame.Position(1, 19)),
            new Ghost("Pinky", "A*", 1, new PacManGame.Position(9, 9), new PacManGame.Position(1, 1)),
            new Ghost("Inky", "Bi-BFS", 2, new PacManGame.Position(9, 11), new PacManGame.Position(19, 19)),
            new Ghost("Clyde", "Greedy", 3, new PacManGame.Position(11, 10), new PacManGame.Position(19, 1))
        };
        pellets[start.row][start.col] = false;
        for (int r = 7; r <= 12; r++) {
            for (int c = 9; c <= 11; c++) pellets[r][c] = false;
        }
        for (boolean[] row : pellets) for (boolean pellet : row) if (pellet) totalPellets++;
        remaining = totalPellets;
        map = new PacManGame.GameMap(size, cells, start, exit, totalPellets);
        resetActors();
        notice = "Collect every pellet. Reach the exit to advance.";
    }

    ArcadeModel nextLevel() {
        if (state != State.WON) return this;
        // A fresh board resets only level-local state; the run's score and lives survive.
        return new ArcadeModel(Math.addExact(level, 1), score, bonusScore, lives, fruitsEaten);
    }

    int totalScore() { return score + bonusScore; }

    String fruitName() { return FRUIT_NAMES[Math.min(level - 1, FRUIT_NAMES.length - 1)]; }

    int fruitPoints() { return FRUIT_POINTS[Math.min(level - 1, FRUIT_POINTS.length - 1)]; }

    private void emit(Sound sound, double row, double col) {
        if (events.size() >= 64) events.removeFirst();
        events.addLast(new Event(sound, row, col));
    }

    void toggleAutopilot() {
        autopilot = !autopilot;
        if (!autopilot) autoRoute = java.util.Collections.emptyList();
        notice = autopilot ? "A* Autopilot ON: routing around ghosts." : "Autopilot OFF: manual control.";
    }

    void beginOrResume() {
        if (state == State.READY || state == State.PAUSED) {
            state = State.RUNNING;
            accumulator = 0;
        }
    }

    void pause() {
        if (state == State.RUNNING) state = State.PAUSED;
    }

    void steer(Direction direction) {
        if (state == State.READY) beginOrResume();
        if (state != State.RUNNING) return;
        if (autopilot) {
            autopilot = false;
            autoRoute = java.util.Collections.emptyList();
        }
        wanted = direction;
        // Reversing is responsive even between tile centers.
        if (player.moving() && direction == player.direction.opposite()) {
            int oldRow = player.row;
            int oldCol = player.col;
            player.row = player.targetRow;
            player.col = player.targetCol;
            player.targetRow = oldRow;
            player.targetCol = oldCol;
            player.progress = 1.0 - player.progress;
            player.direction = direction;
        }
    }

    void update(double seconds) {
        if (state != State.RUNNING && state != State.LIFE_LOST) return;
        // Prevent a delayed UI frame from teleporting actors through each other.
        accumulator += Math.max(0, Math.min(seconds, 0.15));
        while (accumulator >= 0.01) {
            accumulator -= 0.01;
            step(0.01);
            if (state != State.RUNNING && state != State.LIFE_LOST) {
                accumulator = 0;
                break;
            }
        }
    }

    private void step(double seconds) {
        if (state == State.LIFE_LOST) {
            stateTime += seconds;
            if (stateTime >= 1.4) {
                resetActors();
                state = State.READY;
                notice = "A life lost. Your pellets and score are safe.";
            }
            return;
        }
        elapsed += seconds;
        rewardLeft = Math.max(0, rewardLeft - seconds);
        powerLeft = Math.max(0, powerLeft - seconds);
        immunityLeft = Math.max(0, immunityLeft - seconds);
        fruitLeft = Math.max(0, fruitLeft - seconds);
        movePlayer(PLAYER_SPEED * seconds);
        for (Ghost ghost : ghosts) {
            if (ghost.releaseLeft > 0) {
                ghost.releaseLeft = Math.max(0, ghost.releaseLeft - seconds);
                continue;
            }
            moveGhost(ghost, (powerLeft > 0 ? 2.9 : 4.25 + ghost.index * 0.10) * seconds);
        }
        resolveCollisions();
        if (state == State.RUNNING && remaining == 0 && player.centered()
                && player.position().equals(exit)) {
            score += 1000;
            state = State.WON;
            emit(Sound.CLEAR, player.row, player.col);
            notice = "Level " + level + " cleared! +1,000 points. Next: " + ArcadeMaps.forLevel(level + 1).name + ".";
        }
    }

    private void movePlayer(double distance) {
        while (distance > 0 && state == State.RUNNING) {
            if (player.centered()) {
                collectPellet();
                collectFruit();
                if (autopilot) wanted = chooseAutopilotDirection();
                Direction next = canMove(player, wanted) ? wanted : player.direction;
                if (!canMove(player, next)) return;
                player.start(next);
            }
            double used = Math.min(distance, 1 - player.progress);
            player.progress += used;
            distance -= used;
            if (player.progress >= 1 - 1e-9) {
                player.arrive();
                collectPellet();
                collectFruit();
                if (remaining == 0 && player.position().equals(exit)) return;
            }
        }
    }

    void collectPellet() {
        int row = player.row;
        int col = player.col;
        if (!pellets[row][col]) return;
        pellets[row][col] = false;
        remaining--;
        if (powerPellets[row][col]) {
            score += 50;
            powerLeft = POWER_SECONDS;
            ghostsEaten = 0;
            reward("POWER UP", player.position());
            emit(Sound.POWER, row, col);
            notice = "Power up! Chase the blue ghosts.";
            for (Ghost ghost : ghosts) ghost.reverse();
        } else {
            score += 10;
            emit(Sound.CHOMP, row, col);
        }
        int collected = totalPellets - remaining;
        if (totalPellets >= 12 && (collected == totalPellets / 3 || collected == (totalPellets * 2) / 3)) {
            fruitLeft = FRUIT_SECONDS;
            emit(Sound.FRUIT_SPAWN, FRUIT_SPOT.row, FRUIT_SPOT.col);
            notice = fruitName() + " appeared below the ghost house!";
        }
        if (remaining == 0) notice = "All pellets collected. The top exit is OPEN!";
    }

    void collectFruit() {
        if (fruitLeft <= 0 || !player.position().equals(FRUIT_SPOT)) return;
        fruitLeft = 0;
        fruitsEaten++;
        int pts = fruitPoints();
        bonusScore += pts;
        reward(fruitName() + " +" + pts, FRUIT_SPOT);
        emit(Sound.FRUIT, FRUIT_SPOT.row, FRUIT_SPOT.col);
        notice = fruitName() + " collected! +" + pts + " bonus points.";
    }

    private void moveGhost(Ghost ghost, double distance) {
        while (distance > 0) {
            if (ghost.centered()) {
                Direction direction = chooseGhostDirection(ghost);
                if (direction == Direction.NONE) return;
                ghost.start(direction);
            }
            double used = Math.min(distance, 1 - ghost.progress);
            ghost.progress += used;
            distance -= used;
            if (ghost.progress >= 1 - 1e-9) ghost.arrive();
        }
    }

    private Direction chooseGhostDirection(Ghost ghost) {
        if (powerLeft > 0) {
            ghost.lastSearch = null;
            Direction best = Direction.NONE;
            double farthest = -1;
            for (Direction direction : Direction.values()) {
                if (!canMove(ghost, direction) || direction == ghost.direction.opposite()) continue;
                double distance = Math.abs(ghost.row + direction.dr - player.y())
                        + Math.abs(ghost.col + direction.dc - player.x());
                if (distance > farthest) { farthest = distance; best = direction; }
            }
            return best != Direction.NONE ? best : ghost.direction.opposite();
        }
        PacManGame.Position target = ghostTarget(ghost);
        PacManGame.SearchResult route = engine.search(ghost.algorithm, map, ghost.position(), target);
        ghost.lastSearch = route;
        if (route.path.size() < 2) {
            for (Direction direction : Direction.values()) {
                if (canMove(ghost, direction) && direction != ghost.direction.opposite()) return direction;
            }
            return canMove(ghost, ghost.direction.opposite()) ? ghost.direction.opposite() : Direction.NONE;
        }
        PacManGame.Position next = route.path.get(1);
        for (Direction direction : Direction.values()) {
            if (direction.dr == next.row - ghost.row && direction.dc == next.col - ghost.col) return direction;
        }
        return Direction.NONE;
    }

    PacManGame.Position ghostTarget(Ghost ghost) {
        if (scatterMode()) return ghost.corner;
        if (ghost.index == 3 && Math.abs(ghost.row - player.row) + Math.abs(ghost.col - player.col) < 6) {
            return ghost.corner;
        }
        int ahead = ghost.index == 1 ? 4 : ghost.index == 2 ? 2 : 0;
        return nearestWalkable(player.row + player.direction.dr * ahead, player.col + player.direction.dc * ahead);
    }

    boolean scatterMode() { return elapsed % 27 < 7; }

    private PacManGame.Position nearestWalkable(int row, int col) {
        PacManGame.Position best = player.position();
        int nearest = Integer.MAX_VALUE;
        for (int r = 1; r < map.size - 1; r++) {
            for (int c = 1; c < map.size - 1; c++) {
                int distance = Math.abs(r - row) + Math.abs(c - col);
                if (map.isWalkable(r, c) && distance < nearest) {
                    nearest = distance;
                    best = new PacManGame.Position(r, c);
                }
            }
        }
        return best;
    }

    boolean canMove(Actor actor, Direction direction) {
        return direction != Direction.NONE && map.isWalkable(actor.row + direction.dr, actor.col + direction.dc);
    }

    void resolveCollisions() {
        if (state != State.RUNNING) return;
        for (Ghost ghost : ghosts) {
            if (ghost.releaseLeft > 0) continue;
            if (Math.hypot(player.x() - ghost.x(), player.y() - ghost.y()) >= 0.62) continue;
            if (powerLeft > 0) {
                int bonus = 200 << Math.min(ghostsEaten++, 3);
                score += bonus;
                reward("+" + bonus, ghost.position());
                emit(Sound.GHOST, ghost.y(), ghost.x());
                ghost.reset();
                ghost.releaseLeft = 3;
                notice = "Ghost caught! Keep collecting.";
            } else if (immunityLeft <= 0) {
                lives--;
                powerLeft = 0;
                stateTime = 0;
                emit(Sound.DEATH, player.y(), player.x());
                state = lives == 0 ? State.GAME_OVER : State.LIFE_LOST;
                notice = lives == 0 ? "Game over. Start a new game to try again." : "Caught! Get ready for another life.";
                break;
            }
        }
    }

    private void resetActors() {
        player.reset();
        wanted = Direction.NONE;
        autoRoute = java.util.Collections.emptyList();
        for (Ghost ghost : ghosts) {
            ghost.reset();
            ghost.lastSearch = null;
            ghost.releaseLeft = 1.2 + ghost.index * 1.5;
        }
        immunityLeft = 2;
        rewardLeft = 0;
    }

    private Direction chooseAutopilotDirection() {
        PacManGame.Position start = player.position();
        int size = map.size;
        int[][] danger = new int[size][size];
        if (powerLeft <= 1.2) {
            for (Ghost ghost : ghosts) {
                if (ghost.releaseLeft > 0.6) continue;
                for (int r = 1; r < size - 1; r++) {
                    for (int c = 1; c < size - 1; c++) {
                        int d = Math.abs(r - ghost.row) + Math.abs(c - ghost.col);
                        if (d == 0) danger[r][c] += 400;
                        else if (d == 1) danger[r][c] += 180;
                        else if (d == 2) danger[r][c] += 55;
                        else if (d == 3) danger[r][c] += 14;
                    }
                }
            }
        }
        PacManGame.Position target = exit;
        if (powerLeft > 2.2) {
            int best = Integer.MAX_VALUE;
            for (Ghost ghost : ghosts) {
                if (ghost.releaseLeft > 0) continue;
                int d = PacManGame.manhattan(start, ghost.position());
                if (d < best && d <= 8) { best = d; target = ghost.position(); }
            }
        }
        if (target.equals(exit) && fruitLeft > 2.0 && PacManGame.manhattan(start, FRUIT_SPOT) <= 8 && danger[FRUIT_SPOT.row][FRUIT_SPOT.col] < 60) {
            target = FRUIT_SPOT;
        } else if (target.equals(exit) && remaining > 0) {
            int bestScore = Integer.MAX_VALUE;
            for (int r = 1; r < size - 1; r++) {
                for (int c = 1; c < size - 1; c++) {
                    if (!pellets[r][c]) continue;
                    int score = Math.abs(r - start.row) + Math.abs(c - start.col) + danger[r][c];
                    if (powerPellets[r][c] && danger[start.row][start.col] > 10) score -= 8;
                    if (score < bestScore) { bestScore = score; target = new PacManGame.Position(r, c); }
                }
            }
        }
        java.util.List<PacManGame.Position> route = safeAStar(start, target, danger);
        autoRoute = route;
        if (route.size() >= 2) {
            PacManGame.Position next = route.get(1);
            for (Direction d : Direction.values()) {
                if (d.dr == next.row - start.row && d.dc == next.col - start.col) return d;
            }
        }
        Direction fallback = Direction.NONE;
        int lowestDanger = Integer.MAX_VALUE;
        for (Direction d : Direction.values()) {
            if (!canMove(player, d)) continue;
            int penalty = danger[start.row + d.dr][start.col + d.dc];
            if (penalty < lowestDanger) { lowestDanger = penalty; fallback = d; }
        }
        return fallback;
    }

    private java.util.List<PacManGame.Position> safeAStar(PacManGame.Position start, PacManGame.Position goal, int[][] danger) {
        int size = map.size;
        int[][] g = new int[size][size];
        for (int[] row : g) java.util.Arrays.fill(row, Integer.MAX_VALUE);
        boolean[][] closed = new boolean[size][size];
        PacManGame.Position[][] parent = new PacManGame.Position[size][size];
        java.util.PriorityQueue<int[]> open = new java.util.PriorityQueue<>(java.util.Comparator.comparingInt(a -> a[0]));
        g[start.row][start.col] = 0;
        open.add(new int[]{PacManGame.manhattan(start, goal), 0, start.row, start.col});
        while (!open.isEmpty()) {
            int[] node = open.poll();
            int r = node[2], c = node[3];
            if (closed[r][c] || node[1] != g[r][c]) continue;
            closed[r][c] = true;
            if (r == goal.row && c == goal.col) {
                java.util.List<PacManGame.Position> path = new java.util.ArrayList<>();
                for (PacManGame.Position p = goal; p != null; p = parent[p.row][p.col]) path.add(p);
                java.util.Collections.reverse(path);
                return path;
            }
            for (Direction d : Direction.values()) {
                if (d == Direction.NONE) continue;
                int nr = r + d.dr, nc = c + d.dc;
                if (!map.isWalkable(nr, nc) || closed[nr][nc]) continue;
                int ng = g[r][c] + 1 + danger[nr][nc];
                if (ng < g[nr][nc]) {
                    g[nr][nc] = ng;
                    parent[nr][nc] = new PacManGame.Position(r, c);
                    open.add(new int[]{ng + Math.abs(nr - goal.row) + Math.abs(nc - goal.col), ng, nr, nc});
                }
            }
        }
        return java.util.Collections.emptyList();
    }

    private void reward(String text, PacManGame.Position at) {
        rewardText = text;
        rewardAt = at;
        rewardLeft = 1.0;
    }

    PacManGame.SearchResult hint() {
        return hint("A*");
    }

    PacManGame.SearchResult hint(String algorithm) {
        PacManGame.Position target = exit;
        if (remaining > 0) {
            // One breadth-first traversal selects the nearest remaining pellet.
            java.util.ArrayDeque<PacManGame.Position> queue = new java.util.ArrayDeque<>();
            boolean[][] seen = new boolean[map.size][map.size];
            queue.add(player.position());
            seen[player.row][player.col] = true;
            while (!queue.isEmpty()) {
                PacManGame.Position current = queue.remove();
                if (pellets[current.row][current.col]) { target = current; break; }
                for (Direction direction : Direction.values()) {
                    int row = current.row + direction.dr;
                    int col = current.col + direction.dc;
                    if (map.isWalkable(row, col) && !seen[row][col]) {
                        seen[row][col] = true;
                        queue.add(new PacManGame.Position(row, col));
                    }
                }
            }
        }
        return engine.search(algorithm, map, player.position(), target);
    }

    java.util.List<PacManGame.Position> tourTargets() {
        java.util.List<PacManGame.Position> targets = new java.util.ArrayList<>();
        PacManGame.Position start = player.position();
        for (int r = 0; r < map.size; r++) {
            for (int c = 0; c < map.size; c++) {
                if (powerPellets[r][c] && pellets[r][c]) {
                    PacManGame.Position pos = new PacManGame.Position(r, c);
                    if (!pos.equals(start) && !pos.equals(exit) && map.isWalkable(r, c)) {
                        targets.add(pos);
                    }
                }
            }
        }
        if (targets.isEmpty()) {
            int[][] corners = {{1, 1}, {1, map.size - 2}, {map.size - 2, 1}, {map.size - 2, map.size - 2}};
            for (int[] corner : corners) {
                PacManGame.Position pos = new PacManGame.Position(corner[0], corner[1]);
                if (!pos.equals(start) && !pos.equals(exit) && map.isWalkable(pos.row, pos.col)) {
                    targets.add(pos);
                }
            }
        }
        if (!FRUIT_SPOT.equals(start) && !FRUIT_SPOT.equals(exit)
                && map.isWalkable(FRUIT_SPOT.row, FRUIT_SPOT.col) && !targets.contains(FRUIT_SPOT)) {
            targets.add(FRUIT_SPOT);
        }
        return java.util.Collections.unmodifiableList(targets);
    }

    static class Actor {
        final PacManGame.Position spawn;
        int row;
        int col;
        int targetRow;
        int targetCol;
        double progress;
        Direction direction = Direction.NONE;
        Actor(PacManGame.Position spawn) { this.spawn = spawn; reset(); }
        void reset() { teleport(spawn); direction = Direction.NONE; }
        void teleport(PacManGame.Position position) {
            row = targetRow = position.row;
            col = targetCol = position.col;
            progress = 0;
        }
        boolean centered() { return row == targetRow && col == targetCol; }
        boolean moving() { return !centered(); }
        double x() { return col + (targetCol - col) * progress; }
        double y() { return row + (targetRow - row) * progress; }
        PacManGame.Position position() { return new PacManGame.Position(row, col); }
        void start(Direction direction) {
            this.direction = direction;
            targetRow = row + direction.dr;
            targetCol = col + direction.dc;
            progress = 0;
        }
        void arrive() { row = targetRow; col = targetCol; progress = 0; }
    }

    static final class Ghost extends Actor {
        final String name;
        final String algorithm;
        final int index;
        final PacManGame.Position corner;
        double releaseLeft;
        PacManGame.SearchResult lastSearch;
        Ghost(String name, String algorithm, int index, PacManGame.Position spawn, PacManGame.Position corner) {
            super(spawn);
            this.name = name;
            this.algorithm = algorithm;
            this.index = index;
            this.corner = corner;
        }
        void reverse() {
            if (!moving()) { direction = direction.opposite(); return; }
            int oldRow = row;
            int oldCol = col;
            row = targetRow;
            col = targetCol;
            targetRow = oldRow;
            targetCol = oldCol;
            progress = 1 - progress;
            direction = direction.opposite();
        }
    }
}
