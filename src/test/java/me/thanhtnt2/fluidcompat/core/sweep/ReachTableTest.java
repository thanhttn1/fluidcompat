package me.thanhtnt2.fluidcompat.core.sweep;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class ReachTableTest {

    @Test
    void nonPositiveAndUnitReachReturnEmptyTable() {
        assertEquals(0, ReachTable.forReach(-10).size());
        assertEquals(0, ReachTable.forReach(0).size());
        assertEquals(0, ReachTable.forReach(1).size());
    }

    @Test
    void offsetsAreSortedNearestFirstUniqueAndWithinRadius() {
        for (int reach : new int[] {2, 4, 8, 16, 32}) {
            ReachTable table = ReachTable.forReach(reach);
            assertTrue(table.size() > 0);
            int prevDist = 0;
            Set<Long> seen = new HashSet<>();
            for (int i = 0; i < table.size(); i++) {
                int dx = table.dx(i);
                int dz = table.dz(i);
                int distSq = dx * dx + dz * dz;
                assertTrue(Math.abs(dx) + Math.abs(dz) > 1, "center and 4 cardinals must be excluded");
                assertTrue(distSq <= reach * reach);
                assertTrue(distSq >= prevDist, "table must be ordered nearest-first");
                prevDist = distSq;
                long key = (((long) dx) << 32) | (dz & 0xFFFFFFFFL);
                assertTrue(seen.add(key), "duplicate offset in ReachTable");
            }
        }
    }

    @Test
    void excessiveReachClampsSafely() {
        ReachTable table = ReachTable.forReach(200);
        assertEquals(63, table.reach());
        assertTrue(table.size() > 0);
    }
}
