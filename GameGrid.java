/**
 * GameGrid class
 * A static, top-down 2D game grid for a Pacman-style maze.
 * Contains only walls and walkable empty floor (no collectables, doors,
 * or movement logic yet). The outer border is always solid wall so a
 * character cannot escape out of frame.
 *
 * Tile legend:
 *   '#' wall
 *   '.' empty floor (walkable)
 *   'R' player spawn point (walkable)
 *   'C' character spawn point (walkable)
 *   'S' student spawn point (walkable)
 *   'V' vending machine tile (walkable; a stationary sprite is drawn here)
 *   'W' whistle tile (walkable; a stationary sprite is drawn here; stepping on
 *       it freezes the students and removes the whistle)
 *
 * @author
 * @version December 9, 2026
 */
public class GameGrid {

    // Tile character constants
    public static final char WALL = '#';
    public static final char FLOOR = '.';
    public static final char SPAWN = 'R';
    public static final char SPAWN_C = 'C';
    public static final char SPAWN_S = 'S';
    public static final char VENDING = 'V';
    public static final char WHISTLE = 'W';

    // Source layout. Every row must be the same width; validated at construction.
    // Border rows/columns are all walls so the maze is enclosed.
    private static final String[] layoutLevelOne = {
        "#########################",
        "#....S......#..........C#",
        "#..##..###..#..###..##..#",
        "#.....V................V#",
        "#..##..#..#####..#..##..#",
        "#.W..........#..........#",
        "####..###...###..S...####",
        "#...........#...........#",
        "#..##..###..#..###..##..#",
        "#...........W...........#",
        "#.................S.....#",
        "#R......................#",
        "#########################"
    };

    private final int rows;
    private final int cols;
    private final char[][] grid;

    /** Builds the grid from the default Pacman-style layout. */
    public GameGrid() {
        this(layoutLevelOne);
    }

    /**
     * Builds the grid from a custom layout of equal-length rows.
     *
     * @param layout array of strings, each a single row of tile characters
     * @throws IllegalArgumentException if layout is empty or rows differ in width
     */
    public GameGrid(String[] layout) {
        if (layout == null || layout.length == 0) {
            throw new IllegalArgumentException("layout must contain at least one row");
        }
        this.rows = layout.length;
        this.cols = layout[0].length();
        this.grid = new char[rows][cols];
        for (int r = 0; r < rows; r++) {
            if (layout[r].length() != cols) {
                throw new IllegalArgumentException(
                    "row " + r + " has width " + layout[r].length() + ", expected " + cols);
            }
            layout[r].getChars(0, cols, grid[r], 0);
        }
    }

    /** Number of rows in the grid. */
    public int rows() {
        return rows;
    }

    /** Number of columns in the grid. */
    public int cols() {
        return cols;
    }

    /** True if (row, col) lies within the grid bounds. */
    public boolean inBounds(int row, int col) {
        return row >= 0 && row < rows && col >= 0 && col < cols;
    }

    /** Returns the tile character at (row, col), or WALL if out of bounds. */
    public char tile(int row, int col) {
        if (!inBounds(row, col)) {
            return WALL;
        }
        return grid[row][col];
    }

    /** True if the cell is a solid wall (or out of bounds). */
    public boolean isWall(int row, int col) {
        return tile(row, col) == WALL;
    }

    /**
     * Finds the first occurrence of the given tile character in the grid.
     *
     * @param target the tile character to search for
     * @return an int array {row, col}, or null if not found
     */
    public int[] findTile(char target) {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (grid[r][c] == target) {
                    return new int[]{r, c};
                }
            }
        }
        return null;
    }

    /**
     * Finds every occurrence of the given tile character in the grid.
     *
     * @param target the tile character to search for
     * @return a list of {row, col} arrays (empty if the character is absent)
     */
    public java.util.ArrayList<int[]> findTiles(char target) {
        java.util.ArrayList<int[]> results = new java.util.ArrayList<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (grid[r][c] == target) {
                    results.add(new int[]{r, c});
                }
            }
        }
        return results;
    }

    /**
     * Converts a grid cell (row, col) to a pixel X coordinate,
     * using the same centering/scaling logic as GridSprite.
     *
     * @param row     the grid row
     * @param col     the grid column
     * @param frameW  the available frame width in pixels
     * @param frameH  the available frame height in pixels
     * @return the pixel X coordinate of the cell's top-left corner
     */
    public int toPixelX(int row, int col, int frameW, int frameH) {
        int tileSize = Math.min(frameW / cols, frameH / rows);
        int gridPixelW = tileSize * cols;
        int offsetX = (frameW - gridPixelW) / 2;
        return offsetX + col * tileSize;
    }

    /**
     * Converts a grid cell (row, col) to a pixel Y coordinate,
     * using the same centering/scaling logic as GridSprite.
     *
     * @param row     the grid row
     * @param col     the grid column
     * @param frameW  the available frame width in pixels
     * @param frameH  the available frame height in pixels
     * @return the pixel Y coordinate of the cell's top-left corner
     */
    public int toPixelY(int row, int col, int frameW, int frameH) {
        int tileSize = Math.min(frameW / cols, frameH / rows);
        int gridPixelH = tileSize * rows;
        int offsetY = (frameH - gridPixelH) / 2;
        return offsetY + row * tileSize;
    }

    /** True if the cell is walkable (empty floor, any spawn point, vending, or whistle tile). */
    public boolean isWalkable(int row, int col) {
        char t = tile(row, col);
        return t == FLOOR || t == SPAWN || t == SPAWN_C || t == SPAWN_S || t == VENDING || t == WHISTLE;
    }

    /** Renders the grid as a multi-line string for console inspection. */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(rows * (cols + 1));
        for (int r = 0; r < rows; r++) {
            sb.append(grid[r]);
            if (r < rows - 1) {
                sb.append('\n');
            }
        }
        return sb.toString();
    }
}
