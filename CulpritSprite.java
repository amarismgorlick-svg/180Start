/**
 * CulpritSprite class
 * The opponent the RA is trying to catch. Like the other auto-sprites it is
 * nudged to a random walkable neighbor by the game loop via the inherited
 * PixelSprite.tryMoveToRandomWalkableNeighbor(). It is rendered with real,
 * frame-based directional art (no bitmap rotation): the base image
 * (Culprit.png) is the front shown when moving down, a separately drawn back
 * frame is shown when moving up (so you see the back of the culprit), and a
 * horizontally mirrored frame stands in when it moves sideways until dedicated
 * side art exists. This makes the opponent's picture change as it turns,
 * satisfying the "at least one opponent is animated" requirement.
 *
 * @author
 * @version December 13, 2026
 */
class CulpritSprite extends PixelSprite {

    /**
     * Constructs the culprit sprite on the first tile matching a spawn
     * character (e.g. GameGrid.SPAWN_C). The image is Culprit.png.
     *
     * @param filename the sprite image (e.g. "Culprit.png")
     * @param grid     the game grid to position on and wander across
     * @param tileChar the spawn tile character
     */
    public CulpritSprite(String filename, GameGrid grid, char tileChar) {
        super(filename, grid, tileChar);
        loadDirectionalArt(filename);
    }

    /*
     * Loads the back-facing frame. The expected name is CulpritBack.png
     * (base filename + "Back"), but the artwork currently on disk is
     * misspelled "CulrpitBack.png", so we try the correct spelling first and
     * fall back to the typo so the animation works regardless of which file is
     * present. Side art is left null, so the parent mirrors the base frame
     * horizontally for sideways movement until e.g. CulpritSide.png is drawn.
     */
    private void loadDirectionalArt(String filename) {
        String base = stripPng(filename);
        java.awt.image.BufferedImage back = loadFrame(base + "Back.png");
        if (back == null) {
            back = loadFrame("CulrpitBack.png"); // tolerate the on-disk typo
        }
        setDirectionalFrames(back, null);
    }

    // Returns the filename with a trailing ".png" (case-insensitive) removed.
    private static String stripPng(String filename) {
        if (filename.toLowerCase().endsWith(".png")) {
            return filename.substring(0, filename.length() - 4);
        }
        return filename;
    }

    /**
     * Marks this sprite as directional so the parent draw() swaps to the frame
     * facing the culprit's wander direction instead of one unchanging bitmap.
     */
    @Override
    protected boolean isDirectional() {
        return true;
    }
}
