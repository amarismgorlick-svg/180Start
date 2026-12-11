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

            // Initialize GamePanel to be a red
            GamePanel panel = new GamePanel(Color.decode("#DC143C"));

            // Create the game grid and add GridSprite first
            GameGrid gameGrid = new GameGrid();
            panel.addSprite(new GridSprite(gameGrid));

            // Add PixelSprites positioned by grid tile characters
            PixelSprite ra = new PixelSprite("RA.png", gameGrid, GameGrid.SPAWN);
            panel.addSprite(ra);
            PixelSprite culprit = new PixelSprite("Culprit.png", gameGrid, GameGrid.SPAWN_C);
            panel.addSprite(culprit);
            // The timer drives the Culprit's random walk; the RA sprite stays
            // purely keyboard-controlled and is intentionally not registered here.
            panel.addAutoSprite(culprit);
            //panel.addSprite(new PixelSprite("Student.png", gameGrid, GameGrid.SPAWN_S));

            // WASD moves the RA player one tile per press, only onto walkable tiles
            panel.bindKey(KeyEvent.VK_W, () -> ra.tryMove(-1, 0)); // up (forward)
            panel.bindKey(KeyEvent.VK_S, () -> ra.tryMove(1, 0));  // down (back)
            panel.bindKey(KeyEvent.VK_D, () -> ra.tryMove(0, 1));  // right
            panel.bindKey(KeyEvent.VK_A, () -> ra.tryMove(0, -1)); // left
            panel.requestFocusInWindow();

            // Set up the frame parameters and make visible
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(800, 600);
            frame.setLocationRelativeTo(null);
            frame.add(panel);
            frame.setVisible(true);
        });
    }
}

