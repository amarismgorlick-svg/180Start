/**
 * TimeBonusSprite class
 * A moving pickup sprite (the "Student") that wanders the maze on its own,
 * exactly like the Culprit, because it is registered as an auto-sprite in the
 * GamePanel. It never blocks movement: it lives on a walkable tile and simply
 * drifts around. When the player steps onto the same tile, it awards a one-time
 * time bonus (handled by the panel) and then re-arms once the player steps off,
 * so repeated walks onto the sprite each add time, but a single step never
 * stacks multiple bonuses on consecutive ticks.
 *
 * @author 
 * @version December 12, 2026
 */
class TimeBonusSprite extends PixelSprite {

    // Milliseconds this pickup adds to the round countdown when collected.
    public static final int TIME_BONUS_MS = 5000;

    // Tracks overlap on the previous check so we only award on the rising edge
    // (the tick the player first steps onto the tile), not every frame shared.
    private boolean wasOverlapping = false;

    /**
     * Constructs a time-bonus pickup at the given grid tile character.
     *
     * @param filename the sprite image (e.g. "Student.png")
     * @param grid     the game grid to position on and move across
     * @param tileChar the tile character marking its spawn location
     */
    public TimeBonusSprite(String filename, GameGrid grid, char tileChar) {
        super(filename, grid, tileChar);
    }

    /*
     * Checks whether the player currently shares this sprite's tile.
     * Returns true only on the transition from "not overlapping" to
     * "overlapping", so the caller can add the time bonus exactly once per
     * footstep onto the pickup. Subsequent ticks while still standing on it
     * return false until the player leaves and returns.
     *
     * @param playerRow the player's current grid row
     * @param playerCol the player's current grid column
     * @return true if the player just stepped onto this sprite this call
     */
    public boolean justCollected(int playerRow, int playerCol) {
        boolean overlapping = (playerRow == this.getRow() && playerCol == this.getCol());
        boolean newlyCollected = overlapping && !this.wasOverlapping;
        this.wasOverlapping = overlapping;
        return newlyCollected;
    }
}
