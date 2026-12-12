/**
 * WhistleSprite class
 * A stationary, grid-positioned sprite that lives on a 'W' tile and is rendered
 * from Whistle.png while it is still available. Like the vending machine, it is
 * deliberately never registered as an auto-sprite, so the game loop will not
 * nudge it around like the Culprit or the Students. The tile itself is still
 * walkable (see GameGrid#isWalkable), so the RA player and the wandering
 * students can step onto the same cell the whistle occupies. Whistles belong to
 * the panel's background layer (see GamePanel#addBackgroundSprite), which is
 * painted before the regular sprites, so any character that steps onto the
 * whistle's tile is drawn visible on top of it.
 *
 * When the RA player steps onto an available whistle, the whistle is "blown":
 * it triggers the freeze-the-students effect (handled by the GamePanel) and
 * then removes itself from play. Unlike the vending machine, which keeps
 * rendering an empty artwork after use, the whistle disappears entirely
 * (setInvisible(true)) and can never pay out its effect again.
 *
 * @author
 * @version December 12, 2026
 */
class WhistleSprite extends PixelSprite {

    /** The image an available (unused) whistle is rendered from. */
    private static final String IMAGE = "Whistle.png";

    // Whether this whistle has already been blown. It pays out its effect only
    // the first time the player steps onto it; a blown whistle is invisible and
    // does nothing on later visits.
    private boolean used = false;

    /**
     * Constructs a whistle at the given grid tile character.
     *
     * @param grid     the game grid to position on
     * @param tileChar the tile character marking its location (typically 'W')
     */
    public WhistleSprite(GameGrid grid, char tileChar) {
        super(IMAGE, grid, tileChar);
    }

    /**
     * Constructs a whistle at an explicit grid cell.
     *
     * @param grid the game grid to position on
     * @param row  the row of the 'W' tile
     * @param col  the column of the 'W' tile
     */
    public WhistleSprite(GameGrid grid, int row, int col) {
        super(IMAGE, grid, row, col);
    }

    // True while the whistle is still available to be blown.
    public boolean isAvailable() {
        return !this.used;
    }

    /*
     * Blows the whistle: marks it used and removes it from view so it can never
     * trigger its effect again. Repeated calls are harmless, so callers do not
     * need to guard against double-use.
     */
    public void use() {
        if (!this.used) {
            this.used = true;
            setInvisible(true);
        }
    }

    /*
     * Draw the whistle slightly larger than a single floor tile so its art
     * reads as a pickup item on the ground rather than a flat character sprite.
     * The source image is untouched; only its on-screen render size grows,
     * centered on the tile the whistle occupies. Because whistles live on the
     * panel's background layer, characters that step onto the whistle's tile are
     * still painted on top of it and stay visible.
     */
    @Override
    protected double renderScale() {
        return 1.3;
    }
}
