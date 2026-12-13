import java.util.Random;

/**
 * CulpritSprite class
 * The opponent the RA is trying to catch. Like the other auto-sprites it is
 * advanced one tile per throttle tick by the game loop via the inherited
 * PixelSprite.tryMoveToRandomWalkableNeighbor(). This subclass OVERRIDES that
 * method so the culprit does not wander blindly: once the RA player is wired in
 * (setPlayer), it flees when threatened but otherwise patrols normally.
 *
 * The "twist" works like this:
 *   1. GameGrid.distanceField(playerRow, playerCol) runs a breadth-first search
 *      from the player's tile, giving every walkable cell its true shortest
 *      number of steps from the player (walls and unreachable cells get -1).
 *   2. ROAM vs FLEE: when the player is farther than THREAT_RADIUS steps away the
 *      culprit ROAMS: a momentum-biased random walk that keeps going straight and
 *      only turns at junctions or reverses at dead ends. This carries it across
 *      the whole map instead of hovering where it started. (An earlier version
 *      forbade any step that closed on the player, but that pinned the culprit to
 *      a single distance-ring, so it barely wandered.) Only once the player closes
 *      inside the threat radius does it switch to a hard flee.
 *   3. When threatened, the culprit ranks its walkable neighbours with a STRICT
 *      lexicographic comparison (never a weighted sum) so the metrics cannot
 *      cancel each other out. Crucially it does NOT just take the greedy step
 *      that pulls away fastest — that drove it headlong into corners, because
 *      every step deeper into a dead end still "increases distance". Instead it
 *      runs a short escape-runway LOOK-AHEAD on each candidate:
 *        - RETREAT (some neighbour increases distance): rank by
 *          (runway, openness, momentum), where runway = how many further steps
 *          the neighbour can keep climbing the distance field before it dead-ends.
 *          Corners score low, open floor scores high, so it flees somewhere it
 *          can keep running rather than somewhere that traps it.
 *        - BREAKOUT (cornered: no neighbour increases distance): rank by
 *          (openness, momentum, distance) so it dives toward the most connected
 *          cell to slip PAST the chaser instead of vibrating in a dead end.
 *
 * If the player is not set, shares the culprit's tile, is unreachable, or the
 * culprit is fully boxed in (no walkable neighbour at all), it falls back to the
 * ordinary random wander so it never freezes and the round stays winnable.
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

    // How close (in BFS steps) the RA must be before the culprit starts actively
    // fleeing. Beyond this radius the culprit just roams the open map. This is the
    // fix for the old "spins in a corner, never runs away" bug: a culprit that
    // always maximised distance sprinted to the farthest cell (almost always a
    // dead-end corner) LONG before the player arrived, then trapped itself there.
    // By only reacting once the player is near, the culprit stays in open, central
    // areas with plenty of escape routes, and then backs away when actually
    // threatened — which reads as genuine fleeing. Raised to 12 so the culprit
    // senses the RA from much farther away and starts moving off earlier, instead
    // of waiting until the player is almost on top of it.
    private static final int THREAT_RADIUS = 12;

    // How many steps ahead the flee looks to measure an escape "runway" (how long
    // a route keeps buying distance before it dead-ends). Kept small so the
    // per-tick cost stays trivial and the culprit still reacts to a fast chaser.
    private static final int RUNWAY_DEPTH = 10;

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

        // The direction the culprit travelled on its previous move (used as its
        // momentum heading). Undefined (-1,-1) until the first move.
        int headingR = (prevRow >= 0) ? (myRow - prevRow) : -1;
        int headingC = (prevCol >= 0) ? (myCol - prevCol) : -1;

        // Gather the walkable neighbours we can reason about, each with its
        // distance-from-player, its openness (degree), whether it avoids instantly
        // reversing, and whether it continues straight along our heading.
        final int[][] deltas = { {-1, 0}, {1, 0}, {0, -1}, {0, 1} };
        int[] nbR = new int[4];
        int[] nbC = new int[4];
        int[] nbDist = new int[4];
        int[] nbDeg = new int[4];
        int[] nbFwd = new int[4];
        int[] nbStraight = new int[4];
        int[] nbRunway = new int[4];
        int n = 0;
        for (int[] d : deltas) {
            int r = myRow + d[0];
            int c = myCol + d[1];
            if (!grid.isWalkable(r, c)) {
                continue;
            }
            int nd = dist[r][c];
            // Ignore neighbours walled off from the player; they carry no escape
            // distance information and would hide the culprit from a winnable chase.
            if (nd < 0) {
                continue;
            }
            nbR[n] = r;
            nbC[n] = c;
            nbDist[n] = nd;
            nbDeg[n] = walkableDegree(grid, r, c);
            nbFwd[n] = (r == prevRow && c == prevCol) ? 0 : 1;
            nbStraight[n] = (headingR >= 0 && d[0] == headingR && d[1] == headingC) ? 1 : 0;
            // Look ahead to see how far this neighbour can keep fleeing before it
            // runs out of room. This is what stops the culprit bolting into a corner.
            nbRunway[n] = escapeRunway(grid, dist, r, c);
            n++;
        }

        if (n == 0) {
            // Boxed in with no usable neighbour: wander so we never sit still.
            return super.tryMoveToRandomWalkableNeighbor();
        }

        // Two regimes driven entirely by how close the RA is:
        //   threatened (player within THREAT_RADIUS): flee along the escape route
        //       with the longest runway, so it does not run into a dead end.
        //   otherwise: momentum roam that keeps travelling across the open map.
        int bestIdx = (here <= THREAT_RADIUS)
                ? chooseFleeStep(here, nbDist, nbDeg, nbFwd, nbRunway, n)
                : chooseRoamStep(nbDeg, nbFwd, nbStraight, n);

        int chosenR = nbR[bestIdx];
        int chosenC = nbC[bestIdx];

        // tryMove updates the facing heading and re-checks walkability, so the
        // flee keeps the culprit's directional animation working.
        boolean moved = tryMove(chosenR - myRow, chosenC - myCol);
        if (moved) {
            // Remember where we were so the next tick can penalise reversing.
            prevRow = myRow;
            prevCol = myCol;
        }
        return moved;
    }

    /*
     * THREATENED behaviour: flee the player along the escape route with the
     * longest RUNWAY, not merely the quickest single step.
     *
     * The old flee ranked retreats by immediate distance-from-player. That is what
     * drove the culprit into corners: every step deeper into a dead end still
     * "increases distance", so it fled right into the pocket the RA then trapped.
     * Whenever ANY neighbour steps away from the player, the culprit is forced to
     * take one (it must never drift closer when an escape exists) — this is the
     * direct fix for "sometimes it doesn't even move away when I'm near". Among
     * the stepping-away options it then ranks by
     *   (runway, openness, momentum)
     * where runway (see escapeRunway) counts how many further steps the route can
     * keep climbing the distance field before dead-ending. A corner scores a tiny
     * runway and an open floor scores a big one, so it picks an escape it can keep
     * running down rather than the nearest dead end. Only when EVERY neighbour
     * approaches (truly cornered) does it BREAK OUT by (openness, momentum,
     * distance), diving for the most connected cell to slip past the chaser.
     *
     * Exact ties are reservoir-sampled so the escape line stays lively and
     * non-deterministic. Returns the chosen index into the neighbour arrays.
     */
    private int chooseFleeStep(int here, int[] nbDist, int[] nbDeg, int[] nbFwd,
                               int[] nbRunway, int n) {
        int maxDist = Integer.MIN_VALUE;
        for (int i = 0; i < n; i++) {
            if (nbDist[i] > maxDist) {
                maxDist = nbDist[i];
            }
        }
        boolean canRetreat = maxDist > here;

        int bestIdx = -1;
        int tieSeen = 0;
        int[] ka = new int[4];
        int[] kb = new int[4];
        for (int i = 0; i < n; i++) {
            if (canRetreat) {
                // First key = does this step move AWAY (distance strictly greater).
                // It dominates, so the culprit always backs off when it can; the
                // remaining keys then choose the SAFEST (longest-runway) retreat.
                ka[0] = (nbDist[i] > here) ? 1 : 0;
                ka[1] = nbRunway[i];
                ka[2] = nbDeg[i];
                ka[3] = nbFwd[i];
            } else {
                // Cornered: no way to gain distance, so push for the hub.
                ka[0] = nbDeg[i];
                ka[1] = nbFwd[i];
                ka[2] = nbDist[i];
                ka[3] = nbRunway[i];
            }
            if (bestIdx < 0) {
                bestIdx = i;
                tieSeen = 1;
                continue;
            }
            if (canRetreat) {
                kb[0] = (nbDist[bestIdx] > here) ? 1 : 0;
                kb[1] = nbRunway[bestIdx];
                kb[2] = nbDeg[bestIdx];
                kb[3] = nbFwd[bestIdx];
            } else {
                kb[0] = nbDeg[bestIdx];
                kb[1] = nbFwd[bestIdx];
                kb[2] = nbDist[bestIdx];
                kb[3] = nbRunway[bestIdx];
            }
            int cmp = Integer.compare(ka[0], kb[0]);
            if (cmp == 0) cmp = Integer.compare(ka[1], kb[1]);
            if (cmp == 0) cmp = Integer.compare(ka[2], kb[2]);
            if (cmp == 0) cmp = Integer.compare(ka[3], kb[3]);
            if (cmp > 0) {
                bestIdx = i;
                tieSeen = 1;
            } else if (cmp == 0) {
                tieSeen++;
                if (rng.nextInt(tieSeen) == 0) {
                    bestIdx = i;
                }
            }
        }
        return bestIdx;
    }

    /*
     * ROAM behaviour (player out of threat radius): a momentum-biased walk that
     * keeps travelling in the current direction, only turning at junctions and
     * reversing at dead ends. Straight-ahead moves are weighted highest so the
     * culprit actually crosses the map instead of dawdling; an open corridor (a
     * neighbour with more exits) is nudged above a dead-end tip; reversing the way
     * it just came is strongly de-weighted (but never forbidden, so a cul-de-sac
     * still lets it back out). The result is smooth long patrols that cover the
     * whole floor. It may pass near the player while roaming — that is fine, since
     * the moment the RA closes inside THREAT_RADIUS the flee logic takes over and
     * the runway-aware escape keeps it out of traps.
     * Returns the chosen index into the neighbour arrays.
     */
    private int chooseRoamStep(int[] nbDeg, int[] nbFwd, int[] nbStraight, int n) {
        int[] w = new int[n];
        int total = 0;
        for (int i = 0; i < n; i++) {
            int base = 10;            // travelling straight is the strong default
            if (nbStraight[i] == 0) {
                base = 4;             // a turn is allowed but less likely
            }
            base += nbDeg[i];         // prefer roomier neighbours (avoid pockets)
            if (nbFwd[i] == 0) {
                base = 1;             // almost never instantly reverse course
            }
            w[i] = base;
            total += base;
        }
        int roll = rng.nextInt(total);
        for (int i = 0; i < n; i++) {
            roll -= w[i];
            if (roll < 0) {
                return i;
            }
        }
        return n - 1;
    }

    /*
     * Escape RUNWAY: from cell (startRow, startCol), how many further steps can the
     * culprit keep taking that INCREASE its distance-from-player before it runs out
     * of uphill room? We walk the BFS distance field greedily uphill (always to the
     * reachable neighbour with the greatest distance), counting steps, and stop when
     * no neighbour is farther away (we have reached a local maximum / dead end) or
     * after RUNWAY_DEPTH steps. A high runway means "I can keep fleeing from here";
     * a low runway means "this route traps me soon". The cell we are evaluating is
     * assumed already visited (we arrive on it), so the distance only ever grows.
     */
    private int escapeRunway(GameGrid grid, int[][] dist, int startRow, int startCol) {
        int r = startRow;
        int c = startCol;
        int cur = dist[r][c];
        int runway = 0;
        while (runway < RUNWAY_DEPTH) {
            int bestR = -1;
            int bestC = -1;
            int bestD = cur;
            if (grid.isWalkable(r - 1, c) && dist[r - 1][c] > bestD) { bestD = dist[r - 1][c]; bestR = r - 1; bestC = c; }
            if (grid.isWalkable(r + 1, c) && dist[r + 1][c] > bestD) { bestD = dist[r + 1][c]; bestR = r + 1; bestC = c; }
            if (grid.isWalkable(r, c - 1) && dist[r][c - 1] > bestD) { bestD = dist[r][c - 1]; bestR = r; bestC = c - 1; }
            if (grid.isWalkable(r, c + 1) && dist[r][c + 1] > bestD) { bestD = dist[r][c + 1]; bestR = r; bestC = c + 1; }
            if (bestR < 0) {
                break; // no farther neighbour: this route dead-ends here
            }
            runway++;
            r = bestR;
            c = bestC;
            cur = bestD;
        }
        return runway;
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
