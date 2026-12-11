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
     * Real-time round countdown, intended to back the lose condition later.
     * Instead of counting game-loop ticks (which drift when frames drop or the
     * loop lags), we anchor to the wall clock: the panel records the instant the
     * round ends and derives the remaining time from it. Any future display can
     * call getTimeRemainingSeconds() during a repaint and always read a value
     * true to real elapsed time, with no per-tick bookkeeping.
     */
    // Total length of a round in milliseconds (placeholder; tune in the game-balance step).
    private static final int ROUND_DURATION_MS = 60 * 1000;

    // Wall-clock instant (System.currentTimeMillis()) at which this round's timer hits zero.
    private long roundEndsAtMillis;

    public GamePanel(Color color) {
        sprites = new ArrayList<>();
        autoSprites = new ArrayList<>();
        setFocusable(true);
        setBackground(color);
        // Start the real-time round countdown from the moment the panel is built.
        this.roundEndsAtMillis = System.currentTimeMillis() + ROUND_DURATION_MS;

        // The Swing Timer acts as the central game loop.
        // Each tick calls update() for per-frame sprite logic, then repaint().
        gameTimer = new Timer(DEFAULT_TICK_MS, e -> {
            update();
            repaint();
        });
        gameTimer.start();
    }

    /*
     * Game-loop update step, called by the timer on every tick.
     * This is the structural hook where per-frame movement and animation
     * logic will execute. Current key-driven movement (via bindKey) remains
     * unchanged; this method enables future timer-driven sprite updates.
     */
    private void update() {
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
        // Loop through sprites and call draw on each
        for (Sprite s : sprites) {
            s.draw((Graphics2D) g, s.getX(), s.getY(), getWidth(), getHeight());
        }
    }

}


