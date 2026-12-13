import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;

/**
 * Main class
 * Creates the SwingUtilities invoke later
 * Initializes the GamePanel object and adds sprites
 *
 * @author Amaris Gorlick, Qwen3
 * @version April 10, 2026
 */

public class Main {

    // Card names used by the root CardLayout to swap between screens.
    private static final String TITLE_CARD = "title";
    private static final String GAME_CARD = "game";

    // Main method for the program
    public static void main(String[] args) {
        // Run the GUI
        createGUI();
    }

    /*
     * Sets up the JFrame with a CardLayout that swaps between the title
     * screen and the live game. Each level starts with a fresh GamePanel.
     * On a win, the Next Level button advances; on a loss, Return-to-Title
     * discards the panel so the player can start over.
     */
    private static void createGUI() {
        SwingUtilities.invokeLater(() -> {
            // Initialize JFrame
            JFrame frame = new JFrame("Sprite Example");

            CardLayout cardLayout = new CardLayout();
            JPanel root = new JPanel(cardLayout);

            // Build the title screen card. Its Start button installs a fresh game
            // and flips to it. A holder tracks the currently-mounted game panel so
            // the next Start / advance / return can remove and replace it.
            TitleScreen titleScreen = new TitleScreen();
            final GamePanel[] currentGame = new GamePanel[1];

            // Runnable shared by every game panel: go back to the title screen and
            // drop the finished game so a later Start builds a clean one.
            Runnable returnToTitle = () -> {
                cardLayout.show(root, TITLE_CARD);
                if (currentGame[0] != null) {
                    root.remove(currentGame[0]);
                    currentGame[0] = null;
                }
            };

            // Recursive level launcher held in a one-element array so its body can
            // reference itself (the Next Level button advances via level + 1).
            final java.util.function.IntConsumer[] startLevel =
                new java.util.function.IntConsumer[1];
            startLevel[0] = (level) -> {
                // Discard any previous game before mounting a fresh one.
                if (currentGame[0] != null) {
                    root.remove(currentGame[0]);
                }
                // The Next Level action re-enters this launcher with the next level.
                // It is only ever triggered from a non-final level, so level + 1 is
                // always a defined layout.
                Runnable nextLevel = () -> startLevel[0].accept(level + 1);
                GamePanel panel = buildGamePanel(level, returnToTitle, nextLevel);
                currentGame[0] = panel;
                root.add(panel, GAME_CARD);
                cardLayout.show(root, GAME_CARD);
                panel.startGame();
                // Re-assert focus on the game panel AFTER the card layout has
                // performed its show/validate pass. Calling requestFocusInWindow()
                // synchronously here can silently fail because the panel is not yet
                // displayable/focusable in its new position; deferring to the end of
                // the event queue guarantees WASD works immediately without the
                // player having to click the screen first.
                SwingUtilities.invokeLater(panel::requestFocusInWindow);
            };

            titleScreen.getStartButton().addActionListener(
                e -> startLevel[0].accept(GameGrid.MIN_LEVEL));

            // Add the title card and start on it. The game card is added on demand.
            root.add(titleScreen, TITLE_CARD);
            cardLayout.show(root, TITLE_CARD);

            // Set up the frame parameters and make visible
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            // Add the content first so pack() can measure it.
            frame.add(root);
            // Size the window to its content's preferred size (the fixed-size
            // GamePanel / title card) as a sensible default. The panel rendering is
            // fully proportional, so the window may be resized or maximized to fill
            // the EdLesson area without distorting the grid or sprites.
            frame.pack();
            frame.setResizable(true);
            // Launch maximized so the game fills the available screen in EdLesson;
            // the player can still restore/resize if they prefer the compact size.
            frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
            frame.setLocationRelativeTo(null);

            // When the window is maximized, restored, re-activated (e.g. clicking
            // its taskbar entry) or resized, the OS title-bar control briefly holds
            // focus, which strands the GamePanel's WHEN_IN_FOCUSED_WINDOW key
            // bindings and forces the player to click the screen before WASD works.
            // Route focus straight back to the active game panel on every such event.
            final GamePanel[] active = currentGame;
            java.awt.event.ComponentListener focusRestorer = new java.awt.event.ComponentAdapter() {
                @Override
                public void componentResized(java.awt.event.ComponentEvent e) {
                    refocus(active[0]);
                }
                @Override
                public void componentShown(java.awt.event.ComponentEvent e) {
                    refocus(active[0]);
                }
            };
            frame.addComponentListener(focusRestorer);
            frame.addWindowListener(new java.awt.event.WindowAdapter() {
                @Override
                public void windowActivated(java.awt.event.WindowEvent e) {
                    refocus(active[0]);
                }
            });

            frame.setVisible(true);
            // Initial grab once the window is real (covers the launch-maximized case
            // when the game is later started from the title screen).
            refocus(currentGame[0]);
        });
    }

    /*
     * Safely returns keyboard focus to the currently-mounted game panel (if any)
     * by deferring the request to the end of the event queue. Called whenever the
     * window is resized/maximized/re-activated so WASD keeps working without the
     * player needing to click the screen first. No-op when null (e.g. on the
     * title screen).
     */
    private static void refocus(GamePanel panel) {
        if (panel == null) {
            return;
        }
        SwingUtilities.invokeLater(panel::requestFocusInWindow);
    }

    /*
     * Builds a fully-wired GamePanel for the given level: grid, sprites,
     * key bindings. Returned NOT started; caller shows it and calls
     * startGame(). onReturnToTitle wires to defeat; onNextLevel to advance.
     */
    private static GamePanel buildGamePanel(int level, Runnable onReturnToTitle,
                                            Runnable onNextLevel) {
        GamePanel panel = new GamePanel(Color.decode("#DC143C"));
        panel.setCurrentLevel(level);
        panel.setOnReturnToTitle(onReturnToTitle);
        panel.setOnNextLevel(onNextLevel);

        // Background layer: grid, vending machines, whistles (drawn under chars)
        GameGrid gameGrid = new GameGrid(level);
        panel.addBackgroundSprite(new GridSprite(gameGrid));

        // Directional sprites: RA (keyboard) and Culprit (auto-wander)
        RASprite ra = new RASprite("RA.png", gameGrid, GameGrid.SPAWN);
        panel.addSprite(ra);
        panel.setPlayer(ra);
        CulpritSprite culprit = new CulpritSprite("Culprit.png", gameGrid, GameGrid.SPAWN_C);
        // The culprit flees the RA along the shortest route away, so wire the
        // player into it (see CulpritSprite.tryMoveToRandomWalkableNeighbor).
        culprit.setPlayer(ra);
        panel.addSprite(culprit);
        panel.addAutoSprite(culprit);
        panel.setCulprit(culprit);
        // Students: auto-wander, collide with RA to freeze it
        for (int[] s : gameGrid.findTiles(GameGrid.SPAWN_S)) {
            StudentSprite student = new StudentSprite("Student.png", gameGrid, s[0], s[1]);
            panel.addSprite(student);
            panel.addAutoSprite(student);
            panel.addStudent(student);
        }
        // Vending machines: stationary, step-on time bonus
        for (int[] v : gameGrid.findTiles(GameGrid.VENDING)) {
            VendingMachineSprite vm = new VendingMachineSprite(gameGrid, v[0], v[1]);
            panel.addBackgroundSprite(vm);
            panel.addVendingMachine(vm);
        }
        // Whistles: stationary, step-on student freeze, one-shot
        for (int[] w : gameGrid.findTiles(GameGrid.WHISTLE)) {
            WhistleSprite whistle = new WhistleSprite(gameGrid, w[0], w[1]);
            panel.addBackgroundSprite(whistle);
            panel.addWhistle(whistle);
        }

        // WASD moves RA (gated on isStarted so keys are ignored pre-game)
        panel.bindKey(KeyEvent.VK_W, () -> { if (panel.isStarted()) ra.tryMove(-1, 0); });
        panel.bindKey(KeyEvent.VK_S, () -> { if (panel.isStarted()) ra.tryMove(1, 0); });
        panel.bindKey(KeyEvent.VK_D, () -> { if (panel.isStarted()) ra.tryMove(0, 1); });
        panel.bindKey(KeyEvent.VK_A, () -> { if (panel.isStarted()) ra.tryMove(0, -1); });
        // Q skips level (or triggers win on final level)
        panel.bindKey(KeyEvent.VK_Q, () -> {
            if (!panel.isStarted()) {
                return;
            }
            if (panel.hasNextLevel()) {
                onNextLevel.run();
            } else {
                panel.triggerWin();
            }
        });
        panel.requestFocusInWindow();

        return panel;
    }
}
