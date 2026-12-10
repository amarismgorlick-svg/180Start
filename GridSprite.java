import java.awt.*;

/**
 * GridSprite class
 * Implements Sprite to render a GameGrid as a tiled maze.
 * Walls are drawn in gray; walkable floor tiles are drawn in black.
 * The grid is scaled to fit the provided frame dimensions.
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

    /**
     * Constructs a GridSprite from the given GameGrid.
     *
     * @param grid the GameGrid to render
     */
    public GridSprite(GameGrid grid) {
        this.grid = grid;
        this.x = 0;
        this.y = 0;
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
                } else {
                    g.setColor(FLOOR_COLOR);
                }
                g.fillRect(px, py, tileSize, tileSize);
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
