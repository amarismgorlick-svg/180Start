/**
 * VendingMachineSprite class
 * A stationary, grid-positioned sprite that lives on a 'V' tile and is always
 * rendered from VendingMachine.png while stocked. It is deliberately never
 * registered as an auto-sprite, so the game loop will not nudge it around like
 * the Culprit or the Students. The tile itself is still walkable (see
 * GameGrid#isWalkable), so the player and other wandering sprites can step onto
 * the same cell the vending machine occupies. Vending machines belong to the
 * panel's background layer (see GamePanel#addBackgroundSprite), which is painted
 * before the regular sprites, so any other sprite that steps onto the machine's
 * tile is drawn visible on top of it.
 *
 * When the RA player steps onto a stocked machine, the machine "empties": it
 * swaps to EmptyMachine.png and reports itself as empty so the same machine
 * cannot pay out again.
 *
 * @author
 * @version December 12, 2026
 */
class VendingMachineSprite extends PixelSprite {

    /** The image a stocked (full) vending machine is rendered from. */
    private static final String IMAGE = "VendingMachine.png";

    /** The image an emptied vending machine is rendered from. */
    private static final String EMPTY_IMAGE = "EmptyMachine (1).png";

    // Whether this machine still has product to dispense. True until the
    // player steps onto it once; an empty machine never pays out again.
    private boolean stocked = true;

    /**
     * Constructs a vending machine at the given grid tile character.
     *
     * @param grid     the game grid to position on
     * @param tileChar the tile character marking its location (typically 'V')
     */
    public VendingMachineSprite(GameGrid grid, char tileChar) {
        super(IMAGE, grid, tileChar);
    }

    /**
     * Constructs a vending machine at an explicit grid cell.
     *
     * @param grid the game grid to position on
     * @param row  the row of the 'V' tile
     * @param col  the column of the 'V' tile
     */
    public VendingMachineSprite(GameGrid grid, int row, int col) {
        super(IMAGE, grid, row, col);
    }

    // True while the machine still has product to give out.
    public boolean isStocked() {
        return this.stocked;
    }

    /*
     * Drains the machine: flips it to the empty artwork and marks it no
     * longer stocked. Repeated calls are harmless (it just re-loads the empty
     * image), so callers do not need to guard against double-emptying.
     */
    public void empty() {
        if (this.stocked) {
            this.stocked = false;
            swapImage(EMPTY_IMAGE);
        }
    }

    /*
     * Draw the vending machine larger than a single floor tile so its art
     * reads as a piece of furniture rather than a flat character sprite.
     * The source image is untouched; only its on-screen render size grows,
     * centered on the tile the machine occupies. Because vending machines
     * live on the panel's background layer, characters that step onto the
     * machine's tile are still painted on top of it and stay visible.
     */
    @Override
    protected double renderScale() {
        return 1.8;
    }
}
