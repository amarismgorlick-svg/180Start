import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;

/**
 * GamePanel class
 * JPanel with a Swing Timer game loop: updates sprite positions and repaints.
 *
 * This class is the GUI layer only. All of the actual game rules (the round
 * countdown, win/lose conditions, the vending-machine time bonus, and the
 * student/whistle freezes) live in the window-free GameLogic class, which a
 * JUnit test can exercise directly without ever creating a window. The panel
 * asks GameLogic what should happen and then performs the visual/sprite side
 * effects (stopping the timer, revealing buttons, emptying a machine, hiding a
 * whistle, toggling sprite movement flags).
 *
 * @author Amaris Gorlick, Qwen3
 * @version December 13, 2026
 */

class GamePanel extends JPanel {
    private final ArrayList<Sprite> sprites;
    // Background layer (grid, vending machines, whistles) drawn under sprites
    private final ArrayList<Sprite> backgroundSprites;
    // Sprites the game loop auto-moves (Culprit, students)
    private final ArrayList<PixelSprite> autoSprites;
    private final Timer gameTimer;
    // ~16 ms per tick => 60 FPS
    private static final int DEFAULT_TICK_MS = 16;
    // Throttle auto-move to ~240 ms per tile (15 ticks at 16 ms)
    private static final int AUTO_MOVE_TICKS = 15;
    private int tickCount = 0;
    // The culprit cadence: ~240 ms per tile (15 ticks at 16 ms), the same pace
    // as the shared auto-move — a middle ground between the original 13 (too fast
    // to catch) and 17 (too easy).
    private static final int CULPRIT_MOVE_TICKS = 15;
    private int culpritTickCount = 0;

    // The pure, window-free rules engine. The panel owns one and delegates every
    // timing / win / lose / scoring / freeze decision to it.
    private final GameLogic logic = new GameLogic();

    /*
     * Player and interactable sprites tracked by the game loop for collision
     * checks (vending-machine bonus, culprit victory, student freeze, whistle).
     * Optional: when unset, the checks are no-ops.
     */
    private PixelSprite player;
    private final ArrayList<VendingMachineSprite> vendingMachines = new ArrayList<>();

    // Culprit: catching it before the countdown ends wins the round. Null until
    // wired in Main (then the win check is a no-op).
    private PixelSprite culprit;

    // Students: stepping onto the player freezes the player briefly. Only the
    // player's manual movement locks; students keep wandering. Culprit and
    // vending machines are intentionally unaffected.
    private final ArrayList<StudentSprite> students = new ArrayList<>();

    // Whistles: stepping on one freezes all students briefly and removes the
    // whistle (one-shot). Does not affect the RA, Culprit, or countdown.
    private final ArrayList<WhistleSprite> whistles = new ArrayList<>();

    // Hidden until the defeat overlay appears; click runs onReturnToTitle.
    private JButton returnToTitleButton;

    // Action run when Return-to-Title is clicked. Set by Main.
    private Runnable onReturnToTitle;

    // Hidden until the win overlay appears on a non-final level; runs onNextLevel.
    private JButton nextLevelButton;

    // Action run when Next Level is clicked. Set by Main.
    private Runnable onNextLevel;

    // Fixed on-screen size for the whole panel. Locking this (and using
    // frame.pack() in Main) makes the window render at identical dimensions
    // regardless of the host environment, e.g. the EdLesson submission window.
    public static final int PANEL_WIDTH = 800;
    public static final int PANEL_HEIGHT = 800;

    public GamePanel(Color color) {
        sprites = new ArrayList<>();
        backgroundSprites = new ArrayList<>();
        autoSprites = new ArrayList<>();
        setFocusable(true);
        setBackground(color);

        // Pin the panel to a single size so the CardLayout/root never shrinks or
        // stretches it; Main packs the frame around this exact dimension.
        Dimension panelSize = new Dimension(PANEL_WIDTH, PANEL_HEIGHT);
        setPreferredSize(panelSize);
        setMinimumSize(panelSize);
        setMaximumSize(panelSize);

        // Null layout so the end-of-round buttons can be positioned by hand.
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
        // Re-center end-of-round buttons on resize.
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                layoutReturnToTitleButton();
            }
        });

        // The Swing Timer is the game loop: update() then repaint() per tick.
        // Not started here; startGame() arms the countdown and begins the loop.
        gameTimer = new Timer(DEFAULT_TICK_MS, e -> {
            update();
            repaint();
        });
    }

    // Expose the rules engine (read-only delegation) for tests/diagnostics.
    GameLogic getLogic() {
        return this.logic;
    }

    /*
     * Begins a round: arms the countdown and starts the game loop. Idempotent
     * so a repeated Start never resets a running round.
     */
    public void startGame() {
        if (this.logic.isStarted()) {
            return;
        }
        // GameLogic arms the per-level countdown internally.
        this.logic.startRound();
        this.gameTimer.start();
    }

    // True once startGame() ran; gates player input until the game is on screen.
    public boolean isStarted() {
        return this.logic.isStarted();
    }

    // The current level (round), as shown in the HUD.
    public int getCurrentLevel() {
        return this.logic.getCurrentLevel();
    }

    // Sets the displayed level so the HUD stays in sync with the active round.
    public void setCurrentLevel(int level) {
        this.logic.setCurrentLevel(level);
    }

    // True when a further level exists past the current one (used to decide
    // whether a win advances the player or completes the game).
    public boolean hasNextLevel() {
        return this.logic.hasNextLevel();
    }

    // Round length (in seconds) for a level; delegated to the rules engine.
    public static int roundDurationSecondsForLevel(int level) {
        return GameLogic.roundDurationSecondsForLevel(level);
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
     * Centers any visible end-of-round button just below the banner. A win may
     * show both buttons; they stack vertically (Next Level first) so they do
     * not overlap. Only currently-visible buttons are positioned.
     */
    private void layoutEndOfRoundButtons() {
        int w = getWidth();
        int h = getHeight();
        // Match drawCenteredBanner geometry so buttons sit under the text.
        int bannerHeight = Math.max(60, h / 6);
        int bannerBottom = (h - bannerHeight) / 2 + bannerHeight;
        int by = bannerBottom + 20;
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
     * Game-loop update step, called by the timer every tick.
     */
    private void update() {
        // Once the round ends (win/loss), freeze all movement.
        if (this.logic.isPlayerWon() || this.logic.isPlayerLost()) {
            return;
        }
        // Lose check first: if the clock ran out, the culprit escaped.
        if (this.logic.checkLose()) {
            revealReturnToTitle();
            return;
        }
        // Victory check before movement so a collision is caught even if the
        // Culprit would wander off the shared tile this same tick.
        checkCulpritCollision();
        if (this.logic.isPlayerWon()) {
            return;
        }
        // Throttle auto-movement so sprites don't slide every frame. Students (and
        // any other auto-sprite) move on the shared cadence; the culprit is skipped
        // here and moved on its own faster clock below.
        this.tickCount++;
        if (this.tickCount >= AUTO_MOVE_TICKS) {
            this.tickCount = 0;
            for (PixelSprite s : autoSprites) {
                if (s == culprit) {
                    continue;
                }
                s.tryMoveToRandomWalkableNeighbor();
            }
        }
        // Culprit moves faster than the rest so it is harder to corner.
        this.culpritTickCount++;
        if (this.culpritTickCount >= CULPRIT_MOVE_TICKS) {
            this.culpritTickCount = 0;
            if (this.culprit != null) {
                this.culprit.tryMoveToRandomWalkableNeighbor();
            }
        }
        // Collision effects run every tick, independent of the move throttle.
        checkVendingMachineCollisions();
        checkWhistleCollisions();
        // updatePlayerFreeze runs after auto-move so a student that just
        // stepped onto the player this tick freezes it immediately.
        updatePlayerFreeze();
        updateStudentFreeze();
    }

    /*
     * Win condition: the RA player shares the Culprit's tile while the round
     * still has time left. The rules live in GameLogic.checkWin; this only
     * supplies the sprite coordinates and reacts to a win with the GUI side
     * effects (stop the loop, reveal the appropriate button).
     */
    private void checkCulpritCollision() {
        if (this.player == null || this.culprit == null) {
            return;
        }
        boolean won = this.logic.checkWin(
                this.player.getRow(), this.player.getCol(),
                this.culprit.getRow(), this.culprit.getCol());
        if (won) {
            applyWinState();
        }
    }

    /*
     * Switches into the victory state: stops the loop and reveals
     * Next Level (mid-game) or Return to Title (final level).
     */
    private void applyWinState() {
        this.gameTimer.stop();
        if (hasNextLevel()) {
            // Mid-game win: offer to advance via the onNextLevel callback.
            if (nextLevelButton != null) {
                nextLevelButton.setVisible(true);
            }
        } else if (returnToTitleButton != null) {
            // Game complete (final level): reveal Return to Title to restart.
            returnToTitleButton.setVisible(true);
        }
        layoutEndOfRoundButtons();
        repaint();
    }

    /*
     * Public hook for the Q skip on the final level: behaves as if the player
     * won. No-op if a win/loss is already set.
     */
    public void triggerWin() {
        if (this.logic.isPlayerWon() || this.logic.isPlayerLost()) {
            return;
        }
        this.logic.triggerWin();
        applyWinState();
    }

    /*
     * GUI side effect for the defeat state: stop the loop and reveal the
     * return-to-title button. The decision to lose lives in GameLogic.
     */
    private void revealReturnToTitle() {
        this.gameTimer.stop();
        // Make the button visible BEFORE laying it out: the layout helper only
        // positions already-visible buttons, so this guarantees clickable bounds.
        if (returnToTitleButton != null) {
            returnToTitleButton.setVisible(true);
            layoutReturnToTitleButton();
        }
    }

    // True once the player has caught the Culprit before time ran out.
    public boolean isPlayerWon() {
        return this.logic.isPlayerWon();
    }

    // True once the round timer has run out without the player catching the
    // Culprit (i.e. the culprit escaped).
    public boolean isPlayerLost() {
        return this.logic.isPlayerLost();
    }

    // Sets the Culprit sprite that the win condition tracks against the player.
    public void setCulprit(PixelSprite culprit) {
        this.culprit = culprit;
    }

    /*
     * Payout when the player stands on a stocked vending machine: adds time and
     * swaps to empty art. Only the player triggers it; empty machines are inert.
     * The bonus amount is decided by GameLogic.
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
            boolean paidOut = this.logic.applyVendingBonus(
                    pRow, pCol, vm.getRow(), vm.getCol(), vm.isStocked());
            if (paidOut) {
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
     * Player standing on an available whistle freezes all students briefly and
     * removes the whistle (one-shot). Students wandering over it do nothing;
     * the player, Culprit and countdown are untouched. The freeze duration is
     * decided by GameLogic.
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
            if (w.isAvailable() && GameLogic.sameTile(pRow, pCol, w.getRow(), w.getCol())) {
                this.logic.freezeStudents();
                w.use();
            }
        }
    }

    /*
     * Re-enables student auto-walk once the (GameLogic-owned) freeze deadline
     * passes. Cheap when no freeze is active.
     */
    private void updateStudentFreeze() {
        if (this.students.isEmpty()) {
            return;
        }
        this.logic.updateStudentFreeze();
        if (!this.logic.areStudentsFrozen()) {
            for (StudentSprite student : this.students) {
                student.setAutoMoveEnabled(true);
            }
        } else {
            for (StudentSprite student : this.students) {
                student.setAutoMoveEnabled(false);
            }
        }
    }

    /*
     * Player freeze from student collisions: releases when the deadline passes,
     * re-freezes (and refreshes the deadline) while a student shares the tile.
     * Only locks the player's keyboard movement; students keep wandering. The
     * freeze window is owned by GameLogic.
     */
    private void updatePlayerFreeze() {
        if (this.player == null || this.students.isEmpty()) {
            return;
        }
        // Release the freeze if its deadline has passed.
        this.logic.updatePlayerFreeze();
        this.player.setFrozen(this.logic.isPlayerFrozen());
        // Re-freeze (and refresh the deadline) if any student shares the tile.
        int pRow = this.player.getRow();
        int pCol = this.player.getCol();
        if (pRow < 0 || pCol < 0) {
            return;
        }
        for (StudentSprite student : this.students) {
            if (GameLogic.sameTile(pRow, pCol, student.getRow(), student.getCol())) {
                this.logic.freezePlayer();
                this.player.setFrozen(true);
                break;
            }
        }
    }

    /*
     * Extends the round countdown (lose-condition timer) by `seconds`. No effect
     * on the loop tick rate. Delegated to GameLogic.
     */
    public void addTimeSeconds(int seconds) {
        this.logic.addTimeSeconds(seconds);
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
     * Remaining round time in whole seconds (clamped at 0), derived from the
     * wall clock so dropped frames never drift it.
     */
    public int getTimeRemainingSeconds() {
        return this.logic.getTimeRemainingSeconds();
    }

    // Remaining time on the round countdown, in milliseconds, clamped at zero.
    public long getTimeRemainingMillis() {
        return this.logic.getTimeRemainingMillis();
    }

    /*
     * True once the round countdown has reached zero.
     */
    public boolean isTimeUp() {
        return this.logic.isTimeUp();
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
        if (this.logic.isStarted()) {
            drawTimerHUD(g);
        }
        // Victory overlay: drawn last so it covers the frozen final frame.
        if (this.logic.isPlayerWon()) {
            if (hasNextLevel()) {
                drawCenteredBanner(g,
                    "Level " + getCurrentLevel() + " complete! You caught the South Hall Smoker.");
            } else {
                drawCenteredBanner(g, "You caught the South Hall Smoker! You win the game!");
            }
        } else if (this.logic.isPlayerLost()) {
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
        String levelText = String.format("Level: %d", getCurrentLevel());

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
