package me.thanhtnt2.fluidcompat.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PumpStatisticsTest {

    @Test
    void throttlesSetChangedToOncePer20TickWindowAndSkipsZeroDrains() {
        PumpStatistics stats = PumpStatistics.EMPTY;
        assertFalse(stats.shouldMarkChanged(0, 100L));
        assertTrue(stats.shouldMarkChanged(1, 100L));

        stats = stats.withIntake(1, true, 100L);
        assertEquals(1L, stats.totalDrainedLevels());
        assertEquals(1L, stats.completedIntakes());
        assertEquals(0L, stats.starvedIntakes());

        for (long t = 101L; t < 120L; t++) {
            assertFalse(stats.shouldMarkChanged(2, t));
            stats = stats.withIntake(2, true, t);
        }

        assertTrue(stats.shouldMarkChanged(1, 120L));
        stats = stats.withIntake(1, true, 120L);
        assertFalse(stats.shouldMarkChanged(1, 121L));
        assertFalse(stats.shouldMarkChanged(0, 140L));
    }

    @Test
    void starvedTickDoesNotDefeatSetChangedOrTriggerCooldown() {
        PumpStatistics stats = PumpStatistics.EMPTY.withIntake(1, true, 5L);
        assertEquals(5L, stats.lastIntakeGameTime());

        assertFalse(stats.shouldMarkChanged(0, 20L));
        stats = stats.withIntake(0, false, 20L);
        assertEquals(5L, stats.lastIntakeGameTime());
        assertEquals(1L, stats.starvedIntakes());
        assertFalse(stats.isCoolingDown(21L, 10));

        assertTrue(stats.shouldMarkChanged(2, 21L));
        stats = stats.withIntake(2, true, 21L);
        assertEquals(21L, stats.lastIntakeGameTime());
        assertTrue(stats.isCoolingDown(25L, 10));
        assertFalse(stats.isCoolingDown(31L, 10));
    }

    @Test
    void tracksStarvedIntakesAndCooldown() {
        PumpStatistics stats = PumpStatistics.EMPTY.withIntake(2, false, 50L);
        assertEquals(1L, stats.starvedIntakes());
        assertTrue(stats.isCoolingDown(60L, 20));
        assertFalse(stats.isCoolingDown(70L, 20));
        assertFalse(stats.isCoolingDown(55L, 0));
    }
}
