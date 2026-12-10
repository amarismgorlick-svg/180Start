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
 *
 * @author 
 * @version December 9, 2026
 */
public class GameGrid {

    // Tile character constants
    public static final char WALL = '#';
    public static final char FLOOR = '.';

    // Source layout. Every row must be the same width; validated at construction.
    // Border rows/columns are all walls so the maze is enclosed.
    private static final String[] layoutLevelOne = {
        "#########################",
        "#...........#...........#",
        "#..##..###..#..###..##..#",
        "#.......................#",
        "#..##..#..#####..#..##..#",
        "#....#...#...#..........#",
        "####..###...###......####",
        "#...........#...........#",
        "#..##..###..#..###..##..#",
        "#.......................#",
        "#.......................#",
        "#.......................#",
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

    /** True if the cell is walkable empty floor. */
    public boolean isWalkable(int row, int col) {
        return tile(row, col) == FLOOR;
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
