import java.util.ArrayDeque;
import java.util.Random;

/** Dependency-free tests for the actual arcade game, not just the search exercise. */
public final class ArcadeModelTest {
    private static int checks;

    public static void main(String[] args) {
        testPlayfield();
        testMapRotation();
        testMovementAndPause();
        testPelletsAndPower();
        testCollisionsAndLives();
        testExit();
        testGhostAlgorithms();
        testSelectableHintsAndBonusFeatures();
        testFullPlayableClear();
        testLongSimulation();
        System.out.println("PASS: " + checks + " arcade checks (all mazes, level rotation, movement, ghosts, power, lives, and full clears).");
    }

    private static void testPlayfield() {
        ArcadeModel model = new ArcadeModel();
        boolean[][] seen = new boolean[21][21];
        ArrayDeque<PacManGame.Position> queue = new ArrayDeque<>();
        queue.add(model.map.start);
        seen[model.map.start.row][model.map.start.col] = true;
        while (!queue.isEmpty()) {
            PacManGame.Position current = queue.remove();
            for (ArcadeModel.Direction direction : ArcadeModel.Direction.values()) {
                int row = current.row + direction.dr;
                int col = current.col + direction.dc;
                if (model.map.isWalkable(row, col) && !seen[row][col]) {
                    seen[row][col] = true;
                    queue.add(new PacManGame.Position(row, col));
                }
            }
        }
        int count = 0;
        int powers = 0;
        for (int row = 0; row < 21; row++) {
            for (int col = 0; col < 21; col++) {
                if (model.map.isWalkable(row, col)) check(seen[row][col], "Every corridor is connected: " + row + "," + col);
                if (model.pellets[row][col]) count++;
                if (model.powerPellets[row][col]) powers++;
            }
        }
        check(count == model.totalPellets && count == model.remaining, "Accurate pellet totals");
        check(powers == 4, "Four corner power pellets");
        check(seen[model.exit.row][model.exit.col], "Exit reachable");
        check(model.state == ArcadeModel.State.READY && model.lives == 3, "Starts ready with three lives");
    }

    private static void testMovementAndPause() {
        ArcadeModel model = new ArcadeModel();
        model.steer(ArcadeModel.Direction.UP);
        model.update(0.10);
        check(model.player.position().equals(model.map.start), "Blocked direction cannot enter wall");
        model.steer(ArcadeModel.Direction.RIGHT);
        model.update(0.10);
        check(model.player.x() > 10 && model.player.x() < 11, "Smooth sub-tile movement");
        double before = model.player.x();
        model.steer(ArcadeModel.Direction.LEFT);
        check(Math.abs(model.player.x() - before) < 1e-9, "Reversing does not teleport");
        model.update(0.04);
        check(model.player.x() < before, "Mid-corridor reversal responds immediately");
        model.pause();
        double pausedX = model.player.x();
        double pausedTime = model.elapsed;
        model.update(0.15);
        check(model.player.x() == pausedX && model.elapsed == pausedTime, "Pause freezes gameplay");
        model.beginOrResume();
        check(model.state == ArcadeModel.State.RUNNING, "Resume preserves game state");

        ArcadeModel buffered = new ArcadeModel();
        buffered.player.teleport(new PacManGame.Position(13, 1));
        buffered.steer(ArcadeModel.Direction.RIGHT);
        buffered.update(0.10);
        buffered.steer(ArcadeModel.Direction.UP); // row 12,col 2 blocked; row 12,col 3 open
        for (int i = 0; i < 35; i++) buffered.update(0.01);
        check(buffered.player.col == 3 && buffered.player.y() < 13, "Buffered turn occurs at next legal junction");
    }

    private static void testMapRotation() {
        java.util.Set<String> geometries = new java.util.HashSet<>();
        for (int level = 1; level <= ArcadeMaps.count(); level++) {
            ArcadeModel model = new ArcadeModel(level);
            StringBuilder geometry = new StringBuilder();
            int pellets = 0;
            int powers = 0;
            for (int row = 0; row < model.map.size; row++) {
                for (int col = 0; col < model.map.size; col++) {
                    boolean walkable = model.map.isWalkable(row, col);
                    geometry.append(walkable ? '.' : '#');
                    if (walkable) {
                        PacManGame.Position target = new PacManGame.Position(row, col);
                        PacManGame.SearchResult bfs = model.engine.bfs(model.map, model.map.start, target);
                        PacManGame.SearchResult star = model.engine.aStar(model.map, model.map.start, target);
                        check(bfs.found && star.found, model.maze.name + ": every corridor is reachable");
                        check(bfs.pathLength() == star.pathLength(), "Both searches agree in " + model.maze.name);
                    }
                    if (model.pellets[row][col]) {
                        pellets++;
                        check(walkable, "Pellets never occupy walls");
                    }
                    if (model.powerPellets[row][col]) {
                        powers++;
                        check(model.pellets[row][col], "Power pellets are collectable");
                    }
                    if (row == 0 || col == 0 || row == model.map.size - 1 || col == model.map.size - 1) {
                        check(!walkable, "Maze perimeter stays enclosed");
                    }
                }
            }
            check(geometries.add(geometry.toString()), "Every map has genuinely different geometry");
            check(pellets == model.remaining && pellets == model.totalPellets && pellets > 0, "Fresh map has accurate pellet counts");
            check(powers == 4, "Every maze has four power pellets");
            for (ArcadeModel.Ghost ghost : model.ghosts) {
                check(model.map.isWalkable(ghost.spawn.row, ghost.spawn.col), "Ghost spawn is valid");
                check(model.map.isWalkable(ghost.corner.row, ghost.corner.col), "Ghost scatter target is valid");
            }
            check(model.nextLevel() == model, "Cannot skip an uncleared level");
            for (ArcadeModel.State state : new ArcadeModel.State[] {ArcadeModel.State.RUNNING, ArcadeModel.State.PAUSED,
                    ArcadeModel.State.LIFE_LOST, ArcadeModel.State.GAME_OVER}) {
                model.state = state;
                check(model.nextLevel() == model, "No map changes during " + state);
            }
        }

        ArcadeModel model = new ArcadeModel();
        model.score = 3450;
        model.lives = 2;
        for (int cleared = 0; cleared < ArcadeMaps.count() * 2; cleared++) {
            for (boolean[] row : model.pellets) java.util.Arrays.fill(row, false);
            model.remaining = 0;
            model.player.teleport(model.exit);
            model.beginOrResume();
            model.update(0.02);
            int score = model.score;
            check(model.state == ArcadeModel.State.WON, "Reaching a cleared exit completes the level");
            model.update(0.15);
            check(model.score == score, "Completion bonus cannot repeat while waiting");
            ArcadeModel previous = model;
            model = previous.nextLevel();
            check(model.level == previous.level + 1, "Level number advances");
            check(model.maze == ArcadeMaps.forLevel(model.level), "Maps rotate in catalogue order");
            check(model.score == score && model.lives == 2, "Score and remaining lives carry across levels");
            check(model.state == ArcadeModel.State.READY && model.remaining == model.totalPellets, "Next maze starts fresh and ready");
            check(model.powerLeft == 0 && model.ghostsEaten == 0 && model.elapsed == 0 && model.rewardLeft == 0, "Level-local timers and rewards reset");
            check(model.wanted == ArcadeModel.Direction.NONE && model.player.position().equals(model.map.start), "Movement buffers and player position reset");
            check(previous.remaining == 0 && previous.state == ArcadeModel.State.WON, "Completed board is not mutated");
        }
        check(model.maze == ArcadeMaps.forLevel(1), "Catalogue wraps back to Circuit after each three levels");
        check(model.score == 3450 + 6000, "Exit bonus is retained exactly once per level");
        ArcadeModel fresh = new ArcadeModel();
        check(fresh.level == 1 && fresh.score == 0 && fresh.lives == 3, "New run fully resets progression");
        boolean invalid = false;
        try { new ArcadeModel(0); } catch (IllegalArgumentException expected) { invalid = true; }
        check(invalid, "Invalid level rejected");
    }

    private static void testPelletsAndPower() {
        ArcadeModel model = new ArcadeModel();
        int total = model.remaining;
        model.player.teleport(new PacManGame.Position(15, 11));
        model.collectPellet();
        check(model.score == 10 && model.remaining == total - 1, "Regular pellet gives ten points");
        model.collectPellet();
        check(model.score == 10 && model.remaining == total - 1, "Cannot score same pellet twice");
        model.player.teleport(new PacManGame.Position(1, 1));
        model.collectPellet();
        check(model.score == 60 && model.powerLeft == 8 && model.remaining == total - 2, "Power pellet gives 50 points and eight seconds");
        check(model.rewardText.equals("POWER UP") && model.rewardLeft == 1 && model.rewardAt.equals(model.player.position()), "Power feedback names the actual collection event");
        model.beginOrResume();
        model.update(0.1);
        check(model.powerLeft < 8 && model.powerLeft > 7.8, "Power expires in gameplay time");
        model.pause();
        double remainingPower = model.powerLeft;
        double remainingReward = model.rewardLeft;
        model.update(0.1);
        check(model.powerLeft == remainingPower, "Pause preserves power time");
        check(model.rewardLeft == remainingReward, "Pause preserves reward feedback time");
        check(model.hint().found, "A* hint reaches a remaining pellet");
    }

    private static void testCollisionsAndLives() {
        ArcadeModel model = new ArcadeModel();
        model.beginOrResume();
        model.immunityLeft = 0;
        ArcadeModel.Ghost ghost = model.ghosts[0];
        ghost.releaseLeft = 0;
        ghost.teleport(model.player.position());
        model.resolveCollisions();
        check(model.lives == 2 && model.state == ArcadeModel.State.LIFE_LOST, "Collision costs exactly one life");
        int score = model.score;
        int pellets = model.remaining;
        for (int i = 0; i < 150; i++) model.update(0.01);
        check(model.state == ArcadeModel.State.READY && model.player.position().equals(model.map.start), "Respawn waits, then resets actor positions");
        check(model.score == score && model.remaining == pellets, "Respawn preserves score and pellets");
        for (int death = 0; death < 2; death++) {
            model.beginOrResume();
            model.immunityLeft = 0;
            ghost.releaseLeft = 0;
            ghost.teleport(model.player.position());
            model.resolveCollisions();
            if (death == 0) for (int i = 0; i < 150; i++) model.update(0.01);
        }
        check(model.lives == 0 && model.state == ArcadeModel.State.GAME_OVER, "Third death ends game");
        model.resolveCollisions();
        check(model.lives == 0, "Terminal state cannot lose extra lives");

        ArcadeModel powered = new ArcadeModel();
        powered.beginOrResume();
        powered.powerLeft = 8;
        int[] bonuses = {200, 400, 800, 1600};
        int expected = 0;
        for (int i = 0; i < 4; i++) {
            ArcadeModel.Ghost victim = powered.ghosts[i];
            victim.releaseLeft = 0;
            victim.teleport(powered.player.position());
            powered.resolveCollisions();
            expected += bonuses[i];
            check(powered.score == expected, "Escalating ghost-eating bonus");
            check(powered.rewardText.equals("+" + bonuses[i]), "Reward feedback matches the actual ghost bonus");
            check(victim.releaseLeft == 3 && victim.position().equals(victim.spawn), "Eaten ghost returns to center with release delay");
        }
        check(powered.lives == 3 && powered.state == ArcadeModel.State.RUNNING, "Powered collision never loses a life");
    }

    private static void testExit() {
        ArcadeModel model = new ArcadeModel();
        model.player.teleport(model.exit);
        model.beginOrResume();
        model.update(0.02);
        check(model.state == ArcadeModel.State.RUNNING, "Exit stays locked while pellets remain");
        for (boolean[] row : model.pellets) java.util.Arrays.fill(row, false);
        model.remaining = 0;
        model.player.direction = ArcadeModel.Direction.NONE;
        model.update(0.02);
        check(model.state == ArcadeModel.State.WON && model.score == 1000, "Clear pellets and reach exit to win with bonus");
        model.update(0.15);
        check(model.score == 1000, "Victory bonus awarded only once");
    }

    private static void testGhostAlgorithms() {
        ArcadeModel model = new ArcadeModel();
        java.util.Set<String> ghostAlgos = new java.util.HashSet<>();
        for (ArcadeModel.Ghost ghost : model.ghosts) ghostAlgos.add(ghost.algorithm);
        check(ghostAlgos.size() == 4, "Each ghost uses a distinct search algorithm");
        check(ghostAlgos.contains("BFS") && ghostAlgos.contains("A*")
                && ghostAlgos.contains("Bi-BFS") && ghostAlgos.contains("Greedy"),
                "Ghosts demonstrate both BFS/A* and two algorithms outside BFS/A*");

        model.beginOrResume();
        for (int i = 0; i < 700; i++) model.update(0.01);
        for (ArcadeModel.Ghost ghost : model.ghosts) {
            check(ghost.lastSearch != null && ghost.lastSearch.found, "Ghost has a pathfinding route");
            check(ghost.lastSearch.algorithm.equals(ghost.algorithm), "Ghost uses advertised algorithm");
            check(!ghost.position().equals(ghost.spawn), "Ghost moves out of its starting area");
        }

        model.powerLeft = 4.0;
        for (int i = 0; i < 40; i++) model.update(0.01);
        for (ArcadeModel.Ghost ghost : model.ghosts) {
            check(ghost.lastSearch == null, "Frightened ghosts clear stale chase paths");
        }
    }

    private static void testSelectableHintsAndBonusFeatures() {
        ArcadeModel model = new ArcadeModel();
        for (String algo : PacManGame.PATH_ALGORITHMS) {
            PacManGame.SearchResult h = model.hint(algo);
            check(h.found && h.algorithm.equals(algo), "Selectable hint runs " + algo);
        }
        java.util.List<PacManGame.Position> targets = model.tourTargets();
        check(targets.size() >= 4, "Arcade tour targets include power corners and fruit spot");
        for (PacManGame.Position p : targets) {
            check(model.map.isWalkable(p.row, p.col) && !p.equals(model.player.position()) && !p.equals(model.exit),
                    "Tour target is valid and distinct from start/exit");
        }

        // Trigger bonus fruit spawn at 1/3 pellets collected
        ArcadeModel fruitModel = new ArcadeModel();
        int needed = fruitModel.totalPellets / 3;
        int eaten = 0;
        for (int r = 0; r < fruitModel.map.size && eaten < needed; r++) {
            for (int c = 0; c < fruitModel.map.size && eaten < needed; c++) {
                if (fruitModel.pellets[r][c] && !fruitModel.powerPellets[r][c]) {
                    fruitModel.player.teleport(new PacManGame.Position(r, c));
                    fruitModel.collectPellet();
                    eaten++;
                }
            }
        }
        check(fruitModel.fruitLeft > 0, "Bonus fruit spawns at one-third pellet progress");
        fruitModel.events.clear();
        fruitModel.player.teleport(ArcadeModel.FRUIT_SPOT);
        fruitModel.collectFruit();
        check(fruitModel.fruitsEaten == 1 && fruitModel.bonusScore == fruitModel.fruitPoints(), "Collecting bonus fruit awards bonus points");
        check(fruitModel.totalScore() == fruitModel.score + fruitModel.bonusScore, "Total score combines base and bonus scores");
        check(!fruitModel.events.isEmpty() && fruitModel.events.getLast().sound == ArcadeModel.Sound.FRUIT, "Fruit sound event emitted");

        // Autopilot steers safely and yields on manual steer
        ArcadeModel auto = new ArcadeModel();
        auto.beginOrResume();
        auto.toggleAutopilot();
        check(auto.autopilot, "Autopilot enables");
        for (int i = 0; i < 30; i++) auto.update(0.01);
        check(!auto.autoRoute.isEmpty(), "Autopilot builds safe route");
        auto.steer(ArcadeModel.Direction.LEFT);
        check(!auto.autopilot, "Manual steering disables autopilot");
    }

    private static void testFullPlayableClear() {
        for (int level = 1; level <= ArcadeMaps.count(); level++) clearThroughContinuousMovement(new ArcadeModel(level));
    }

    private static void clearThroughContinuousMovement(ArcadeModel model) {
        model.beginOrResume();
        for (ArcadeModel.Ghost ghost : model.ghosts) ghost.releaseLeft = 100_000;
        // Steering agent queues the next turn before each tile center, exactly as keyboard input does.
        int frames = 0;
        PacManGame.Position previousPlan = null;
        while (model.state == ArcadeModel.State.RUNNING && frames++ < 150_000) {
            PacManGame.Position planningFrom = model.player.moving()
                    ? new PacManGame.Position(model.player.targetRow, model.player.targetCol) : model.player.position();
            if (planningFrom.equals(previousPlan)) {
                model.update(0.01);
                continue;
            }
            previousPlan = planningFrom;
            PacManGame.Position target = model.exit;
            int shortest = Integer.MAX_VALUE;
            for (int row = 1; row < model.map.size - 1; row++) {
                for (int col = 1; col < model.map.size - 1; col++) {
                    if (!model.pellets[row][col] || (planningFrom.row == row && planningFrom.col == col)) continue;
                    PacManGame.Position candidate = new PacManGame.Position(row, col);
                    PacManGame.SearchResult path = model.engine.bfs(model.map, planningFrom, candidate);
                    if (path.pathLength() < shortest) { shortest = path.pathLength(); target = candidate; }
                }
            }
            PacManGame.SearchResult route = model.engine.aStar(model.map, planningFrom, target);
            if (route.path.size() >= 2) {
                char command = PacManGame.commandForStep(planningFrom, route.path.get(1));
                ArcadeModel.Direction direction = command == 'W' ? ArcadeModel.Direction.UP : command == 'S' ? ArcadeModel.Direction.DOWN
                        : command == 'A' ? ArcadeModel.Direction.LEFT : ArcadeModel.Direction.RIGHT;
                // Directly buffer, avoiding reversal before finishing the intended incoming step.
                model.wanted = direction;
            } else model.wanted = ArcadeModel.Direction.NONE;
            model.update(0.01);
        }
        check(model.state == ArcadeModel.State.WON, model.maze.name + " is fully clearable through continuous movement");
        check(model.remaining == 0 && model.player.position().equals(model.exit), "All pellets collected and exit reached");
        check(model.score == (model.totalPellets - 4) * 10 + 4 * 50 + 1000, "Full-clear score is exact");
    }

    private static void testLongSimulation() {
        Random random = new Random(2026);
        for (int run = 0; run < 10; run++) {
            ArcadeModel model = new ArcadeModel(1 + run % ArcadeMaps.count());
            model.beginOrResume();
            for (int i = 0; i < 5000; i++) {
                if (i % 13 == 0) model.steer(ArcadeModel.Direction.values()[1 + random.nextInt(4)]);
                if (model.state == ArcadeModel.State.READY) model.beginOrResume();
                model.update(0.01);
                check(model.lives >= 0 && model.lives <= 3, "Lives within bounds");
                check(model.remaining >= 0 && model.remaining <= model.totalPellets, "Pellet count within bounds");
                check(model.map.isWalkable(model.player.row, model.player.col)
                        && model.map.isWalkable(model.player.targetRow, model.player.targetCol), "Player never crosses walls");
                for (ArcadeModel.Ghost ghost : model.ghosts) {
                    check(model.map.isWalkable(ghost.row, ghost.col) && model.map.isWalkable(ghost.targetRow, ghost.targetCol), "Ghost never crosses walls");
                }
            }
        }
    }

    private static void check(boolean condition, String description) {
        checks++;
        if (!condition) throw new AssertionError(description);
    }
}
