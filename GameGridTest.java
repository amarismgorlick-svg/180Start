import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Test class for GameGrid.
 *
 * @author
 * @version December 10, 2026
 */
class GameGridTest {

    private GameGrid grid;

    /**
     * Sets up a fresh grid to test against before each test.
     */
    @BeforeEach
    void setUp() {
        grid = new GameGrid();
    }

    /**
     * Skeleton for the first test: a freshly built default grid should
     * have a positive number of rows and columns.
     */
    @Test
    void testDefaultGridHasDimensions() {
        assertFalse(grid.isWalkable(0, 0));
        assertTrue(grid.isWalkable(1, 1));
        assertFalse(grid.isWalkable(2, 3));
        assertTrue(grid.rows() > 0, "rows should be positive");
        assertTrue(grid.cols() > 0, "cols should be positive");
    }
}
