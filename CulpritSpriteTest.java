import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Test class for the CulpritSprite fleeing behaviour (Twist).
 *
 * The flee decision lives inside the public tryMoveToRandomWalkableNeighbor()
 * override: it runs a BFS distance field from the player, then ranks the
 * culprit's walkable neighbours with a strict lexicographic comparison. The
 * grids below are small enough that exactly one neighbour wins the ranking
 * (no score ties), so the chosen tile is fully deterministic even though the
 * class keeps a Random source for breaking ties.
 *
 * @author Amaris Gorlick, Qwen3
 * @version December 13, 2026
 */
class CulpritSpriteTest {

    // A filename that is guaranteed not to load; a null image does not affect
    // movement logic, so the flee can be tested without real sprite art.
    private static final String NO_IMAGE = "does-not-exist.png";

    /*
     * Builds a culprit standing on the single 'C' tile of the layout and an RA
     * player (plain PixelSprite) on the tile (pRow, pCol) of the SAME grid, then
     * wires them together so the culprit knows whom to flee from.
     */
    private CulpritSprite makeCulprit(String[] layout, int pRow, int pCol) {
        GameGrid grid = new GameGrid(layout);
        CulpritSprite culprit = new CulpritSprite(NO_IMAGE, grid, GameGrid.SPAWN_C);
        PixelSprite player = new PixelSprite(NO_IMAGE, grid, pRow, pCol);
        culprit.setPlayer(player);
        return culprit;
    }

    /**
     * Core requirement: when the RA is nearby, the culprit must step onto the
     * neighbour that moves it AWAY from the player. In this one-tile-wide
     * corridor the only escape is to the right, so it must land on the cell one
     * column farther from the RA.
     */
    @Test
    void testFleeMovesToCorrectTileAwayFromPlayer() {
        String[] layout = {
            "#########",
            "#R..C...#",
            "#########"
        };
        CulpritSprite culprit = makeCulprit(layout, 1, 1);
        // Sanity: culprit on (1,4), RA on (1,1) -> within the threat radius.
        assertEquals(1, culprit.getRow());
        assertEquals(4, culprit.getCol());

        boolean moved = culprit.tryMoveToRandomWalkableNeighbor();

        assertTrue(moved, "the culprit should be able to flee");
        // Fleeing means increasing distance from the RA, i.e. moving right to (1,5).
        assertEquals(1, culprit.getRow(), "corridor has no vertical escape");
        assertEquals(5, culprit.getCol(), "culprit should back away to the far tile");
    }

    /**
     * Runway/openness-aware flee: at a junction where more than one neighbour
     * increases distance, the culprit must NOT bolt into a side dead-end where
     * the RA would trap it. Here the cell straight away (1,7) is a one-tile
     * pocket, while stepping down (2,6) reaches a long open corridor, so the
     * correct tile is the open-corridor cell (2,6).
     */
    @Test
    void testFleeAvoidsDeadEndAndTakesOpenRoute() {
        String[] layout = {
            "#########",
            "#R....C.#",
            "##.###.##",
            "#.......#",
            "#########"
        };
        // RA at (1,1); culprit at (1,6).
        CulpritSprite culprit = makeCulprit(layout, 1, 1);
        assertEquals(1, culprit.getRow());
        assertEquals(6, culprit.getCol());

        boolean moved = culprit.tryMoveToRandomWalkableNeighbor();
        assertTrue(moved, "culprit has an escape and should move");

        int r = culprit.getRow();
        int c = culprit.getCol();
        assertFalse(r == 1 && c == 7, "should not flee into the dead-end pocket (1,7)");
        assertFalse(r == 1 && c == 5, "should not move closer to the RA at (1,5)");
        assertEquals(2, r, "should escape downward into the open bottom corridor");
        assertEquals(6, c, "should stay on its column while fleeing into the open area");
    }

    /**
     * Robustness fallback: a culprit that is fully walled in has nowhere to flee
     * (and nowhere to wander), so the move must safely fail rather than throw or
     * pass through a wall. This exercises the boxed-in (n == 0) branch.
     */
    @Test
    void testBoxedInCulpritCannotMove() {
        String[] layout = {
            "#########",
            "#R....#C#",
            "#########"
        };
        // The 'C' at (1,7) is wall on up/down/left/right, so it cannot move.
        CulpritSprite culprit = makeCulprit(layout, 1, 1);
        assertEquals(1, culprit.getRow());
        assertEquals(7, culprit.getCol());

        boolean moved = culprit.tryMoveToRandomWalkableNeighbor();
        assertFalse(moved, "a fully walled-in culprit should be unable to move");
        assertEquals(1, culprit.getRow(), "boxed-in culprit must stay put (row)");
        assertEquals(7, culprit.getCol(), "boxed-in culprit must stay put (col)");
    }
}
