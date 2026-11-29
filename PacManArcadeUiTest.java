import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/** Native-window Swing UI tests and high-DPI offscreen captures. */
public final class PacManArcadeUiTest {
    private static PacManArcade window;
    private static int checks;
    private static final Path SHOTS = Path.of(".impeccable", "review", "remake-after");

    public static void main(String[] args) throws Exception {
        Files.createDirectories(SHOTS);
        for (int level = 1; level <= ArcadeMaps.count(); level++) {
            ArcadeModel model = new ArcadeModel(level);
            java.awt.Shape walls = PacManArcade.wallShape(model.map);
            for (int row = 0; row < model.map.size; row++) {
                for (int col = 0; col < model.map.size; col++) {
                    check(walls.contains(col + 0.5, row + 0.5) != model.map.isWalkable(row, col),
                            "Rounded wall geometry matches collision cells in " + model.maze.name);
                }
            }
        }
        SwingUtilities.invokeAndWait(() -> {
            PacManArcade.configureTheme();
            window = new PacManArcade();
            window.sound.setMuted(true);
            window.soundCheck.setSelected(false);
            window.setVisible(true);
            window.validate();
            window.board.requestFocusInWindow();
        });
        try {
            Thread.sleep(350);
            capture("01-ready-1180.png");

            triggerKey(KeyEvent.VK_RIGHT);
            Thread.sleep(450);
            onUi(() -> check(window.model.totalScore() > 0 && window.model.player.x() > 10, "Keyboard starts and moves player"));
            capture("02-playing-1180.png");

            // Toggle ghost paths (G) and stage a visible bonus fruit so both render in capture
            triggerKey(KeyEvent.VK_G);
            onUi(() -> {
                check(window.showGhostPaths, "G toggles ghost paths overlay");
                window.model.fruitLeft = 6.0;
                for (ArcadeModel.Ghost g : window.model.ghosts) g.releaseLeft = 0;
                window.model.update(0.35);
                window.refresh();
            });
            capture("02b-ghostpaths-1180.png");
            triggerKey(KeyEvent.VK_G);
            onUi(() -> check(!window.showGhostPaths, "G disables ghost paths overlay"));

            // Toggle Autopilot (T) and verify manual override
            triggerKey(KeyEvent.VK_T);
            Thread.sleep(220);
            onUi(() -> check(window.model.autopilot, "T activates A* Autopilot"));
            triggerKey(KeyEvent.VK_LEFT);
            onUi(() -> check(!window.model.autopilot, "Manual direction disables Autopilot"));

            triggerKey(KeyEvent.VK_SPACE);
            onUi(() -> check(window.model.state == ArcadeModel.State.PAUSED, "Space pauses game"));
            capture("03-paused-1180.png");

            onUi(() -> {
                window.model.immunityLeft = 5.0;
                window.model.beginOrResume();
                window.hintAlgoCombo.setSelectedItem("Bi-BFS");
                window.hintButton.doClick();
                check(window.hint != null && window.hint.found && window.hint.algorithm.equals("Bi-BFS"),
                        "Hint uses selected algorithm Bi-BFS");
            });
            triggerKey(KeyEvent.VK_SPACE);
            onUi(() -> check(window.model.state == ArcadeModel.State.PAUSED, "Space pauses after Hint button"));
            onUi(() -> window.newGameButton.doClick());
            triggerKey(KeyEvent.VK_SPACE);
            onUi(() -> check(window.model.state == ArcadeModel.State.RUNNING, "Space starts after New game button"));
            triggerKey(KeyEvent.VK_SPACE);
            onUi(() -> {
                window.hintAlgoCombo.setSelectedItem("A*");
                window.hint = null;
                triggerEnter(window.hintButton);
                check(window.hint != null, "Enter activates focused Play controls");
            });
            onUi(() -> window.hint = null);
            triggerKey(KeyEvent.VK_H);
            onUi(() -> check(window.hint != null && window.hint.found, "H displays a hint"));

            // Tab 2: Algorithms
            triggerKey(KeyEvent.VK_2);
            onUi(() -> check(window.currentPage.equals("Algorithms"), "Keyboard navigation selects Algorithms"));
            onUi(() -> window.searches.animate.doClick());
            Thread.sleep(260);
            onUi(() -> {
                check(window.searches.revealed > 0, "Animation reveals actual expansion order");
                window.searches.playing = false;
                window.searches.showPaths();
                window.searches.stepSearches();
                check(window.searches.revealed == window.searches.expansionLimit(), "Show paths then Step clamps at expansion limit");
                window.searches.animateSearches();
                check(window.searches.revealed == 0 && window.searches.playing, "Animation restarts normally after completed Step");
                window.searches.playing = false;
            });
            onUi(() -> { window.searches.revealed = 25; window.searches.sync(); });
            capture("04-race-anim-1180.png");
            onUi(() -> { window.searches.revealed = Integer.MAX_VALUE; window.searches.sync(); });
            capture("05-race-paths-1180.png");

            for (int index = 1; index <= 5; index++) {
                final int size = index;
                onUi(() -> {
                    window.searches.sizes.setSelectedIndex(size);
                    int optLen = window.searches.canvasFor("BFS").result.pathLength();
                    for (String algo : PacManGame.PATH_ALGORITHMS) {
                        PacManGame.SearchResult res = window.searches.canvasFor(algo).result;
                        check(res.found, algo + " finds route at benchmark size index " + size);
                        if (PacManGame.info(algo).optimal) {
                            check(res.pathLength() == optLen, algo + " matches optimal path length");
                        } else {
                            check(res.pathLength() >= optLen, algo + " does not beat optimal length");
                        }
                    }
                });
            }
            onUi(() -> { window.searches.revealed = Integer.MAX_VALUE; window.searches.sync(); });
            capture("06-race50-1180.png");

            // Tour mode in Race All
            onUi(() -> {
                window.searches.sizes.setSelectedIndex(3); // 20x20
                window.searches.setMode(true);
                window.searches.showPaths();
                int bt = window.searches.canvasFor("Backtracking").result.pathLength();
                int hk = window.searches.canvasFor("Held-Karp").result.pathLength();
                int gn = window.searches.canvasFor("Greedy NN").result.pathLength();
                check(bt == hk && gn >= bt, "Tour planners satisfy optimality invariants in UI");
            });
            capture("06b-tour-race-1180.png");

            // Compare 2 mode in Path mode
            onUi(() -> {
                window.searches.setMode(false);
                window.searches.sizes.setSelectedIndex(0);
                window.searches.setCompareMode(true);
                window.searches.leftAlgoCombo.setSelectedItem("A*");
                window.searches.rightAlgoCombo.setSelectedItem("Greedy");
                window.searches.showPaths();
                check(window.searches.leftCanvas.result.algorithm.equals("A*")
                        && window.searches.rightCanvas.result.algorithm.equals("Greedy"),
                        "Compare 2 updates left/right algorithms");
            });
            capture("06c-compare2-1180.png");
            onUi(() -> window.searches.setCompareMode(false));

            // Tab 3: Results
            triggerKey(KeyEvent.VK_3);
            onUi(() -> { check(window.currentPage.equals("Results"), "Keyboard navigation selects Results"); window.results.run.doClick(); });
            waitForWorker();
            onUi(() -> {
                check(window.results.report != null && window.results.report.trialCount() == 200, "Background benchmark runs all 200 trials");
                check(window.results.tableModel.getRowCount() == 25, "Path table shows 25 average rows (5 algorithms x 5 sizes)");
            });
            capture("07-results-time-1180.png");

            onUi(() -> window.results.switchChartMetric(false));
            capture("07b-results-visited-1180.png");

            onUi(() -> {
                window.results.switchMode(true);
                check(window.results.tableModel.getRowCount() == 15, "Tour table shows 15 average rows (3 planners x 5 sizes)");
            });
            capture("07c-results-tour-1180.png");

            onUi(() -> {
                window.results.switchMode(false);
                window.results.switchChartMetric(true);
                window.results.export.doClick();
            });
            waitForWorker();
            onUi(() -> check(window.results.message.getText().startsWith("Saved "), "In-game export completes"));
            check(Files.readAllLines(Path.of("pacman_raw_runs.csv")).size() == 201, "Export contains all 200 raw runs plus header");

            // Tab 4: Guide
            triggerKey(KeyEvent.VK_4);
            onUi(() -> check(window.currentPage.equals("Guide"), "Keyboard navigation selects Guide"));
            capture("08-guide-1180.png");

            // Minimum size 960x740 responsiveness
            onUi(() -> {
                window.tabs.get("Results").doClick();
                window.setSize(960, 740);
                window.validate();
            });
            capture("09-results-960.png");
            onUi(() -> { window.tabs.get("Algorithms").doClick(); window.searches.sizes.setSelectedIndex(0); window.searches.showPaths(); });
            capture("10-search-960.png");
            onUi(() -> { window.tabs.get("Play").doClick(); window.restart(); });
            capture("11-ready-960.png");

            onUi(() -> {
                window.stillAnimation.doClick();
                check(window.simpleMotion, "Reduced decorative motion control works");
                window.model.player.teleport(new PacManGame.Position(1, 1));
                window.model.collectPellet();
                window.model.beginOrResume();
                window.refresh();
            });
            capture("12-powered-960.png");

            onUi(() -> {
                window.model.pause();
                window.model.powerLeft = 0;
                window.model.lives = 1;
                window.model.beginOrResume();
                window.model.immunityLeft = 0;
                window.model.ghosts[0].teleport(window.model.player.position());
                window.model.ghosts[0].releaseLeft = 0;
                window.model.resolveCollisions();
                window.refresh();
                check(window.model.state == ArcadeModel.State.GAME_OVER, "Game-over render comes from collision rules");
            });
            capture("13-gameover-960.png");

            onUi(() -> {
                window.restart();
                window.model.score = 1230;
                window.model.lives = 2;
                for (boolean[] row : window.model.pellets) java.util.Arrays.fill(row, false);
                window.model.remaining = 0;
                window.model.player.teleport(window.model.exit);
                window.model.beginOrResume();
                window.model.update(0.02);
                window.refresh();
                check(window.model.state == ArcadeModel.State.WON, "Level-clear render comes from exit rules");
                check(window.startButton.getText().startsWith("Next level"), "Completion offers next level rather than restarting the run");
                check(!window.hintButton.isEnabled(), "Hint is disabled during level completion");
                window.hint = null;
                window.showHint();
                check(window.hint == null, "H cannot bypass the disabled hint during completion");
            });
            capture("14-levelclear-960.png");

            triggerKey(KeyEvent.VK_SPACE);
            onUi(() -> {
                check(window.model.level == 2 && window.model.state == ArcadeModel.State.RUNNING, "Space enters the next maze and starts play");
                check(window.model.score == 2230 && window.model.lives == 2, "UI transition preserves score and lives");
                check(window.model.maze.name.equals("Crossroads") && window.levelLabel.getText().contains("Crossroads"), "Current map is shown correctly");
                check(window.hint == null && window.hintLeft == 0, "Old hint paths never carry into a different maze");
                check(window.searches.searchMap == window.model.map, "Live algorithm source refreshes after changing maps");
            });
            capture("15-crossroads-960.png");

            onUi(() -> {
                window.setSize(1180, 860);
                window.validate();
                completeCurrentLevel();
            });
            triggerKey(KeyEvent.VK_SPACE);
            onUi(() -> {
                check(window.model.level == 3 && window.model.maze.name.equals("Switchback"), "Third maze loads");
                check(window.model.lives == 2 && window.model.score == 3230, "Run totals survive a second transition");
                window.stillAnimation.doClick();
                check(!window.simpleMotion, "Decorative motion can be restored");
            });
            capture("16-switchback-1180.png");

            onUi(() -> { window.tabs.get("Play").doClick(); completeCurrentLevel(); });
            triggerKey(KeyEvent.VK_SPACE);
            onUi(() -> check(window.model.level == 4 && window.model.maze.name.equals("Circuit") && window.model.score == 4230,
                    "Map rotation wraps without resetting the run"));
            onUi(() -> triggerEnter(window.newGameButton));
            onUi(() -> check(window.model.level == 1 && window.model.score == 0 && window.model.lives == 3,
                    "Explicit New game resets level, score, and lives"));
            onUi(() -> { window.restart(); window.model.beginOrResume(); window.tabs.get("Algorithms").doClick(); });
            onUi(() -> check(window.model.state == ArcadeModel.State.PAUSED, "Leaving Play preserves and pauses game"));
            System.out.println("PASS: " + checks + " native Swing checks; captures in " + SHOTS);
        } finally {
            onUi(() -> { window.clock.stop(); window.dispose(); });
        }
    }

    private static void completeCurrentLevel() {
        for (boolean[] row : window.model.pellets) java.util.Arrays.fill(row, false);
        window.model.remaining = 0;
        window.model.player.teleport(window.model.exit);
        window.model.player.direction = ArcadeModel.Direction.NONE;
        window.model.wanted = ArcadeModel.Direction.NONE;
        window.model.beginOrResume();
        window.model.update(0.02);
        window.refresh();
    }

    private static void triggerKey(int keyCode) throws Exception {
        onUi(() -> {
            JComponent content = (JComponent) window.getContentPane();
            KeyStroke ks = KeyStroke.getKeyStroke(keyCode, 0);
            Object key = content.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(ks);
            check(key != null, "Missing window key binding for " + KeyEvent.getKeyText(keyCode));
            Action action = content.getActionMap().get(key);
            check(action != null, "Missing action for key " + KeyEvent.getKeyText(keyCode));
            action.actionPerformed(new ActionEvent(content, ActionEvent.ACTION_PERFORMED, ks.toString()));
        });
    }

    private static void triggerEnter(JComponent comp) {
        KeyStroke ks = KeyStroke.getKeyStroke("ENTER");
        Object key = comp.getInputMap(JComponent.WHEN_FOCUSED).get(ks);
        check(key != null, "Missing ENTER binding on control");
        Action action = comp.getActionMap().get(key);
        check(action != null, "Missing ENTER action on control");
        action.actionPerformed(new ActionEvent(comp, ActionEvent.ACTION_PERFORMED, "ENTER"));
    }

    private static void waitForWorker() throws Exception {
        long deadline = System.nanoTime() + 45_000_000_000L;
        while (System.nanoTime() < deadline) {
            final boolean[] done = {false};
            onUi(() -> done[0] = !window.results.busy);
            if (done[0]) return;
            Thread.sleep(100);
        }
        throw new AssertionError("Background worker timed out");
    }

    private static void onUi(Runnable action) throws Exception { SwingUtilities.invokeAndWait(action); }

    private static void capture(String name) throws Exception {
        Thread.sleep(180);
        final AssertionError[] err = {null};
        onUi(() -> {
            window.validate();
            JComponent content = (JComponent) window.getContentPane();
            content.revalidate();
            content.validate();
            content.doLayout();
            int w = Math.max(1, content.getWidth());
            int h = Math.max(1, content.getHeight());
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setColor(PacManArcade.GROUND);
            g.fillRect(0, 0, w, h);
            content.printAll(g);
            g.dispose();
            int nonGround = 0;
            int groundRgb = PacManArcade.GROUND.getRGB() & 0xFFFFFF;
            for (int y = 0; y < h; y += 3) {
                for (int x = 0; x < w; x += 3) {
                    if ((img.getRGB(x, y) & 0xFFFFFF) != groundRgb) nonGround++;
                }
            }
            if (nonGround < 50) {
                err[0] = new AssertionError("Captured blank/empty frame for " + name);
                return;
            }
            try {
                ImageIO.write(img, "png", SHOTS.resolve(name).toFile());
            } catch (Exception ex) {
                err[0] = new AssertionError("Failed writing " + name + ": " + ex.getMessage());
            }
        });
        if (err[0] != null) throw err[0];
    }

    private static void check(boolean condition, String message) { checks++; if (!condition) throw new AssertionError(message); }
}
