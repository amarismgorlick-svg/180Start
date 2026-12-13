import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;

/**
 * GamePanel class
 * A class that extends JPanel with a Swing Timer-based game loop
 * that controls sprite movement updates and repaints on every tick.
 *
 * @author Amaris Gorlick
 * @version April 10, 2026
 */

class GamePanel extends JPanel {
    // A list that contains the sprites to be animated
    private final ArrayList<Sprite> sprites;

    // Sprites drawn on a lower (background) layer, before the regular sprites.
    // Anything that walks onto a background sprite's tile is painted afterward,
    // so it stays visible on top (e.g. vending machines under the player).
    private final ArrayList<Sprite> backgroundSprites;

    // Sprites that the game timer should drift around on its own (e.g. the
    // Culprit). Kept separate from the draw list so we can auto-move some
    // sprites without touching others (e.g. the key-driven RA player).
    private final ArrayList<PixelSprite> autoSprites;

    // The game-loop timer: controls both movement updates and repaints
    private final Timer gameTimer;

    // Default tick interval in milliseconds (~16 ms ≈ 60 FPS)
    private static final int DEFAULT_TICK_MS = 16;

    // How many timer ticks to wait between auto-sprite moves. At 16ms/tick,
    // 15 ticks ≈ 240ms per tile, which reads as a reasonable walking pace
    // without the sprite zipping across the maze.
    private static final int AUTO_MOVE_TICKS = 15;

    // Counter used to throttle auto-sprite movement down from the repaint rate.
    private int tickCount = 0;

    /*
     * The player-controlled sprite (the RA) and the vending machines it can
     * interact with. These are kept here so the game loop can detect the
     * player stepping onto a stocked machine and pay out the time bonus.
     * Both are optional: when unset (null / empty), the collision check is a
     * no-op, so the panel still works before the wiring in Main is applied.
     */
    private PixelSprite player;
    private final ArrayList<VendingMachineSprite> vendingMachines = new ArrayList<>();

    /*
     * The Culprit sprite, tracked separately from the other wandering
     * auto-sprites (students). The game loop checks the player against the
     * Culprit every tick; if they ever occupy the same tile before the round
     * countdown hits zero, the player wins and the game freezes. Null until
     * wired up in Main, in which case the win check is a no-op.
     */
    private PixelSprite culprit;

    /*
     * The student sprites that roam the maze. When one steps onto the same tile
     * as the player (the RA), the player is frozen in place for a few seconds.
     * Kept as a list so the game loop can test the player against every student
     * each tick. Students are unaffected by the freeze and keep wandering (they
     * are auto-sprites driven independently); only the player's manual movement
     * is locked. Tracked separately from the Culprit and vending machines, which
     * the student freeze intentionally does NOT touch.
     */
    private final ArrayList<StudentSprite> students = new ArrayList<>();

    // How long (seconds) the player stays frozen after colliding with a student.
    private static final int PLAYER_FREEZE_SECONDS = 3;

    // Wall-clock instant (System.currentTimeMillis()) at which the player's
    // freeze expires and they can move again. 0 means not frozen.
    private long playerFrozenUntilMillis = 0;

    /*
     * The whistle sprites scattered on the map. When the RA player steps onto an
     * available whistle, all student sprites stop wandering for a short time and
     * the whistle disappears (it can never trigger again). Kept as a list so the
     * game loop can test the player against every whistle each tick. The effect
     * is the mirror of the student freeze: it immobilizes the roaming students,
     * and intentionally does NOT affect the RA player, the Culprit, or the round
     * countdown. Tracked separately from vending machines, which have their own
     * (time-bonus) effect.
     */
    private final ArrayList<WhistleSprite> whistles = new ArrayList<>();

    // How long (seconds) the students stay frozen after a whistle is blown.
    private static final int STUDENT_FREEZE_SECONDS = 4;

    // Wall-clock instant (System.currentTimeMillis()) at which the students'
    // freeze expires and they resume wandering. 0 means not frozen.
    private long studentsFrozenUntilMillis = 0;

    // Set true the instant the player catches the Culprit in time. Freezes
    // movement and switches the panel into its victory display state.
    private boolean playerWon = false;

    // Set true the instant the round countdown hits zero without the player
    // having caught the Culprit. Mirrors playerWon: the culprit slipped away,
    // so movement freezes and the panel switches into its defeat display state.
    private boolean playerLost = false;

    // Seconds added to the round countdown each time the player uses a
    // stocked vending machine.
    private static final int VENDING_TIME_BONUS_SECONDS = 5;

    /*
     * Real-time round countdown, intended to back the lose condition later.
     * Instead of counting game-loop ticks (which drift when frames drop or the
     * loop lags), we anchor to the wall clock: the panel records the instant the
     * round ends and derives the remaining time from it. Any future display can
     * call getTimeRemainingSeconds() during a repaint and always read a value
     * true to real elapsed time, with no per-tick bookkeeping.
     */
    // Per-level round length, in seconds. Levels share all rules but get a
    // different timer, so the countdown (and thus difficulty) varies by level.
    // Level 1 is the open introduction map and gets the most generous clock;
    // the original map is now Level 2; the new, more labyrinthine map is Level 3
    // and gets the tightest clock.
    private static final int LEVEL_ONE_DURATION_SECONDS = 90;
    private static final int LEVEL_TWO_DURATION_SECONDS = 60;
    private static final int LEVEL_THREE_DURATION_SECONDS = 45;

    /*
     * Round length (in seconds) for a given level. Anything at or beyond the
     * final level uses the final level's duration; Level 1 (the introduction,
     * and any lower value) uses the most generous duration; otherwise Level 2.
     */
    public static int roundDurationSecondsForLevel(int level) {
        if (level >= GameGrid.MAX_LEVEL) {
            return LEVEL_THREE_DURATION_SECONDS;
        }
        if (level <= 1) {
            return LEVEL_ONE_DURATION_SECONDS;
        }
        return LEVEL_TWO_DURATION_SECONDS;
    }

    // Wall-clock instant (System.currentTimeMillis()) at which this round's timer hits zero.
    // Not armed in the constructor anymore: the round begins (and the countdown starts)
    // only when startGame() is called, so the panel can sit idle behind the title screen.
    private long roundEndsAtMillis;

    // True once the game has been started from the title screen. Gates the
    // keyboard-driven player movement so WASD does nothing while the title card
    // is showing (the panel is built eagerly in Main but kept invisible until
    // Start is pressed). startGame() flips this on and kicks off the game loop.
    private boolean started = false;

    /*
     * The level (round) the player is currently on, shown in the HUD next to the
     * timer. The game currently runs Level 2 and Level 3; Main sets this per
     * round via setCurrentLevel(). Kept as state on the panel (rather than
     * derived) so the HUD, the round timer and the win/next-level logic all read
     * the level from a single place. Defaults to the lowest playable level.
     */
    private int currentLevel = GameGrid.MIN_LEVEL;

    /*
     * The "Return to Title Screen" button shown only after the player loses.
     * It is a real Swing child component (so it is clickable) that the panel
     * keeps invisible until the defeat overlay appears. Its click runs the
     * onReturnToTitle callback wired by Main, which swaps the view back to the
     * title screen so the player can start a fresh round.
     */
    private JButton returnToTitleButton;

    // Action run when the player clicks the Return-to-Title button. Set by Main.
    private Runnable onReturnToTitle;

    /*
     * The "Next Level" button shown only after the player wins a round that has a
     * further level. Like the Return-to-Title button it is a hidden child
     * component revealed by the win check; its click runs the onNextLevel callback
     * wired by Main, which builds and starts the next level's panel.
     */
    private JButton nextLevelButton;

    // Action run when the player clicks the Next Level button. Set by Main.
    private Runnable onNextLevel;

    public GamePanel(Color color) {
        sprites = new ArrayList<>();
        backgroundSprites = new ArrayList<>();
        autoSprites = new ArrayList<>();
        setFocusable(true);
        setBackground(color);

        // Null layout so this otherwise custom-painted panel can position the
        // defeat-state button by hand, centered beneath the banner. The sprite
        // painting in paintComponent is independent of the layout manager.
        setLayout(null);
        returnToTitleButton = new JButton("Return to Title Screen");
        returnToTitleButton.setFont(new Font("SansSerif", Font.BOLD, 20));
        returnToTitleButton.setFocusPainted(false);
        returnToTitleButton.setVisible(false);
        returnToTitleButton.addActionListener(e -> {
            if (onReturnToTitle != null) {
                onReturnToTitle.run();
            }
        });
        add(returnToTitleButton);
        nextLevelButton = new JButton("Next Level");
        nextLevelButton.setFont(new Font("SansSerif", Font.BOLD, 20));
        nextLevelButton.setFocusPainted(false);
        nextLevelButton.setVisible(false);
        nextLevelButton.addActionListener(e -> {
            if (onNextLevel != null) {
                onNextLevel.run();
            }
        });
        add(nextLevelButton);
        // Keep the end-of-round buttons centered under the banner if the frame is
        // resized while a win/loss state is showing.
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                layoutReturnToTitleButton();
            }
        });

        // The Swing Timer acts as the central game loop.
        // Each tick calls update() for per-frame sprite logic, then repaint().
        // It is NOT started here: the round begins when startGame() is called,
        // so the panel does not advance the countdown or move sprites while the
        // title screen is still on top of it.
        gameTimer = new Timer(DEFAULT_TICK_MS, e -> {
            update();
            repaint();
        });
    }

    /*
     * Begins a round: arms the real-time countdown and starts the game loop.
     * Intended to be called once, when the player presses Start on the title
     * screen. Idempotent: pressing Start again (or any later call) does not
     * re-arm the clock or double-start the timer, so the running round is
     * never reset mid-play.
     */
    public void startGame() {
        if (this.started) {
            return;
        }
        this.started = true;
        // Arm the round countdown from the instant the player actually starts,
        // using the duration defined for the current level.
        long durationMs = roundDurationSecondsForLevel(this.currentLevel) * 1000L;
        this.roundEndsAtMillis = System.currentTimeMillis() + durationMs;
        this.gameTimer.start();
    }

    // True once startGame() has been called. Used to gate player input so the
    // RA does not move while the title screen is still showing.
    public boolean isStarted() {
        return this.started;
    }

    // The level (round) the player is currently on, as shown in the HUD.
    public int getCurrentLevel() {
        return this.currentLevel;
    }

    // Advances/sets the displayed level. Intended to be called by the future
    // level-skipping (Q) logic so the HUD stays in sync with the active round.
    public void setCurrentLevel(int level) {
        if (level >= GameGrid.MIN_LEVEL) {
            this.currentLevel = level;
        }
    }

    // True when a further level exists past the current one (used to decide
    // whether a win advances the player or completes the game).
    public boolean hasNextLevel() {
        return this.currentLevel < GameGrid.MAX_LEVEL;
    }

    /*
     * Registers the action to run when the player clicks the Return-to-Title
     * button after losing (Main uses it to swap the view back to the title screen).
     */
    public void setOnReturnToTitle(Runnable action) {
        this.onReturnToTitle = action;
    }

    /*
     * Registers the action to run when the player clicks the Next Level button
     * after winning a round that has a further level (Main builds and starts the
     * next level's panel).
     */
    public void setOnNextLevel(Runnable action) {
        this.onNextLevel = action;
    }

    /*
     * Lays out any visible end-of-round button so it sits centered horizontally
     * just below the end-of-round banner band. Called when a button is shown and
     * on resize. Only buttons currently visible are positioned (a win shows
     * Next Level, a loss shows Return to Title, and both share this slot since
     * win and loss never happen on the same round).
     */
    private void layoutEndOfRoundButtons() {
        int w = getWidth();
        int h = getHeight();
        // Match the vertical geometry used by drawCenteredBanner so the buttons
        // sit right under the banner rather than overlapping its text.
        int bannerHeight = Math.max(60, h / 6);
        int bannerBottom = (h - bannerHeight) / 2 + bannerHeight;
        int by = bannerBottom + 20;
        // A win can reveal both buttons at once (Next Level on top, Return to
        // Title below it), so lay them out in that order and advance `by` past
        // each visible button so they stack vertically instead of overlapping.
        for (JButton b : new JButton[] { nextLevelButton, returnToTitleButton }) {
            if (b != null && b.isVisible()) {
                Dimension pref = b.getPreferredSize();
                b.setBounds((w - pref.width) / 2, by, pref.width, pref.height);
                by += pref.height + 12;
            }
        }
    }

    // Convenience wrapper retained for the loss path.
    private void layoutReturnToTitleButton() {
        layoutEndOfRoundButtons();
    }

    /*
     * Game-loop update step, called by the timer on every tick.
     * This is the structural hook where per-frame movement and animation
     * logic will execute. Current key-driven movement (via bindKey) remains
     * unchanged; this method enables future timer-driven sprite updates.
     */
    private void update() {
        // Once the round has ended (win or loss), freeze all movement.
        // (The final repaint showing the end-of-round overlay already happened
        // on the tick that set the flag.)
        if (this.playerWon || this.playerLost) {
            return;
        }
        // Lose check runs first: if the clock has run out, the culprit has
        // escaped in the chaos and the round is over before any collision or
        // movement on this tick can be considered.
        checkTimeUp();
        if (this.playerLost) {
            return;
        }
        // Victory check runs BEFORE any movement this tick, so a collision is
        // caught even if the Culprit would wander off the shared tile on this
        // same tick (whether the player stepped onto it between ticks, or the
        // Culprit stepped onto the player on a previous tick).
        checkCulpritCollision();
        if (this.playerWon) {
            return;
        }
        // Throttle auto-movement so sprites don't slide every repaint frame.
        // The rest of the loop (and any keyboard-driven sprite moves) are
        // rendered by the repaint that immediately follows this call.
        this.tickCount++;
        if (this.tickCount >= AUTO_MOVE_TICKS) {
            this.tickCount = 0;
            for (PixelSprite s : autoSprites) {
                s.tryMoveToRandomWalkableNeighbor();
            }
        }
        // Independent of the move throttle: every tick, see whether the player
        // is standing on a stocked vending machine and, if so, empty it and
        // award the time bonus once.
        checkVendingMachineCollisions();
        // Independent of the move throttle: every tick, see whether the player
        // is standing on an available whistle and, if so, freeze the students
        // and remove the whistle from play.
        checkWhistleCollisions();
        // Independent of the move throttle: keep the player frozen/unfrozen as
        // students collide with them and as the freeze duration elapses. Runs
        // after the auto-move step so a student that just stepped onto the
        // player's tile this tick triggers the freeze immediately.
        updatePlayerFreeze();
        // Release the students' whistle freeze once its deadline elapses so they
        // resume their random walk.
        updateStudentFreeze();
    }

    /*
     * Detects the win condition: the RA player sharing the Culprit's tile
     * while the round countdown still has time left. Stepping onto each other
     * at any point before the clock hits zero wins; if the clock has already
     * run out, the collision no longer counts.
     */
    private void checkCulpritCollision() {
        if (this.player == null || this.culprit == null) {
            return;
        }
        // Winning is only possible while the round timer has not expired.
        if (isTimeUp()) {
            return;
        }
        int pRow = this.player.getRow();
        int pCol = this.player.getCol();
        if (pRow < 0 || pCol < 0) {
            return;
        }
        if (this.culprit.getRow() == pRow && this.culprit.getCol() == pCol) {
            applyWinState();
        }
    }

    /*
     * Switches the panel into its victory display state: stops the loop, flags
     * the win, and reveals the appropriate end-of-round button (Next Level on a
     * mid-game win, Return to Title once the whole game is won). Shared by the
     * catch-the-Culprit collision check and the Q skip on the final level.
     */
    private void applyWinState() {
        if (this.playerWon) {
            return;
        }
        this.playerWon = true;
        // Stop the loop so nothing else moves; the repaint scheduled after
        // this update() draws the final frame with the victory overlay.
        this.gameTimer.stop();
        if (hasNextLevel()) {
            // Mid-game win: only offer to advance. The Next Level button
            // runs its onNextLevel callback (wired in Main) to build and
            // start the following level's panel.
            if (nextLevelButton != null) {
                nextLevelButton.setVisible(true);
            }
        } else if (returnToTitleButton != null) {
            // Whole game won (final level): the game is complete, so reveal
            // the Return to Title button. Its onReturnToTitle callback (wired
            // in Main) swaps to the title card and drops this finished panel,
            // letting the Start button begin a fresh run with all the same
            // rules. Next Level stays hidden since there is no further level.
            returnToTitleButton.setVisible(true);
        }
        layoutEndOfRoundButtons();
        repaint();
    }

    /*
     * Public hook used by the Q skip on the final level (wired in Main): it makes
     * the panel behave exactly as if the player had won, showing the victory
     * overlay and the Return to Title button. No-op if a win is already set.
     */
    public void triggerWin() {
        applyWinState();
    }

    /*
     * Detects the lose condition: the round countdown reaching zero before the
     * player caught the Culprit. The culprit escapes in the chaos of the alarm,
     * so we freeze the loop; the repaint scheduled after this update() draws
     * the final frame with the defeat overlay.
     */
    private void checkTimeUp() {
        if (!isTimeUp()) {
            return;
        }
        this.playerLost = true;
        this.gameTimer.stop();
        // Reveal the Return-to-Title button so the player can replay (back to the
        // title screen) on any level. Make it visible BEFORE laying it out: the
        // layout helper only positions buttons that are already visible, so
        // showing it first guarantees it gets real bounds under the null layout
        // and is actually clickable. The timer still repaints once after this
        // update() returns, drawing the defeat banner; the button is a child
        // component shown on top of it.
        if (returnToTitleButton != null) {
            returnToTitleButton.setVisible(true);
            layoutReturnToTitleButton();
        }
    }

    // True once the player has caught the Culprit before time ran out.
    public boolean isPlayerWon() {
        return this.playerWon;
    }

    // True once the round timer has run out without the player catching the
    // Culprit (i.e. the culprit escaped).
    public boolean isPlayerLost() {
        return this.playerLost;
    }

    // Sets the Culprit sprite that the win condition tracks against the player.
    public void setCulprit(PixelSprite culprit) {
        this.culprit = culprit;
    }

    /*
     * Detects the RA player standing on the same tile as a stocked vending
     * machine. Only the player triggers the payout (other wandering sprites
     * may share the tile without affecting the machine). The first time the
     * player lands on a stocked machine it adds time to the round countdown
     * and swaps to its empty art; empty machines do nothing on later visits.
     */
    private void checkVendingMachineCollisions() {
        if (this.player == null || this.vendingMachines.isEmpty()) {
            return;
        }
        int pRow = this.player.getRow();
        int pCol = this.player.getCol();
        if (pRow < 0 || pCol < 0) {
            return;
        }
        for (VendingMachineSprite vm : this.vendingMachines) {
            if (vm.isStocked() && vm.getRow() == pRow && vm.getCol() == pCol) {
                addTimeSeconds(VENDING_TIME_BONUS_SECONDS);
                vm.empty();
            }
        }
    }

    // Registers a student so the game loop can detect it colliding with the
    // player and apply the freeze.
    public void addStudent(StudentSprite student) {
        this.students.add(student);
    }

    // Registers a whistle so the game loop can detect the player stepping on it.
    public void addWhistle(WhistleSprite whistle) {
        this.whistles.add(whistle);
    }

    /*
     * Detects the RA player standing on the same tile as an available whistle.
     * Only the player triggers the effect (students wandering over a whistle do
     * nothing). The first time the player lands on an available whistle, every
     * student is frozen in place for STUDENT_FREEZE_SECONDS and the whistle is
     * removed from view so it cannot pay out again. The player, the Culprit, and
     * the round countdown are deliberately left untouched.
     */
    private void checkWhistleCollisions() {
        if (this.player == null || this.whistles.isEmpty()) {
            return;
        }
        int pRow = this.player.getRow();
        int pCol = this.player.getCol();
        if (pRow < 0 || pCol < 0) {
            return;
        }
        for (WhistleSprite w : this.whistles) {
            if (w.isAvailable() && w.getRow() == pRow && w.getCol() == pCol) {
                freezeStudents(STUDENT_FREEZE_SECONDS);
                w.use();
            }
        }
    }

    /*
     * Freezes all roaming students for the given number of seconds by disabling
     * their auto-walk and pushing out the wall-clock deadline at which they
     * resume. Re-blowing (a later whistle) simply extends the deadline, so the
     * longest active freeze always wins. The student freeze only locks the
     * AI random walk; the RA player's keyboard movement, the Culprit, and the
     * round countdown are not affected here.
     */
    private void freezeStudents(int seconds) {
        if (this.students.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        long until = now + seconds * 1000L;
        // Extend (never shorten) the active freeze window.
        this.studentsFrozenUntilMillis = Math.max(this.studentsFrozenUntilMillis, until);
        for (StudentSprite student : this.students) {
            student.setAutoMoveEnabled(false);
        }
    }

    /*
     * Releases the student freeze once its wall-clock deadline passes by
     * re-enabling each student's auto-walk. Runs every tick and is cheap when no
     * freeze is active (students are already moving). Independent of the
     * player's own freeze and of the round countdown.
     */
    private void updateStudentFreeze() {
        if (this.students.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (this.studentsFrozenUntilMillis != 0 && now >= this.studentsFrozenUntilMillis) {
            this.studentsFrozenUntilMillis = 0;
            for (StudentSprite student : this.students) {
                student.setAutoMoveEnabled(true);
            }
        }
    }

    /*
     * Manages the player freeze triggered by student collisions. Each tick it
     * first releases the freeze once the wall-clock deadline passes, then
     * re-freezes the player if any student currently shares their tile (which
     * also refreshes the deadline). The freeze only locks the player's manual
     * keyboard movement; students keep wandering, and the round countdown is
     * unaffected. The Culprit and vending machines are never touched here.
     */
    private void updatePlayerFreeze() {
        if (this.player == null || this.students.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        // Release the freeze if its deadline has passed.
        if (this.player.isFrozen() && now >= this.playerFrozenUntilMillis) {
            this.player.setFrozen(false);
        }
        // Re-freeze (and refresh the deadline) if any student shares the tile.
        int pRow = this.player.getRow();
        int pCol = this.player.getCol();
        if (pRow < 0 || pCol < 0) {
            return;
        }
        for (StudentSprite student : this.students) {
            if (student.getRow() == pRow && student.getCol() == pCol) {
                this.player.setFrozen(true);
                this.playerFrozenUntilMillis = now + PLAYER_FREEZE_SECONDS * 1000L;
                break;
            }
        }
    }

    /*
     * Extends the round countdown by the given number of seconds by pushing
     * the wall-clock deadline out. This is the lose-condition timer only; it
     * has no effect on the game-loop tick rate that drives sprite movement.
     */
    public void addTimeSeconds(int seconds) {
        if (seconds <= 0) {
            return;
        }
        // If the round already elapsed, restart from "now" so the bonus is
        // actually usable; otherwise just push the existing deadline out.
        long now = System.currentTimeMillis();
        long base = Math.max(this.roundEndsAtMillis, now);
        this.roundEndsAtMillis = base + seconds * 1000L;
    }

    // Sets the player-controlled sprite that vending-machine collisions track.
    public void setPlayer(PixelSprite player) {
        this.player = player;
    }

    // Registers a vending machine so the game loop can detect player collisions.
    public void addVendingMachine(VendingMachineSprite vm) {
        this.vendingMachines.add(vm);
    }

    /*
     * Remaining time on the round countdown, in whole seconds, clamped at zero.
     * Derived from the wall clock on each call, so it stays accurate even if the
     * game loop drops or lags frames. A future HUD can render this directly.
     */
    public int getTimeRemainingSeconds() {
        long remainingMs = getTimeRemainingMillis();
        // Round up so the display shows the starting value at t=0 and only
        // reaches 0 once the countdown has truly elapsed.
        return (int) Math.ceil(remainingMs / 1000.0);
    }

    // Remaining time on the round countdown, in milliseconds, clamped at zero.
    public long getTimeRemainingMillis() {
        long remaining = this.roundEndsAtMillis - System.currentTimeMillis();
        return Math.max(0, remaining);
    }

    /*
     * True once the round countdown has reached zero. This is the raw lose
     * signal only; no game-over handling is wired up here yet, per scope.
     */
    public boolean isTimeUp() {
        return getTimeRemainingMillis() <= 0;
    }

    // Method to add sprites to the game panel
    public void addSprite(Sprite s) {
        this.sprites.add(s);
    }

    /*
     * Adds a sprite to the background layer. Background sprites are painted
     * before all regular sprites, so any sprite that occupies the same tile
     * (e.g. a student stepping onto a vending machine) is drawn on top of
     * them and remains fully visible.
     */
    public void addBackgroundSprite(Sprite s) {
        this.backgroundSprites.add(s);
    }

    /*
     * Registers a grid-positioned sprite so the game timer will nudge it to
     * a random walkable neighbor every AUTO_MOVE_TICKS ticks. Sprites added
     * here must also be added via addSprite() so they get drawn.
     */
    public void addAutoSprite(PixelSprite s) {
        this.autoSprites.add(s);
    }

    /*
     * Binds a key (e.g. KeyEvent.VK_W) to an action using Swing key bindings.
     * Key bindings fire whenever the panel has focus, unlike a raw KeyListener.
     * The panel is made focusable in the constructor and requested focus on show.
     *
     * The bound action only mutates game state (e.g. attempts a sprite move);
     * it does NOT trigger a repaint directly. The game-loop timer is the single
     * authority that repaints, so movement driven by keys is rendered on the
     * next tick together with any timer-driven updates.
     */
    public void bindKey(int keyCode, Runnable action) {
        String name = "key_" + keyCode;
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(
            KeyStroke.getKeyStroke(keyCode, 0), name);
        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                // Record the intent; the game timer performs the repaint.
                action.run();
            }
        });
    }

    // Method that loops through all sprites and draws them every time repaint is called by the timer
    protected void paintComponent(Graphics g) {
        // This super call is required!
        super.paintComponent(g);
        // Background layer first (grid, vending machines), so everything on
        // the regular sprite layer paints over them.
        for (Sprite s : backgroundSprites) {
            s.draw((Graphics2D) g, s.getX(), s.getY(), getWidth(), getHeight());
        }
        // Loop through sprites and call draw on each
        for (Sprite s : sprites) {
            s.draw((Graphics2D) g, s.getX(), s.getY(), getWidth(), getHeight());
        }
        // HUD (timer + level): drawn after sprites but before end-of-round
        // banners so the player can always see time remaining and current level.
        if (this.started) {
            drawTimerHUD(g);
        }
        // Victory overlay: drawn last so it covers the frozen final frame.
        if (this.playerWon) {
            if (hasNextLevel()) {
                drawCenteredBanner(g,
                    "Level " + this.currentLevel + " complete! You caught the South Hall Smoker.");
            } else {
                drawCenteredBanner(g, "You caught the South Hall Smoker! You win the game!");
            }
        } else if (this.playerLost) {
            drawCenteredBanner(g, "The South Hall Smoker escaped in the chaos of the alarm. You lose!");
        }
    }

    /*
     * Paints the round countdown timer in the top-right corner of the panel in
     * MM:SS format, and the current level immediately to its left. The timer
     * value is derived from the wall-clock deadline (roundEndsAtMillis) on every
     * repaint, so it stays accurate even if frames are dropped. The timer text
     * turns red when fewer than 10 seconds remain. Both boxes share the same
     * font size, height and vertical position so the HUD reads as one row.
     */
    private void drawTimerHUD(Graphics g) {
        int remainingSeconds = getTimeRemainingSeconds();
        int minutes = remainingSeconds / 60;
        int seconds = remainingSeconds % 60;
        String timeText = String.format("Time: %02d:%02d", minutes, seconds);
        String levelText = String.format("Level: %d", this.currentLevel);

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                            RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int fontSize = Math.max(18, getHeight() / 25);
        g2.setFont(new Font("SansSerif", Font.BOLD, fontSize));
        FontMetrics fm = g2.getFontMetrics();

        int padding = 8;
        int boxHeight = fm.getHeight() + padding * 2;
        int boxY = 10;
        int gap = 10; // horizontal space between the two HUD boxes
        int margin = 10; // right-edge margin from the panel border

        // Timer box: anchored to the top-right corner.
        int timerBoxWidth = fm.stringWidth(timeText) + padding * 2;
        int timerBoxX = getWidth() - timerBoxWidth - margin;

        // Level box: drawn just to the left of the timer box.
        int levelBoxWidth = fm.stringWidth(levelText) + padding * 2;
        int levelBoxX = timerBoxX - gap - levelBoxWidth;

        drawHUDBox(g2, fm, levelText, levelBoxX, boxY, levelBoxWidth, boxHeight,
                   padding, Color.WHITE);

        // Timer text turns red when time is running low, white otherwise.
        Color timerColor = (remainingSeconds <= 10) ? Color.RED : Color.WHITE;
        drawHUDBox(g2, fm, timeText, timerBoxX, boxY, timerBoxWidth, boxHeight,
                   padding, timerColor);

        g2.dispose();
    }

    /*
     * Draws a single rounded, semi-transparent HUD box with left-aligned text
     * of the given color. Shared by the timer and level displays so they look
     * identical apart from their contents.
     */
    private void drawHUDBox(Graphics2D g2, FontMetrics fm, String text,
                            int boxX, int boxY, int boxWidth, int boxHeight,
                            int padding, Color textColor) {
        g2.setColor(new Color(0, 0, 0, 160));
        g2.fillRoundRect(boxX, boxY, boxWidth, boxHeight, 10, 10);
        g2.setColor(textColor);
        int textX = boxX + padding;
        int textY = boxY + padding + fm.getAscent();
        g2.drawString(text, textX, textY);
    }

    /*
     * Paints a semi-transparent banner across the middle of the panel with the
     * given message centered on it. Used by the victory and loss end-of-round
     * states. The loss message is long, so the font is auto-shrunk until the
     * whole line fits within the panel width (with a side margin), guaranteeing
     * it never spills off-screen.
     */
    private void drawCenteredBanner(Graphics g, String message) {
        int w = getWidth();
        int h = getHeight();
        int bannerHeight = Math.max(60, h / 6);
        int bannerY = (h - bannerHeight) / 2;

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(new Color(0, 0, 0, 180));
        g2.fillRect(0, bannerY, w, bannerHeight);

        g2.setColor(Color.WHITE);
        // Start at the banner-proportional size, then shrink step-by-step until
        // the rendered line fits inside the usable width (panel minus margins).
        int margin = 20;
        int usableWidth = Math.max(10, w - margin * 2);
        float size = bannerHeight * 0.35f;
        g2.setFont(getFont().deriveFont(Font.BOLD, size));
        FontMetrics fm = g2.getFontMetrics();
        while (fm.stringWidth(message) > usableWidth && size > 8f) {
            size -= 1f;
            g2.setFont(getFont().deriveFont(Font.BOLD, size));
            fm = g2.getFontMetrics();
        }
        int textX = (w - fm.stringWidth(message)) / 2;
        int textY = bannerY + (bannerHeight - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(message, textX, textY);
        g2.dispose();
    }

}


