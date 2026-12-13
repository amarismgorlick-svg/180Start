import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * GridSprite class
 * Implements Sprite to render a GameGrid as a tiled maze.
 * Walls are drawn as beveled gray blocks with a subtle vertical gradient and
 * edge highlights/shadows, so contiguous wall runs read as a single extruded
 * maze structure rather than flat tiles; walkable floor tiles are drawn using
 * the FloorTile.png artwork (scaled to each tile), falling back to a solid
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
    // Walls use a small palette so each block can be shaded with a vertical
    // gradient plus beveled edges (highlight toward the light source at the
    // top-left, shadow toward the bottom-right).
    private static final Color WALL_TOP = new Color(120, 126, 138);
    private static final Color WALL_BOTTOM = new Color(74, 79, 90);
    private static final Color WALL_HIGHLIGHT = new Color(168, 176, 190);
    private static final Color WALL_SHADOW = new Color(44, 47, 56);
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
     *   - Walls are shaded gray blocks with beveled edges and a vertical
     *     gradient. Edge highlights/shadows are only drawn where the wall is
     *     exposed to a walkable tile, so contiguous walls read as one structure.
     *   - Walkable tiles (floor, spawn) are black (with floor artwork when present)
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
                    drawWallTile(g, row, col, px, py, tileSize);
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

    /*
     * Draws a single wall tile with a vertical gradient and beveled edges so
     * contiguous walls read as one extruded structure rather than a flat gray
     * field. Highlights are painted on the top and left edges (light source
     * assumed to be the top-left) and shadows on the bottom and right edges,
     * but only where that edge is exposed to a walkable tile. Edges shared
     * with another wall tile are skipped so internal seams disappear and long
     * wall runs look like single solid blocks.
     */
    private void drawWallTile(Graphics2D g, int row, int col,
                              int px, int py, int tileSize) {
        // Base fill: vertical gradient gives the block a soft shaded look.
        g.setPaint(new GradientPaint(
            px, py, WALL_TOP,
            px, py + tileSize, WALL_BOTTOM));
        g.fillRect(px, py, tileSize, tileSize);

        // Bevel thickness scales with tile size so it stays visible on small
        // tiles without overwhelming large ones.
        int bevel = Math.max(1, tileSize / 8);

        boolean topExposed    = !grid.isWall(row - 1, col);
        boolean leftExposed   = !grid.isWall(row, col - 1);
        boolean bottomExposed = !grid.isWall(row + 1, col);
        boolean rightExposed  = !grid.isWall(row, col + 1);

        // Highlight edges (top and left).
        g.setColor(WALL_HIGHLIGHT);
        if (topExposed) {
            g.fillRect(px, py, tileSize, bevel);
        }
        if (leftExposed) {
            // Inset vertically so the corner joins the top/bottom strips cleanly.
            int topPad = topExposed ? bevel : 0;
            int botPad = bottomExposed ? bevel : 0;
            g.fillRect(px, py + topPad, bevel, tileSize - topPad - botPad);
        }

        // Shadow edges (bottom and right).
        g.setColor(WALL_SHADOW);
        if (bottomExposed) {
            g.fillRect(px, py + tileSize - bevel, tileSize, bevel);
        }
        if (rightExposed) {
            int topPad = topExposed ? bevel : 0;
            int botPad = bottomExposed ? bevel : 0;
            g.fillRect(px + tileSize - bevel, py + topPad,
                       bevel, tileSize - topPad - botPad);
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
