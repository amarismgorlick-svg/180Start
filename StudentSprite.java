/**
 * StudentSprite class
 * A grid-positioned pickup/non-player sprite (the "Student") that moves exactly
 * like the Culprit: it is registered as an auto-sprite on the GamePanel, so the
 * game loop nudges it to a random walkable neighbor every AUTO_MOVE_TICKS via
 * the inherited PixelSprite.tryMoveToRandomWalkableNeighbor(). It spawns on an
 * 'S' tile, which the GameGrid treats as walkable.
 *
 * @author 
 * @version December 12, 2026
 */
class StudentSprite extends PixelSprite {

    /**
     * Constructs a student sprite at an explicit grid cell (one of the 'S'
     * spawn tiles). The image is Student.png.
     *
     * @param filename the sprite image (e.g. "Student.png")
     * @param grid     the game grid to position on and wander across
     * @param row      the spawn row
     * @param col      the spawn column
     */
    public StudentSprite(String filename, GameGrid grid, int row, int col) {
        super(filename, grid, row, col);
    }
}
