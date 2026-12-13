import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.function.LongSupplier;

/**
 * Test class for the window-free GameLogic rules engine.
 *
 * Every test drives a rule (winning, losing, the vending-machine time bonus,
 * the student/whistle freezes and the round countdown) through a fake clock so
 * no test ever has to sleep or wait on real time. Each method asserts on a
 * behavioural outcome (a state transition or a time change), not merely on a
 * getter or constant.
 *
 * @author Amaris Gorlick, Qwen3
 * @version December 13, 2026
 */
class GameLogicTest {

    // A mutable clock we hand to GameLogic so we control "now".
    private long fakeNow;
    private final LongSupplier clock = () -> fakeNow;
    private GameLogic logic;

    @BeforeEach
    void setUp() {
        fakeNow = 0L;
        logic = new GameLogic(clock);
        // Level 2 default-ish: use the explicit intro level for predictable timing.
        logic.setCurrentLevel(1);
        logic.startRound();
    }

    // ---- Winning ----------------------------------------------------------

    /**
     * Catching the culprit while time remains flips the game into the won state.
     */
    @Test
    void testCatchingCulpritBeforeTimeExpiresWins() {
        // Player and culprit share tile (3,4); round still has time.
        boolean won = logic.checkWin(3, 4, 3, 4);
        assertTrue(won, "stepping onto the culprit's tile should win");
        assertTrue(logic.isPlayerWon(), "game should be in the won state");
        assertFalse(logic.isPlayerLost(), "a win is not a loss");
    }

    /**
     * A collision on different tiles must NOT win.
     */
    @Test
    void testCulpritCollisionOnDifferentTilesDoesNotWin() {
        boolean won = logic.checkWin(1, 1, 5, 6);
        assertFalse(won, "different tiles are not a catch");
        assertFalse(logic.isPlayerWon());
    }

    /**
     * Once the countdown has expired, stepping on the culprit no longer wins:
     * losing takes priority over a late catch.
     */
    @Test
    void testCannotWinAfterClockRanOut() {
        // Let the whole level-1 duration elapse.
        fakeNow += GameLogic.LEVEL_ONE_DURATION_SECONDS * 1000L + 1;
        assertTrue(logic.checkLose(), "time running out should lose the round");

        boolean won = logic.checkWin(2, 2, 2, 2);
        assertFalse(won, "a catch after the clock is up must not count as a win");
        assertFalse(logic.isPlayerWon());
        assertTrue(logic.isPlayerLost());
    }

    /**
     * After a win, further collision checks are inert (the result is sticky and
     * the round cannot also flip to a loss).
     */
    @Test
    void testWinIsStickyAndCannotBecomeALoss() {
        assertTrue(logic.checkWin(4, 4, 4, 4));
        // Even if the clock now runs out, the already-won round stays won.
        fakeNow += GameLogic.LEVEL_ONE_DURATION_SECONDS * 1000L + 1;
        assertFalse(logic.checkLose(), "a won round should not transition to lost");
        assertTrue(logic.isPlayerWon());
        assertFalse(logic.isPlayerLost());
    }

    // ---- Losing -----------------------------------------------------------

    /**
     * Running the clock to zero without a catch puts the game in the lost state.
     */
    @Test
    void testTimeRunningOutLosesTheRound() {
        assertFalse(logic.checkLose(), "round should still be live at t=0");
        fakeNow += GameLogic.LEVEL_ONE_DURATION_SECONDS * 1000L;
        assertTrue(logic.checkLose(), "the tick the clock hits zero is a loss");
        assertTrue(logic.isPlayerLost());
        assertFalse(logic.isPlayerWon());
    }

    // ---- Scoring / time bonus --------------------------------------------

    /**
     * Standing on a stocked vending machine extends the countdown by exactly the
     * configured bonus and reports the payout.
     */
    @Test
    void testStockedVendingMachinePaysOutTimeBonus() {
        long before = logic.getTimeRemainingMillis();
        boolean paid = logic.applyVendingBonus(2, 3, 2, 3, true);
        assertTrue(paid, "stepping on a stocked machine pays out");
        long after = logic.getTimeRemainingMillis();
        assertEquals(GameLogic.VENDING_TIME_BONUS_SECONDS * 1000L, after - before,
                "the bonus should add exactly VENDING_TIME_BONUS_SECONDS of time");
    }

    /**
     * An already-empty machine never pays out, so it cannot farm infinite time.
     */
    @Test
    void testEmptyVendingMachinePaysNothing() {
        long before = logic.getTimeRemainingMillis();
        boolean paid = logic.applyVendingBonus(2, 3, 2, 3, false);
        assertFalse(paid, "an empty machine must not pay out");
        assertEquals(before, logic.getTimeRemainingMillis(),
                "no time should be added for an empty machine");
    }

    /**
     * A stocked machine only pays when the player actually shares its tile.
     */
    @Test
    void testVendingMachinePaysOnlyWhenSharingTile() {
        assertFalse(logic.applyVendingBonus(1, 1, 9, 9, true),
                "different tiles should not trigger a payout");
    }

    /**
     * Scoring rule edge: a bonus claimed after the clock already hit zero
     * restarts from "now", so the added time is actually usable.
     */
    @Test
    void testTimeBonusAfterTimeoutIsUsable() {
        fakeNow += GameLogic.LEVEL_ONE_DURATION_SECONDS * 1000L + 1000;
        assertTrue(logic.isTimeUp(), "clock should be exhausted first");
        logic.addTimeSeconds(GameLogic.VENDING_TIME_BONUS_SECONDS);
        assertFalse(logic.isTimeUp(), "a bonus after expiry should restore usable time");
        assertEquals(GameLogic.VENDING_TIME_BONUS_SECONDS,
                logic.getTimeRemainingSeconds());
    }

    // ---- Freezes (student collision / whistle) ---------------------------

    /**
     * Colliding with a student freezes the player for PLAYER_FREEZE_SECONDS and
     * the freeze lifts once that window passes.
     */
    @Test
    void testPlayerFreezeLastsConfiguredDurationThenLifts() {
        logic.freezePlayer();
        assertTrue(logic.isPlayerFrozen(), "player should be frozen right after colliding");

        // Just inside the window: still frozen.
        fakeNow += GameLogic.PLAYER_FREEZE_SECONDS * 1000L - 1;
        logic.updatePlayerFreeze();
        assertTrue(logic.isPlayerFrozen(), "freeze should hold until the deadline");

        // Past the window: released.
        fakeNow += 2;
        logic.updatePlayerFreeze();
        assertFalse(logic.isPlayerFrozen(), "freeze should expire after PLAYER_FREEZE_SECONDS");
    }

    /**
     * Blowing a whistle freezes the students and the freeze ends after the
     * configured duration.
     */
    @Test
    void testWhistleFreezesStudentsForItsDuration() {
        logic.freezeStudents();
        assertTrue(logic.areStudentsFrozen());

        fakeNow += GameLogic.STUDENT_FREEZE_SECONDS * 1000L - 1;
        logic.updateStudentFreeze();
        assertTrue(logic.areStudentsFrozen(), "still within the student freeze window");

        fakeNow += 2;
        logic.updateStudentFreeze();
        assertFalse(logic.areStudentsFrozen(), "student freeze should expire on schedule");
    }

    /**
     * A second whistle during an active student freeze only ever extends the
     * deadline (longest freeze wins), never shortens it.
     */
    @Test
    void testReblowingWhistleOnlyExtendsStudentFreeze() {
        logic.freezeStudents();                 // until STUDENT_FREEZE_SECONDS from t=0
        fakeNow += 1000L;                        // 1s later
        logic.freezeStudents();                  // should push deadline out, not reset it back
        long deadline = GameLogic.STUDENT_FREEZE_SECONDS * 1000L + 1000L;
        // Just before the (extended) deadline, the freeze must still hold...
        fakeNow = deadline - 1;
        logic.updateStudentFreeze();
        assertTrue(logic.areStudentsFrozen(),
                "re-blowing must extend, not shorten, the freeze");
        // ...and only lift once past the extended deadline.
        fakeNow = deadline + 1;
        logic.updateStudentFreeze();
        assertFalse(logic.areStudentsFrozen());
    }

    // ---- Countdown / level difficulty ------------------------------------

    /**
     * Later levels start with a shorter countdown than earlier ones (the rules
     * scale difficulty purely as a behaviour of startRound, verified by reading
     * the live remaining time for two freshly-started rounds).
     */
    @Test
    void testLaterLevelsGiveLessTime() {
        // setUp already started a level-1 round at fakeNow = 0.
        int levelOneSeconds = logic.getTimeRemainingSeconds();

        // A brand-new logic instance on the hardest level.
        fakeNow = 0L;
        GameLogic hard = new GameLogic(clock);
        hard.setCurrentLevel(GameGrid.MAX_LEVEL);
        hard.startRound();
        int levelMaxSeconds = hard.getTimeRemainingSeconds();

        assertTrue(levelOneSeconds > levelMaxSeconds,
                "the intro level should give strictly more time than the final level");
    }
}
