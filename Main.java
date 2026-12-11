import javax.swing.*;
import java.awt.*;

/**
 * Main class
 * Creates the SwingUtilities invoke later
 * Initializes the GamePanel object and adds sprites
 *
 * @author Purdue CS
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
            panel.addSprite(new PixelSprite("RA.png", gameGrid, GameGrid.SPAWN));
            panel.addSprite(new PixelSprite("Culprit.png", gameGrid, GameGrid.SPAWN_C));
            //panel.addSprite(new PixelSprite("Student.png", gameGrid, GameGrid.SPAWN_S));

            // Set up the frame parameters and make visible
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(800, 600);
            frame.setLocationRelativeTo(null);
            frame.add(panel);
            frame.setVisible(true);
        });
    }
}

