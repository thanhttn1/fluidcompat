package me.thanhtnt2.fluidcompat.core.sweep;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import me.thanhtnt2.fluidcompat.api.sweep.SweepCursor;
import org.junit.jupiter.api.Test;

class SweepPlannerTest {

    private static String key(int x, int y, int z) {
        return x + "," + y + "," + z;
    }

    @Test
    void emptyHeadDiscoversFluidAcrossZeroMinusOneAndPlusOneLayers() {
        Map<String, String> world = new HashMap<>();
        world.put(key(2, 1, 2), "water");
        SweepCursor cursor = new SweepCursor();

        SweepPlanner.Search<String> result = SweepPlanner.search(0, 0, 0, cursor, 4, 64, (x, y, z) -> world.get(key(x, y, z)));
        assertTrue(result.found());
        assertEquals("water", result.fluid());
        assertEquals(2, result.x());
        assertEquals(1, result.y());
        assertEquals(2, result.z());
        assertTrue(result.fromRing());
    }

    @Test
    void cursorAlwaysAdvancesPastUndrainablePipeCell() {
        Map<String, String> world = new HashMap<>();
        world.put(key(1, 0, 1), "water");
        world.put(key(3, 0, 0), "water");

        SweepCursor cursor = new SweepCursor();
        SweepPlanner.Search<String> first = SweepPlanner.search(0, 0, 0, cursor, 4, 64, (x, y, z) -> world.get(key(x, y, z)));
        assertTrue(first.found());
        assertEquals(1, first.x());
        assertEquals(1, first.z());
        int cursorAfterFirst = cursor.nextOffset();
        assertNotEquals(first.foundIndex(), cursorAfterFirst, "cursor must advance past found slot to prevent pinning");

        SweepPlanner.Search<String> second = SweepPlanner.search(0, 0, 0, cursor, 4, 64, (x, y, z) -> world.get(key(x, y, z)));
        assertTrue(second.found());
        assertEquals(3, second.x());
        assertEquals(0, second.z());
    }

    @Test
    void vanillaBackendSkipsNonSourceSeedsAndFindsSourceInRing() {
        assertFalse(SweepPlanner.isDrainableCell(false, false));
        assertTrue(SweepPlanner.isDrainableCell(true, false));
        assertTrue(SweepPlanner.isDrainableCell(false, true));
        assertTrue(SweepPlanner.isDrainableCell(true, true));

        Map<String, Boolean> lavaIsSource = new HashMap<>();
        lavaIsSource.put(key(0, 0, 0), false);
        lavaIsSource.put(key(1, 0, 0), false);
        lavaIsSource.put(key(2, 0, 2), true);

        SweepCursor cursor = new SweepCursor();
        SweepPlanner.Search<String> result = SweepPlanner.search(0, 0, 0, cursor, 4, 64, (x, y, z) -> {
            Boolean source = lavaIsSource.get(key(x, y, z));
            if (source == null || !SweepPlanner.isDrainableCell(source, false)) {
                return null;
            }
            return "lava";
        });
        assertTrue(result.found());
        assertEquals("lava", result.fluid());
        assertEquals(2, result.x());
        assertEquals(2, result.z());
        assertTrue(result.fromRing());
    }

    @Test
    void reachZeroAndNegativeDoNotCrash() {
        SweepCursor cursor = new SweepCursor();
        SweepPlanner.Search<String> zero = SweepPlanner.search(0, 0, 0, cursor, 0, 24, (x, y, z) -> null);
        assertFalse(zero.found());
        assertNull(zero.fluid());
        assertTrue(zero.passComplete());

        SweepPlanner.Search<String> neg = SweepPlanner.search(0, 0, 0, cursor, -4, 24, (x, y, z) -> null);
        assertFalse(neg.found());
        assertTrue(neg.passComplete());
    }

    @Test
    void scanBudgetPaginatesAndWrapsCleanly() {
        SweepCursor cursor = new SweepCursor();
        int reach = 4;
        int totalEntries = ReachTable.forReach(reach).size();
        assertTrue(totalEntries > 10);

        SweepPlanner.Search<String> partial = SweepPlanner.search(0, 0, 0, cursor, reach, 5, (x, y, z) -> null);
        assertFalse(partial.found());
        assertFalse(partial.passComplete());
        assertEquals(5, cursor.nextOffset());

        int steps = 1;
        while (!partial.passComplete() && steps < 100) {
            partial = SweepPlanner.search(0, 0, 0, cursor, reach, 5, (x, y, z) -> null);
            steps++;
        }
        assertTrue(partial.passComplete());
        assertEquals(0, cursor.nextOffset());
    }

    @Test
    void nullCursorOnlyChecksSeeds() {
        Map<String, String> world = new HashMap<>();
        world.put(key(2, 0, 0), "lava");
        SweepPlanner.Search<String> res = SweepPlanner.search(0, 0, 0, null, 8, 24, (x, y, z) -> world.get(key(x, y, z)));
        assertFalse(res.found());
        assertTrue(res.passComplete());

        world.put(key(0, 1, 0), "lava");
        SweepPlanner.Search<String> seedHit = SweepPlanner.search(0, 0, 0, null, 8, 24, (x, y, z) -> world.get(key(x, y, z)));
        assertTrue(seedHit.found());
        assertEquals("lava", seedHit.fluid());
        assertFalse(seedHit.fromRing());
    }
}
