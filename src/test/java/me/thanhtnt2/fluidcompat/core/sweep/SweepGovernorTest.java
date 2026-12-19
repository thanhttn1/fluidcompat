package me.thanhtnt2.fluidcompat.core.sweep;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SweepGovernorTest {

    private static SweepGovernor.Settings defaultSettings() {
        return new SweepGovernor.Settings(true, 8, 1_500_000L, 90.0D, 600, 3);
    }

    @Test
    void sparseWindowUsesElapsedTicksDivisorInsteadOfHardcoded20() {
        SweepGovernor governor = new SweepGovernor();
        SweepGovernor.Settings settings = defaultSettings();

        assertEquals(SweepGovernor.Decision.ALLOW, governor.acquire(100L, 15.0D, 1, settings));
        governor.record(40_000_000L, 4);

        assertEquals(SweepGovernor.Decision.ALLOW, governor.acquire(300L, 15.0D, 1, settings));
        assertEquals(SweepGovernor.WindowEvent.NONE, governor.consumeEvent());
        assertEquals(0, governor.tripCount());
        assertFalse(governor.isPermanentlyOff());
    }

    @Test
    void emergencyMsptSpikesNeverLatchPermanentOffAndAutoRecover() {
        SweepGovernor governor = new SweepGovernor();
        SweepGovernor.Settings settings = defaultSettings();

        long tick = 0L;
        for (int spike = 0; spike < 10; spike++) {
            assertEquals(SweepGovernor.Decision.ALLOW, governor.acquire(tick, 20.0D, 1, settings));
            governor.record(5_000L, 1);

            tick += 20L;
            assertEquals(SweepGovernor.Decision.DISABLED, governor.acquire(tick, 120.0D, 1, settings));
            assertEquals(SweepGovernor.WindowEvent.TRIPPED_EMERGENCY, governor.consumeEvent());
            assertFalse(governor.isPermanentlyOff(), "unrelated MSPT spike must never latch permanentlyOff");
            assertEquals(0, governor.tripCount(), "emergency pause must not consume cost tripCount");

            assertEquals(SweepGovernor.Decision.DISABLED, governor.acquire(tick + 100L, 15.0D, 1, settings));

            tick += settings.tripCooldownTicks();
        }
        assertEquals(10, governor.emergencyPauseCount());
        assertEquals(SweepGovernor.Decision.ALLOW, governor.acquire(tick, 15.0D, 1, settings));
    }

    @Test
    void repeatedCostOverrunsLatchPermanentOffUntilReset() {
        SweepGovernor governor = new SweepGovernor();
        SweepGovernor.Settings settings = defaultSettings();

        long tick = 0L;
        for (int i = 1; i <= 3; i++) {
            assertEquals(SweepGovernor.Decision.ALLOW, governor.acquire(tick, 20.0D, 1, settings));
            governor.record(50_000_000L, 1);
            tick += 20L;
            assertEquals(SweepGovernor.Decision.DISABLED, governor.acquire(tick, 20.0D, 1, settings));
            assertEquals(SweepGovernor.WindowEvent.TRIPPED_COST, governor.consumeEvent());
            assertEquals(i, governor.tripCount());
            tick += settings.tripCooldownTicks();
        }
        assertTrue(governor.isPermanentlyOff());
        assertEquals(SweepGovernor.Decision.DISABLED, governor.acquire(tick + 10_000L, 10.0D, 1, settings));

        governor.reset();
        assertFalse(governor.isPermanentlyOff());
        assertEquals(SweepGovernor.Decision.ALLOW, governor.acquire(0L, 10.0D, 1, settings));
    }

    @Test
    void slowdownShrinksPerTickCapAndThrottlesExcess() {
        SweepGovernor governor = new SweepGovernor();
        SweepGovernor.Settings settings = defaultSettings();

        assertEquals(SweepGovernor.Decision.ALLOW, governor.acquire(10L, 20.0D, 4, settings));
        assertEquals(SweepGovernor.Decision.ALLOW, governor.acquire(10L, 20.0D, 4, settings));
        assertEquals(SweepGovernor.Decision.THROTTLED, governor.acquire(10L, 20.0D, 4, settings));
        assertEquals(1L, governor.totalThrottled());
    }
}
