import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;

/**
 * Main class
 * Creates the SwingUtilities invoke later
 * Initializes the GamePanel object and adds sprites
 *
 * @author Amaris Gorlick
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
     * Declares the invokeLater()
     * Sets up the JFrame, the title screen and the game cards.
     *
     * The frame swaps between the title screen and the live game using a
     * CardLayout. Each time a level starts, buildGamePanel() creates a brand-new
     * GamePanel for that level with fresh sprites, grid and countdown, so a
     * finished round (win or loss) never carries over. The game begins on the
     * first playable level (Level 2). On a win that has a further level, the
     * panel's Next Level button advances to the next level (buildGamePanel is
     * re-invoked with level + 1), giving the same rules on a different grid and
     * timer. On a loss the Return-to-Title button swaps back to the title card
     * and discards the finished panel so the player can start over cleanly.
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
                panel.requestFocusInWindow();
            };

            titleScreen.getStartButton().addActionListener(
                e -> startLevel[0].accept(GameGrid.MIN_LEVEL));

            // Add the title card and start on it. The game card is added on demand.
            root.add(titleScreen, TITLE_CARD);
            cardLayout.show(root, TITLE_CARD);

            // Set up the frame parameters and make visible
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            // Sized to fit the full wanted-poster card (which is taller than it is
            // wide); the game panel scales to whatever the frame gives it.
            frame.setSize(820, 800);
            frame.setLocationRelativeTo(null);
            frame.add(root);
            frame.setVisible(true);
        });
    }

    /*
     * Builds a fully-wired GamePanel for a single round of the given level: the
     * level's grid, the RA player, the Culprit, the wandering students, the
     * vending machines and the whistles, plus the WASD key bindings. The panel is
     * returned NOT started; the caller shows it and calls startGame() so the
     * countdown only begins on screen. Each level shares all the rules but uses a
     * different grid (GameGrid.layoutForLevel) and a different round timer (the
     * panel derives its duration from the level).
     *
     * onReturnToTitle is wired to the panel's defeat button (back to the title
     * screen); onNextLevel is wired to the Next Level button (advance to the next
     * level) and only appears when the current level has a successor.
     */
    private static GamePanel buildGamePanel(int level, Runnable onReturnToTitle,
                                            Runnable onNextLevel) {
        // Initialize GamePanel to be a red
        GamePanel panel = new GamePanel(Color.decode("#DC143C"));
        // Record which level this panel represents so the HUD, the round timer and
        // the win/next-level logic all read it from the panel.
        panel.setCurrentLevel(level);
        panel.setOnReturnToTitle(onReturnToTitle);
        panel.setOnNextLevel(onNextLevel);

        // Create this level's game grid and add GridSprite first, on the background
        // layer so every character sprite paints on top of it.
        GameGrid gameGrid = new GameGrid(level);
        panel.addBackgroundSprite(new GridSprite(gameGrid));

        // Add PixelSprites positioned by grid tile characters
        PixelSprite ra = new PixelSprite("RA.png", gameGrid, GameGrid.SPAWN);
        panel.addSprite(ra);
        // The panel tracks the RA so it can detect the player stepping
        // onto a stocked vending machine and pay out the time bonus.
        panel.setPlayer(ra);
        PixelSprite culprit = new PixelSprite("Culprit.png", gameGrid, GameGrid.SPAWN_C);
        panel.addSprite(culprit);
        // The timer drives the Culprit's random walk; the RA sprite stays
        // purely keyboard-controlled and is intentionally not registered here.
        panel.addAutoSprite(culprit);
        // The panel tracks the Culprit so the game loop can detect the
        // player stepping onto the same tile for the victory condition.
        panel.setCulprit(culprit);
        // Add one StudentSprite per 'S' tile. Like the Culprit, each is
        // registered as an auto-sprite so the game loop drives its random
        // walk across walkable tiles (the 'S' tiles are walkable).
        for (int[] s : gameGrid.findTiles(GameGrid.SPAWN_S)) {
            StudentSprite student = new StudentSprite("Student.png", gameGrid, s[0], s[1]);
            panel.addSprite(student);
            panel.addAutoSprite(student);
            // Register with the panel so the game loop can detect the
            // student colliding with the RA and freeze the player.
            panel.addStudent(student);
        }
        // Add one VendingMachineSprite per 'V' tile. These are NOT
        // registered as auto-sprites, so the game loop never moves them;
        // the 'V' tiles are still walkable so the player can step onto
        // the same cell. They live on the background layer, so any sprite
        // that walks onto a 'V' tile is drawn on top and stays visible.
        for (int[] v : gameGrid.findTiles(GameGrid.VENDING)) {
            VendingMachineSprite vm = new VendingMachineSprite(gameGrid, v[0], v[1]);
            panel.addBackgroundSprite(vm);
            // Register with the panel so the game loop checks the player
            // against this machine for the step-on time bonus.
            panel.addVendingMachine(vm);
        }
        // Add one WhistleSprite per 'W' tile, mirroring the vending machines:
        // NOT registered as auto-sprites (the game loop never moves them), and
        // placed on the background layer so any character that walks onto a 'W'
        // tile is drawn on top and stays visible. When the RA steps on one, the
        // panel freezes the roaming students for a short time and removes the
        // whistle so it cannot trigger again.
        for (int[] w : gameGrid.findTiles(GameGrid.WHISTLE)) {
            WhistleSprite whistle = new WhistleSprite(gameGrid, w[0], w[1]);
            panel.addBackgroundSprite(whistle);
            // Register with the panel so the game loop checks the player
            // against this whistle for the step-on student freeze.
            panel.addWhistle(whistle);
        }

        // WASD moves the RA player one tile per press, only onto walkable tiles.
        // Movement is gated on panel.isStarted() so the RA does not respond to keys
        // while the title screen is still showing (the game panel is built when
        // Start is pressed and stays inactive until startGame() arms the loop).
        panel.bindKey(KeyEvent.VK_W, () -> { if (panel.isStarted()) ra.tryMove(-1, 0); }); // up (forward)
        panel.bindKey(KeyEvent.VK_S, () -> { if (panel.isStarted()) ra.tryMove(1, 0); });  // down (back)
        panel.bindKey(KeyEvent.VK_D, () -> { if (panel.isStarted()) ra.tryMove(0, 1); });  // right
        panel.bindKey(KeyEvent.VK_A, () -> { if (panel.isStarted()) ra.tryMove(0, -1); }); // left
        // Pressing Q skips the current level. On a non-final level it reuses the
        // exact same advance path as the Next Level button (onNextLevel re-launches
        // the following level). On the final level there is no next level, so Q
        // instead makes the panel behave as if the player won (triggerWin shows the
        // victory overlay and the Return to Title button). Gated on the round being
        // in progress so it does nothing before Start. This is in addition to the
        // existing wired button progression.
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
