import java.util.function.LongSupplier;

/**
 * GameLogic class
 *
 * The pure, window-free rules of the game: the round countdown, the win
 * condition (catch the culprit before time expires), the lose condition
 * (the clock runs out), the scoring/time-bonus payouts, and the temporary
 * freezes applied when the player collides with a student or blows a
 * whistle. None of this needs a window or any AWT/Swing type, so a JUnit
 * test can instantiate GameLogic directly and drive every rule by hand.
 *
 * The class never touches sprites: callers hand it plain (row, col) tile
 * coordinates and boolean flags (e.g. "is this machine stocked?"). GameLogic
 * decides the consequences. This keeps the rule set independent of the GUI
 * layer that renders it.
 *
 * Time: every deadline is computed from an injectable clock rather than
 * System.currentTimeMillis() directly. The production clock is the wall
 * clock; tests inject a fake one so countdown, win-before-time-out and
 * freeze-expiry behaviour can be verified deterministically without
 * sleeping.
 *
 * @author Amaris Gorlick, Qwen3
 * @version December 13, 2026
 */
class GameLogic {

    // Seconds added per stocked vending-machine use (the round's main "score":
    // extra time to keep chasing the culprit).
    public static final int VENDING_TIME_BONUS_SECONDS = 5;

    // Seconds the player stays frozen after colliding with a student.
    public static final int PLAYER_FREEZE_SECONDS = 3;

    // Seconds the students stay frozen after the player blows a whistle.
    public static final int STUDENT_FREEZE_SECONDS = 4;

    // Per-level round lengths (difficulty scales: later levels give less time).
    public static final int LEVEL_ONE_DURATION_SECONDS = 70;
    public static final int LEVEL_TWO_DURATION_SECONDS = 55;
    public static final int LEVEL_THREE_DURATION_SECONDS = 40;

    /*
     * Round length (in seconds) for a level: >= final level uses the final
     * duration; <= 1 uses the generous intro duration; otherwise Level 2.
     */
    public static int roundDurationSecondsForLevel(int level) {
        if (level >= GameGrid.MAX_LEVEL) {
            return LEVEL_THREE_DURATION_SECONDS;
        }
        if (level <= 1) {
            return LEVEL_ONE_DURATION_SECONDS;
        }
        return LEVEL_TWO_DURATION_SECONDS;
    }

    /*
     * Collision primitive shared by every same-tile check in the game: two
     * entities occupy the same grid cell exactly when both coordinates match.
     * A negative coordinate (an unset/off-grid sprite) never collides.
     */
    public static boolean sameTile(int r1, int c1, int r2, int c2) {
        if (r1 < 0 || c1 < 0 || r2 < 0 || c2 < 0) {
            return false;
        }
        return r1 == r2 && c1 == c2;
    }

    // The clock source: returns the current time in milliseconds. Defaults to
    // the wall clock; tests inject a controllable fake.
    private final LongSupplier clock;

    // The level currently being played (round). Clamped to a valid minimum so
    // duration lookups are always meaningful.
    private int currentLevel = GameGrid.MIN_LEVEL;

    // Wall-clock instant at which the current round's countdown hits zero.
    // Not armed until startRound() runs, so the logic can sit idle before the
    // player leaves the title screen.
    private long roundEndsAtMillis = 0;

    // True once the round has begun (startRound() called). Gates the rules so
    // nothing happens pre-game.
    private boolean started = false;

    // Set the instant the player catches the culprit (victory state).
    private boolean playerWon = false;

    // Set the instant the countdown hits zero (defeat state).
    private boolean playerLost = false;

    // Wall-clock instant the player's student-collision freeze expires (0 = not frozen).
    private long playerFrozenUntilMillis = 0;

    // Wall-clock instant the students' whistle freeze expires (0 = not frozen).
    private long studentsFrozenUntilMillis = 0;

    /** Builds logic driven by the real wall clock. */
    public GameLogic() {
        this(System::currentTimeMillis);
    }

    /**
     * Builds logic driven by a supplied clock. Tests pass a fake clock whose
     * value they control so timing rules are deterministic.
     *
     * @param clock a source of "now" in milliseconds
     */
    public GameLogic(LongSupplier clock) {
        this.clock = clock;
    }

    // ---- Lifecycle / level ------------------------------------------------

    /**
     * Begins a round: arms the countdown for the current level's duration and
     * flips on the started flag. Idempotent so a repeated start never resets a
     * running round.
     */
    public void startRound() {
        if (this.started) {
            return;
        }
        this.started = true;
        long durationMs = roundDurationSecondsForLevel(this.currentLevel) * 1000L;
        this.roundEndsAtMillis = nowMillis() + durationMs;
    }

    // True once startRound() has run.
    public boolean isStarted() {
        return this.started;
    }

    // The current level (round).
    public int getCurrentLevel() {
        return this.currentLevel;
    }

    // Sets the active level; ignores values below the defined minimum.
    public void setCurrentLevel(int level) {
        if (level >= GameGrid.MIN_LEVEL) {
            this.currentLevel = level;
        }
    }

    // True when a further level exists past the current one (drives the
    // next-level vs game-complete decision on a win).
    public boolean hasNextLevel() {
        return this.currentLevel < GameGrid.MAX_LEVEL;
    }

    // ---- Countdown / scoring ---------------------------------------------

    // Current clock reading from the injected source.
    private long nowMillis() {
        return clock.getAsLong();
    }

    /*
     * Extends the round countdown (the score) by `seconds`. Negative/zero
     * requests are ignored. If the clock already ran out, the bonus restarts
     * from "now" so the extra time is actually usable.
     */
    public void addTimeSeconds(int seconds) {
        if (seconds <= 0) {
            return;
        }
        long now = nowMillis();
        long base = Math.max(this.roundEndsAtMillis, now);
        this.roundEndsAtMillis = base + seconds * 1000L;
    }

    // Remaining time on the round countdown, in milliseconds, clamped at zero.
    public long getTimeRemainingMillis() {
        long remaining = this.roundEndsAtMillis - nowMillis();
        return Math.max(0, remaining);
    }

    /*
     * Remaining round time in whole seconds (clamped at 0), rounded up so the
     * display shows the starting value at t=0.
     */
    public int getTimeRemainingSeconds() {
        return (int) Math.ceil(getTimeRemainingMillis() / 1000.0);
    }

    // True once the round countdown has reached zero.
    public boolean isTimeUp() {
        return getTimeRemainingMillis() <= 0;
    }

    // ---- Winning / losing -------------------------------------------------

    /*
     * Win condition: the player shares the culprit's tile while the round still
     * has time left. Returns true only on the tick the win first happens (it is
     * sticky afterwards). After the clock expires a collision no longer wins.
     */
    public boolean checkWin(int playerRow, int playerCol, int culpritRow, int culpritCol) {
        if (this.playerWon || this.playerLost) {
            return false;
        }
        if (isTimeUp()) {
            return false;
        }
        if (sameTile(playerRow, playerCol, culpritRow, culpritCol)) {
            this.playerWon = true;
            return true;
        }
        return false;
    }

    /*
     * Forces the victory state (used by the final-level skip key). No-op once
     * won or lost.
     */
    public void triggerWin() {
        if (!this.playerLost) {
            this.playerWon = true;
        }
    }

    /*
     * Lose condition: the countdown has hit zero without a win. Returns true if
     * this call is the one that flips the game into the lost state, and true
     * (without re-firing) once already lost.
     */
    public boolean checkLose() {
        if (this.playerLost) {
            return true;
        }
        if (this.playerWon) {
            return false;
        }
        if (isTimeUp()) {
            this.playerLost = true;
            return true;
        }
        return false;
    }

    // True once the player has caught the culprit before time ran out.
    public boolean isPlayerWon() {
        return this.playerWon;
    }

    // True once the round timer ran out before the culprit was caught.
    public boolean isPlayerLost() {
        return this.playerLost;
    }

    // ---- Collisions: vending machine, student, whistle -------------------

    /*
     * Vending-machine scoring rule: standing on a STOCKED machine pays out the
     * time bonus and returns true so the caller can mark it empty. An empty
     * machine (or any other tile) pays nothing and returns false.
     */
    public boolean applyVendingBonus(int playerRow, int playerCol,
                                     int machineRow, int machineCol, boolean stocked) {
        if (stocked && sameTile(playerRow, playerCol, machineRow, machineCol)) {
            addTimeSeconds(VENDING_TIME_BONUS_SECONDS);
            return true;
        }
        return false;
    }

    // ---- Freezes ----------------------------------------------------------

    /*
     * Applies the player freeze triggered by stepping onto a student: the
     * player cannot move for PLAYER_FREEZE_SECONDS from `now`. Re-colliding
     * refreshes (extends) the window so a student that stays on the tile keeps
     * the player locked.
     */
    public void freezePlayer() {
        this.playerFrozenUntilMillis = Math.max(this.playerFrozenUntilMillis,
                                                nowMillis() + PLAYER_FREEZE_SECONDS * 1000L);
    }

    // True while the player's student-collision freeze is still in effect.
    public boolean isPlayerFrozen() {
        return this.playerFrozenUntilMillis != 0 && nowMillis() < this.playerFrozenUntilMillis;
    }

    /*
     * Applies the student freeze triggered by blowing a whistle: the roaming
     * students stay put for STUDENT_FREEZE_SECONDS from `now`. Re-blowing only
     * ever extends the deadline (longest freeze wins), never shortens it.
     */
    public void freezeStudents() {
        this.studentsFrozenUntilMillis = Math.max(this.studentsFrozenUntilMillis,
                                                  nowMillis() + STUDENT_FREEZE_SECONDS * 1000L);
    }

    // True while the students' whistle freeze is still in effect.
    public boolean areStudentsFrozen() {
        return this.studentsFrozenUntilMillis != 0 && nowMillis() < this.studentsFrozenUntilMillis;
    }

    // Releases an expired student freeze so callers can re-enable their wander.
    public void updateStudentFreeze() {
        if (this.studentsFrozenUntilMillis != 0 && nowMillis() >= this.studentsFrozenUntilMillis) {
            this.studentsFrozenUntilMillis = 0;
        }
    }

    // Releases an expired player freeze so callers can re-enable movement.
    public void updatePlayerFreeze() {
        if (this.playerFrozenUntilMillis != 0 && nowMillis() >= this.playerFrozenUntilMillis) {
            this.playerFrozenUntilMillis = 0;
        }
    }
}
