import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Test class for the window-free movement and collision rules in PixelSprite.
 *
 * PixelSprite carries the core "can this character stand here and walk there"
 * behaviour without any window: tryMove() rejects moves onto walls/out of
 * bounds and onto a frozen sprite's controls, and the AI wander
 * (tryMoveToRandomWalkableNeighbor) honours the auto-move switch the whistle
 * uses to immobilise students. Each test asserts on a behavioural outcome
 * (a tile change or a rejected move), not on a bare getter.
 *
 * A deliberately non-existent image name is used: the constructor tolerates a
 * null image, and image loading has no bearing on movement logic.
 *
 * @author Amaris Gorlick, Qwen3
 * @version December 13, 2026
 */
class PixelSpriteTest {

    private static final String NO_IMAGE = "does-not-exist.png";

    private GameGrid grid(String... rows) {
        return new GameGrid(rows);
    }

    /**
     * Walking onto an open tile moves the sprite and reports success.
     */
    @Test
    void testTryMoveOntoWalkableTileSucceeds() {
        GameGrid g = grid(
            "#######",
            "#R....#",
            "#######");
        PixelSprite s = new PixelSprite(NO_IMAGE, g, GameGrid.SPAWN);
        assertEquals(1, s.getRow());
        assertEquals(1, s.getCol());

        assertTrue(s.tryMove(0, 1), "moving right onto open floor should succeed");
        assertEquals(1, s.getRow());
        assertEquals(2, s.getCol(), "sprite should now occupy the tile it walked to");
    }

    /**
     * Collision rule: a move into a wall is rejected and leaves the sprite put.
     */
    @Test
    void testTryMoveIntoWallIsBlocked() {
        GameGrid g = grid(
            "#######",
            "#R.#..#",
            "#######");
        PixelSprite s = new PixelSprite(NO_IMAGE, g, GameGrid.SPAWN);

        // (1,1) -> (1,2) is floor, but (1,3) is the wall. From (1,1) try straight
        // up into the border wall at (0,1).
        assertFalse(s.tryMove(-1, 0), "moving into the top border wall must be blocked");
        assertEquals(1, s.getRow(), "blocked move must not change the row");
        assertEquals(1, s.getCol(), "blocked move must not change the column");
    }

    /**
     * Boundary rule: a sprite at the maze edge cannot walk off the grid (the
     * always-wall border keeps every character in frame).
     */
    @Test
    void testCannotWalkOutOfBounds() {
        GameGrid g = grid(
            "#####",
            "#R..#",
            "#####");
        PixelSprite s = new PixelSprite(NO_IMAGE, g, GameGrid.SPAWN);
        // Push left repeatedly against the border; the sprite must stay on floor.
        assertFalse(s.tryMove(0, -1), "left border is a wall");
        assertEquals(1, s.getCol());
    }

    /**
     * Freeze rule: while frozen (a student collision), manual tryMove is fully
     * rejected even toward open floor, so the player cannot escape the freeze.
     */
    @Test
    void testFrozenSpriteCannotMoveManually() {
        GameGrid g = grid(
            "#######",
            "#R....#",
            "#######");
        PixelSprite s = new PixelSprite(NO_IMAGE, g, GameGrid.SPAWN);
        // First prove it can move unfrozen.
        assertTrue(s.tryMove(0, 1));

        s.setFrozen(true);
        int beforeRow = s.getRow();
        int beforeCol = s.getCol();
        assertFalse(s.tryMove(0, 1), "a frozen sprite must ignore keyboard movement");
        assertEquals(beforeRow, s.getRow(), "frozen sprite must not drift (row)");
        assertEquals(beforeCol, s.getCol(), "frozen sprite must not drift (col)");

        // Unfreezing restores control.
        s.setFrozen(false);
        assertTrue(s.tryMove(0, 1), "unfreezing should let the sprite move again");
    }

    /**
     * Whistle rule: with auto-move disabled (students frozen by the whistle),
     * the AI wander is rejected and the sprite stays exactly in place.
     */
    @Test
    void testAutoMoveDisabledStopsTheWander() {
        GameGrid g = grid(
            "#######",
            "#..C..#",
            "#######");
        PixelSprite s = new PixelSprite(NO_IMAGE, g, GameGrid.SPAWN_C);
        int r0 = s.getRow();
        int c0 = s.getCol();

        s.setAutoMoveEnabled(false);
        for (int i = 0; i < 20; i++) {
            assertFalse(s.tryMoveToRandomWalkableNeighbor(),
                    "a disabled auto-walk must always be rejected");
        }
        assertEquals(r0, s.getRow(), "immobilised sprite must not move (row)");
        assertEquals(c0, s.getCol(), "immobilised sprite must not move (col)");
    }

    /**
     * A boxed-in sprite has no walkable neighbour, so the wander safely fails
     * rather than slipping through a wall.
     */
    @Test
    void testBoxedInSpriteCannotWander() {
        GameGrid g = grid(
            "#######",
            "###C###",
            "#######");
        PixelSprite s = new PixelSprite(NO_IMAGE, g, GameGrid.SPAWN_C);
        assertFalse(s.tryMoveToRandomWalkableNeighbor(),
                "nowhere to walk means the wander must fail");
        assertEquals(1, s.getRow());
        assertEquals(3, s.getCol());
    }

    /**
     * A free sprite with several exits always wanders to one of its open
     * neighbours (it never teleports through a wall or leaves the floor).
     */
    @Test
    void testWanderOnlyLandsOnWalkableNeighbours() {
        GameGrid g = grid(
            "#######",
            "#..C..#",
            "#######");
        PixelSprite s = new PixelSprite(NO_IMAGE, g, GameGrid.SPAWN_C);
        for (int i = 0; i < 50; i++) {
            int prevR = s.getRow();
            int prevC = s.getCol();
            assertTrue(s.tryMoveToRandomWalkableNeighbor(),
                    "an open corridor always has somewhere to wander");
            assertTrue(g.isWalkable(s.getRow(), s.getCol()),
                    "wander must always end on a walkable tile");
            int dr = Math.abs(s.getRow() - prevR);
            int dc = Math.abs(s.getCol() - prevC);
            assertEquals(1, dr + dc, "wander must move exactly one orthogonal step");
        }
    }
}
