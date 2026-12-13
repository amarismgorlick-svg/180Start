/**
 * RASprite class
 * The player-controlled Resident Assistant. It behaves exactly like a
 * PixelSprite positioned on a grid tile and moved by the keyboard (WASD), but
 * it is rendered with real, frame-based directional art: instead of rotating a
 * single bitmap, the sprite swaps between separate pre-drawn PNGs depending on
 * the direction it last moved. The base image (e.g. RA.png) is treated as the
 * front (facing the viewer / moving down); RABack.png is shown when moving up
 * (so you see the back of the character); moving sideways paints a horizontally
 * mirrored frame as a stand-in until dedicated side art is supplied. This makes
 * the picture itself change as the RA turns, satisfying the animation
 * requirement for the player character.
 *
 * @author
 * @version December 13, 2026
 */
class RASprite extends PixelSprite {

    /**
     * Constructs the RA sprite positioned on the first tile matching a spawn
     * character (e.g. GameGrid.SPAWN). The image is RA.png.
     *
     * @param filename the sprite image (e.g. "RA.png")
     * @param grid     the game grid to position on
     * @param tileChar the spawn tile character
     */
    public RASprite(String filename, GameGrid grid, char tileChar) {
        super(filename, grid, tileChar);
        loadDirectionalArt(filename);
    }

    /**
     * Constructs the RA sprite at an explicit grid cell.
     *
     * @param filename the sprite image (e.g. "RA.png")
     * @param grid     the game grid to position on
     * @param row      the spawn row
     * @param col      the spawn column
     */
    public RASprite(String filename, GameGrid grid, int row, int col) {
        super(filename, grid, row, col);
        loadDirectionalArt(filename);
    }

    /*
     * Loads the back-facing frame for this sprite. The base filename's
     * ".png" extension is replaced with "Back.png" (RA.png -> RABack.png).
     * Side art is intentionally left null for now, so the parent mirrors the
     * base frame horizontally when the RA moves left/right; supplying e.g.
     * RASide.png here later would switch to the real drawing automatically.
     */
    private void loadDirectionalArt(String filename) {
        String base = stripPng(filename);
        java.awt.image.BufferedImage back = loadFrame(base + "Back.png");
        setDirectionalFrames(back, null);
    }

    // Returns the filename with a trailing ".png" (case-insensitive) removed,
    // or the original string when it has no .png suffix.
    private static String stripPng(String filename) {
        if (filename.toLowerCase().endsWith(".png")) {
            return filename.substring(0, filename.length() - 4);
        }
        return filename;
    }

    /**
     * Marks this sprite as directional so the parent draw() swaps to the frame
     * (front/back/side) matching the current heading instead of always painting
     * the base image.
     */
    @Override
    protected boolean isDirectional() {
        return true;
    }
}
