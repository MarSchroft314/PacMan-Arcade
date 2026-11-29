import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.io.InputStream;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.MenuSelectionManager;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.text.JTextComponent;

/** Native Java2D Neo-Arcade Pac-Man & 8-Algorithm Visualization Suite. */
@SuppressWarnings("serial")
public final class PacManArcade extends JFrame {
    static final Color GROUND = new Color(6, 8, 18);
    static final Color SURFACE = new Color(14, 19, 36);
    static final Color SURFACE_ALT = new Color(21, 28, 51);
    static final Color BORDER = new Color(35, 45, 75);
    static final Color INK = new Color(243, 246, 255);
    static final Color MUTED = new Color(154, 166, 197);
    static final Color YELLOW = new Color(255, 221, 55);
    static final Color BLUE = new Color(49, 94, 255);
    static final Color CYAN = new Color(109, 220, 236);
    static final Color MINT = new Color(74, 222, 128);
    static final Color AMBER = new Color(255, 159, 67);
    static final Color WALL_FILL = new Color(7, 14, 43);
    static final Color PELLET = new Color(244, 213, 176);
    static final Color FRIGHTENED = new Color(67, 104, 255);
    static final Color CONTROL = new Color(38, 46, 72);
    static final Color[] GHOST_COLORS = {
        new Color(255, 83, 91), new Color(255, 167, 206), CYAN, new Color(255, 159, 67)
    };
    static final Font BODY = new Font("Segoe UI", Font.PLAIN, 13);
    static final Font BOLD = BODY.deriveFont(Font.BOLD);
    static final Font SMALL = new Font("Segoe UI", Font.PLAIN, 12);
    static final Font SMALL_BOLD = SMALL.deriveFont(Font.BOLD);
    static final Font MONO = new Font("Consolas", Font.BOLD, 13);
    static final Font PIXEL = loadPixelFont();

    ArcadeModel model = new ArcadeModel();
    int highScore;
    final ArcadeSound sound = new ArcadeSound();
    final CardLayout pages = new CardLayout();
    final JPanel pageHost = panel(pages);
    final Map<String, ArcadeTab> tabs = new LinkedHashMap<>();
    final Board board = new Board();

    final JLabel scoreLabel = label("000000", YELLOW, new Font("Consolas", Font.BOLD, 24));
    final JLabel highScoreLabel = label("000000", INK, new Font("Consolas", Font.BOLD, 20));
    final JLabel hudLevelBadge = label("", INK, SMALL_BOLD);
    final JLabel hudFruitBadge = label("", AMBER, SMALL_BOLD);
    final JLabel livesLabel = label("3 lives", INK, BOLD);

    final JLabel levelLabel = label("", INK, BOLD.deriveFont(18f));
    final JLabel mapDescription = label("", MUTED, SMALL);
    final JLabel statusLabel = label("Ready to play", INK, BOLD.deriveFont(15f));
    final JLabel noticeLabel = label("", MUTED, SMALL);
    final JLabel ghostMode = label("", MUTED, SMALL);
    final JLabel powerLabel = label("", MUTED, SMALL);
    final JProgressBar pelletProgress = new JProgressBar();
    final JProgressBar powerProgress = new JProgressBar(0, (int) (ArcadeModel.POWER_SECONDS * 100));
    final MapCycle mapCycle = new MapCycle();

    final ArcadeButton startButton = new ArcadeButton("Start game  ·  Space", ButtonStyle.GOLD, this::startPause);
    final ArcadeButton hintButton = new ArcadeButton("Hint  ·  H", ButtonStyle.PRIMARY, this::showHint);
    final JComboBox<String> hintAlgoCombo = new JComboBox<>(PacManGame.PATH_ALGORITHMS);
    final ArcadeButton autopilotButton = new ArcadeButton("Autopilot  ·  T", ButtonStyle.SECONDARY, this::toggleAutopilot);
    final ArcadeButton newGameButton = new ArcadeButton("New  ·  R", ButtonStyle.SECONDARY, this::restart);
    final JCheckBox ghostPathsCheck = checkbox("Show ghost paths  ·  G", false);
    final JCheckBox soundCheck = checkbox("Sound effects  ·  M", true);
    final JCheckBox stillAnimation = checkbox("Reduce decorative motion", false);

    final SearchPage searches = new SearchPage();
    final ResultsPage results = new ResultsPage();
    final GuidePage guide = new GuidePage();
    final Timer clock;

    final List<Particle> particles = new ArrayList<>();
    String currentPage = "Play";
    String hintAlgorithm = "A*";
    long lastFrame = System.nanoTime();
    PacManGame.SearchResult hint;
    double hintLeft;
    boolean showGhostPaths;
    boolean simpleMotion;
    boolean spaceHeld;

    final KeyEventDispatcher playSpace = event -> {
        Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (!currentPage.equals("Play") || focused == null || SwingUtilities.getWindowAncestor(focused) != this
                || event.isAltDown() || event.isControlDown() || event.isMetaDown()
                || MenuSelectionManager.defaultManager().getSelectedPath().length > 0) {
            spaceHeld = false;
            return false;
        }
        if (event.getKeyCode() == KeyEvent.VK_SPACE) {
            if (event.getID() == KeyEvent.KEY_PRESSED && !spaceHeld) {
                spaceHeld = true;
                startPause();
            }
            if (event.getID() == KeyEvent.KEY_RELEASED) spaceHeld = false;
            event.consume();
            return true;
        }
        if (event.getID() == KeyEvent.KEY_TYPED && event.getKeyChar() == ' ') {
            event.consume();
            return true;
        }
        return false;
    };

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            configureTheme();
            PacManArcade game = new PacManArcade();
            game.setVisible(true);
        });
    }

    PacManArcade() {
        super("Pac-Man Arcade | Pathfinding & Algorithm Lab");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(960, 740));
        setSize(1180, 860);
        setLocationRelativeTo(null);

        JPanel root = panel(new BorderLayout(0, 12));
        root.setBorder(BorderFactory.createEmptyBorder(16, 20, 14, 20));

        JPanel top = panel(new BorderLayout(20, 8));
        JPanel brand = panel(new BorderLayout(0, 5));
        brand.add(label("PAC-MAN", YELLOW, PIXEL.deriveFont(25f)), BorderLayout.NORTH);
        brand.add(label("Neo-Arcade · 8 Pathfinding & Tour Algorithms", MUTED, SMALL), BorderLayout.SOUTH);
        top.add(brand, BorderLayout.WEST);

        JPanel nav = panel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        ButtonGroup group = new ButtonGroup();
        for (String name : new String[] {"Play", "Algorithms", "Results", "Guide"}) {
            ArcadeTab tab = new ArcadeTab(name);
            int width = name.equals("Algorithms") ? 116 : 92;
            tab.setPreferredSize(new Dimension(width, 38));
            tab.setSelected(name.equals("Play"));
            tab.addActionListener(event -> switchPage(name));
            bindEnter(tab, tab::doClick);
            group.add(tab);
            tabs.put(name, tab);
            nav.add(tab);
        }
        top.add(nav, BorderLayout.EAST);
        top.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER));
        JPanel topWrap = panel(new BorderLayout());
        topWrap.add(top, BorderLayout.CENTER);
        topWrap.setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 0));
        root.add(topWrap, BorderLayout.NORTH);

        pageHost.add(playPage(), "Play");
        pageHost.add(searches, "Algorithms");
        pageHost.add(results, "Results");
        pageHost.add(guide, "Guide");
        root.add(pageHost, BorderLayout.CENTER);
        setContentPane(root);

        installKeys(root);
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(playSpace);
        addWindowListener(new WindowAdapter() {
            @Override public void windowDeactivated(WindowEvent event) {
                model.pause();
                spaceHeld = false;
                refresh();
            }
            @Override public void windowClosing(WindowEvent event) { clock.stop(); }
            @Override public void windowClosed(WindowEvent event) {
                clock.stop();
                KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(playSpace);
                sound.close();
            }
        });
        clock = new Timer(16, event -> frame());
        clock.start();
        refresh();
    }

    private JPanel playPage() {
        JPanel page = panel(new BorderLayout(18, 0));
        JPanel game = panel(new BorderLayout(0, 8));

        JPanel hud = cardPanel(new BorderLayout(10, 0), 10, 12);
        JPanel leftHud = panel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        leftHud.setOpaque(false);

        JPanel scoreBlock = panel(new BorderLayout(0, 1));
        scoreBlock.setOpaque(false);
        scoreBlock.add(label("SCORE", MUTED, SMALL_BOLD), BorderLayout.NORTH);
        scoreBlock.add(scoreLabel, BorderLayout.SOUTH);
        leftHud.add(scoreBlock);

        JPanel highBlock = panel(new BorderLayout(0, 1));
        highBlock.setOpaque(false);
        highBlock.add(label("HIGH", MUTED, SMALL_BOLD), BorderLayout.NORTH);
        highBlock.add(highScoreLabel, BorderLayout.SOUTH);
        leftHud.add(highBlock);

        JPanel badges = panel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        badges.setOpaque(false);
        hudLevelBadge.setOpaque(true);
        hudLevelBadge.setBackground(SURFACE_ALT);
        hudLevelBadge.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1, true),
                BorderFactory.createEmptyBorder(3, 7, 3, 7)));
        badges.add(hudLevelBadge);
        hudFruitBadge.setOpaque(true);
        hudFruitBadge.setBackground(SURFACE_ALT);
        hudFruitBadge.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1, true),
                BorderFactory.createEmptyBorder(3, 7, 3, 7)));
        badges.add(hudFruitBadge);
        leftHud.add(badges);

        hud.add(leftHud, BorderLayout.WEST);

        livesLabel.setIcon(new Icon() {
            @Override public int getIconWidth() { return 64; }
            @Override public int getIconHeight() { return 20; }
            @Override public void paintIcon(Component component, Graphics graphics, int x, int y) {
                Graphics2D g = quality(graphics);
                for (int i = 0; i < 3; i++) {
                    drawPacMan(g, x + i * 22, y + 1, 18, 0, 34, i < model.lives ? YELLOW : CONTROL);
                }
                g.dispose();
            }
        });
        livesLabel.setIconTextGap(10);
        livesLabel.setHorizontalTextPosition(JLabel.LEFT);
        hud.add(livesLabel, BorderLayout.EAST);

        game.add(hud, BorderLayout.NORTH);
        game.add(board, BorderLayout.CENTER);

        JLabel footer = label("Arrows / WASD: move   ·   Space: play/pause   ·   H: hint   ·   G: ghost paths   ·   T: autopilot   ·   M: sound", MUTED, SMALL);
        footer.setHorizontalAlignment(JLabel.CENTER);
        footer.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        game.add(footer, BorderLayout.SOUTH);
        page.add(game, BorderLayout.CENTER);

        // Sidebar
        JPanel side = panel(null);
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));

        // Card 1: Status & Actions
        JPanel statusCard = cardBox(12, 12);
        addLeft(statusCard, levelLabel);
        gap(statusCard, 3);
        mapDescription.setMaximumSize(new Dimension(256, 36));
        addLeft(statusCard, mapDescription);
        gap(statusCard, 8);
        addLeft(statusCard, statusLabel);
        gap(statusCard, 3);
        noticeLabel.setPreferredSize(new Dimension(256, 36));
        noticeLabel.setMaximumSize(new Dimension(256, 36));
        addLeft(statusCard, noticeLabel);
        gap(statusCard, 10);
        startButton.setMaximumSize(new Dimension(256, 40));
        startButton.setPreferredSize(new Dimension(256, 40));
        addLeft(statusCard, startButton);
        gap(statusCard, 8);

        hintAlgoCombo.setSelectedItem("A*");
        styleCombo(hintAlgoCombo, 88, 36);
        hintAlgoCombo.addActionListener(event -> {
            String selected = (String) hintAlgoCombo.getSelectedItem();
            if (selected != null) hintAlgorithm = selected;
        });
        JPanel hintRow = panel(new BorderLayout(8, 0));
        hintRow.setOpaque(false);
        hintRow.setMaximumSize(new Dimension(256, 36));
        hintRow.setAlignmentX(0);
        hintRow.add(hintButton, BorderLayout.CENTER);
        hintRow.add(hintAlgoCombo, BorderLayout.EAST);
        statusCard.add(hintRow);
        gap(statusCard, 8);

        JPanel utilRow = panel(new GridLayout(1, 2, 8, 0));
        utilRow.setOpaque(false);
        utilRow.setMaximumSize(new Dimension(256, 34));
        utilRow.setAlignmentX(0);
        utilRow.add(autopilotButton);
        utilRow.add(newGameButton);
        statusCard.add(utilRow);

        addLeft(side, statusCard);
        gap(side, 10);

        // Card 2: Progress
        JPanel progCard = cardBox(10, 12);
        addLeft(progCard, label("Pellets collected", MUTED, SMALL_BOLD));
        gap(progCard, 6);
        pelletProgress.setStringPainted(true);
        pelletProgress.setForeground(YELLOW);
        pelletProgress.setBackground(SURFACE_ALT);
        pelletProgress.setBorder(BorderFactory.createLineBorder(BORDER, 1));
        pelletProgress.setFont(SMALL_BOLD);
        pelletProgress.setMaximumSize(new Dimension(256, 22));
        addLeft(progCard, pelletProgress);
        gap(progCard, 8);
        addLeft(progCard, powerLabel);
        gap(progCard, 5);
        powerProgress.setForeground(CYAN);
        powerProgress.setBackground(SURFACE_ALT);
        powerProgress.setBorderPainted(false);
        powerProgress.setMaximumSize(new Dimension(256, 7));
        powerProgress.getAccessibleContext().setAccessibleName("Power-up time remaining");
        addLeft(progCard, powerProgress);

        addLeft(side, progCard);
        gap(side, 10);

        // Card 3: Ghost AI Roster
        JPanel ghostCard = cardBox(10, 12);
        JPanel ghostHead = panel(new BorderLayout());
        ghostHead.setOpaque(false);
        ghostHead.setMaximumSize(new Dimension(256, 20));
        ghostHead.setAlignmentX(0);
        ghostHead.add(label("Ghost AI Roster", INK, SMALL_BOLD), BorderLayout.WEST);
        ghostHead.add(ghostMode, BorderLayout.EAST);
        ghostCard.add(ghostHead);
        gap(ghostCard, 8);

        JPanel chase = panel(new GridLayout(1, 4, 4, 0));
        chase.setOpaque(false);
        chase.setPreferredSize(new Dimension(256, 60));
        chase.setMaximumSize(new Dimension(256, 60));
        chase.setAlignmentX(0);
        String[] behavior = {"Direct chase", "4 cells ahead", "Meet-in-middle", "Greedy ambush"};
        for (int i = 0; i < model.ghosts.length; i++) {
            final int index = i;
            ArcadeModel.Ghost gRef = model.ghosts[i];
            JPanel row = panel(new BorderLayout(0, 2));
            row.setOpaque(false);
            row.setToolTipText(gRef.name + " · " + gRef.algorithm + " · " + behavior[i]);
            row.getAccessibleContext().setAccessibleName(gRef.name + ", " + gRef.algorithm + ", " + behavior[i]);
            JComponent icon = new JComponent() {
                @Override protected void paintComponent(Graphics graphics) {
                    Graphics2D g = quality(graphics);
                    drawGhost(g, (getWidth() - 20) / 2.0, 2, 20, GHOST_COLORS[index], false, ArcadeModel.Direction.RIGHT, 0);
                    g.dispose();
                }
            };
            icon.setPreferredSize(new Dimension(26, 25));
            row.add(icon, BorderLayout.NORTH);
            String algoColorHex = PacManGame.hexColor(gRef.algorithm);
            JLabel caption = label("<html><center><span style='color:#F3F6FF'>" + gRef.name
                    + "</span><br><span style='color:" + algoColorHex + "'><b>" + gRef.algorithm
                    + "</b></span></center></html>", MUTED, SMALL.deriveFont(10.5f));
            caption.setHorizontalAlignment(JLabel.CENTER);
            row.add(caption, BorderLayout.CENTER);
            chase.add(row);
        }
        ghostCard.add(chase);
        gap(ghostCard, 6);
        ghostPathsCheck.addActionListener(event -> {
            showGhostPaths = ghostPathsCheck.isSelected();
            board.repaint();
        });
        bindEnter(ghostPathsCheck, ghostPathsCheck::doClick);
        addLeft(ghostCard, ghostPathsCheck);

        addLeft(side, ghostCard);
        gap(side, 10);

        // Card 4: Map Cycle & Settings
        JPanel mapCard = cardBox(10, 12);
        addLeft(mapCard, label("Map cycle", INK, SMALL_BOLD));
        gap(mapCard, 6);
        addLeft(mapCard, mapCycle);
        gap(mapCard, 6);
        soundCheck.addActionListener(event -> sound.setMuted(!soundCheck.isSelected()));
        bindEnter(soundCheck, soundCheck::doClick);
        addLeft(mapCard, soundCheck);
        gap(mapCard, 3);
        stillAnimation.addActionListener(event -> {
            simpleMotion = stillAnimation.isSelected();
            if (simpleMotion) particles.clear();
            board.repaint();
        });
        bindEnter(stillAnimation, stillAnimation::doClick);
        stillAnimation.setToolTipText("Reduces pulsing, mouth chomp, and particle animations while keeping essential movement visible.");
        addLeft(mapCard, stillAnimation);

        addLeft(side, mapCard);
        side.add(Box.createVerticalGlue());

        JScrollPane help = new JScrollPane(side);
        styleScrollPane(help, GROUND);
        help.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        help.setPreferredSize(new Dimension(296, 600));
        page.add(help, BorderLayout.EAST);
        return page;
    }

    private void installKeys(JComponent root) {
        for (String key : new String[] {"UP", "W", "LEFT", "A", "DOWN", "S", "RIGHT", "D"}) {
            ArcadeModel.Direction direction = key.equals("UP") || key.equals("W") ? ArcadeModel.Direction.UP
                    : key.equals("LEFT") || key.equals("A") ? ArcadeModel.Direction.LEFT
                    : key.equals("DOWN") || key.equals("S") ? ArcadeModel.Direction.DOWN : ArcadeModel.Direction.RIGHT;
            bind(root, key, () -> {
                if (currentPage.equals("Play")) { model.steer(direction); refresh(); }
            });
        }
        bind(root, "SPACE", () -> { if (currentPage.equals("Play")) startPause(); });
        bind(root, "P", () -> { if (currentPage.equals("Play")) startPause(); });
        bind(root, "ESCAPE", () -> { model.pause(); refresh(); });
        bind(root, "R", () -> { if (currentPage.equals("Play")) restart(); });
        bind(root, "H", () -> { if (currentPage.equals("Play")) showHint(); });
        bind(root, "G", () -> {
            if (currentPage.equals("Play")) {
                ghostPathsCheck.doClick();
            }
        });
        bind(root, "T", () -> { if (currentPage.equals("Play")) toggleAutopilot(); });
        bind(root, "M", () -> soundCheck.doClick());
        bind(root, "1", () -> selectPage("Play"));
        bind(root, "2", () -> selectPage("Algorithms"));
        bind(root, "3", () -> selectPage("Results"));
        bind(root, "4", () -> selectPage("Guide"));
    }

    private void selectPage(String name) {
        Component focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (focusOwner instanceof JTextComponent) return;
        tabs.get(name).doClick();
    }

    void switchPage(String name) {
        model.pause();
        currentPage = name;
        pages.show(pageHost, name);
        if (!name.equals("Algorithms")) searches.playing = false;
        else if (searches.sizes.getSelectedIndex() == 0) searches.prepare();
        refresh();
    }

    void startPause() {
        if (model.state == ArcadeModel.State.WON) {
            model = model.nextLevel();
            clearHint();
            particles.clear();
            if (searches.sizes.getSelectedIndex() == 0) searches.prepare();
        } else if (model.state == ArcadeModel.State.GAME_OVER) {
            restart();
        }
        if (model.state == ArcadeModel.State.RUNNING) model.pause();
        else model.beginOrResume();
        lastFrame = System.nanoTime();
        refresh();
    }

    void restart() {
        model = new ArcadeModel();
        clearHint();
        particles.clear();
        if (searches.sizes.getSelectedIndex() == 0) searches.prepare();
        lastFrame = System.nanoTime();
        refresh();
    }

    private void clearHint() {
        hint = null;
        hintLeft = 0;
    }

    void showHint() {
        if (!hintButton.isEnabled()) return;
        String algo = (String) hintAlgoCombo.getSelectedItem();
        if (algo == null) algo = hintAlgorithm;
        hintAlgorithm = algo;
        hint = model.hint(algo);
        hintLeft = 4.5;
        if (hint.found) {
            model.notice = String.format(Locale.US, "%s route (%d moves, %d visited)%s.",
                    hint.algorithm, hint.pathLength(), hint.visitedCells,
                    model.remaining == 0 ? " to exit" : " to nearest pellet");
        } else {
            model.notice = hint.algorithm + " found no route.";
        }
        refresh();
    }

    void toggleAutopilot() {
        if (model.state == ArcadeModel.State.WON || model.state == ArcadeModel.State.GAME_OVER
                || model.state == ArcadeModel.State.LIFE_LOST) return;
        if (model.state == ArcadeModel.State.READY || model.state == ArcadeModel.State.PAUSED) {
            model.beginOrResume();
        }
        model.toggleAutopilot();
        lastFrame = System.nanoTime();
        refresh();
    }

    void frame() {
        long now = System.nanoTime();
        double seconds = (now - lastFrame) / 1_000_000_000.0;
        lastFrame = now;
        if (currentPage.equals("Play")) {
            model.update(seconds);
            drainEvents();
            updateParticles(seconds);
            if (model.state == ArcadeModel.State.RUNNING) hintLeft = Math.max(0, hintLeft - seconds);
            refresh();
        } else if (currentPage.equals("Algorithms")) {
            searches.advance();
        }
    }

    private void drainEvents() {
        while (!model.events.isEmpty()) {
            ArcadeModel.Event ev = model.events.removeFirst();
            sound.play(ev.sound);
            if (!simpleMotion) spawnParticles(ev);
        }
    }

    private void spawnParticles(ArcadeModel.Event ev) {
        double px = ev.col + 0.5;
        double py = ev.row + 0.5;
        int count;
        Color color;
        switch (ev.sound) {
            case CHOMP: count = 4; color = PELLET; break;
            case POWER:
                addParticle(new Particle(px, py, 0, 0, 0.55, 0.55, 1.0, CYAN, true));
                count = 10; color = YELLOW; break;
            case GHOST: count = 12; color = CYAN; break;
            case FRUIT: count = 12; color = AMBER; break;
            case FRUIT_SPAWN:
                addParticle(new Particle(px, py, 0, 0, 0.50, 0.50, 0.9, AMBER, true));
                count = 6; color = YELLOW; break;
            case DEATH: count = 18; color = YELLOW; break;
            default:
                addParticle(new Particle(px, py, 0, 0, 0.75, 0.75, 1.5, MINT, true));
                count = 18; color = YELLOW; break;
        }
        for (int i = 0; i < count; i++) {
            double angle = (2 * Math.PI * i) / count + (ev.row + ev.col) * 0.37;
            double speed = (ev.sound == ArcadeModel.Sound.CHOMP ? 1.6 : 2.8) + (i % 3) * 0.65;
            double life = ev.sound == ArcadeModel.Sound.CHOMP ? 0.25 : 0.55;
            Color c = (ev.sound == ArcadeModel.Sound.CLEAR && i % 3 == 0) ? CYAN
                    : (ev.sound == ArcadeModel.Sound.CLEAR && i % 3 == 1) ? MINT : color;
            addParticle(new Particle(px, py, Math.cos(angle) * speed, Math.sin(angle) * speed,
                    life, life, ev.sound == ArcadeModel.Sound.CHOMP ? 0.14 : 0.20, c, false));
        }
    }

    private void addParticle(Particle p) {
        if (particles.size() >= 160) particles.remove(0);
        particles.add(p);
    }

    private void updateParticles(double seconds) {
        double dt = Math.min(seconds, 0.08);
        Iterator<Particle> it = particles.iterator();
        while (it.hasNext()) {
            Particle p = it.next();
            p.life -= dt;
            if (p.life <= 0) {
                it.remove();
            } else {
                p.x += p.vx * dt;
                p.y += p.vy * dt;
            }
        }
    }

    void refresh() {
        int total = model.totalScore();
        if (total > highScore) highScore = total;
        scoreLabel.setText(String.format(Locale.US, "%06d", total));
        highScoreLabel.setText(String.format(Locale.US, "%06d", highScore));
        Color accent = new Color(model.maze.accentRgb);
        hudLevelBadge.setText("LVL " + model.level + " · " + model.maze.name);
        hudLevelBadge.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(accent, 1, true),
                BorderFactory.createEmptyBorder(3, 7, 3, 7)));
        if (model.fruitLeft > 0) {
            hudFruitBadge.setText(model.fruitName() + " +" + model.fruitPoints());
            hudFruitBadge.setForeground(YELLOW);
            hudFruitBadge.setVisible(true);
        } else if (model.fruitsEaten > 0) {
            hudFruitBadge.setText("Fruits: " + model.fruitsEaten);
            hudFruitBadge.setForeground(AMBER);
            hudFruitBadge.setVisible(true);
        } else {
            hudFruitBadge.setText(model.fruitName());
            hudFruitBadge.setForeground(MUTED);
            hudFruitBadge.setVisible(true);
        }

        livesLabel.setText(model.lives + (model.lives == 1 ? " life" : " lives"));
        livesLabel.repaint();
        levelLabel.setText("Level " + model.level + " · " + model.maze.name);
        mapDescription.setText("<html><div style='width:225px'>" + model.maze.description + "</div></html>");

        String title;
        switch (model.state) {
            case RUNNING: title = model.autopilot ? "A* Autopilot active"
                    : model.powerLeft > 0 ? "Turn the tables!" : "Keep moving."; break;
            case PAUSED: title = "Paused"; break;
            case LIFE_LOST: title = "Caught!"; break;
            case WON: title = "Level complete"; break;
            case GAME_OVER: title = "Game over"; break;
            default: title = "Ready to play";
        }
        statusLabel.setText(title);
        noticeLabel.setText("<html><div style='width:225px'>" + model.notice + "</div></html>");
        startButton.setText(model.state == ArcadeModel.State.RUNNING ? "Pause  ·  Space"
                : model.state == ArcadeModel.State.PAUSED ? "Resume  ·  Space"
                : model.state == ArcadeModel.State.WON ? "Next level  ·  Space"
                : model.state == ArcadeModel.State.GAME_OVER ? "Play again  ·  Space"
                : "Start game  ·  Space");
        startButton.setEnabled(model.state != ArcadeModel.State.LIFE_LOST);

        boolean activeOrReady = model.state != ArcadeModel.State.WON
                && model.state != ArcadeModel.State.GAME_OVER
                && model.state != ArcadeModel.State.LIFE_LOST;
        hintButton.setEnabled(activeOrReady);
        hintAlgoCombo.setEnabled(activeOrReady);
        autopilotButton.setEnabled(activeOrReady);
        autopilotButton.setText(model.autopilot ? "Autopilot ON" : "Autopilot  ·  T");
        autopilotButton.setActiveHighlight(model.autopilot, MINT);

        pelletProgress.setMaximum(model.totalPellets);
        pelletProgress.setValue(model.totalPellets - model.remaining);
        pelletProgress.setString((model.totalPellets - model.remaining) + " / " + model.totalPellets);

        if (model.powerLeft > 0) {
            powerLabel.setText(String.format(Locale.US, "Power · %.1f seconds remaining", model.powerLeft));
            powerLabel.setForeground(YELLOW);
        } else if (model.remaining == 0) {
            powerLabel.setText("Exit OPEN · top center");
            powerLabel.setForeground(MINT);
        } else if (model.fruitLeft > 0) {
            powerLabel.setText(String.format(Locale.US, "%s bonus · %.1fs left", model.fruitName(), model.fruitLeft));
            powerLabel.setForeground(AMBER);
        } else {
            powerLabel.setText("Exit locked · " + model.remaining + " pellets left");
            powerLabel.setForeground(MUTED);
        }
        powerProgress.setValue((int) Math.round(model.powerLeft * 100));
        powerProgress.getAccessibleContext().setAccessibleDescription(String.format(Locale.US, "%.1f seconds remaining", model.powerLeft));
        ghostMode.setText(model.powerLeft > 0 ? "Frightened" : (model.scatterMode() ? "Scatter" : "Chase"));
        ghostMode.setForeground(model.powerLeft > 0 ? CYAN : MUTED);
        mapCycle.getAccessibleContext().setAccessibleDescription("Circuit, Crossroads, Switchback. Current map: " + model.maze.name);
        mapCycle.repaint();
        board.getAccessibleContext().setAccessibleDescription("Pac-Man game. Level " + model.level + ", " + model.maze.name + ". " + title + ". Score " + total
                + ". " + model.lives + " lives. " + model.remaining + " pellets remaining. Arrow keys or WASD to move.");
        board.repaint();
    }

    static Color colorFor(String algorithm) {
        return Color.decode(PacManGame.hexColor(algorithm));
    }

    static Color withAlpha(Color c, int alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, alpha)));
    }

    final class MapCycle extends JPanel {
        final Shape[] silhouettes = new Shape[ArcadeMaps.count()];

        MapCycle() {
            setOpaque(false);
            setPreferredSize(new Dimension(256, 88));
            setMaximumSize(new Dimension(256, 88));
            getAccessibleContext().setAccessibleName("Three-maze rotation preview");
            for (int i = 0; i < silhouettes.length; i++) {
                silhouettes[i] = wallShape(new ArcadeModel(i + 1).map);
            }
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = quality(graphics);
            double slot = getWidth() / (double) silhouettes.length;
            double size = Math.min(58, slot - 12);
            for (int i = 0; i < silhouettes.length; i++) {
                boolean current = i == ArcadeMaps.indexForLevel(model.level);
                ArcadeMaps.Maze m = ArcadeMaps.forLevel(i + 1);
                double x = i * slot + (slot - size) / 2;
                Graphics2D miniature = (Graphics2D) g.create();
                miniature.translate(x, 0);
                paintArcadeWalls(miniature, silhouettes[i], size / ArcadeMaps.SIZE, current ? YELLOW : new Color(m.accentRgb));
                miniature.dispose();
                g.setColor(current ? YELLOW : MUTED);
                g.setFont(SMALL.deriveFont(11f));
                centerText(g, m.name, (i + 0.5) * slot, size + 16);
                if (current) g.fill(new Rectangle2D.Double(x + 8, size + 21, size - 16, 3));
            }
            g.dispose();
        }
    }

    final class Board extends JPanel {
        PacManGame.GameMap cachedMap;
        Shape walls;
        Shape nextWalls;

        Board() {
            setBackground(GROUND);
            setFocusable(true);
            getAccessibleContext().setAccessibleName("Pac-Man playfield");
            setToolTipText("Arrow keys or WASD to move. Space to pause. H shows a hint. G toggles ghost paths.");
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent event) { requestFocusInWindow(); }
            });
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = quality(graphics);
            int size = model.map.size;
            double cell = Math.min(getWidth() / (double) size, getHeight() / (double) size);
            if (cell <= 0) { g.dispose(); return; }
            double x = (getWidth() - cell * size) / 2;
            double y = (getHeight() - cell * size) / 2;
            g.translate(x, y);

            // Subtle board surface plate
            g.setColor(new Color(4, 6, 14));
            g.fill(new RoundRectangle2D.Double(0, 0, cell * size, cell * size, cell * 0.4, cell * 0.4));

            if (cachedMap != model.map) {
                cachedMap = model.map;
                walls = wallShape(cachedMap);
                nextWalls = wallShape(new ArcadeModel(model.level + 1).map);
            }
            Color accent = new Color(model.maze.accentRgb);
            paintArcadeWalls(g, walls, cell, accent);

            double phase = simpleMotion ? 0 : model.elapsed;
            for (int r = 0; r < size; r++) {
                for (int c = 0; c < size; c++) {
                    if (!model.pellets[r][c]) continue;
                    double cx = (c + 0.5) * cell;
                    double cy = (r + 0.5) * cell;
                    if (model.powerPellets[r][c]) {
                        double radius = cell * (0.17 + 0.025 * Math.sin(phase * 5));
                        g.setColor(withAlpha(YELLOW, 55));
                        double halo = cell * 0.34;
                        g.fill(new Ellipse2D.Double(cx - halo, cy - halo, halo * 2, halo * 2));
                        g.setColor(YELLOW);
                        g.fill(new Ellipse2D.Double(cx - radius, cy - radius, radius * 2, radius * 2));
                        g.setStroke(new BasicStroke((float) Math.max(1, cell * 0.045)));
                        double ring = cell * 0.28;
                        g.draw(new Ellipse2D.Double(cx - ring, cy - ring, ring * 2, ring * 2));
                    } else {
                        double radius = cell * 0.068;
                        g.setColor(PELLET);
                        g.fill(new Ellipse2D.Double(cx - radius, cy - radius, radius * 2, radius * 2));
                    }
                }
            }

            // Bonus Fruit
            if (model.fruitLeft > 0) {
                double fx = ArcadeModel.FRUIT_SPOT.col * cell;
                double fy = ArcadeModel.FRUIT_SPOT.row * cell;
                double pulse = simpleMotion ? 1.0 : (0.94 + 0.06 * Math.sin(phase * 7));
                drawFruit(g, fx + cell * 0.14, fy + cell * 0.14, cell * 0.72 * pulse, model.level);
                double frac = Math.max(0.0, Math.min(1.0, model.fruitLeft / ArcadeModel.FRUIT_SECONDS));
                g.setColor(withAlpha(AMBER, 170));
                g.setStroke(new BasicStroke((float) Math.max(1.2, cell * 0.05)));
                g.draw(new Arc2D.Double(fx + cell * 0.06, fy + cell * 0.06, cell * 0.88, cell * 0.88,
                        90, 360 * frac, Arc2D.OPEN));
            }

            // Top exit gate
            g.setColor(model.remaining == 0 ? MINT : MUTED);
            g.setStroke(new BasicStroke((float) Math.max(2, cell * 0.09), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            double gateX = model.exit.col * cell;
            if (model.remaining == 0) {
                g.setColor(withAlpha(MINT, 55));
                g.fill(new Ellipse2D.Double(gateX + cell * 0.1, cell * 0.95, cell * 0.8, cell * 0.8));
                g.setColor(MINT);
                Path2D arrow = new Path2D.Double();
                arrow.moveTo(gateX + cell * 0.23, cell * 1.50);
                arrow.lineTo(gateX + cell * 0.50, cell * 1.24);
                arrow.lineTo(gateX + cell * 0.77, cell * 1.50);
                g.draw(arrow);
            } else {
                g.draw(new Line2D.Double(gateX + cell * 0.16, cell * 1.14, gateX + cell * 0.84, cell * 1.14));
            }
            g.setFont(BOLD.deriveFont((float) Math.max(10, cell * 0.34)));
            centerText(g, "EXIT", gateX + cell / 2, cell * 0.76);

            // Ghost paths overlay
            if (showGhostPaths && model.powerLeft <= 0) {
                for (ArcadeModel.Ghost ghost : model.ghosts) {
                    if (ghost.releaseLeft > 0 || ghost.lastSearch == null || ghost.lastSearch.path.size() < 2) continue;
                    Color gc = withAlpha(GHOST_COLORS[ghost.index], 150);
                    drawDashedRoute(g, ghost.lastSearch.path, cell, gc, 0.075f);
                    PacManGame.Position target = ghost.lastSearch.path.get(ghost.lastSearch.path.size() - 1);
                    g.setColor(gc);
                    g.setStroke(new BasicStroke((float) Math.max(1.4, cell * 0.05)));
                    g.draw(new Ellipse2D.Double((target.col + 0.25) * cell, (target.row + 0.25) * cell, cell * 0.5, cell * 0.5));
                }
            }

            // Autopilot route
            if (model.autopilot && model.autoRoute != null && model.autoRoute.size() >= 2) {
                drawDashedRoute(g, model.autoRoute, cell, withAlpha(MINT, 210), 0.095f);
            }

            // Hint route
            if (hint != null && hintLeft > 0 && hint.found) {
                Color hc = colorFor(hint.algorithm);
                drawRoute(g, hint.path, cell, withAlpha(hc, 85), 0.19f);
                drawRoute(g, hint.path, cell, hc, 0.10f);
            }

            // Particles
            for (Particle p : particles) {
                int alpha = Math.max(0, Math.min(255, (int) Math.round(230 * (p.life / p.maxLife))));
                g.setColor(withAlpha(p.color, alpha));
                if (p.ring) {
                    double r = (1.0 - p.life / p.maxLife + 0.2) * p.size * cell;
                    g.setStroke(new BasicStroke((float) Math.max(1.2, cell * 0.06)));
                    g.draw(new Ellipse2D.Double(p.x * cell - r, p.y * cell - r, r * 2, r * 2));
                } else {
                    double r = p.size * cell * 0.5;
                    g.fill(new Ellipse2D.Double(p.x * cell - r, p.y * cell - r, r * 2, r * 2));
                }
            }

            // Ghosts
            for (ArcadeModel.Ghost ghost : model.ghosts) {
                Color color = model.powerLeft > 0 ? FRIGHTENED : GHOST_COLORS[ghost.index];
                if (model.powerLeft > 0 && model.powerLeft < 2 && !simpleMotion && ((int) (model.powerLeft * 5)) % 2 == 0) color = INK;
                drawGhost(g, (ghost.x() + 0.1) * cell, (ghost.y() + 0.1) * cell, cell * 0.8, color,
                        model.powerLeft > 0, ghost.direction, phase);
            }

            // Pac-Man
            boolean visible = simpleMotion || model.immunityLeft <= 0 || ((int) (model.elapsed * 7)) % 2 == 0;
            if (visible || model.state != ArcadeModel.State.RUNNING) {
                double angle = simpleMotion ? 30 : 12 + 25 * (0.5 + 0.5 * Math.sin(phase * 28));
                double facing = model.player.direction == ArcadeModel.Direction.LEFT ? 180
                        : model.player.direction == ArcadeModel.Direction.UP ? 90
                        : model.player.direction == ArcadeModel.Direction.DOWN ? 270 : 0;
                double diameter = cell * 0.88;
                drawPacMan(g, (model.player.x() + 0.5) * cell - diameter / 2,
                        (model.player.y() + 0.5) * cell - diameter / 2, diameter, facing, angle, YELLOW);
            }

            // Floating bonus text
            if (model.rewardLeft > 0 && model.rewardAt != null && model.state == ArcadeModel.State.RUNNING) {
                g.setColor(YELLOW);
                g.setFont(BOLD.deriveFont((float) Math.max(12, cell * 0.44)));
                double textWidth = g.getFontMetrics().stringWidth(model.rewardText);
                double rewardX = Math.max(textWidth / 2 + 4, Math.min(cell * size - textWidth / 2 - 4, (model.rewardAt.col + 0.5) * cell));
                double lift = simpleMotion ? 0 : (1 - model.rewardLeft) * cell * 0.45;
                double rewardY = Math.max(cell * 1.4, (model.rewardAt.row + 0.05) * cell - lift);
                centerText(g, model.rewardText, rewardX, rewardY);
            }

            if (model.state != ArcadeModel.State.RUNNING) paintState(g, cell * size, cell);

            if (hasFocus()) {
                g.setColor(withAlpha(accent, 190));
                g.setStroke(new BasicStroke(2));
                g.draw(new RoundRectangle2D.Double(1, 1, cell * size - 2, cell * size - 2, cell * 0.4, cell * 0.4));
            } else {
                g.setColor(BORDER);
                g.setStroke(new BasicStroke(1));
                g.draw(new RoundRectangle2D.Double(0.5, 0.5, cell * size - 1, cell * size - 1, cell * 0.4, cell * 0.4));
            }
            g.dispose();
        }

        private void paintState(Graphics2D g, double side, double cell) {
            boolean cleared = model.state == ArcadeModel.State.WON;
            boolean gameOver = model.state == ArcadeModel.State.GAME_OVER;
            String title;
            String subtitle;
            switch (model.state) {
                case PAUSED: title = "PAUSED"; subtitle = "Your chase can wait. Space to resume."; break;
                case LIFE_LOST: title = "CAUGHT!"; subtitle = "Score and pellets saved. Get ready."; break;
                case WON: title = "LEVEL CLEAR"; subtitle = "Exit bonus +1,000 · Total " + model.totalScore(); break;
                case GAME_OVER: title = "GAME OVER"; subtitle = "Level " + model.level + " · Final " + model.totalScore()
                        + (model.fruitsEaten > 0 ? " · Fruits " + model.fruitsEaten : ""); break;
                default: title = "READY!"; subtitle = "Level " + model.level + " · " + model.maze.name;
            }
            double width = Math.min(side - cell * 2, 480);
            double height = cleared ? 248 : gameOver ? 176 : 152;
            double x = (side - width) / 2;
            double y = (side - height) / 2;
            g.setColor(new Color(4, 6, 14, 155));
            g.fill(new Rectangle2D.Double(0, 0, side, side));
            g.setColor(SURFACE);
            g.fill(new RoundRectangle2D.Double(x, y, width, height, 16, 16));
            g.setColor(cleared ? MINT : gameOver ? GHOST_COLORS[0] : new Color(model.maze.accentRgb));
            g.setStroke(new BasicStroke(1.8f));
            g.draw(new RoundRectangle2D.Double(x, y, width, height, 16, 16));

            g.setColor(YELLOW);
            fitCenteredText(g, title, PIXEL.deriveFont(22f), side / 2, y + 44, width - 32);
            g.setColor(INK);
            fitCenteredText(g, subtitle, BODY, side / 2, y + 74, width - 32);
            if (cleared) {
                ArcadeMaps.Maze nextMaze = ArcadeMaps.forLevel(model.level + 1);
                double previewSize = 100;
                Graphics2D preview = (Graphics2D) g.create();
                preview.translate(side / 2 - 128, y + 94);
                paintArcadeWalls(preview, nextWalls, previewSize / ArcadeMaps.SIZE, new Color(nextMaze.accentRgb));
                preview.dispose();
                double textX = side / 2 - 6;
                g.setColor(MUTED);
                g.setFont(BODY);
                g.drawString("Up next · Level " + (model.level + 1), (float) textX, (float) (y + 118));
                g.setColor(INK);
                g.setFont(BOLD.deriveFont(19f));
                g.drawString(nextMaze.name, (float) textX, (float) (y + 146));
                g.setColor(MUTED);
                g.setFont(SMALL);
                g.drawString("Score + lives carry over", (float) textX, (float) (y + 170));
            } else if (gameOver) {
                g.setColor(MUTED);
                fitCenteredText(g, "High score: " + highScore + " · Press R to reset", SMALL, side / 2, y + 105, width - 32);
            }
            String action = cleared ? "Space to enter the next maze"
                    : model.state == ArcadeModel.State.READY ? "Arrow keys or Space to start"
                    : model.state == ArcadeModel.State.GAME_OVER ? "Space to play again · R to reset" : "";
            if (!action.isEmpty()) {
                g.setColor(YELLOW);
                fitCenteredText(g, action, BOLD, side / 2, y + height - 22, width - 32);
            }
        }
    }

    final class SearchPage extends JPanel {
        final JComboBox<String> sizes = new JComboBox<>(new String[] {"Arcade · 21×21", "5×5", "10×10", "20×20", "30×30", "50×50"});
        final JSpinner speed = new JSpinner(new SpinnerNumberModel(5, 1, 60, 1));
        final PillToggle modeToggle = new PillToggle("Start → Goal (5)", "Collect Fruits → Goal (3)");
        final PillToggle viewToggle = new PillToggle("Race All", "Compare 2");
        final JComboBox<String> leftAlgoCombo = new JComboBox<>();
        final JComboBox<String> rightAlgoCombo = new JComboBox<>();
        final JPanel compareSelectors = panel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        final ArcadeButton newMazeBtn = new ArcadeButton("New maze", ButtonStyle.SECONDARY, this::newMaze);
        final ArcadeButton animate = new ArcadeButton("Animate", ButtonStyle.GOLD, this::animateSearches);

        final Map<String, SearchCanvas> raceCanvases = new LinkedHashMap<>();
        final SearchCanvas leftCanvas = new SearchCanvas("BFS", true);
        final SearchCanvas rightCanvas = new SearchCanvas("A*", false);
        final SearchCanvas bfsCanvasProxy;
        final SearchCanvas starCanvasProxy;

        final CardLayout viewCards = new CardLayout();
        final JPanel canvasHost = panel(viewCards);
        final JPanel raceHost = panel(new BorderLayout());
        final JPanel compareHost = panel(new GridLayout(1, 2, 16, 0));

        final JLabel summary = label("", MUTED, SMALL);
        final JLabel explainLeft = label("", MUTED, SMALL);
        final JLabel explainRight = label("", MUTED, SMALL);

        PacManGame.GameMap searchMap;
        PacManGame.Position start;
        PacManGame.Position goal;
        List<PacManGame.Position> tourItems = java.util.Collections.emptyList();
        boolean tourMode;
        boolean compareMode;
        String focusedAlgorithm = "BFS";
        int revealed;
        boolean playing;
        long seed = 2026;
        long lastAdvance;
        private boolean syncingCombos;

        SearchPage() {
            super(new BorderLayout(0, 10));
            setBackground(GROUND);

            for (String algo : PacManGame.PATH_ALGORITHMS) {
                SearchCanvas canvas = new SearchCanvas(algo, false);
                canvas.addMouseListener(new MouseAdapter() {
                    @Override public void mousePressed(MouseEvent e) {
                        focusedAlgorithm = algo;
                        sync();
                    }
                });
                raceCanvases.put(algo, canvas);
            }
            for (String algo : PacManGame.TOUR_ALGORITHMS) {
                SearchCanvas canvas = new SearchCanvas(algo, false);
                canvas.addMouseListener(new MouseAdapter() {
                    @Override public void mousePressed(MouseEvent e) {
                        focusedAlgorithm = algo;
                        sync();
                    }
                });
                raceCanvases.put(algo, canvas);
            }
            bfsCanvasProxy = raceCanvases.get("BFS");
            starCanvasProxy = raceCanvases.get("A*");

            JPanel top = cardPanel(new BorderLayout(0, 8), 10, 14);
            JPanel headRow = panel(new BorderLayout(12, 0));
            headRow.setOpaque(false);
            headRow.add(label("Watch the algorithms work.", INK, BOLD.deriveFont(20f)), BorderLayout.WEST);
            headRow.add(label("Compare BFS & A* against extra algorithms on identical mazes.", MUTED, SMALL), BorderLayout.EAST);
            top.add(headRow, BorderLayout.NORTH);

            JPanel controls = panel(new GridLayout(2, 1, 0, 8));
            controls.setOpaque(false);

            JPanel row1 = panel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            row1.setOpaque(false);
            modeToggle.onSelect(idx -> setMode(idx == 1));
            row1.add(modeToggle);
            viewToggle.onSelect(idx -> setCompareMode(idx == 1));
            row1.add(viewToggle);
            row1.add(label("Playfield", MUTED, SMALL_BOLD));
            styleCombo(sizes, 146, 34);
            sizes.addActionListener(event -> prepare());
            row1.add(sizes);
            newMazeBtn.setPreferredSize(new Dimension(102, 34));
            row1.add(newMazeBtn);
            controls.add(row1);

            JPanel row2 = panel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            row2.setOpaque(false);
            animate.setPreferredSize(new Dimension(112, 34));
            ArcadeButton stepBtn = new ArcadeButton("Step", ButtonStyle.SECONDARY, this::stepSearches);
            stepBtn.setPreferredSize(new Dimension(74, 34));
            ArcadeButton showBtn = new ArcadeButton("Show paths", ButtonStyle.SECONDARY, this::showPaths);
            showBtn.setPreferredSize(new Dimension(108, 34));
            ArcadeButton resetBtn = new ArcadeButton("Reset", ButtonStyle.SECONDARY, this::prepare);
            resetBtn.setPreferredSize(new Dimension(78, 34));
            row2.add(animate);
            row2.add(stepBtn);
            row2.add(showBtn);
            row2.add(resetBtn);
            row2.add(label("Cells/frame", MUTED, SMALL));
            styleSpinner(speed, 56, 32);
            row2.add(speed);

            compareSelectors.setOpaque(false);
            styleCombo(leftAlgoCombo, 120, 32);
            styleCombo(rightAlgoCombo, 120, 32);
            leftAlgoCombo.addActionListener(e -> {
                if (!syncingCombos) prepareCompare();
            });
            rightAlgoCombo.addActionListener(e -> {
                if (!syncingCombos) prepareCompare();
            });
            compareSelectors.add(label("Left", MUTED, SMALL));
            compareSelectors.add(leftAlgoCombo);
            compareSelectors.add(label("Right", MUTED, SMALL));
            compareSelectors.add(rightAlgoCombo);
            compareSelectors.setVisible(false);
            row2.add(compareSelectors);

            controls.add(row2);
            top.add(controls, BorderLayout.CENTER);
            add(top, BorderLayout.NORTH);

            compareHost.add(leftCanvas);
            compareHost.add(rightCanvas);
            canvasHost.add(raceHost, "RACE");
            canvasHost.add(compareHost, "COMPARE");
            add(canvasHost, BorderLayout.CENTER);

            JPanel notes = cardPanel(new BorderLayout(0, 6), 8, 14);
            notes.add(summary, BorderLayout.NORTH);
            JPanel explanations = panel(new GridLayout(1, 2, 16, 0));
            explanations.setOpaque(false);
            explanations.add(explainLeft);
            explanations.add(explainRight);
            notes.add(explanations, BorderLayout.CENTER);
            add(notes, BorderLayout.SOUTH);

            populateAlgoCombos();
            rebuildRaceGrid();
            prepare();
        }

        void setMode(boolean tour) {
            if (this.tourMode == tour) return;
            this.tourMode = tour;
            modeToggle.setSelectedIndex(tour ? 1 : 0);
            focusedAlgorithm = tour ? PacManGame.TOUR_ALGORITHMS[0] : PacManGame.PATH_ALGORITHMS[0];
            populateAlgoCombos();
            rebuildRaceGrid();
            prepare();
        }

        void setCompareMode(boolean compare) {
            if (this.compareMode == compare) return;
            this.compareMode = compare;
            viewToggle.setSelectedIndex(compare ? 1 : 0);
            compareSelectors.setVisible(compare);
            viewCards.show(canvasHost, compare ? "COMPARE" : "RACE");
            prepare();
        }

        SearchCanvas canvasFor(String algorithm) {
            return raceCanvases.get(algorithm);
        }

        private void populateAlgoCombos() {
            syncingCombos = true;
            leftAlgoCombo.removeAllItems();
            rightAlgoCombo.removeAllItems();
            String[] pool = tourMode ? PacManGame.TOUR_ALGORITHMS : PacManGame.PATH_ALGORITHMS;
            for (String algo : pool) {
                leftAlgoCombo.addItem(algo);
                rightAlgoCombo.addItem(algo);
            }
            leftAlgoCombo.setSelectedIndex(0);
            rightAlgoCombo.setSelectedIndex(pool.length > 1 ? 1 : 0);
            syncingCombos = false;
        }

        private void rebuildRaceGrid() {
            raceHost.removeAll();
            if (!tourMode) {
                JPanel grid = panel(new GridLayout(2, 1, 0, 10));
                JPanel topRow = panel(new GridLayout(1, 3, 12, 0));
                topRow.add(raceCanvases.get("BFS"));
                topRow.add(raceCanvases.get("A*"));
                topRow.add(raceCanvases.get("Bi-BFS"));
                JPanel botRow = panel(new GridLayout(1, 2, 12, 0));
                botRow.add(raceCanvases.get("DFS"));
                botRow.add(raceCanvases.get("Greedy"));
                grid.add(topRow);
                grid.add(botRow);
                raceHost.add(grid, BorderLayout.CENTER);
            } else {
                JPanel row = panel(new GridLayout(1, 3, 12, 0));
                for (String algo : PacManGame.TOUR_ALGORITHMS) {
                    row.add(raceCanvases.get(algo));
                }
                raceHost.add(row, BorderLayout.CENTER);
            }
            raceHost.revalidate();
            raceHost.repaint();
        }

        void newMaze() {
            if (sizes.getSelectedIndex() == 0) return;
            seed++;
            prepare();
        }

        void prepare() {
            playing = false;
            revealed = 0;
            boolean arcade = sizes.getSelectedIndex() == 0;
            newMazeBtn.setEnabled(!arcade);
            if (arcade) {
                searchMap = model.map;
                start = model.player.position();
                goal = model.exit;
                tourItems = model.tourTargets();
            } else {
                int[] values = {5, 10, 20, 30, 50};
                searchMap = model.engine.generateMap(values[sizes.getSelectedIndex() - 1], seed);
                start = searchMap.start;
                goal = searchMap.goal;
                tourItems = searchMap.items;
            }
            if (!tourMode) {
                for (String algo : PacManGame.PATH_ALGORITHMS) {
                    raceCanvases.get(algo).setAlgorithmResult(algo,
                            model.engine.measureSearch(algo, searchMap, start, goal), false);
                }
            } else {
                for (String algo : PacManGame.TOUR_ALGORITHMS) {
                    raceCanvases.get(algo).setAlgorithmResult(algo,
                            model.engine.measureTour(algo, searchMap, start, goal, tourItems), true);
                }
            }
            prepareCompare();
        }

        private void prepareCompare() {
            if (searchMap == null) return;
            playing = false;
            revealed = 0;
            String leftAlgo = (String) leftAlgoCombo.getSelectedItem();
            String rightAlgo = (String) rightAlgoCombo.getSelectedItem();
            if (leftAlgo == null || rightAlgo == null) return;
            if (tourMode) {
                leftCanvas.setAlgorithmResult(leftAlgo, model.engine.measureTour(leftAlgo, searchMap, start, goal, tourItems), true);
                rightCanvas.setAlgorithmResult(rightAlgo, model.engine.measureTour(rightAlgo, searchMap, start, goal, tourItems), true);
            } else {
                leftCanvas.setAlgorithmResult(leftAlgo, model.engine.measureSearch(leftAlgo, searchMap, start, goal), false);
                rightCanvas.setAlgorithmResult(rightAlgo, model.engine.measureSearch(rightAlgo, searchMap, start, goal), false);
            }
            String modeNote = tourMode
                    ? "Collect all " + tourItems.size() + " items then reach G. Solid = optimal tour."
                    : "Same S and G. Click any card in Race All to inspect its explanation below.";
            summary.setText(modeNote + " Single-run timings are illustrative; use Results for warmed-up 5-run averages.");
            sync();
        }

        void animateSearches() {
            if (revealed >= expansionLimit()) revealed = 0;
            playing = !playing;
            sync();
        }

        void advance() {
            if (!playing || System.nanoTime() - lastAdvance < 45_000_000) return;
            lastAdvance = System.nanoTime();
            advanceCells((Integer) speed.getValue());
            if (revealed >= expansionLimit()) playing = false;
            sync();
        }

        int expansionLimit() {
            int max = 0;
            if (compareMode) {
                if (leftCanvas.result != null) max = Math.max(max, leftCanvas.result.visitedCells);
                if (rightCanvas.result != null) max = Math.max(max, rightCanvas.result.visitedCells);
                return max;
            }
            String[] pool = tourMode ? PacManGame.TOUR_ALGORITHMS : PacManGame.PATH_ALGORITHMS;
            for (String algo : pool) {
                PacManGame.SearchResult r = raceCanvases.get(algo).result;
                if (r != null) max = Math.max(max, r.visitedCells);
            }
            return max;
        }

        void advanceCells(int cells) {
            revealed = (int) Math.min(expansionLimit(), Math.max(0L, (long) revealed) + Math.max(0, cells));
        }

        void stepSearches() { playing = false; advanceCells(1); sync(); }
        void showPaths() { playing = false; revealed = expansionLimit(); sync(); }

        void sync() {
            animate.setText(playing ? "Pause" : "Animate");
            if (compareMode) {
                leftCanvas.repaint();
                rightCanvas.repaint();
                if (leftCanvas.result != null && rightCanvas.result != null) {
                    explainLeft.setText(formatInfoHtml(leftCanvas.algorithmName));
                    explainRight.setText(formatInfoHtml(rightCanvas.algorithmName));
                }
            } else {
                String[] pool = tourMode ? PacManGame.TOUR_ALGORITHMS : PacManGame.PATH_ALGORITHMS;
                for (String algo : pool) raceCanvases.get(algo).repaint();
                explainLeft.setText(formatInfoHtml(focusedAlgorithm));
                String legendHtml = tourMode
                        ? "<html><div style='color:#9AA6C5'><b>Collect-All-Fruits Planners (Outside BFS &amp; A*):</b><br>"
                        + "<span style='color:#FF535B'>Backtracking + B&amp;B</span> &amp; <span style='color:#C084FC'>Held-Karp DP</span> guarantee exact shortest tours; "
                        + "<span style='color:#FF9F43'>Greedy NN</span> picks nearest fruit greedily.</div></html>"
                        : "<html><div style='color:#9AA6C5'><b>Legend:</b> Cyan dot <b>S</b> = Start · Gold dot <b>G</b> = Goal · "
                        + "<span style='color:#4ADE80'>OPTIMAL</span> = shortest path · <span style='color:#FF9F43'>NON-OPTIMAL</span> = trade-off demo.<br>"
                        + "Includes <b>BFS</b> &amp; <b>A*</b> plus 3 extra algorithms (<b>DFS</b>, <b>Greedy</b>, <b>Bi-BFS</b>).</div></html>";
                explainRight.setText(legendHtml);
            }
        }

        private String formatInfoHtml(String algo) {
            PacManGame.AlgorithmInfo info = PacManGame.info(algo);
            String hex = PacManGame.hexColor(algo);
            return "<html><div><b style='color:" + hex + "'>" + info.title + "</b> "
                    + "<span style='color:#9AA6C5'>(" + info.paradigm + ")</span><br>"
                    + "<span style='color:#F3F6FF'>" + info.whySelected + "</span><br>"
                    + "<span style='color:#9AA6C5'>" + info.structure + " · Time " + info.time
                    + " · Space " + info.space + " · " + (info.optimal ? "Optimal" : "Non-optimal") + "</span></div></html>";
        }

        final class SearchCanvas extends JPanel {
            String algorithmName;
            boolean isTour;
            final boolean fixedCompareSlot;
            PacManGame.SearchResult result;

            SearchCanvas(String name, boolean fixedCompareSlot) {
                this.algorithmName = name;
                this.fixedCompareSlot = fixedCompareSlot;
                setBackground(SURFACE);
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                getAccessibleContext().setAccessibleName(name + " search visualization");
            }

            void setAlgorithmResult(String algo, PacManGame.SearchResult result, boolean isTour) {
                this.algorithmName = algo;
                this.result = result;
                this.isTour = isTour;
                getAccessibleContext().setAccessibleName(algo + " search visualization");
            }

            @Override protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                if (result == null || searchMap == null) return;
                Graphics2D g = quality(graphics);
                int w = getWidth();
                int h = getHeight();
                Color accent = colorFor(algorithmName);
                PacManGame.AlgorithmInfo info = PacManGame.info(algorithmName);
                boolean focused = !compareMode && algorithmName.equals(focusedAlgorithm);

                // Card frame
                g.setColor(SURFACE);
                g.fill(new RoundRectangle2D.Double(1, 1, w - 2, h - 2, 12, 12));
                g.setColor(focused ? accent : BORDER);
                g.setStroke(new BasicStroke(focused ? 1.8f : 1.0f));
                g.draw(new RoundRectangle2D.Double(1, 1, w - 2, h - 2, 12, 12));

                // Header row
                g.setColor(accent);
                g.fill(new Ellipse2D.Double(14, 15, 10, 10));
                g.setColor(INK);
                g.setFont(BOLD.deriveFont(16f));
                g.drawString(algorithmName, 30, 26);

                // Optimal badge
                String badge = info.optimal ? "OPTIMAL" : "NON-OPTIMAL";
                Color badgeColor = info.optimal ? MINT : AMBER;
                g.setFont(SMALL_BOLD.deriveFont(10.5f));
                FontMetrics fm = g.getFontMetrics();
                int bw = fm.stringWidth(badge) + 14;
                int bx = w - bw - 12;
                if (bx > 105) {
                    g.setColor(withAlpha(badgeColor, 34));
                    g.fill(new RoundRectangle2D.Double(bx, 11, bw, 19, 10, 10));
                    g.setColor(withAlpha(badgeColor, 160));
                    g.draw(new RoundRectangle2D.Double(bx, 11, bw, 19, 10, 10));
                    g.setColor(badgeColor);
                    g.drawString(badge, bx + 7, 24);
                }

                // Subheader
                int shown = Math.min(revealed, result.visitedCells);
                g.setColor(MUTED);
                g.setFont(SMALL);
                String pathStr = result.found ? ("Path " + result.pathLength() + " moves") : "Unreachable";
                g.drawString("Visited " + shown + " / " + result.visitedCells + "   ·   " + pathStr, 14, 46);

                // Grid
                double topPad = 56;
                double botPad = 34;
                double cell = Math.max(1.0, Math.min((w - 24.0) / searchMap.size, (h - topPad - botPad) / searchMap.size));
                double ox = (w - cell * searchMap.size) / 2;
                double oy = topPad + (h - topPad - botPad - cell * searchMap.size) / 2;
                g.translate(ox, oy);
                drawWalls(g, searchMap, cell, false);

                // Wave-gradient visited shading
                double inset = Math.min(0.9, cell * 0.08);
                for (int i = 0; i < shown; i++) {
                    PacManGame.Position pos = result.expansionOrder.get(i);
                    double recency = shown <= 1 ? 1.0 : (double) i / (shown - 1);
                    int alpha = (i == shown - 1 && revealed < result.visitedCells) ? 235 : (int) (95 + 100 * recency);
                    g.setColor(withAlpha(accent, alpha));
                    g.fill(new Rectangle2D.Double(pos.col * cell + inset, pos.row * cell + inset,
                            cell - inset * 2, cell - inset * 2));
                }

                // Collectible items in Tour mode
                if (isTour) {
                    for (PacManGame.Position item : tourItems) {
                        double r = Math.max(2.0, cell * 0.25);
                        g.setColor(AMBER);
                        g.fill(new Ellipse2D.Double((item.col + 0.5) * cell - r, (item.row + 0.5) * cell - r, r * 2, r * 2));
                    }
                }

                // Final path once all expansions revealed
                if (revealed >= result.visitedCells && result.found) {
                    drawRoute(g, result.path, cell, withAlpha(GROUND, 210), 0.22f);
                    drawRoute(g, result.path, cell, YELLOW, 0.12f);
                    if (isTour) {
                        for (int idx = 0; idx < result.itemOrder.size(); idx++) {
                            PacManGame.Position item = result.itemOrder.get(idx);
                            if (cell >= 10) {
                                g.setColor(GROUND);
                                g.setFont(BOLD.deriveFont((float) Math.max(8, cell * 0.42)));
                                centerText(g, Integer.toString(idx + 1), (item.col + 0.5) * cell, (item.row + 0.65) * cell);
                            }
                        }
                    }
                }

                drawEndpoint(g, start, cell, CYAN, "S");
                drawEndpoint(g, goal, cell, YELLOW, "G");
                g.translate(-ox, -oy);

                // Footer stats
                g.setFont(SMALL.deriveFont(11.5f));
                g.setColor(MUTED);
                String memStr = result.allocatedBytes < 0 ? "N/A"
                        : String.format(Locale.US, "%.2f KiB", result.allocatedBytes / 1024.0);
                String extra = isTour
                        ? ("States " + result.searchStates)
                        : ((w < 300 ? "F:" : "Frontier ") + result.peakFrontier);
                String footerText = String.format(Locale.US, "%.4f ms  ·  %s  ·  %s",
                        result.elapsedNanos / 1_000_000.0, memStr, extra);
                g.drawString(footerText, 14, h - 12);
                g.dispose();
            }
        }
    }

    final class ResultsPage extends JPanel {
        final ResultTable tableModel = new ResultTable();
        final JTable table = new JTable(tableModel);
        final MultiChart leftChart = new MultiChart(true, true);
        final MultiChart rightChart = new MultiChart(false, true);
        final PillToggle modeToggle = new PillToggle("Start → Goal (5)", "Collect Fruits → Goal (3)");
        final PillToggle chartMetricToggle = new PillToggle("Time & Memory", "Visited & Path");
        final ArcadeButton run = new ArcadeButton("Run performance tests", ButtonStyle.GOLD, this::runBenchmarks);
        final ArcadeButton export = new ArcadeButton("Export CSV + SVG", ButtonStyle.SECONDARY, this::exportResults);
        final JLabel message = label("Run benchmarks to collect 200 real measurements across all 8 algorithms and 5 maze sizes.", MUTED, SMALL);
        final JProgressBar progress = new JProgressBar(0, 100);
        PacManGame.BenchmarkReport report;
        boolean tourMode;
        boolean timeAndMemory = true;
        boolean busy;

        ResultsPage() {
            super(new BorderLayout(0, 12));
            setBackground(GROUND);

            JPanel header = cardPanel(new BorderLayout(0, 8), 10, 14);
            JPanel titleRow = panel(new BorderLayout(12, 0));
            titleRow.setOpaque(false);
            titleRow.add(label("Eight algorithms. Five sizes. Measured comparisons.", INK, BOLD.deriveFont(20f)), BorderLayout.WEST);
            titleRow.add(chartMetricToggle, BorderLayout.EAST);
            header.add(titleRow, BorderLayout.NORTH);

            JPanel actions = panel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            actions.setOpaque(false);
            modeToggle.onSelect(idx -> switchMode(idx == 1));
            chartMetricToggle.onSelect(idx -> switchChartMetric(idx == 0));
            actions.add(modeToggle);
            run.setPreferredSize(new Dimension(190, 36));
            actions.add(run);
            export.setPreferredSize(new Dimension(150, 36));
            export.setEnabled(false);
            actions.add(export);
            progress.setPreferredSize(new Dimension(150, 22));
            progress.setForeground(YELLOW);
            progress.setBackground(SURFACE_ALT);
            progress.setBorder(BorderFactory.createLineBorder(BORDER, 1));
            progress.setStringPainted(true);
            progress.setVisible(false);
            actions.add(progress);
            header.add(actions, BorderLayout.CENTER);
            header.add(message, BorderLayout.SOUTH);
            add(header, BorderLayout.NORTH);

            table.setRowHeight(26);
            table.setFont(SMALL);
            table.getTableHeader().setFont(SMALL_BOLD);
            table.getTableHeader().setReorderingAllowed(false);
            table.setBackground(SURFACE);
            table.setForeground(INK);
            table.setShowVerticalLines(false);
            table.setShowHorizontalLines(true);
            table.setGridColor(BORDER);
            applyTableRenderers();

            JScrollPane scroll = new JScrollPane(table);
            styleScrollPane(scroll, SURFACE);
            scroll.setPreferredSize(new Dimension(700, 280));

            JPanel data = new JPanel(new BorderLayout(0, 12)) {
                @Override public void doLayout() {
                    int height = Math.min(290, Math.max(165, getHeight() - 255));
                    if (scroll.getPreferredSize().height != height) scroll.setPreferredSize(new Dimension(700, height));
                    super.doLayout();
                }
            };
            data.setBackground(GROUND);
            data.add(scroll, BorderLayout.NORTH);

            JPanel charts = panel(new GridLayout(1, 2, 16, 0));
            charts.add(leftChart);
            charts.add(rightChart);
            data.add(charts, BorderLayout.CENTER);
            add(data, BorderLayout.CENTER);

            JPanel notes = panel(new GridLayout(2, 1, 0, 4));
            notes.add(label("5 measured runs per algorithm & size (200 trials total) · Warmed-up JVM · Same seeded map per size · Rotating order", MUTED, SMALL));
            notes.add(label("Solid line = guaranteed optimal · Dashed = non-optimal trade-off · Memory = JVM thread heap allocation (1 KiB = 1024 bytes).", MUTED, SMALL));
            add(notes, BorderLayout.SOUTH);
        }

        private void applyTableRenderers() {
            table.getColumnModel().getColumn(1).setCellRenderer(new DefaultTableCellRenderer() {
                @Override public Component getTableCellRendererComponent(JTable t, Object val, boolean sel, boolean foc, int r, int c) {
                    JLabel lbl = (JLabel) super.getTableCellRendererComponent(t, val, sel, foc, r, c);
                    String algo = val == null ? "" : val.toString();
                    lbl.setBackground(sel ? SURFACE_ALT : SURFACE);
                    lbl.setForeground(INK);
                    lbl.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 6));
                    lbl.setIcon(new Icon() {
                        @Override public int getIconWidth() { return 10; }
                        @Override public int getIconHeight() { return 10; }
                        @Override public void paintIcon(Component comp, Graphics g, int x, int y) {
                            Graphics2D g2 = quality(g);
                            g2.setColor(colorFor(algo));
                            g2.fill(new Ellipse2D.Double(x, y + 1, 8, 8));
                            g2.dispose();
                        }
                    });
                    lbl.setIconTextGap(7);
                    return lbl;
                }
            });
            table.getColumnModel().getColumn(2).setCellRenderer(new DefaultTableCellRenderer() {
                @Override public Component getTableCellRendererComponent(JTable t, Object val, boolean sel, boolean foc, int r, int c) {
                    JLabel lbl = (JLabel) super.getTableCellRendererComponent(t, val, sel, foc, r, c);
                    lbl.setHorizontalAlignment(JLabel.CENTER);
                    lbl.setBackground(sel ? SURFACE_ALT : SURFACE);
                    lbl.setForeground("Yes".equals(val) ? MINT : AMBER);
                    return lbl;
                }
            });
            DefaultTableCellRenderer numeric = new DefaultTableCellRenderer();
            numeric.setHorizontalAlignment(JLabel.RIGHT);
            for (int i = 3; i < table.getColumnCount(); i++) {
                table.getColumnModel().getColumn(i).setCellRenderer(numeric);
            }
        }

        void switchMode(boolean tour) {
            this.tourMode = tour;
            modeToggle.setSelectedIndex(tour ? 1 : 0);
            tableModel.setTourMode(tour);
            applyTableRenderers();
            refreshDataView();
        }

        void switchChartMetric(boolean timeAndMemory) {
            this.timeAndMemory = timeAndMemory;
            chartMetricToggle.setSelectedIndex(timeAndMemory ? 0 : 1);
            refreshDataView();
        }

        private void refreshDataView() {
            List<PacManGame.BenchmarkRow> activeRows = report == null
                    ? java.util.Collections.emptyList()
                    : (tourMode ? report.tourRows : report.rows);
            String[] activeAlgos = tourMode ? PacManGame.TOUR_ALGORITHMS : PacManGame.PATH_ALGORITHMS;
            tableModel.rows = activeRows;
            tableModel.fireTableDataChanged();
            leftChart.configure(timeAndMemory ? MultiChart.Kind.TIME : MultiChart.Kind.VISITED, activeAlgos, activeRows);
            rightChart.configure(timeAndMemory ? MultiChart.Kind.MEMORY : MultiChart.Kind.PATH, activeAlgos, activeRows);
        }

        void runBenchmarks() {
            if (busy) return;
            busy = true;
            run.setEnabled(false);
            export.setEnabled(false);
            progress.setVisible(true);
            progress.setValue(0);
            message.setText("Warming up the JVM, then measuring 200 searches across 8 algorithms and 5 sizes…");
            SwingWorker<PacManGame.BenchmarkReport, Void> worker = new SwingWorker<>() {
                @Override protected PacManGame.BenchmarkReport doInBackground() {
                    return new PacManGame().benchmark(this::setProgress);
                }
                @Override protected void done() {
                    try {
                        report = get();
                        refreshDataView();
                        message.setText("Complete: " + report.trialCount()
                                + " measured runs (" + report.rows.size() + " path rows, "
                                + report.tourRows.size() + " tour rows).");
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        message.setText("Tests interrupted. You can run them again.");
                    } catch (ExecutionException exception) {
                        message.setText("Tests failed: " + exception.getCause().getMessage());
                    } finally {
                        busy = false;
                        run.setEnabled(true);
                        export.setEnabled(report != null);
                        progress.setVisible(false);
                    }
                }
            };
            worker.addPropertyChangeListener(event -> {
                if (event.getPropertyName().equals("progress")) progress.setValue((Integer) event.getNewValue());
            });
            worker.execute();
        }

        void exportResults() {
            if (report == null || busy) return;
            busy = true;
            run.setEnabled(false);
            export.setEnabled(false);
            message.setText("Saving CSV tables and SVG graphs…");
            SwingWorker<List<String>, Void> worker = new SwingWorker<>() {
                @Override protected List<String> doInBackground() throws Exception {
                    return new PacManGame().exportReport(report);
                }
                @Override protected void done() {
                    try {
                        List<String> files = get();
                        message.setText("Saved " + files.size() + " CSV/SVG files in " + Paths.get(".").toAbsolutePath().normalize());
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        message.setText("Export interrupted. Try again.");
                    } catch (ExecutionException exception) {
                        message.setText("Could not save files: " + exception.getCause().getMessage());
                    } finally {
                        busy = false;
                        run.setEnabled(true);
                        export.setEnabled(true);
                    }
                }
            };
            worker.execute();
        }
    }

    static final class ResultTable extends AbstractTableModel {
        private static final String[] PATH_COLS = {"Size", "Algorithm", "Optimal", "Avg time (ms)", "Allocated (KiB)", "Visited", "Frontier", "Path (moves)"};
        private static final String[] TOUR_COLS = {"Size", "Algorithm", "Optimal", "Avg time (ms)", "Allocated (KiB)", "Visited", "States", "Path (moves)"};
        boolean tourMode;
        List<PacManGame.BenchmarkRow> rows = java.util.Collections.emptyList();

        void setTourMode(boolean tourMode) {
            if (this.tourMode != tourMode) {
                this.tourMode = tourMode;
                fireTableStructureChanged();
            }
        }

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return PATH_COLS.length; }
        @Override public String getColumnName(int column) { return (tourMode ? TOUR_COLS : PATH_COLS)[column]; }
        @Override public Object getValueAt(int row, int column) {
            PacManGame.BenchmarkRow value = rows.get(row);
            switch (column) {
                case 0: return value.size + "×" + value.size;
                case 1: return value.algorithm;
                case 2: return PacManGame.info(value.algorithm).optimal ? "Yes" : "No";
                case 3: return String.format(Locale.US, "%.6f", value.averageTimeMs);
                case 4: return Double.isNaN(value.averageMemoryKb) ? "N/A" : String.format(Locale.US, "%.3f", value.averageMemoryKb);
                case 5: return String.format(Locale.US, "%.0f", value.averageVisited);
                case 6: return String.format(Locale.US, "%.0f", value.extraValue());
                default: return value.pathLength;
            }
        }
    }

    static final class MultiChart extends JPanel {
        enum Kind { TIME, MEMORY, VISITED, PATH }
        Kind kind;
        String[] algorithms = PacManGame.PATH_ALGORITHMS;
        List<PacManGame.BenchmarkRow> rows = java.util.Collections.emptyList();

        MultiChart(boolean time, boolean initial) {
            this.kind = time ? Kind.TIME : Kind.MEMORY;
            setBackground(SURFACE);
            getAccessibleContext().setAccessibleName("Benchmark comparison graph");
        }

        void configure(Kind kind, String[] algorithms, List<PacManGame.BenchmarkRow> rows) {
            this.kind = kind;
            this.algorithms = algorithms;
            this.rows = rows;
            repaint();
        }

        private double valueOf(PacManGame.BenchmarkRow row) {
            switch (kind) {
                case TIME: return row.averageTimeMs;
                case MEMORY: return row.averageMemoryKb;
                case VISITED: return row.averageVisited;
                default: return row.pathLength;
            }
        }

        private String title() {
            switch (kind) {
                case TIME: return "Execution time · ms";
                case MEMORY: return "Heap allocation · KiB";
                case VISITED: return "Visited cells expanded";
                default: return "Path length · moves";
            }
        }

        private String formatTick(double v) {
            if (kind == Kind.TIME) return String.format(Locale.US, "%.3f", v);
            if (kind == Kind.MEMORY) return String.format(Locale.US, "%.1f", v);
            return String.format(Locale.US, "%.0f", v);
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = quality(graphics);
            int w = getWidth();
            int h = getHeight();
            g.setColor(SURFACE);
            g.fill(new RoundRectangle2D.Double(0, 0, w, h, 12, 12));
            g.setColor(BORDER);
            g.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, 12, 12));

            g.setColor(INK);
            g.setFont(BOLD.deriveFont(15f));
            g.drawString(title(), 16, 25);

            if (rows.isEmpty() || (kind == Kind.MEMORY && rows.stream().anyMatch(row -> Double.isNaN(row.averageMemoryKb)))) {
                g.setColor(MUTED);
                g.setFont(BODY);
                centerText(g, rows.isEmpty() ? "Run the tests to plot measured data."
                        : "Allocation counters unavailable on this JVM.", w / 2.0, h / 2.0);
                g.dispose();
                return;
            }

            // Compute wrapping legend rows
            g.setFont(SMALL.deriveFont(11f));
            FontMetrics fm = g.getFontMetrics();
            int left = 64;
            int right = w - 20;
            int lx = left;
            int ly = 44;
            int legendRows = 1;
            List<int[]> legendPos = new ArrayList<>();
            for (String algo : algorithms) {
                int itemW = 28 + fm.stringWidth(algo) + 14;
                if (lx + itemW > right && lx > left) {
                    lx = left;
                    ly += 18;
                    legendRows++;
                }
                legendPos.add(new int[] {lx, ly});
                lx += itemW;
            }

            int top = 46 + legendRows * 18 + 6;
            int bottom = h - 42;
            if (bottom - top < 40) { g.dispose(); return; }

            double max = rows.stream().mapToDouble(this::valueOf).max().orElse(1) * 1.15;
            if (max <= 0 || Double.isNaN(max)) max = 1;

            for (int i = 0; i <= 4; i++) {
                int y = bottom - (bottom - top) * i / 4;
                g.setColor(new Color(38, 46, 70));
                g.drawLine(left, y, right, y);
                g.setColor(MUTED);
                String tick = formatTick(max * i / 4);
                g.drawString(tick, left - fm.stringWidth(tick) - 8, y + 4);
            }

            for (int size : PacManGame.TEST_SIZES) {
                int x = left + (int) ((size - 5) / 45.0 * (right - left));
                g.setColor(MUTED);
                centerText(g, Integer.toString(size), x, bottom + 16);
            }
            centerText(g, "Input size N (N × N)", (left + right) / 2.0, h - 8);

            for (int a = 0; a < algorithms.length; a++) {
                String algo = algorithms[a];
                boolean optimal = PacManGame.info(algo).optimal;
                Color c = colorFor(algo);
                g.setColor(c);
                g.setStroke(optimal ? new BasicStroke(2.2f)
                        : new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0, new float[] {6, 4}, 0));
                Path2D line = new Path2D.Double();
                boolean first = true;
                for (PacManGame.BenchmarkRow row : rows) {
                    if (!row.algorithm.equals(algo)) continue;
                    double x = left + (row.size - 5) / 45.0 * (right - left);
                    double y = bottom - valueOf(row) / max * (bottom - top);
                    if (first) { line.moveTo(x, y); first = false; } else line.lineTo(x, y);
                    drawMarker(g, a, x, y);
                }
                g.draw(line);

                int[] lp = legendPos.get(a);
                g.drawLine(lp[0], lp[1] - 4, lp[0] + 20, lp[1] - 4);
                drawMarker(g, a, lp[0] + 10, lp[1] - 4);
                g.setColor(INK);
                g.drawString(algo, lp[0] + 25, lp[1]);
            }
            g.dispose();
        }

        private static void drawMarker(Graphics2D g, int index, double x, double y) {
            switch (index % 4) {
                case 0:
                    g.fill(new Ellipse2D.Double(x - 3.2, y - 3.2, 6.4, 6.4));
                    break;
                case 1:
                    g.fill(new Rectangle2D.Double(x - 3, y - 3, 6, 6));
                    break;
                case 2:
                    Path2D diamond = new Path2D.Double();
                    diamond.moveTo(x, y - 4);
                    diamond.lineTo(x + 4, y);
                    diamond.lineTo(x, y + 4);
                    diamond.lineTo(x - 4, y);
                    diamond.closePath();
                    g.fill(diamond);
                    break;
                default:
                    Path2D tri = new Path2D.Double();
                    tri.moveTo(x, y - 4);
                    tri.lineTo(x + 3.8, y + 3.2);
                    tri.lineTo(x - 3.8, y + 3.2);
                    tri.closePath();
                    g.fill(tri);
                    break;
            }
        }
    }

    final class GuidePage extends JPanel {
        GuidePage() {
            super(new BorderLayout(0, 12));
            setBackground(GROUND);

            JPanel content = new ScrollableColumn();
            content.setBorder(BorderFactory.createEmptyBorder(0, 0, 12, 8));

            JPanel intro = cardPanel(new BorderLayout(0, 6), 12, 16);
            intro.setAlignmentX(0);
            intro.add(label("Algorithm Selection, Complexity & Game Architecture", INK, BOLD.deriveFont(20f)), BorderLayout.NORTH);
            intro.add(wrapText("This remake implements the two suggested baselines (BFS and A* Search) plus six additional algorithms outside BFS & A*:\n"
                    + "• Point-to-point: DFS, Greedy Best-First, Bidirectional BFS   •   Collect-all-items: Backtracking + B&B, Held-Karp DP, Greedy NN.", MUTED, BODY), BorderLayout.CENTER);
            intro.setMaximumSize(new Dimension(Integer.MAX_VALUE, 124));
            content.add(intro);
            gap(content, 12);

            // Summary table
            List<String> allAlgos = new ArrayList<>();
            allAlgos.addAll(Arrays.asList(PacManGame.PATH_ALGORITHMS));
            allAlgos.addAll(Arrays.asList(PacManGame.TOUR_ALGORITHMS));
            String[] cols = {"Algorithm", "Category", "Paradigm", "Data Structure", "Worst-Case Time", "Auxiliary Space", "Optimal"};
            Object[][] data = new Object[allAlgos.size()][cols.length];
            for (int i = 0; i < allAlgos.size(); i++) {
                String a = allAlgos.get(i);
                PacManGame.AlgorithmInfo inf = PacManGame.info(a);
                data[i][0] = inf.name;
                data[i][1] = PacManGame.isTourAlgorithm(a) ? "Collect Fruits" : "Start → Goal";
                data[i][2] = inf.paradigm;
                data[i][3] = inf.structure;
                data[i][4] = inf.time;
                data[i][5] = inf.space;
                data[i][6] = inf.optimal ? "Yes" : "No";
            }
            JTable summaryTable = new JTable(data, cols) {
                @Override public boolean isCellEditable(int r, int c) { return false; }
            };
            summaryTable.setRowHeight(26);
            summaryTable.setFont(SMALL);
            summaryTable.getTableHeader().setFont(SMALL_BOLD);
            summaryTable.getTableHeader().setReorderingAllowed(false);
            summaryTable.setBackground(SURFACE);
            summaryTable.setForeground(INK);
            summaryTable.setGridColor(BORDER);
            summaryTable.setShowVerticalLines(false);
            summaryTable.setShowHorizontalLines(true);
            int[] colWidths = {95, 95, 200, 175, 130, 135, 62};
            for (int c = 0; c < colWidths.length; c++) {
                summaryTable.getColumnModel().getColumn(c).setPreferredWidth(colWidths[c]);
            }
            JPanel tableCard = cardPanel(new BorderLayout(0, 8), 12, 16);
            tableCard.add(label("Big-O Complexity Overview (V = N² grid cells, E ≤ 4V edges, K = collectible fruits)", INK, BOLD), BorderLayout.NORTH);
            JPanel tableHolder = new JPanel(new BorderLayout());
            tableHolder.setBackground(SURFACE);
            tableHolder.add(summaryTable.getTableHeader(), BorderLayout.NORTH);
            tableHolder.add(summaryTable, BorderLayout.CENTER);
            tableCard.add(tableHolder, BorderLayout.CENTER);
            tableCard.setAlignmentX(0);
            tableCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 282));
            content.add(tableCard);
            gap(content, 12);

            // 2-column explanation cards
            JPanel cardsGrid = panel(new GridLayout(4, 2, 12, 12));
            cardsGrid.setAlignmentX(0);
            String[] usage = {
                "Play (Blinky AI), Selectable Hint, Algorithms & Results",
                "Play (Pinky AI), Default Hint, Autopilot, Algorithms & Results",
                "Algorithms & Results (stack trade-off), Selectable Hint",
                "Play (Clyde AI), Selectable Hint, Algorithms & Results",
                "Play (Inky AI), Selectable Hint, Algorithms & Results",
                "Algorithms (Collect Fruits mode) & Results",
                "Algorithms (Collect Fruits mode) & Results",
                "Algorithms (Collect Fruits mode) & Results"
            };
            for (int i = 0; i < allAlgos.size(); i++) {
                String algo = allAlgos.get(i);
                PacManGame.AlgorithmInfo inf = PacManGame.info(algo);
                Color algoColor = colorFor(algo);
                JPanel card = cardPanel(new BorderLayout(0, 6), 10, 14);
                card.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 3, 0, 0, algoColor),
                        BorderFactory.createCompoundBorder(
                                BorderFactory.createLineBorder(BORDER, 1),
                                BorderFactory.createEmptyBorder(10, 12, 10, 12))));
                card.setPreferredSize(new Dimension(380, 152));

                JPanel titleRow = panel(new FlowLayout(FlowLayout.LEFT, 0, 0));
                titleRow.setOpaque(false);
                titleRow.add(label(inf.title, algoColor, BOLD));
                titleRow.add(label("  ·  " + inf.paradigm, MUTED, SMALL));
                card.add(titleRow, BorderLayout.NORTH);

                JTextArea bodyText = wrapText("How: " + inf.summary
                        + "\nWhy selected: " + inf.whySelected
                        + "\nUsed in: " + usage[i], MUTED, SMALL);
                card.add(bodyText, BorderLayout.CENTER);
                cardsGrid.add(card);
            }
            content.add(cardsGrid);
            gap(content, 12);

            JPanel defense = cardPanel(new BorderLayout(0, 6), 12, 16);
            defense.setAlignmentX(0);
            defense.add(label("Defense & Measurement Notes", YELLOW, BOLD), BorderLayout.NORTH);
            defense.add(wrapText(
                    "• Why BFS and A* agree on shortest path: Every grid step costs 1, and Manhattan distance |dr| + |dc| is admissible and consistent.\n"
                    + "• Why fewer visited cells does not guarantee lower time: A* maintains a PriorityQueue (O(log V) per push/pop), whereas BFS uses a constant-time ArrayDeque.\n"
                    + "• Memory measurement: Uses JVM ThreadMXBean.getCurrentThreadAllocatedBytes() to measure heap bytes allocated during search, not peak live heap.\n"
                    + "• OOP architecture: Rules live in ArcadeModel, mazes in ArcadeMaps, sound synthesis in ArcadeSound, shared engines in PacManGame, and Java2D rendering in PacManArcade.",
                    MUTED, SMALL), BorderLayout.CENTER);
            defense.setMaximumSize(new Dimension(Integer.MAX_VALUE, 130));
            content.add(defense);

            JScrollPane scroll = new JScrollPane(content);
            styleScrollPane(scroll, GROUND);
            scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            SwingUtilities.invokeLater(() -> scroll.getVerticalScrollBar().setValue(0));
            add(scroll, BorderLayout.CENTER);
        }
    }

    static final class ScrollableColumn extends JPanel implements javax.swing.Scrollable {
        ScrollableColumn() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBackground(GROUND);
        }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(java.awt.Rectangle r, int o, int d) { return 18; }
        @Override public int getScrollableBlockIncrement(java.awt.Rectangle r, int o, int d) { return 120; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    static JTextArea wrapText(String text, Color color, Font font) {
        JTextArea area = new JTextArea(text);
        area.setColumns(24);
        area.setMinimumSize(new Dimension(50, 20));
        area.setCaretPosition(0);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setEditable(false);
        area.setFocusable(false);
        area.setOpaque(false);
        area.setForeground(color);
        area.setFont(font);
        area.setBorder(BorderFactory.createEmptyBorder());
        return area;
    }

    static void drawWalls(Graphics2D g, PacManGame.GameMap map, double cell, boolean contours) {
        if (contours) {
            paintArcadeWalls(g, wallShape(map), cell, BLUE);
            return;
        }
        for (int r = 0; r < map.size; r++) {
            for (int c = 0; c < map.size; c++) {
                if (map.isWalkable(r, c)) continue;
                g.setColor(new Color(28, 39, 74));
                g.fill(new Rectangle2D.Double(c * cell, r * cell, cell, cell));
            }
        }
    }

    /** Merge tiles once, inset the contour, and round its corners without changing collisions. */
    static Shape wallShape(PacManGame.GameMap map) {
        Area raw = new Area();
        for (int row = 0; row < map.size; row++) {
            int col = 0;
            while (col < map.size) {
                if (map.isWalkable(row, col)) { col++; continue; }
                int from = col;
                while (col < map.size && !map.isWalkable(row, col)) col++;
                raw.add(new Area(new Rectangle2D.Double(from, row, col - from, 1)));
            }
        }
        Area inset = new Area(raw);
        inset.subtract(new Area(new BasicStroke(0.48f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(raw)));
        Area rounded = new Area(inset);
        rounded.add(new Area(new BasicStroke(0.20f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(inset)));
        rounded.intersect(raw);
        return rounded;
    }

    static void paintArcadeWalls(Graphics2D graphics, Shape walls, double cell, Color color) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.scale(cell, cell);
        g.setColor(withAlpha(color, 45));
        g.setStroke(new BasicStroke((float) Math.max(1.4 / cell, 0.16), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(walls);
        g.setColor(WALL_FILL);
        g.fill(walls);
        g.setColor(color);
        g.setStroke(new BasicStroke((float) Math.max(0.75 / cell, 0.075), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(walls);
        g.dispose();
    }

    static void drawFruit(Graphics2D g, double x, double y, double size, int level) {
        int kind = (level - 1) % 4;
        if (kind == 0) { // Cherry
            g.setColor(new Color(74, 222, 128));
            g.setStroke(new BasicStroke((float) Math.max(1.2, size * 0.10), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D stem = new Path2D.Double();
            stem.moveTo(x + size * 0.30, y + size * 0.62);
            stem.quadTo(x + size * 0.45, y + size * 0.12, x + size * 0.65, y + size * 0.12);
            stem.quadTo(x + size * 0.62, y + size * 0.38, x + size * 0.72, y + size * 0.65);
            g.draw(stem);
            g.setColor(new Color(255, 68, 92));
            g.fill(new Ellipse2D.Double(x + size * 0.12, y + size * 0.48, size * 0.40, size * 0.40));
            g.fill(new Ellipse2D.Double(x + size * 0.48, y + size * 0.52, size * 0.40, size * 0.40));
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(x + size * 0.21, y + size * 0.56, size * 0.10, size * 0.10));
            g.fill(new Ellipse2D.Double(x + size * 0.57, y + size * 0.60, size * 0.10, size * 0.10));
        } else if (kind == 1) { // Strawberry
            g.setColor(new Color(255, 76, 98));
            Path2D berry = new Path2D.Double();
            berry.moveTo(x + size * 0.50, y + size * 0.92);
            berry.curveTo(x + size * 0.10, y + size * 0.62, x + size * 0.12, y + size * 0.24, x + size * 0.50, y + size * 0.24);
            berry.curveTo(x + size * 0.88, y + size * 0.24, x + size * 0.90, y + size * 0.62, x + size * 0.50, y + size * 0.92);
            g.fill(berry);
            g.setColor(MINT);
            g.fill(new RoundRectangle2D.Double(x + size * 0.30, y + size * 0.14, size * 0.40, size * 0.16, 4, 4));
            g.setColor(YELLOW);
            g.fill(new Ellipse2D.Double(x + size * 0.35, y + size * 0.44, size * 0.08, size * 0.08));
            g.fill(new Ellipse2D.Double(x + size * 0.56, y + size * 0.48, size * 0.08, size * 0.08));
            g.fill(new Ellipse2D.Double(x + size * 0.45, y + size * 0.66, size * 0.08, size * 0.08));
        } else if (kind == 2) { // Orange
            g.setColor(new Color(255, 159, 67));
            g.fill(new Ellipse2D.Double(x + size * 0.14, y + size * 0.20, size * 0.72, size * 0.72));
            g.setColor(MINT);
            g.fill(new Ellipse2D.Double(x + size * 0.48, y + size * 0.08, size * 0.24, size * 0.15));
        } else { // Melon / Star Bonus
            g.setColor(MINT);
            g.fill(new Ellipse2D.Double(x + size * 0.12, y + size * 0.18, size * 0.76, size * 0.76));
            g.setColor(YELLOW);
            g.fill(new Ellipse2D.Double(x + size * 0.30, y + size * 0.36, size * 0.40, size * 0.40));
        }
    }

    static void drawPacMan(Graphics2D g, double x, double y, double size, double facing, double mouth, Color color) {
        g.setColor(color);
        g.fill(new Arc2D.Double(x, y, size, size, facing + mouth, 360 - mouth * 2, Arc2D.PIE));
        double eyeAngle = Math.toRadians(facing + 68);
        double eyeSize = size * 0.085;
        g.setColor(GROUND);
        g.fill(new Ellipse2D.Double(x + size / 2 + Math.cos(eyeAngle) * size * 0.27 - eyeSize / 2,
                y + size / 2 - Math.sin(eyeAngle) * size * 0.27 - eyeSize / 2, eyeSize, eyeSize));
    }

    static void drawGhost(Graphics2D g, double x, double y, double size, Color color, boolean frightened, ArcadeModel.Direction direction, double phase) {
        g.setColor(color);
        Path2D body = new Path2D.Double();
        body.moveTo(x, y + size);
        body.lineTo(x, y + size * 0.48);
        body.curveTo(x, y - size * 0.12, x + size, y - size * 0.12, x + size, y + size * 0.48);
        body.lineTo(x + size, y + size);
        for (int i = 5; i >= 0; i--) body.lineTo(x + size * i / 6, y + size * (i % 2 == ((int) (phase * 7) % 2) ? 0.82 : 1));
        body.closePath();
        g.fill(body);
        g.setColor(frightened ? (color.equals(INK) ? BLUE : INK) : Color.WHITE);
        if (frightened) {
            g.fill(new Ellipse2D.Double(x + size * 0.24, y + size * 0.40, size * 0.10, size * 0.10));
            g.fill(new Ellipse2D.Double(x + size * 0.65, y + size * 0.40, size * 0.10, size * 0.10));
            g.setStroke(new BasicStroke((float) Math.max(1, size * 0.055)));
            Path2D mouth = new Path2D.Double();
            mouth.moveTo(x + size * 0.20, y + size * 0.71);
            for (int i = 1; i <= 6; i++) mouth.lineTo(x + size * (0.20 + i * 0.10), y + size * (i % 2 == 0 ? 0.71 : 0.64));
            g.draw(mouth);
        } else {
            for (double eye : new double[] {0.17, 0.57}) {
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Double(x + size * eye, y + size * 0.28, size * 0.27, size * 0.33));
                g.setColor(new Color(28, 55, 142));
                g.fill(new Ellipse2D.Double(x + size * (eye + 0.08 + direction.dc * 0.045), y + size * (0.39 + direction.dr * 0.06), size * 0.12, size * 0.16));
            }
        }
    }

    static void drawRoute(Graphics2D g, List<PacManGame.Position> path, double cell, Color color, float width) {
        if (path.isEmpty()) return;
        g.setColor(color);
        g.setStroke(new BasicStroke((float) Math.max(2, cell * width), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D route = new Path2D.Double();
        route.moveTo((path.get(0).col + 0.5) * cell, (path.get(0).row + 0.5) * cell);
        for (PacManGame.Position position : path) route.lineTo((position.col + 0.5) * cell, (position.row + 0.5) * cell);
        g.draw(route);
    }

    static void drawDashedRoute(Graphics2D g, List<PacManGame.Position> path, double cell, Color color, float width) {
        if (path.isEmpty()) return;
        g.setColor(color);
        float dash = (float) Math.max(4, cell * 0.24);
        g.setStroke(new BasicStroke((float) Math.max(1.8, cell * width), BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND, 0, new float[] {dash, dash * 0.85f}, 0));
        Path2D route = new Path2D.Double();
        route.moveTo((path.get(0).col + 0.5) * cell, (path.get(0).row + 0.5) * cell);
        for (PacManGame.Position position : path) route.lineTo((position.col + 0.5) * cell, (position.row + 0.5) * cell);
        g.draw(route);
    }

    static void drawEndpoint(Graphics2D g, PacManGame.Position position, double cell, Color color, String name) {
        g.setColor(color);
        g.fill(new Ellipse2D.Double((position.col + 0.12) * cell, (position.row + 0.12) * cell, cell * 0.76, cell * 0.76));
        if (cell >= 12) {
            g.setColor(GROUND);
            g.setFont(BOLD.deriveFont((float) Math.max(8, cell * 0.48)));
            centerText(g, name, (position.col + 0.5) * cell, (position.row + 0.67) * cell);
        }
    }

    static Graphics2D quality(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }

    static void centerText(Graphics2D g, String text, double x, double baseline) {
        g.drawString(text, (float) (x - g.getFontMetrics().stringWidth(text) / 2.0), (float) baseline);
    }

    static void fitCenteredText(Graphics2D g, String text, Font font, double x, double baseline, double width) {
        g.setFont(font);
        int measured = g.getFontMetrics().stringWidth(text);
        if (measured > width) g.setFont(font.deriveFont((float) Math.max(11, font.getSize2D() * width / measured)));
        centerText(g, text, x, baseline);
    }

    static JPanel panel(java.awt.LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(GROUND);
        return panel;
    }

    static JPanel cardPanel(java.awt.LayoutManager layout, int padV, int padH) {
        JPanel p = new JPanel(layout) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = quality(g);
                g2.setColor(SURFACE);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 12, 12));
                g2.setColor(BORDER);
                g2.draw(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, 12, 12));
                g2.dispose();
            }
        };
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(padV, padH, padV, padH));
        return p;
    }

    static JPanel cardBox(int padV, int padH) {
        JPanel p = cardPanel(null, padV, padH);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setAlignmentX(0);
        return p;
    }

    static JLabel label(String text, Color color, Font font) {
        JLabel label = new JLabel(text);
        label.setForeground(color);
        label.setFont(font);
        return label;
    }

    static JCheckBox checkbox(String text, boolean selected) {
        JCheckBox box = new JCheckBox(text, selected);
        box.setOpaque(false);
        box.setForeground(MUTED);
        box.setFont(SMALL);
        box.setFocusPainted(false);
        box.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        box.setIcon(new Icon() {
            @Override public int getIconWidth() { return 16; }
            @Override public int getIconHeight() { return 16; }
            @Override public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = quality(g);
                g2.setColor(box.isSelected() ? withAlpha(YELLOW, 40) : SURFACE_ALT);
                g2.fill(new RoundRectangle2D.Double(x, y, 15, 15, 5, 5));
                g2.setColor(box.isSelected() ? YELLOW : (box.isFocusOwner() ? CYAN : BORDER));
                g2.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, 14, 14, 5, 5));
                if (box.isSelected()) {
                    g2.setColor(YELLOW);
                    g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    Path2D check = new Path2D.Double();
                    check.moveTo(x + 3.5, y + 8);
                    check.lineTo(x + 6.5, y + 11);
                    check.lineTo(x + 11.5, y + 4.5);
                    g2.draw(check);
                }
                g2.dispose();
            }
        });
        return box;
    }

    static void styleCombo(JComboBox<String> combo, int width, int height) {
        combo.setFont(SMALL_BOLD);
        combo.setBackground(SURFACE_ALT);
        combo.setForeground(INK);
        combo.setPreferredSize(new Dimension(width, height));
        combo.setMaximumSize(new Dimension(width, height));
        combo.setBorder(BorderFactory.createLineBorder(BORDER, 1, true));
        combo.setFocusable(true);
        combo.setUI(new BasicComboBoxUI() {
            @Override protected JButton createArrowButton() {
                JButton arrow = new JButton() {
                    @Override protected void paintComponent(Graphics g) {
                        Graphics2D g2 = quality(g);
                        g2.setColor(SURFACE_ALT);
                        g2.fillRect(0, 0, getWidth(), getHeight());
                        g2.setColor(combo.isEnabled() ? MUTED : new Color(90, 100, 130));
                        g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        int cx = getWidth() / 2;
                        int cy = getHeight() / 2;
                        Path2D p = new Path2D.Double();
                        p.moveTo(cx - 4, cy - 2);
                        p.lineTo(cx, cy + 2);
                        p.lineTo(cx + 4, cy - 2);
                        g2.draw(p);
                        g2.dispose();
                    }
                };
                arrow.setBorder(BorderFactory.createEmptyBorder());
                arrow.setContentAreaFilled(false);
                arrow.setFocusPainted(false);
                return arrow;
            }
            @Override public void paintCurrentValueBackground(Graphics g, java.awt.Rectangle bounds, boolean hasFocus) {
                g.setColor(SURFACE_ALT);
                g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
            }
        });
        combo.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object val, int idx, boolean sel, boolean foc) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(list, val, idx, sel, foc);
                lbl.setBackground(sel ? CONTROL : SURFACE_ALT);
                lbl.setForeground(combo.isEnabled() ? INK : MUTED);
                lbl.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
                return lbl;
            }
        });
    }

    static void styleSpinner(JSpinner spinner, int width, int height) {
        spinner.setPreferredSize(new Dimension(width, height));
        spinner.setMaximumSize(new Dimension(width, height));
        spinner.setBorder(BorderFactory.createLineBorder(BORDER, 1, true));
        spinner.setBackground(SURFACE_ALT);
        JComponent editor = spinner.getEditor();
        if (editor instanceof JSpinner.DefaultEditor) {
            JSpinner.DefaultEditor de = (JSpinner.DefaultEditor) editor;
            de.setBackground(SURFACE_ALT);
            de.getTextField().setBackground(SURFACE_ALT);
            de.getTextField().setForeground(INK);
            de.getTextField().setCaretColor(YELLOW);
            de.getTextField().setFont(SMALL_BOLD);
            de.getTextField().setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        }
        for (Component child : spinner.getComponents()) {
            if (child instanceof JButton) {
                child.setBackground(CONTROL);
                child.setForeground(INK);
            }
        }
    }

    static void styleScrollPane(JScrollPane scroll, Color track) {
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(track);
        scroll.setBackground(track);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.getVerticalScrollBar().setUI(new ArcadeScrollBarUI(track));
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(8, 8));
        scroll.getHorizontalScrollBar().setUI(new ArcadeScrollBarUI(track));
        scroll.getHorizontalScrollBar().setPreferredSize(new Dimension(8, 8));
    }

    enum ButtonStyle { GOLD, PRIMARY, SECONDARY }

    static final class ArcadeButton extends JButton {
        final ButtonStyle style;
        boolean hovered;
        boolean activeHighlight;
        Color highlightColor = MINT;

        ArcadeButton(String text, ButtonStyle style, Runnable action) {
            super(text);
            this.style = style;
            setFont(SMALL_BOLD);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setMargin(new Insets(0, 10, 0, 10));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(Math.max(80, getPreferredSize().width + 12), 36));
            addActionListener(event -> action.run());
            bindEnter(this, this::doClick);
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
            });
        }

        void setActiveHighlight(boolean active, Color color) {
            if (this.activeHighlight != active || !color.equals(this.highlightColor)) {
                this.activeHighlight = active;
                this.highlightColor = color;
                repaint();
            }
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = quality(g);
            int w = getWidth();
            int h = getHeight();
            boolean pressed = getModel().isPressed();
            Color fill;
            Color text;
            Color stroke;
            if (!isEnabled()) {
                fill = SURFACE_ALT;
                text = new Color(110, 120, 150);
                stroke = BORDER;
            } else if (activeHighlight) {
                fill = withAlpha(highlightColor, hovered ? 65 : 42);
                text = highlightColor;
                stroke = highlightColor;
            } else if (style == ButtonStyle.GOLD) {
                fill = pressed ? new Color(220, 185, 30) : hovered ? new Color(255, 232, 95) : YELLOW;
                text = GROUND;
                stroke = fill;
            } else if (style == ButtonStyle.PRIMARY) {
                fill = pressed ? CONTROL : hovered ? new Color(50, 62, 98) : SURFACE_ALT;
                text = INK;
                stroke = CYAN;
            } else {
                fill = pressed ? CONTROL : hovered ? new Color(46, 56, 88) : SURFACE_ALT;
                text = INK;
                stroke = hovered ? MUTED : BORDER;
            }
            g2.setColor(fill);
            g2.fill(new RoundRectangle2D.Double(1, 1, w - 2, h - 2, 10, 10));
            g2.setColor(isFocusOwner() ? CYAN : stroke);
            g2.setStroke(new BasicStroke(isFocusOwner() ? 1.8f : 1.1f));
            g2.draw(new RoundRectangle2D.Double(1, 1, w - 2, h - 2, 10, 10));
            g2.setColor(text);
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            int tx = (w - fm.stringWidth(getText())) / 2;
            int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(getText(), tx, ty);
            g2.dispose();
        }
    }

    static final class ArcadeTab extends JToggleButton {
        boolean hovered;

        ArcadeTab(String text) {
            super(text);
            setFont(BOLD);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
            });
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = quality(g);
            int w = getWidth();
            int h = getHeight();
            boolean sel = isSelected();
            g2.setColor(sel ? SURFACE_ALT : hovered ? new Color(18, 25, 48) : SURFACE);
            g2.fill(new RoundRectangle2D.Double(1, 1, w - 2, h - 2, 10, 10));
            g2.setColor(isFocusOwner() ? CYAN : sel ? BORDER : new Color(25, 33, 56));
            g2.draw(new RoundRectangle2D.Double(1, 1, w - 2, h - 2, 10, 10));
            if (sel) {
                g2.setColor(YELLOW);
                g2.fill(new RoundRectangle2D.Double(12, h - 4, w - 24, 3, 2, 2));
            }
            g2.setColor(sel ? INK : MUTED);
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(getText(), (w - fm.stringWidth(getText())) / 2, (h - fm.getHeight()) / 2 + fm.getAscent() - (sel ? 1 : 0));
            g2.dispose();
        }
    }

    static final class PillToggle extends JPanel {
        final List<JToggleButton> pills = new ArrayList<>();
        java.util.function.IntConsumer listener;
        int selectedIndex;

        PillToggle(String... labels) {
            super(new FlowLayout(FlowLayout.LEFT, 3, 3));
            setOpaque(false);
            ButtonGroup bg = new ButtonGroup();
            for (int i = 0; i < labels.length; i++) {
                final int idx = i;
                JToggleButton btn = new JToggleButton(labels[i]) {
                    @Override protected void paintComponent(Graphics g) {
                        Graphics2D g2 = quality(g);
                        boolean sel = isSelected();
                        g2.setColor(sel ? CONTROL : new Color(0, 0, 0, 0));
                        g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 8, 8));
                        if (sel) {
                            g2.setColor(YELLOW);
                            g2.draw(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, 8, 8));
                        }
                        g2.setColor(sel ? YELLOW : MUTED);
                        g2.setFont(SMALL_BOLD);
                        FontMetrics fm = g2.getFontMetrics();
                        g2.drawString(getText(), (getWidth() - fm.stringWidth(getText())) / 2,
                                (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                        g2.dispose();
                    }
                };
                btn.setContentAreaFilled(false);
                btn.setBorderPainted(false);
                btn.setFocusPainted(false);
                btn.setOpaque(false);
                btn.setMargin(new Insets(4, 10, 4, 10));
                btn.setFont(SMALL_BOLD);
                btn.setPreferredSize(new Dimension(btn.getPreferredSize().width + 8, 28));
                btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                btn.setSelected(i == 0);
                btn.addActionListener(e -> {
                    selectedIndex = idx;
                    if (listener != null) listener.accept(idx);
                    repaint();
                });
                bg.add(btn);
                pills.add(btn);
                add(btn);
            }
        }

        void onSelect(java.util.function.IntConsumer listener) {
            this.listener = listener;
        }

        void setSelectedIndex(int idx) {
            if (idx >= 0 && idx < pills.size()) {
                selectedIndex = idx;
                pills.get(idx).setSelected(true);
                repaint();
            }
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = quality(g);
            g2.setColor(SURFACE_ALT);
            g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 10, 10));
            g2.setColor(BORDER);
            g2.draw(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, 10, 10));
            g2.dispose();
        }
    }

    static final class ArcadeScrollBarUI extends BasicScrollBarUI {
        final Color trackBg;
        ArcadeScrollBarUI(Color trackBg) { this.trackBg = trackBg; }

        @Override protected void configureScrollBarColors() {
            this.thumbColor = new Color(46, 58, 94);
            this.trackColor = trackBg;
        }

        @Override protected JButton createDecreaseButton(int orientation) { return zeroButton(); }
        @Override protected JButton createIncreaseButton(int orientation) { return zeroButton(); }

        private JButton zeroButton() {
            JButton btn = new JButton();
            btn.setPreferredSize(new Dimension(0, 0));
            btn.setMinimumSize(new Dimension(0, 0));
            btn.setMaximumSize(new Dimension(0, 0));
            return btn;
        }

        @Override protected void paintTrack(Graphics g, JComponent c, java.awt.Rectangle r) {
            g.setColor(trackBg);
            g.fillRect(r.x, r.y, r.width, r.height);
        }

        @Override protected void paintThumb(Graphics g, JComponent c, java.awt.Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g2 = quality(g);
            g2.setColor(isThumbRollover() ? new Color(75, 95, 150) : thumbColor);
            g2.fill(new RoundRectangle2D.Double(r.x + 1, r.y + 1, r.width - 2, r.height - 2, 6, 6));
            g2.dispose();
        }
    }

    private static final class Particle {
        double x;
        double y;
        final double vx;
        final double vy;
        double life;
        final double maxLife;
        final double size;
        final Color color;
        final boolean ring;

        Particle(double x, double y, double vx, double vy, double life, double maxLife, double size, Color color, boolean ring) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.life = life;
            this.maxLife = maxLife;
            this.size = size;
            this.color = color;
            this.ring = ring;
        }
    }

    static void addLeft(JPanel parent, JComponent component) { component.setAlignmentX(0); parent.add(component); }
    static void gap(JPanel panel, int pixels) { panel.add(Box.createVerticalStrut(pixels)); }

    static void bind(JComponent component, String key, Runnable action) {
        component.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
        component.getActionMap().put(key, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { action.run(); }
        });
    }

    static void bindEnter(JComponent component, Runnable action) {
        component.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ENTER"), "activate-control");
        component.getActionMap().put("activate-control", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { action.run(); }
        });
    }

    static Font loadPixelFont() {
        try (InputStream stream = PacManArcade.class.getResourceAsStream("/pacman-assets/PressStart2P-Regular.ttf")) {
            if (stream != null) return Font.createFont(Font.TRUETYPE_FONT, stream);
        } catch (Exception exception) {
            // Offline launch remains playable if a resource was omitted.
        }
        return new Font("Consolas", Font.BOLD, 24);
    }

    static void configureTheme() {
        UIManager.put("control", SURFACE);
        UIManager.put("text", INK);
        UIManager.put("nimbusBase", SURFACE);
        UIManager.put("Button.focus", MUTED);
        UIManager.put("Button.select", CONTROL);
        UIManager.put("Button.disabledText", MUTED);
        UIManager.put("ComboBox.background", SURFACE_ALT);
        UIManager.put("ComboBox.foreground", INK);
        UIManager.put("ComboBox.disabledBackground", SURFACE_ALT);
        UIManager.put("ComboBox.disabledForeground", MUTED);
        UIManager.put("ComboBox.selectionBackground", CONTROL);
        UIManager.put("ComboBox.selectionForeground", INK);
        UIManager.put("TextField.background", SURFACE_ALT);
        UIManager.put("TextField.foreground", INK);
        UIManager.put("TextField.caretForeground", YELLOW);
        UIManager.put("TableHeader.background", SURFACE_ALT);
        UIManager.put("TableHeader.foreground", INK);
        UIManager.put("Table.selectionBackground", SURFACE_ALT);
        UIManager.put("Table.selectionForeground", INK);
        UIManager.put("ProgressBar.selectionBackground", INK);
        UIManager.put("ProgressBar.selectionForeground", GROUND);
        UIManager.put("Spinner.background", SURFACE_ALT);
        UIManager.put("Panel.background", GROUND);
        UIManager.put("ScrollPane.background", GROUND);
        UIManager.put("Viewport.background", GROUND);
    }
}
