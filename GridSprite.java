import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * GridSprite class
 * Implements Sprite to render a GameGrid as a tiled maze.
 * Walls are drawn in gray; walkable floor tiles are drawn using the
 * FloorTile.png artwork (scaled to each tile), falling back to a solid
 * black fill if that image cannot be loaded.
 * The grid is scaled to fit the provided frame dimensions.
 *
 * Because this sprite is added to the background layer before the
 * vending-machine and whistle sprites (see Main), those objects paint on
 * top of the floor tile here, so drawing the floor under their tiles does
 * not change their appearance or behavior.
 *
 * @author
 * @version December 10, 2026
 */
class GridSprite implements Sprite {

    private final GameGrid grid;
    private double x;
    private double y;

    // Colors for tiles
    private static final Color WALL_COLOR = Color.GRAY;
    private static final Color FLOOR_COLOR = Color.BLACK;

    // Artwork drawn on every walkable floor tile, scaled to the tile size.
    // Null if the image could not be loaded, in which case FLOOR_COLOR is used.
    private final BufferedImage floorImage;

    // Filename of the walkable floor tile artwork.
    private static final String FLOOR_TILE_FILE = "FloorTile.png";

    /**
     * Constructs a GridSprite from the given GameGrid.
     *
     * @param grid the GameGrid to render
     */
    public GridSprite(GameGrid grid) {
        this.grid = grid;
        this.x = 0;
        this.y = 0;
        this.floorImage = loadImage(FLOOR_TILE_FILE);
    }

    /*
     * Loads the floor-tile image by filename, trying the filesystem first
     * (relative to the working directory) and then the classpath. Returns null
     * if the image cannot be found or decoded, so drawing falls back to a
     * solid fill instead of crashing.
     */
    private BufferedImage loadImage(String filename) {
        // 1. Try as a file on disk (relative to current working directory).
        try {
            File f = new File(filename);
            if (f.exists()) {
                BufferedImage img = ImageIO.read(f);
                if (img != null) {
                    return img;
                }
            } else {
                System.err.println("GridSprite: file not found on disk: " + f.getAbsolutePath());
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        // 2. Fall back to the classpath (independent of working directory).
        try {
            BufferedImage img = ImageIO.read(getClass().getResource("/" + filename));
            if (img != null) {
                return img;
            }
        } catch (Exception e) {
            // fall through to null
        }
        System.err.println("GridSprite: could not load floor tile image '" + filename
            + "'; falling back to solid fill.");
        return null;
    }

    /**
     * Draws the grid scaled to fit within frameW x frameH.
     * Each tile is rendered as a filled rectangle:
     *   - Walls are gray
     *   - Walkable tiles (floor, spawn) are black
     *
     * @param g       the Graphics2D context
     * @param x       the top-left x offset in pixels
     * @param y       the top-left y offset in pixels
     * @param frameW  the available width in pixels
     * @param frameH  the available height in pixels
     */
    @Override
    public void draw(Graphics2D g, double x, double y, int frameW, int frameH) {
        this.x = x;
        this.y = y;

        int rows = grid.rows();
        int cols = grid.cols();

        // Calculate tile size to fit the grid within the frame
        int tileW = frameW / cols;
        int tileH = frameH / rows;

        // Use the smaller dimension for square tiles
        int tileSize = Math.min(tileW, tileH);

        // Center the grid within the frame
        int gridPixelW = tileSize * cols;
        int gridPixelH = tileSize * rows;
        int offsetX = (int) x + (frameW - gridPixelW) / 2;
        int offsetY = (int) y + (frameH - gridPixelH) / 2;

        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                int px = offsetX + col * tileSize;
                int py = offsetY + row * tileSize;

                if (grid.isWall(row, col)) {
                    g.setColor(WALL_COLOR);
                    g.fillRect(px, py, tileSize, tileSize);
                } else {
                    // Lay down the solid floor color first so any transparent
                    // parts of the tile artwork (and sub-pixel seams between
                    // scaled tiles) still read as floor rather than the panel
                    // background behind it.
                    g.setColor(FLOOR_COLOR);
                    g.fillRect(px, py, tileSize, tileSize);
                    // Draw the floor-tile artwork scaled to this tile. Vending
                    // machines and whistles are painted later on the background
                    // layer (see Main), so they stay visible on top of this.
                    if (floorImage != null) {
                        g.drawImage(floorImage, px, py, tileSize, tileSize, null);
                    }
                }
            }
        }
    }

    @Override
    public double getX() {
        return this.x;
    }

    @Override
    public double getY() {
        return this.y;
    }
}
