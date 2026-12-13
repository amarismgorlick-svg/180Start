import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Random;

/**
 * PixelSprite class
 * An example sprite class that reads from a PNG file and has a default animation
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class PixelSprite implements Sprite {

    // Basic tracker for animation loop
    private int animationStep = 0;
    // x y coordinate
    private double x;
    private double y;
    // Value to scale by
    private int scale = 0;
    // Image to be rendered
    private BufferedImage image;
    // Optional grid reference for tile-based positioning
    private GameGrid grid;
    private char tileChar;
    private boolean gridPositioned;
    // Current tile the sprite occupies (used for movement). -1 means unset.
    private int curRow = -1;
    private int curCol = -1;
    // Tile the sprite just stepped off, used to bias the random walk against
    // immediately reversing back the way it came. -1 means "no previous tile".
    private int backRow = -1;
    private int backCol = -1;
    // Shared random source used for AI-style random neighbor movement.
    private final Random rng = new Random();
    // Direction the sprite currently faces (grid deltas), used by directional
    // sprites to choose which pre-drawn frame to paint. Defaults to facing the
    // viewer (south / +row) so a resting sprite shows its front art. Only
    // consulted by sprites whose isDirectional() returns true (the RA, Culprit).
    private int dirRow = 1;
    private int dirCol = 0;
    // Optional pre-drawn back-facing frame, shown when the sprite moves up
    // (away from the viewer). Null means fall back to the front frame. Loaded
    // by directional subclasses via setBackFrame().
    private BufferedImage backFrame;
    // Optional pre-drawn side-facing frame, shown when the sprite moves
    // horizontally. Null means fall back to a horizontally mirrored front
    // frame (a stand-in until dedicated left/right art is drawn).
    private BufferedImage sideFrame;
    // When true, the keyboard-driven tryMove is rejected so the sprite cannot
    // walk. Only affects manual movement; the AI random walk
    // (tryMoveToRandomWalkableNeighbor) is intentionally left untouched so a
    // frozen sprite that is also an auto-sprite keeps drifting. Used to freeze
    // the RA player after it collides with a student.
    private boolean frozen = false;
    // When false, the AI random walk (tryMoveToRandomWalkableNeighbor) is
    // rejected so the sprite stops wandering in place. This is the knob the
    // whistle uses to immobilize the roaming students, complementing `frozen`
    // (which only locks the keyboard-driven player). Defaults to true so every
    // existing auto-sprite keeps drifting unless something turns it off.
    private boolean autoMoveEnabled = true;
    // When true the sprite renders nothing. Used by one-shot pickups such as
    // the whistle, which vanish from the maze after being stepped on but must
    // remain registered so the game loop can keep tracking their tile.
    private boolean invisible = false;

    /*
     * PixelSprite constructor - takes an image filename, reads the image file and stores it.
     * Sets starting x and y values
     */
    public PixelSprite(String filename, int x, int y) {
        this.x = x;
        this.y = y;
        this.gridPositioned = false;
        this.image = loadImage(filename);
    }

    /*
     * Loads an image by filename, trying the filesystem first (relative to the
     * working directory) and then falling back to the classpath. Returns null
     * only if the image cannot be found or decoded by either method.
     */
    private BufferedImage loadImage(String filename) {
        // 1. Try as a file on disk (relative to current working directory).
        try {
            File f = new File(filename);
            if (f.exists()) {
                BufferedImage img = ImageIO.read(f);
                if (img != null) {
                    return img;
                }
            } else {
                System.err.println("PixelSprite: file not found on disk: " + f.getAbsolutePath());
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        // 2. Fall back to the classpath (independent of working directory).
        try {
            java.io.InputStream in = getClass().getResourceAsStream("/" + filename);
            if (in != null) {
                BufferedImage cp = ImageIO.read(in);
                in.close();
                if (cp != null) {
                    return cp;
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        System.err.println("PixelSprite: could not load image from disk or classpath: " + filename);
        return null;
    }

    /*
     * PixelSprite constructor - positions sprite based on a GameGrid tile character.
     * The sprite will compute its pixel position dynamically during draw().
     */
    public PixelSprite(String filename, GameGrid grid, char tileChar) {
        this.x = 0;
        this.y = 0;
        this.grid = grid;
        this.tileChar = tileChar;
        this.gridPositioned = true;
        // Seed the current tile from the spawn character's location.
        int[] start = grid.findTile(tileChar);
        if (start != null) {
            this.curRow = start[0];
            this.curCol = start[1];
        }
        this.image = loadImage(filename);
    }

    /*
     * PixelSprite constructor - positions sprite at an explicit grid cell.
     * Used to spawn several sprites of the same tile type (e.g. every 'S')
     * at their individual coordinates rather than all on the first match.
     */
    public PixelSprite(String filename, GameGrid grid, int row, int col) {
        this.x = 0;
        this.y = 0;
        this.grid = grid;
        this.tileChar = grid.tile(row, col);
        this.gridPositioned = true;
        this.curRow = row;
        this.curCol = col;
        this.image = loadImage(filename);
    }

    /*
     * Attempts to move the grid-positioned sprite by (dRow, dCol) tiles.
     * The move is rejected (and returns false) if the target tile is a wall
     * or out of bounds, so the sprite only walks on walkable tiles and
     * cannot leave the maze.
     */
    public boolean tryMove(int dRow, int dCol) {
        // A frozen sprite ignores all keyboard movement until unfrozen.
        if (this.frozen) {
            return false;
        }
        if (!this.gridPositioned) {
            return false;
        }
        int newRow = this.curRow + dRow;
        int newCol = this.curCol + dCol;
        if (this.grid.isWalkable(newRow, newCol)) {
            this.curRow = newRow;
            this.curCol = newCol;
            // Record the heading so directional sprites swap to the pre-drawn
            // frame that faces the way they moved.
            this.dirRow = dRow;
            this.dirCol = dCol;
            return true;
        }
        return false;
    }

    // Bias for the random walk: forward directions are pulled with this
    // weight, while the tile just stepped off only gets weight 1, so the
    // sprite still occasionally doubles back but mostly presses onward.
    private static final int FORWARD_WEIGHT = 3;

    /*
     * Moves the grid-positioned sprite to a randomly chosen walkable
     * neighboring tile (4-directional). Walls and out-of-bounds cells are
     * never selected. The pick is weighted to favor directions other than
     * the one it just came from (which keeps a small chance, weight 1, so
     * it can still reverse, e.g. at dead ends). If no neighbor is walkable,
     * the sprite stays put and the method returns false.
     */
    public boolean tryMoveToRandomWalkableNeighbor() {
        if (!this.gridPositioned || this.curRow < 0 || this.curCol < 0) {
            return false;
        }
        // A sprite with its auto-walk disabled stays put; the whistle uses this
        // to freeze the roaming students for a set duration.
        if (!this.autoMoveEnabled) {
            return false;
        }
        // Collect legal neighbors along with a selection weight for each.
        ArrayList<int[]> options = new ArrayList<>(4);
        ArrayList<Integer> weights = new ArrayList<>(4);
        int totalWeight = 0;
        final int[][] deltas = { {-1, 0}, {1, 0}, {0, -1}, {0, 1} };
        for (int[] d : deltas) {
            int r = this.curRow + d[0];
            int c = this.curCol + d[1];
            if (this.grid.isWalkable(r, c)) {
                boolean isReverse = (r == this.backRow && c == this.backCol);
                int w = isReverse ? 1 : FORWARD_WEIGHT;
                options.add(new int[]{r, c});
                weights.add(w);
                totalWeight += w;
            }
        }
        if (options.isEmpty()) {
            return false;
        }
        // Weighted random pick over the accumulated weights.
        int roll = this.rng.nextInt(totalWeight);
        int chosen = 0;
        for (int i = 0; i < options.size(); i++) {
            roll -= weights.get(i);
            if (roll < 0) {
                chosen = i;
                break;
            }
        }
        int[] pick = options.get(chosen);
        // The tile we leave becomes the low-probability "came from" marker.
        this.backRow = this.curRow;
        this.backCol = this.curCol;
        // Record the heading before committing the move so directional sprites
        // swap to the frame facing the way they wander, just like the RA.
        this.dirRow = pick[0] - this.curRow;
        this.dirCol = pick[1] - this.curCol;
        this.curRow = pick[0];
        this.curCol = pick[1];
        return true;
    }

    /*
     * Overrides interface draw method
     * Updates x and y, calculates scale, and performs animation
     * You can set up scale such that all images are the same size if desired
     * You can also use multiple images to create animation loops!
     * You should try out multiple approaches
     */
    @Override
    public void draw(Graphics2D g, double xx, double yy, int frameW, int frameH) {
        // If grid-positioned, compute pixel coords from the current tile
        if (this.gridPositioned) {
            if (this.curRow < 0 || this.curCol < 0) {
                // Fall back to the spawn character if no tile is set yet.
                int[] pos = this.grid.findTile(this.tileChar);
                if (pos != null) {
                    this.curRow = pos[0];
                    this.curCol = pos[1];
                }
            }
            this.x = this.grid.toPixelX(this.curRow, this.curCol, frameW, frameH);
            this.y = this.grid.toPixelY(this.curRow, this.curCol, frameW, frameH);
        } else {
            //update x and y from caller
            this.x = xx;
            this.y = yy;
        }

        // Calculate scale factor -> constant can be any value that works for your design
        this.scale = frameW / 300;

        // Resets animation loop -> you could also have it switch directions! Try out ideas and see what works.
       // if (this.animationStep > (3 * this.scale)) {
        //    this.animationStep = 0;
        //}

        // Skip rendering if the sprite is intentionally hidden (e.g. a used
        // whistle that has been removed from play) or if its image failed to
        // load. Coordinates still update above so a hidden sprite keeps
        // tracking its tile for any collision logic that relies on it.
        if (this.invisible || this.image == null) {
            return;
        }

        // Convert to int for draw (animation on the y axis commented out)
        int px = (int) x;
        int py = (int) y; // was: (int) y - animationStep * scale

        // Scale sprite to tile size when grid-positioned. Subclasses can
        // enlarge a sprite beyond one tile via renderScale(); the extra size
        // grows symmetrically about the tile so the sprite stays centered on
        // the cell it occupies.
        if (this.gridPositioned) {
            int tileSize = Math.min(frameW / this.grid.cols(), frameH / this.grid.rows());
            int renderSize = Math.max(1, (int) Math.round(tileSize * renderScale()));
            int pxOffset = (renderSize - tileSize) / 2;
            int pyOffset = (renderSize - tileSize) / 2;
            // Choose the pre-drawn frame matching the current heading. For a
            // non-directional sprite this is just the base image (identical to
            // the original behavior). For a directional sprite it swaps between
            // the front, back, and side art as the sprite turns.
            BufferedImage frame = facingFrame();
            if (needsHorizontalMirror()) {
                // Moving left with no dedicated left-facing art: paint the
                // right/base frame mirrored about the tile center as a side
                // stand-in (replaced automatically once side art is supplied).
                AffineTransform old = g.getTransform();
                double cx = px + tileSize / 2.0;
                g.translate(cx, 0);
                g.scale(-1, 1);
                g.translate(-cx, 0);
                g.drawImage(frame, px - pxOffset, py - pyOffset, renderSize, renderSize, null);
                g.setTransform(old);
            } else {
                g.drawImage(frame, px - pxOffset, py - pyOffset, renderSize, renderSize, null);
            }
        } else {
            g.drawImage(image, px, py, this.image.getWidth(), this.image.getHeight(), null);
        }

        // Increment the animation loop (animation disabled)
        // this.animationStep += Math.max(1 * this.scale / 2, 1);
    }

    /*
     * Replaces the sprite's image at runtime by loading a different file.
     * Used for state changes such as a vending machine going from full to
     * empty. Loads through the same disk-then-classpath fallback as the
     * constructor, so a missing file leaves the current image unchanged
     * rather than blanking the sprite.
     */
    protected void swapImage(String filename) {
        BufferedImage next = loadImage(filename);
        if (next != null) {
            this.image = next;
        }
    }

    /*
     * Multiplier applied to the one-tile render size for grid-positioned
     * sprites. Defaults to 1.0 (exactly one tile). Subclasses override this
     * to draw larger art without modifying the source image or its tile.
     */
    protected double renderScale() {
        return 1.0;
    }

    /*
     * Whether this sprite should render a different pre-drawn frame depending
     * on the direction it is facing. Defaults to false (the original "one
     * picture, slid around" behavior) so static sprites like vending machines,
     * whistles and the students are unaffected. The RA player and the Culprit
     * override this to true so the actual bitmap shown changes as they turn,
     * which is genuine frame-based animation (not a rotated single image).
     */
    protected boolean isDirectional() {
        return false;
    }

    /*
     * Registers a pre-drawn back-facing frame (shown when the sprite moves up,
     * away from the viewer) and an optional side-facing frame (shown when the
     * sprite moves horizontally). Called by directional subclasses. Either may
     * be null, in which case the parent falls back to the front art (back) or a
     * mirrored front (side) so nothing ever renders blank.
     */
    protected void setDirectionalFrames(BufferedImage back, BufferedImage side) {
        this.backFrame = back;
        this.sideFrame = side;
    }

    /*
     * Loads a directional frame image by filename through the same
     * disk-then-classpath fallback as the constructor, returning null on a miss.
     * Provided so directional subclasses can resolve their back/side art (and
     * try alternate spellings) and hand the result to setDirectionalFrames().
     */
    protected BufferedImage loadFrame(String filename) {
        return loadImage(filename);
    }

    /*
     * Picks the BufferedImage to paint for the current heading: the back art
     * when facing up, the side art (or base) when moving horizontally, and the
     * front art otherwise. Falls back to the base image whenever a specialized
     * frame has not been supplied, so a directional sprite is never blank.
     */
    private BufferedImage facingFrame() {
        if (!isDirectional()) {
            return this.image;
        }
        if (this.dirRow < 0) {
            // Facing up (away from the viewer): show the back of the character.
            return this.backFrame != null ? this.backFrame : this.image;
        }
        if (this.dirRow == 0 && this.dirCol != 0) {
            // Moving sideways: prefer dedicated side art if it was drawn.
            return this.sideFrame != null ? this.sideFrame : this.image;
        }
        // Facing down (toward the viewer) or at rest: show the front.
        return this.image;
    }

    /*
     * True when a directional sprite is moving left and no dedicated left-facing
     * art exists, so draw() paints the base frame horizontally mirrored as a
     * right-facing side stand-in. Returns false once side art is supplied (the
     * sideFrame is used directly) or for any other heading.
     */
    private boolean needsHorizontalMirror() {
        return isDirectional() && this.dirRow == 0 && this.dirCol < 0
               && this.sideFrame == null;
    }

    /*
     * Freezes or unfreezes this sprite. While frozen, keyboard-driven tryMove
     * is rejected (the sprite cannot be walked) but the AI random walk is
     * unaffected, and the round timer keeps running. Used to briefly immobilize
     * the RA after it collides with a student.
     */
    public void setFrozen(boolean frozen) {
        this.frozen = frozen;
    }

    // True while this sprite's manual movement is frozen.
    public boolean isFrozen() {
        return this.frozen;
    }

    /*
     * Enables or disables the AI random walk for this sprite. When disabled,
     * tryMoveToRandomWalkableNeighbor is rejected so the sprite stops drifting,
     * while its tile state and rendering are otherwise untouched. Used by the
     * whistle to temporarily freeze the roaming students.
     */
    public void setAutoMoveEnabled(boolean enabled) {
        this.autoMoveEnabled = enabled;
    }

    // True while this sprite's AI random walk is allowed.
    public boolean isAutoMoveEnabled() {
        return this.autoMoveEnabled;
    }

    // Hides or shows this sprite. A hidden sprite still updates its position
    // and remains tracked by the game loop, but paints nothing to the screen.
    public void setInvisible(boolean invisible) {
        this.invisible = invisible;
    }

    // True while this sprite is hidden from view.
    public boolean isInvisible() {
        return this.invisible;
    }

    // The grid this sprite is positioned on, or null if not grid-positioned.
    // Exposed so subclasses (e.g. the fleeing Culprit) can run their own
    // grid-aware logic such as pathfinding against the player's tile.
    protected GameGrid getGrid() {
        return this.grid;
    }

    // Current grid row the sprite occupies, or -1 if not grid-positioned/set.
    public int getRow() {
        return this.curRow;
    }

    // Current grid column the sprite occupies, or -1 if not grid-positioned/set.
    public int getCol() {
        return this.curCol;
    }

    // Method to get x value for draw
    @Override
    public double getX() {
        return this.x;
    }

    // Method to get y value for draw
    @Override
    public double getY() {
        return this.y;
    }
}

