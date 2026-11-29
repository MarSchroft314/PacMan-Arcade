---
name: Pac-Man Arcade
description: Classic Pac-Man in a true-black native Swing interface, with visible search algorithms and measured results.
colors:
  ground: "#000000"
  surface: "#111111"
  ink: "#f5f5f5"
  muted: "#b7b7b7"
  yellow: "#ffdd37"
  blue: "#315eff"
  cyan: "#6ddcec"
  ghost-red: "#ff535b"
  ghost-pink: "#ffa7ce"
  ghost-orange: "#ffb45a"
  button-secondary: "#262626"
  control-selected: "#414141"
  button-pressed: "#5a5a5a"
  disabled-text: "#a0a0a0"
  table-header: "#232323"
  table-selection: "#3c3c3c"
  table-rule: "#2c2c2c"
  chart-rule: "#303030"
  wall-fill: "#060d29"
  search-wall: "#253156"
  search-expanded: "#3e8f9d"
  ghost-frightened: "#4368ff"
  pellet: "#f4d5b0"
  ghost-eye: "#ffffff"
  ghost-pupil: "#1c378e"
  exit-locked: "#999999"
typography:
  display:
    fontFamily: "Press Start 2P, Consolas"
    fontSize: "26pt"
    fontWeight: 400
  headline:
    fontFamily: "Segoe UI"
    fontSize: "24pt"
    fontWeight: 700
  title:
    fontFamily: "Segoe UI"
    fontSize: "20pt"
    fontWeight: 700
  chart-title:
    fontFamily: "Segoe UI"
    fontSize: "16pt"
    fontWeight: 700
  body:
    fontFamily: "Segoe UI"
    fontSize: "14pt"
    fontWeight: 400
  label:
    fontFamily: "Segoe UI"
    fontSize: "14pt"
    fontWeight: 700
  note:
    fontFamily: "Segoe UI"
    fontSize: "12pt"
    fontWeight: 400
  chart-axis:
    fontFamily: "Segoe UI"
    fontSize: "11pt"
    fontWeight: 400
  score:
    fontFamily: "Consolas"
    fontSize: "26pt"
    fontWeight: 700
spacing:
  gap-8: "8px"
  gap-10: "10px"
  gap-12: "12px"
  gap-16: "16px"
  gap-20: "20px"
  gap-24: "24px"
components:
  play-primary:
    backgroundColor: "{colors.yellow}"
    textColor: "{colors.ground}"
    typography: "{typography.label}"
    height: "44px"
  button-primary:
    backgroundColor: "{colors.ink}"
    textColor: "{colors.ground}"
    typography: "{typography.label}"
    height: "38px"
  button-secondary:
    backgroundColor: "{colors.button-secondary}"
    textColor: "{colors.ink}"
    typography: "{typography.label}"
    height: "38px"
  navigation-tab:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.ink}"
    typography: "{typography.label}"
    width: "98px"
    height: "40px"
  navigation-algorithms:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.ink}"
    typography: "{typography.label}"
    width: "126px"
    height: "40px"
  navigation-selected:
    backgroundColor: "{colors.control-selected}"
    textColor: "{colors.ink}"
    typography: "{typography.label}"
    height: "40px"
  playfield-select:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.ink}"
    typography: "{typography.body}"
    width: "154px"
    height: "36px"
  search-speed:
    width: "60px"
    height: "34px"
  motion-checkbox:
    backgroundColor: "{colors.ground}"
    textColor: "{colors.muted}"
    typography: "{typography.note}"
  pellet-progress:
    backgroundColor: "{colors.surface}"
    typography: "{typography.body}"
    width: "250px"
    height: "24px"
  table-row:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.ink}"
    typography: "{typography.body}"
    height: "27px"
  search-canvas:
    backgroundColor: "{colors.surface}"
  chart:
    backgroundColor: "{colors.surface}"
  playfield:
    backgroundColor: "{colors.ground}"
---

# Design System: Pac-Man Arcade

## Current Play surface — rotating-map refresh

This amendment supersedes the earlier single-maze Play descriptions below. Algorithms and Results retain their existing presentation and measurement method. The native Java stack, classic palette, two display/body roles plus tabular score face, and flat true-black shell remain.

- **Progression:** Circuit (209 pellets), Crossroads (225), and Switchback (221) are distinct 21×21 mazes, each with four power pellets. Reaching a cleared exit pauses on a Level clear panel; Space/P or Next level loads the following map and starts play. Score and remaining lives persist; level-local state resets. The catalogue repeats while level numbers continue increasing. New game intentionally resets the run.
- **Board geometry:** `wallShape` merges contiguous wall runs in unit-grid coordinates, insets their outline, and rounds the resulting corners. The Board caches current and next wall shapes on map changes rather than rebuilding the constructive geometry every frame. Collision cells are unchanged. A thin blue contour and dark wall fill replace the old disconnected per-tile contour segments. The outer board focus outline is rounded and muted; the board remains centered and square.
- **Character and progress details:** Pac-Man is 0.88 cell with a small black eye; life icons use the same shape at 18 user units, with spent lives charcoal. Ordinary pellet radius is 0.065 cell. Power pellets use a 0.17-cell pulsing center and a fixed 0.28-cell outline for legibility. The power-time meter uses cyan on the existing near-black track. Brief power/ghost reward text rises slightly during play; reduced decorative motion stops that travel. No glows or gradients were added.
- **HUD and help:** The wordmark uses Press Start 2P at 26 nominal points. The sidebar leads with a 20-point current level/map and body-size maze description, followed by a 16-point state. The Play primary action uses yellow with black text at 44 units high; other buttons retain their existing neutral treatment. Map-cycle miniatures and 11-point names identify the current maze in yellow. A compact four-column ghost legend preserves names and actual BFS/A* roles, with behavior tooltips and accessible names. Help still scrolls at compact sizes.
- **State panels:** An overall dark veil separates a flat near-black state panel from the board. Normal panels are up to 500 units wide and 156 high; level-clear panels are 248 high and show a 102-unit next-map preview, preserved-run explanation, and continuation action. A fitted pixel headline keeps long state text inside the panel. The panel has a 16-unit corner treatment; it is a floating game-state surface, not a dashboard card.
- **Native interaction:** Play Space remains window-dispatched before focused controls. Enter and native Tab traversal remain intact. Hint is disabled during completion, recovery, and game-over, including its keyboard shortcut. A level change or New game clears hint paths and refreshes the live algorithm map. No browser preview or browser-detector score stands in for native-window checks.

Verification for this refresh is recorded separately in `.impeccable/review/MAP_REFRESH_REVIEW.md`; the earlier three-fix reviewer verdict below is historical, not approval of this newer batch.

## Overview

**Creative North Star: "Classic Pac-Man"**

The user-pinned classic arcade direction is the visual authority: a black playfield, connected blue wall contours, yellow Pac-Man, pellets, and four distinct ghosts. The supporting interface is true-black and flat. Color describes characters, routes, search expansion, or measured graph series rather than decorating ordinary controls.

The native Windows application uses Swing controls and Java2D drawing, not a browser or a mobile design system. Arcade lettering marks the brand and on-board game states; readable body text supports play and algorithm inspection. This record describes the current implementation, not a new interview or a broader review approval. It is grounded in `PacManArcade.java`, `PRODUCT.md`, `.impeccable/arcade-brief.md`, and the existing native captures under `.impeccable/review/`.

The latest handoff reports the independent reviewer's **ship** verdict for three scored fixes: focused-control Space handling, bounded search counters, and raw-seed removal, with no material visual regressions from that batch. It also reports 1,293,717 search/legacy checks, 350,276 arcade checks, and 28 native-window checks passing, plus a clean native launch/close through `PlayPacMan.vbs`. These are supplied verification results, not tests rerun by this documenter, and do not imply browser or composition approval beyond that review scope.

**Key Characteristics:**
- Classic game colors on true black, with neutral supporting controls.
- Pixel brand and playfield status lettering; Segoe UI instruction and data roles.
- A centered, scalable square game canvas with persistent three-tab navigation.
- Flat search and chart surfaces; compact layouts preserve legibility through scrolling.
- Java2D characters and walls, with essential movement retained when decorative motion is reduced.

The frontmatter is a documentary token layer: names for observed Java constants and repeated paint/control values, not new runtime constants or a request to refactor the app. Its length suffixes are portability notation. `px` represents Swing/Java2D **user-space units**, not guaranteed physical screen pixels or browser CSS pixels; `pt` records nominal `java.awt.Font` sizes. Java's graphics transform and desktop scaling govern device output. Font weights map plain to 400 and bold to 700; the missing-resource pixel fallback is explicitly bold Consolas. No application-defined line-height, tracking, control padding, or corner-radius scale exists, so none is fabricated here.

## Colors

The classic character palette sits within a near-black neutral interface; the frontmatter owns the exact color values.

### Primary
- **Arcade Yellow** (`yellow`): Pac-Man, power pellets, brand and game-state headlines, unlocked exit, hint/routes, pellet progress fill, power status, and the A* graph series.
- **Wall Blue** (`blue`): connected playfield wall contours, not a general button accent.

### Secondary
- **Chase Cyan** (`cyan`): Inky, the search start marker, and the BFS graph series.
- **Blinky Red**, **Pinky Pink**, **Clyde Orange** (`ghost-red`, `ghost-pink`, `ghost-orange`): stable character identities on the board and in the chase legend.
- **Frightened Blue** (`ghost-frightened`): edible ghosts; their final power interval may alternate with `ink` unless decorative motion is reduced.
- **Pellet Cream** (`pellet`): ordinary small pellets. They are not the same yellow as power pellets.
- **Expansion Teal** (`search-expanded`): expanded cells in **both** search canvases. It is darker than the cyan used for BFS graph lines and the start endpoint.
- **Wall Interior**, **Search Wall**, **Ghost Pupil** (`wall-fill`, `search-wall`, `ghost-pupil`): dark blue material inside arcade walls, solid demonstration-map walls, and directional eye detail respectively.

### Neutral
- **True Black** (`ground`): the root, supporting page panels, playfield corridors, and primary-button text.
- **Near Black** (`surface`): search canvases, charts, table body, combo backgrounds, and progress tracks.
- **Bright Ink** / **Muted Ink** (`ink`, `muted`): primary text and secondary explanations; primary buttons invert bright ink against black text.
- **Control Charcoal**, **Selected Gray**, **Pressed Gray**, **Disabled Gray** (`button-secondary`, `control-selected`, `button-pressed`, `disabled-text`): secondary button fill and Swing UI-default state colors. Selected gray also serves combo-list selection.
- **Table Header**, **Table Selection**, **Table Rule**, **Chart Rule** (`table-header`, `table-selection`, `table-rule`, `chart-rule`): distinct neutral header, row selection, horizontal separators, and graph grid lines.
- **Eye White** (`ghost-eye`): normal ghost eyes; distinct from the off-white interface ink.
- **Locked Exit Gray** (`exit-locked`): closed gate and its label; the open gate changes to arcade yellow.

**The Color Has a Job Rule.** Keep ordinary controls neutral; reserve classic colors for the game, search state, progress, and algorithm series. Do not merge expanded-cell teal with BFS-series cyan.

## Typography

**Display Font:** Press Start 2P, loaded from `/pacman-assets/PressStart2P-Regular.ttf`; a missing or unreadable resource falls back to bold Consolas. The OFL is packaged in `pacman-assets/OFL.txt`.

**Body Font:** Segoe UI. The source requests this installed family directly; Java performs platform font resolution rather than using a CSS fallback stack.

**Score Font:** bold Consolas, formatting a zero-padded six-digit score.

### Hierarchy
- **Display**: plain pixel lettering for the PAC-MAN brand (23 nominal font points). Board overlays derive the pixel font at `min(24, cell × 0.75)` rather than sharing a fixed display size.
- **Headline**: bold Segoe UI (24 points), reused for Algorithms and Results page headings.
- **Title**: bold Segoe UI (20 points), used for the play sidebar state and search-canvas headings.
- **Chart title**: bold Segoe UI (16 points), identifying execution time and heap allocation.
- **Body**: plain Segoe UI (14 points), used for instructions, notices, explanatory text, table cells, combo values, and progress text.
- **Label**: bold Segoe UI (14 points), used for buttons, tabs, table headers, lives, and functional section labels.
- **Note**: plain Segoe UI (12 points), used for methodological notes, canvas timing footers, and the decorative-motion checkbox.
- **Chart axis**: plain Segoe UI (11 points), used for ticks, axis label, and series legends.
- **Score**: bold Consolas (26 points), distinct from both the body face and arcade display face.

Text placement uses Swing preferred sizes or Java2D `FontMetrics` and explicit baselines, not an imposed typographic scale ratio or CSS line-height. Small endpoint letters appear only when the cell size is at least 14 user units; their font is bold Segoe UI at half a cell. The gate label uses `max(9, cell × 0.32)`.

**The Pixel Roles Rule.** Use the pixel face for the arcade brand and on-board state headlines, not for instructions, control labels, tables, or chart axes.

## Layout

**The Native Units Rule.** Treat dimensions as Swing/Java2D user-space measurements and fonts as nominal Java Font point sizes; do not translate this document into device-pixel guarantees or CSS breakpoints.

- **Window and frame:** initial JFrame bounds are 1140 × 860; minimum bounds are 960 × 740. These are outer window dimensions, including native decorations in the review captures. The verified desktop work area is 1536 × 864, which accommodates the default window; 960 × 740 is the reviewed supported compact size. The work area is environment evidence, not a new application breakpoint. Root empty-border insets are top 20, left 24, bottom 16, right 24. The header reserves a 20-unit bottom gap; brand and tagline have a 7-unit vertical gap.
- **Navigation:** right-aligned `FlowLayout`, with gaps 8 horizontally and 4 vertically. Play and Results have preferred bounds 98 × 40; Algorithms is 126 × 40. A `ButtonGroup` selects one page in a `CardLayout`; the header remains in place.
- **Play:** a `BorderLayout` separates the expanding game region from a preferred-width 270-unit help scroll pane by 24 units. The HUD sits above the board; controls/help sit beside it. The 21 × 21 board uses `cell = min(boardWidth / 21, boardHeight / 21)` and is centered in both axes, so it remains square without stretching.
- **Play details:** HUD insets are top 6, left 2, bottom 10, right 10, with a 12-unit score-label gap. Footer top inset is 10. The notice has preferred and maximum bounds 245 × 62. Help buttons have maximum bounds 250 × 38; progress has maximum bounds 250 × 24. Those are maximums, not a promise that every layout stretches controls to that width. Chase rows cap at 250 × 30, with a 9-unit label gap and 28 × 28 icon region.
- **Compact play:** the help pane suppresses horizontal scrolling and scrolls vertically as needed; scrollbar unit increment is 18. The bottom rules and decorative-motion setting may be below the initial compact viewport but remain reachable. The board scales down rather than pushing the help controls outside the window.
- **Algorithms:** source/speed and actions occupy two separate toolbar rows (8-unit row gap), with 10-unit `FlowLayout` gaps. Two search canvases remain side by side with a 20-unit gap; there is no narrow-window stacking breakpoint. Canvas drawings reserve 32 units horizontally and 118 vertically around the map, with a top map offset of 70. Cell size is at least 1 user unit. Explanation columns also use a 20-unit gap.
- **Results:** a seven-column scrollable JTable sits above paired charts. Rows are 27 units tall. The table viewport starts with preferred bounds 700 × 298; during layout its preferred height becomes `min(298, max(170, dataHeight - 240))`. A 16-unit gap separates table and charts; charts have a 20-unit horizontal gap. This trades visible table rows for readable graph height at 960 × 740, not a CSS breakpoint or an explicit chart minimum-size property.
- **Graph geometry:** each chart reserves left 68, right 22, top 61, bottom 44 for plotting, labels, and legend. Both charts use the same spatial conventions even when their data ranges differ.

The reused gap aliases record 8, 10, 12, 16, 20, and 24 user units. Additional local offsets above are observed component geometry, not an invented global spacing scale. `JLabel` text sometimes uses Swing's internal HTML renderer for wrapping: `html(text, width)` writes `floor(width × 0.75)` into its HTML width, and the notice uses 175. This does not make the application a website or define a browser content container.

## Elevation & Depth

There are no application-authored shadows, glows, or gradients. Flat near-black surfaces separate search and chart content from the true-black shell; contours and neutral separators supply structure. Non-running game states place a black rectangle with Java alpha 225 over the board so context remains faintly visible. This is a translucent state veil, not elevation or a blur. Swing look-and-feel delegates still paint native control borders, focus details, and scrollbars; the Windows title bar remains OS-owned.

## Shapes

Support surfaces are rectangular. The app does not define control border radii or padding: JButton, JToggleButton, JComboBox, JSpinner, JCheckBox, and JProgressBar retain their Swing look-and-feel geometry. Empty borders remove the help/table scroll-pane surround rather than declaring a new rounded-card component.

The game supplies its own form language: contiguous blue contour segments with round stroke caps/joins, circular pellets, a pie-arc Pac-Man, and curved ghost bodies with alternating skirt points. Contour stroke width is `max(1.8, cell × 0.075)` with an inset of `cell × 0.15`. Routes have round caps/joins and width `max(2, cell × factor)`, using factor 0.10 for the play hint and 0.15 for demonstration paths. Shape is also informational in charts: BFS uses circular markers; A* uses square markers and a dashed line.

## Components

### Buttons

Neutral, rectangular native actions. Primary buttons use bright ink fill and black text; secondary buttons use control charcoal and bright ink text. The common factory sets bold body font and preferred height 38; preferred width is `max(100, nativePreferredWidth + 6)`, while maximum width is 250. Padding, hover painting, and button border geometry are not custom tokens. A hand cursor is assigned. UI defaults provide pressed fill, disabled text, and muted focus color; exact painting depends on the active Swing delegate. Enter is bound to activate a focused action. Tab and Shift+Tab traverse native focusable controls. On Play, Space controls gameplay start/pause even with a focused control, without also activating that control. Other pages preserve standard Swing Space control activation.

Start changes to Pause, Resume, or Play again with game state. Start and Hint disable during life-loss recovery; Hint also disables after win/game-over. Benchmark and export controls disable while their background workers are busy; export initially disables until results exist.

### Navigation

Three visible toggle buttons: Play, Algorithms, Results. Selected fill comes from `ToggleButton.select`; focus comes from `ToggleButton.focus`. Focus and selection are distinct: a previously focused tab may retain its focus mark while another page is selected. Enter activates a focused tab; number keys 1–3 select pages. Switching pages pauses play and uses `CardLayout`, preserving the game rather than starting a new one.

### Search Inputs

The playfield combo has preferred bounds 154 × 36 and body font; choices are the live 21 × 21 arcade board and five benchmark sizes. The speed spinner has preferred bounds 60 × 34 and a numeric model from 1 to 40, initially 5. It does not explicitly receive the body font or a custom editor skin. `Spinner.background` is set, but the captured editor remains light under the current delegate; do not document it as an entirely black input. The source has no general standalone text-field or chip component.

### Progress and Motion Setting

Pellet progress displays collected/total counts, yellow fill, near-black track, and body text, with maximum bounds 250 × 24. The benchmark progress indicator has preferred bounds 165 × 24 and becomes visible only while measuring. UI defaults use bright ink text over the dark track and black text over fill.

The native checkbox reads “Reduce decorative motion” in the note font. Enter toggles it; Space remains the play pause command. This setting affects board decoration only: it freezes power-pellet pulsing and ghost-skirt phase, fixes Pac-Man's mouth angle, suppresses immunity blinking and late-power flashing, and keeps essential character movement visible. Search animation has its own Step, Animate/Pause, Show paths, Reset, and speed controls.

### Playfield and State Veil

An expanding Java2D canvas, not a raster asset. Pac-Man diameter is 0.85 cell; board ghosts are 0.8 cell. Ordinary pellet radius is 0.055 cell; power-pellet radius is `cell × (0.14 + 0.025 × sin(phase × 5))`. Ghost legend drawings use size 21 inside the separate 28-unit icon region.

Ready, Paused, Caught, You Win, and Game Over share a centered rectangular state veil of width `min(cell × 17, 490)` and height 98. The headline uses pixel yellow and the subtitle uses body ink. A focused board draws a muted outline with stroke width 2 around its centered square. The board exposes an accessible name and a refreshed state/score/lives/pellet description.

The Swing timer requests frames every 16 ms, with elapsed time measured by `System.nanoTime`; this is not a guaranteed 60 fps. Decorative phase comes from model elapsed time. Normal mouth half-angle is `12 + 25 × (0.5 + 0.5 × sin(phase × 28))`; reduced decoration fixes it at 30. An A* hint remains visible for four seconds of running game time, not a hover animation.

### Search Canvases

Two flat near-black canvases identify BFS and A*, with title, expanded-cell count, path length, and timing/allocation/frontier footer. Both use expansion teal, yellow completed routes, cyan start, and yellow goal; small cells omit endpoint letters. An animation advance is gated by at least 45 ms between updates and reveals the spinner's cells-per-update count, despite the UI label “Cells / frame.” Step reveals one cell; Show paths reveals the full result. The timer cadence does not promise fixed wall-clock playback intervals.

### Results Table and Charts

The JTable uses body text, bold headers, dark header/selection defaults, horizontal separators only in the body, and right alignment for columns from time onward. Column reordering is disabled. The table scrolls when the compact layout reduces its viewport height.

Both Java2D charts use actual five-run averages. BFS is cyan, a solid 2-unit line, and 6-unit circular markers; A* is yellow, a 2-unit dashed line with dash lengths 6/4, and 6-unit square markers. The input-size positions are 5, 10, 20, 30, and 50; there are five horizontal grid/tick levels. Each y maximum is the data maximum multiplied by 1.15, falling back to 1 for a nonpositive range. Empty charts prompt the user to run tests; unavailable allocation counters produce an explicit message rather than fabricated memory data. “Heap allocation” is not peak live memory.

The schemaVersion 2 sidecar extends this record with native layout, motion, focus/state behavior, and provenance. Its HTML/CSS component samples and synthesized tonal ramps are **preview-only portable illustrations**, not Java implementation code, native computed styles, extra app tokens, or new benchmark evidence. They do not load or ship raster assets, and browser font rendering is not a pixel-faithful Swing font measurement.

## Do's and Don'ts

### Do:
- **Do** preserve classic Pac-Man characters, blue contours, yellow game feedback, and the true-black supporting shell.
- **Do** keep pixel lettering in brand and board-state roles, with Segoe UI for readable controls and data.
- **Do** preserve native Tab/Shift+Tab traversal, Enter activation, dedicated Play Space start/pause, and standard Space control activation on other pages.
- **Do** preserve compact table/help scrolling and enough chart room instead of shrinking every component to fit.
- **Do** distinguish BFS cyan solid/circle series from A* yellow dashed/square series, and label allocation honestly.
- **Do** keep essential movement visible when decorative motion is reduced.

### Don't:
- **Don't** replace the dominant playfield with a map prompt, ASCII display, or generic metric tiles.
- **Don't** add decorative glows, gradients, or shadow-card styling to the flat supporting interface.
- **Don't** treat document aliases, preview ramps, or HTML/CSS samples as tokens or assets already implemented in Java.
- **Don't** invent native padding, corner radii, font line-height, responsive breakpoints, or performance measurements.
- **Don't** confuse selected-page state with keyboard focus, or dark spinner background defaults with a fully dark editor.
- **Don't** expand the three-fix ship verdict into browser, composition, or broader review approval, or treat staged state captures as an unstaged playthrough.
