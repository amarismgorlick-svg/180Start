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

    // Main method for the program
    public static void main(String[] args) {
        // Run the GUI
        createGUI();
    }

    /*
     * Declares the invokeLater()
     * Sets up the JFrame and GamePanel
     * Adds sprites to the GamePanel
     */
    private static void createGUI() {
        SwingUtilities.invokeLater(() -> {
            // Initialize JFrame
            JFrame frame = new JFrame("Sprite Example");

            // The frame swaps between the title screen and the live game using a
            // CardLayout. The title card is shown first; wiring the Start button
            // to flip to the game card is a later step and intentionally left out
            // of scope here.
            CardLayout cardLayout = new CardLayout();
            JPanel root = new JPanel(cardLayout);
            final String TITLE_CARD = "title";
            final String GAME_CARD = "game";

            // Initialize GamePanel to be a red
            GamePanel panel = new GamePanel(Color.decode("#DC143C"));

            // Create the game grid and add GridSprite first, on the background
            // layer so every character sprite paints on top of it.
            GameGrid gameGrid = new GameGrid();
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
            // the same cell (the vending-machine pickup effect is a later
            // feature and is intentionally not wired up here yet). They live
            // on the background layer, so any sprite that walks onto a 'V'
            // tile is drawn on top of the machine and stays visible.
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
            // while the title screen is still showing (the game panel is built eagerly
            // but stays inactive until Start is pressed and startGame() arms the loop).
            panel.bindKey(KeyEvent.VK_W, () -> { if (panel.isStarted()) ra.tryMove(-1, 0); }); // up (forward)
            panel.bindKey(KeyEvent.VK_S, () -> { if (panel.isStarted()) ra.tryMove(1, 0); });  // down (back)
            panel.bindKey(KeyEvent.VK_D, () -> { if (panel.isStarted()) ra.tryMove(0, 1); });  // right
            panel.bindKey(KeyEvent.VK_A, () -> { if (panel.isStarted()) ra.tryMove(0, -1); }); // left
            panel.requestFocusInWindow();

            // Build the title screen card and wire its Start button: pressing it
            // reveals the game level and begins the round (arming the countdown and
            // starting the game loop via panel.startGame()). Focus moves to the panel
            // so the WASD key bindings are live immediately.
            TitleScreen titleScreen = new TitleScreen();
            titleScreen.getStartButton().addActionListener(e -> {
                cardLayout.show(root, GAME_CARD);
                panel.startGame();
                panel.requestFocusInWindow();
            });

            // Add both cards to the root and start on the title screen.
            root.add(titleScreen, TITLE_CARD);
            root.add(panel, GAME_CARD);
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
}

