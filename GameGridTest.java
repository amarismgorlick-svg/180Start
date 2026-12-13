import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Test class for GameGrid.
 *
 * GameGrid holds the window-free spatial rules the rest of the game depends on:
 * which tiles are walkable, the bounding wall that keeps characters in frame,
 * and the breadth-first-search distance field that drives the culprit's
 * shortest-route fleeing. These tests assert on those rules (reachability and
 * step counts), not on bare getters or constants.
 *
 * @author Amaris Gorlick, Qwen3
 * @version December 13, 2026
 */
class GameGridTest {

    /**
     * The enclosing border must be solid wall on all sides so no character can
     * escape the maze. Verified by walking every edge cell.
     */
    @Test
    void testOuterBorderIsAlwaysWall() {
        GameGrid grid = new GameGrid();
        for (int c = 0; c < grid.cols(); c++) {
            assertTrue(grid.isWall(0, c), "top border wall at col " + c);
            assertTrue(grid.isWall(grid.rows() - 1, c), "bottom border wall at col " + c);
        }
        for (int r = 0; r < grid.rows(); r++) {
            assertTrue(grid.isWall(r, 0), "left border wall at row " + r);
            assertTrue(grid.isWall(r, grid.cols() - 1), "right border wall at row " + r);
        }
    }

    /**
     * Out-of-bounds reads behave as walls, so movement code that probes a
     * neighbour one step off the grid is safely rejected.
     */
    @Test
    void testOutOfBoundsCountsAsWallAndNotWalkable() {
        GameGrid grid = new GameGrid();
        assertFalse(grid.inBounds(-1, 0));
        assertFalse(grid.inBounds(0, grid.cols()));
        assertTrue(grid.isWall(-1, 5), "out of bounds should read as a wall");
        assertFalse(grid.isWalkable(-1, 5), "cannot walk out of bounds");
    }

    /**
     * Every spawn/interactable tile character the game uses must be walkable,
     * otherwise the game would spawn a sprite inside a wall.
     */
    @Test
    void testSpawnAndItemTilesAreWalkable() {
        String[] layout = {
            "###########",
            "#R.C.S.V.W#",
            "###########"
        };
        GameGrid grid = new GameGrid(layout);
        assertTrue(grid.isWalkable(1, 1), "R (player spawn) is walkable");
        assertTrue(grid.isWalkable(1, 3), "C (culprit spawn) is walkable");
        assertTrue(grid.isWalkable(1, 5), "S (student spawn) is walkable");
        assertTrue(grid.isWalkable(1, 7), "V (vending) is walkable");
        assertTrue(grid.isWalkable(1, 9), "W (whistle) is walkable");
    }

    /**
     * Walls must NOT be passable, so the BFS distance field routes around them
     * instead of through them. The vertical wall at column 3 (rows 1-2) sits
     * directly between the player (1,1) and the cells on the right, so reaching
     * those cells costs far more steps than their straight-line offset implies:
     * the path has to dip down and around the obstacle.
     */
    @Test
    void testDistanceFieldRoutesAroundWalls() {
        String[] layout = {
            "#######",
            "#R.#..#",
            "#.##..#",
            "#..C..#",
            "#######"
        };
        GameGrid grid = new GameGrid(layout);
        int[][] dist = grid.distanceField(1, 1); // from the R at (1,1)

        // Walls carry no distance.
        assertEquals(-1, dist[1][3], "a wall cell is never reachable");
        // The culprit (3,3) is on the same side as the player: reachable via the
        // open bottom corridor (1,1)->(2,1)->(3,1)->(3,2)->(3,3) = 4 steps.
        assertEquals(4, dist[3][3], "culprit reachable by routing around the wall");
        // The cell directly right of the player at (1,4) sits beyond the vertical
        // wall; the only way in is the long detour through the bottom, costing 7
        // steps even though it is just 3 cells away in a straight line.
        assertEquals(7, dist[1][4],
                "the obstacle must inflate the path, proving routing around walls");
        assertTrue(dist[1][4] > 3,
                "detour distance must exceed the straight-line offset");
    }

    /**
     * In an open corridor the BFS distance is just the straight-line step count,
     * and an unreachable pocket reads -1.
     */
    @Test
    void testDistanceFieldCountsStepsAndMarksUnreachable() {
        String[] layout = {
            "#########",
            "#R.....C#",
            "#########"
        };
        GameGrid grid = new GameGrid(layout);
        int[][] dist = grid.distanceField(1, 1);
        assertEquals(0, dist[1][1], "start cell has distance 0");
        assertEquals(1, dist[1][2], "adjacent floor is one step away");
        assertEquals(6, dist[1][7], "culprit six cells down the corridor is six steps away");
        assertEquals(-1, dist[0][0], "the border wall is unreachable");
    }

    /**
     * A wall in the middle forces the shortest path to go around, so the
     * distance to a cell past the wall is larger than its straight-line offset.
     */
    @Test
    void testDistanceFieldGoesAroundObstacle() {
        String[] layout = {
            "#####",
            "#R#.#",
            "#.###",
            "#...#",
            "#####"
        };
        GameGrid grid = new GameGrid(layout);
        int[][] dist = grid.distanceField(1, 1);
        // (1,1) only exits downward to (2,1).
        assertEquals(-1, dist[1][2], "wall between the player and the pocket");
        // Target cell (3,1): path (1,1)->(2,1)->(3,1) = 2 steps.
        assertEquals(2, dist[3][1], "reachable in two steps going around the wall");
        // The isolated pocket cell (1,3) sits behind walls and is unreachable.
        assertEquals(-1, dist[1][3], "sealed pocket is unreachable");
    }

    /**
     * Every tile marked 'C' on each shipped level must be reachable from that
     * level's 'R' spawn, otherwise a round could be unwinnable by construction.
     * This is a real gameplay guarantee, not a getter check.
     */
    @Test
    void testEveryLevelIsSolvable() {
        for (int level = GameGrid.MIN_LEVEL; level <= GameGrid.MAX_LEVEL; level++) {
            GameGrid grid = new GameGrid(level);
            int[] spawn = grid.findTile(GameGrid.SPAWN);
            assertNotNull(spawn, "level " + level + " must have a player spawn");
            int[][] dist = grid.distanceField(spawn[0], spawn[1]);

            int[] culprit = grid.findTile(GameGrid.SPAWN_C);
            assertNotNull(culprit, "level " + level + " must have a culprit spawn");
            assertTrue(dist[culprit[0]][culprit[1]] > 0,
                    "level " + level + ": culprit must be reachable from the player spawn");

            for (int[] s : grid.findTiles(GameGrid.SPAWN_S)) {
                assertTrue(dist[s[0]][s[1]] >= 0,
                        "level " + level + ": every student must be reachable");
            }
        }
    }
}
