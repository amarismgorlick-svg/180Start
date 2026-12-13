import java.util.Random;

/**
 * CulpritSprite class
 * The opponent the RA is trying to catch. Like the other auto-sprites it is
 * advanced one tile per throttle tick by the game loop via the inherited
 * PixelSprite.tryMoveToRandomWalkableNeighbor(). This subclass OVERRIDES that
 * method so the culprit does not wander blindly: once the RA player is wired in
 * (setPlayer), it instead flees along a shortest route around the walls that
 * trends away from the player.
 *
 * The "twist" works like this:
 *   1. GameGrid.distanceField(playerRow, playerCol) runs a breadth-first search
 *      from the player's tile, giving every walkable cell its true shortest
 *      number of steps from the player (walls and unreachable cells get -1).
 *   2. Distance is the HARD priority: the culprit only considers neighbours that
 *      keep it at least as far from the player as it is now (dist >= current),
 *      so it always trends AWAY. Among those it prefers the most OPEN cell
 *      (highest walkable degree) so it steers clear of dead-end pockets, then
 *      avoids simply reversing the way it came, then breaks remaining ties at
 *      random. Crucially, openness is only ever a TIE-BREAKER between
 *      equal-distance options — it can never outweigh actually running away.
 *      (An earlier version added openness*4 to the distance score, which let a
 *      sidestep toward a junction outrank a step away from the RA, so the
 *      culprit orbited open cells instead of fleeing. Lexicographic ordering
 *      fixes that.)
 *   3. When no neighbour preserves distance (genuinely cornered), it takes the
 *      least-bad one (maximum distance), again preferring openness then
 *      momentum, so it retreats down the corridor rather than freezing.
 *
 * If the player is not set, shares the culprit's tile, or the culprit is fully
 * boxed in (no walkable neighbour at all), it falls back to the ordinary random
 * wander so it never freezes and the round always stays winnable.
 *
 * Like the RA it is rendered with real, frame-based directional art: the base
 * image (Culprit.png) is the front shown when moving down, a separately drawn
 * back frame (CulpritBack.png) is shown when moving up, and a horizontally
 * mirrored frame stands in for sideways movement until dedicated side art
 * exists. This makes the opponent's picture change as it turns, satisfying the
 * "at least one opponent is animated" requirement.
 *
 * @author Amaris Gorlick, Qwen3
 * @version December 13, 2026
 */
class CulpritSprite extends PixelSprite {

    // The RA sprite this culprit runs away from. Null until wired in Main, so a
    // culprit with no player simply uses the inherited random wander.
    private PixelSprite player;

    // Shared random source for breaking score ties during the flee.
    private final Random rng = new Random();

    // The tile the culprit occupied on its previous move, used to discourage
    // instantly reversing back the way it came (momentum). -1 means "none yet".
    private int prevRow = -1;
    private int prevCol = -1;

    /**
     * Constructs the culprit sprite on the first tile matching a spawn
     * character (e.g. GameGrid.SPAWN_C). The image is Culprit.png.
     *
     * @param filename the sprite image (e.g. "Culprit.png")
     * @param grid     the game grid to position on and flee across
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
     * Registers the RA the culprit should flee from. Called by Main once both
     * sprites exist. Until this is set, the culprit just wanders randomly.
     *
     * @param player the player-controlled sprite to run away from
     */
    public void setPlayer(PixelSprite player) {
        this.player = player;
    }

    /*
     * Game-loop move step. Instead of the inherited random walk, this flees the
     * player along an openness-aware escape route. It keeps the auto-walk
     * disabled guard (in case something turns the culprit off) and otherwise
     * falls back to the parent's random wander whenever fleeing is impossible.
     */
    @Override
    public boolean tryMoveToRandomWalkableNeighbor() {
        // The flee is a form of auto-walk, so honour the same off switch.
        if (!isAutoMoveEnabled()) {
            return false;
        }
        GameGrid grid = getGrid();
        int myRow = getRow();
        int myCol = getCol();
        // Without a grid/tile, or a live player, just wander.
        if (grid == null || myRow < 0 || myCol < 0 || player == null) {
            return super.tryMoveToRandomWalkableNeighbor();
        }
        int pRow = player.getRow();
        int pCol = player.getCol();
        if (pRow < 0 || pCol < 0) {
            return super.tryMoveToRandomWalkableNeighbor();
        }

        // Shortest-step distance from the player to every walkable cell.
        int[][] dist = grid.distanceField(pRow, pCol);
        int here = dist[myRow][myCol];
        // Unreachable from the player (odd map): nothing to flee along.
        if (here < 0) {
            return super.tryMoveToRandomWalkableNeighbor();
        }

        // Choose the neighbour with the best escape, ranking by a STRICT
        // lexicographic tuple (distance, openness, momentum, random). Distance is
        // the dominant key so the culprit always trends away from the RA first;
        // openness only breaks ties between equal-distance neighbours (so it
        // prefers a junction over a dead-end pocket when both move it the same
        // number of tiles away); momentum avoids instantly reversing; and a final
        // random tiebreak keeps the escape line lively. Because the comparison is
        // lexicographic rather than a weighted sum, openness (range 1-4) can never
        // outweigh a real step away (which moves the dominant distance key), which
        // is what previously made the culprit orbit junctions instead of fleeing.
        final int[][] deltas = { {-1, 0}, {1, 0}, {0, -1}, {0, 1} };
        int bestR = -1;
        int bestC = -1;
        int bestDist = Integer.MIN_VALUE;
        int bestDeg = Integer.MIN_VALUE;
        int bestFwd = Integer.MIN_VALUE; // 1 if not a reversal, 0 if reversing
        int tieCount = 0;
        for (int[] d : deltas) {
            int r = myRow + d[0];
            int c = myCol + d[1];
            if (!grid.isWalkable(r, c)) {
                continue;
            }
            int nd = dist[r][c];
            // Ignore neighbours unreachable from the player (e.g. walled off);
            // they carry no escape-distance information.
            if (nd < 0) {
                continue;
            }
            int deg = walkableDegree(grid, r, c);
            int fwd = (r == prevRow && c == prevCol) ? 0 : 1;
            // Reservoir-sample cells tied on ALL of (dist, deg, fwd) so the final
            // random tiebreak picks among genuinely equivalent escapes.
            int cmp = compareEscape(nd, deg, fwd, bestDist, bestDeg, bestFwd);
            if (cmp > 0) {
                bestDist = nd;
                bestDeg = deg;
                bestFwd = fwd;
                bestR = r;
                bestC = c;
                tieCount = 1;
            } else if (cmp == 0) {
                tieCount++;
                if (rng.nextInt(tieCount) == 0) {
                    bestR = r;
                    bestC = c;
                }
            }
        }

        // Boxed in (no usable neighbour): wander so we never sit still.
        if (bestR < 0) {
            return super.tryMoveToRandomWalkableNeighbor();
        }
        // tryMove updates the facing heading and re-checks walkability, so the
        // flee keeps the culprit's directional animation working.
        boolean moved = tryMove(bestR - myRow, bestC - myCol);
        if (moved) {
            // Remember where we were so the next tick can penalise reversing.
            prevRow = myRow;
            prevCol = myCol;
        }
        return moved;
    }

    /*
     * Lexicographic compare of two escape candidates keyed by
     * (distance, openness, momentum) — higher distance wins first, then higher
     * openness, then non-reversal. Returns >0 if (aDist,aDeg,aFwd) is the better
     * escape, <0 if (bDist,bDeg,bFwd) is, and 0 if they tie on all three keys.
     */
    private static int compareEscape(int aDist, int aDeg, int aFwd,
                                     int bDist, int bDeg, int bFwd) {
        if (aDist != bDist) {
            return Integer.compare(aDist, bDist);
        }
        if (aDeg != bDeg) {
            return Integer.compare(aDeg, bDeg);
        }
        return Integer.compare(aFwd, bFwd);
    }

    /*
     * Counts how many of the 4 orthogonal neighbours of (row, col) are walkable.
     * A dead-end tip returns 1, a corridor 2, and a junction/open room tile 3-4.
     * Used as the culprit's "how many escape routes does this cell give me"
     * signal so it steers away from corners it could get stuck in.
     */
    private static int walkableDegree(GameGrid grid, int row, int col) {
        int degree = 0;
        if (grid.isWalkable(row - 1, col)) degree++;
        if (grid.isWalkable(row + 1, col)) degree++;
        if (grid.isWalkable(row, col - 1)) degree++;
        if (grid.isWalkable(row, col + 1)) degree++;
        return degree;
    }

    /**
     * Marks this sprite as directional so the parent draw() swaps to the frame
     * facing the culprit's movement direction instead of one unchanging bitmap.
     */
    @Override
    protected boolean isDirectional() {
        return true;
    }
}
