// Temporary verification harness (delete after use).
// Runs the culprit's flee logic on the real Level 2 grid while an RA actively
// chases it, and checks that the culprit tends to INCREASE its distance rather
// than orbiting (the old bug). Prints per-step distances and a summary.
public class FleeSim {
    public static void main(String[] args) {
        GameGrid grid = new GameGrid(2);

        CulpritSprite culprit = new CulpritSprite("Culprit.png", grid, GameGrid.SPAWN_C);
        PixelSprite ra = new PixelSprite("RA.png", grid, GameGrid.SPAWN);
        culprit.setPlayer(ra);

        final int[][] deltas = { {-1,0},{1,0},{0,-1},{0,1} };
        int increases = 0, decreases = 0, same = 0;
        int prevDist = -1;

        for (int step = 0; step < 80; step++) {
            int cr = culprit.getRow(), cc = culprit.getCol();
            int rr = ra.getRow(), rc = ra.getCol();
            // Distance from RA to culprit via BFS from RA.
            int[][] d = grid.distanceField(rr, rc);
            int dist = d[cr][cc];
            if (prevDist >= 0) {
                if (dist > prevDist) increases++;
                else if (dist < prevDist) decreases++;
                else same++;
            }
            System.out.printf("step %2d  RA=(%d,%d) C=(%d,%d) dist=%d%n",
                    step, rr, rc, cr, cc, dist);
            prevDist = dist;
            if (dist <= 1) { System.out.println("CAUGHT"); break; }

            // RA chases: step onto the walkable neighbor that minimizes dist to culprit.
            int[][] toC = grid.distanceField(cr, cc);
            int bestR = rr, bestC = rc, best = toC[rr][rc];
            for (int[] dd : deltas) {
                int nr = rr + dd[0], nc = rc + dd[1];
                if (grid.isWalkable(nr, nc) && toC[nr][nc] >= 0 && toC[nr][nc] < best) {
                    best = toC[nr][nc]; bestR = nr; bestC = nc;
                }
            }
            ra.tryMove(bestR - rr, bestC - rc);

            // Culprit flees.
            culprit.tryMoveToRandomWalkableNeighbor();
        }
        System.out.printf("%nSummary -> increases=%d same=%d decreases=%d%n",
                increases, same, decreases);
    }
}
