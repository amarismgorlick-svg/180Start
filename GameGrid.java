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

    // Total number of playable levels. Level 1 is a short, open introduction
    // (fewer students and power-ups); the original layout is Level 2; the new,
    // more labyrinthine layout is Level 3.
    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 3;

    // Source layouts. Every row must be the same width; validated at construction.
    // Border rows/columns are all walls so each maze is enclosed. Layouts are
    // keyed by level number; layoutForLevel() maps a level to its source rows.

    // Level 1 (introduction map). Deliberately simple: wide, mostly open floor
    // so a new player can learn the controls and the chase before the tighter
    // mazes. It keeps every tile type (one 'R', one 'C', some 'S', 'V', 'W') so
    // all game rules function identically, but with fewer students (2) and
    // fewer power-ups (1 vending machine, 1 whistle) than later levels.
    private static final String[] layoutLevelOne = {
        "#########################",
        "#R..........#..........C#",
        "#.......................#",
        "#.....S.....#.....W.....#",
        "#...........#...........#",
        "####....#########....####",
        "#...........#...........#",
        "#.....V.....#.....S.....#",
        "#...........#...........#",
        "#########################"
    };

    // Level 2 (the original map).
    private static final String[] layoutLevelTwo = {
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

    // Level 3 (a new, narrower-corridor layout). Same tile legend as every
    // level: exactly one 'R' (player spawn), one 'C' (culprit), several 'S'
    // (students), 'V' vending machines and 'W' whistles, all on walkable floor.
    private static final String[] layoutLevelThree = {
        "#########################",
        "#R.....#..........#....C#",
        "#..#...#...####...#...#.#",
        "#..#......#....#.....#..#",
        "#..####...#.##.#..####..#",
        "#.......#.#.#..#.#.....W#",
        "#.#####.#.#.#.##.#.####.#",
        "#.#S..#...#.#....#.#..#.#",
        "#.#.#.#####.######.#.#..#",
        "#...#.......#......#.#V.#",
        "#.#########.####.###.##.#",
        "#....W..S..........#....#",
        "#########################"
    };

    /*
     * Returns the source layout rows for a given level number. Levels outside the
     * defined range clamp to the nearest available layout so the caller always
     * receives a valid, enclosed maze.
     */
    public static String[] layoutForLevel(int level) {
        if (level <= 1) {
            return layoutLevelOne;
        }
        if (level >= MAX_LEVEL) {
            return layoutLevelThree;
        }
        return layoutLevelTwo;
    }

    private final int rows;
    private final int cols;
    private final char[][] grid;

    /** Builds the grid from the default (Level 2) Pacman-style layout. */
    public GameGrid() {
        this(layoutLevelTwo);
    }

    /** Builds the grid for the given level number, using its defined layout. */
    public GameGrid(int level) {
        this(layoutForLevel(level));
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

    /**
     * Breadth-first-search distance field: for every walkable cell, the minimum
     * number of orthogonal steps needed to reach it from (startRow, startCol),
     * travelling only across walkable tiles. Cells that are walls or simply
     * unreachable from the start are recorded as -1.
     *
     * This is the core of the culprit's "shortest route away" behaviour: the
     * CulpritSprite treats the player's tile as the start, then repeatedly steps
     * onto the neighbour with the LARGEST distance value, which makes it flee
     * along a genuine shortest path around the walls rather than sliding
     * straight through them.
     *
     * @param startRow the BFS source row (should be walkable)
     * @param startCol the BFS source column (should be walkable)
     * @return a rows x cols array of step counts, -1 for walls/unreachable
     */
    public int[][] distanceField(int startRow, int startCol) {
        int[][] dist = new int[rows][cols];
        for (int[] row : dist) {
            java.util.Arrays.fill(row, -1);
        }
        if (!isWalkable(startRow, startCol)) {
            return dist;
        }
        java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>();
        dist[startRow][startCol] = 0;
        queue.add(new int[] { startRow, startCol });
        final int[][] deltas = { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } };
        while (!queue.isEmpty()) {
            int[] cell = queue.poll();
            int here = dist[cell[0]][cell[1]];
            for (int[] d : deltas) {
                int r = cell[0] + d[0];
                int c = cell[1] + d[1];
                if (isWalkable(r, c) && dist[r][c] == -1) {
                    dist[r][c] = here + 1;
                    queue.add(new int[] { r, c });
                }
            }
        }
        return dist;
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
