package me.thanhtnt2.fluidcompat.core.compat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import me.thanhtnt2.fluidcompat.api.sweep.FluidSweepResult.Status;
import org.junit.jupiter.api.Test;

class PumpSweepHelperTest {

    @Test
    void backsOffOnlyOnNothingFoundAndNeverOnSearchingOrThrottled() {
        PumpSweepHelper helper = new PumpSweepHelper();

        helper.recordOutcome(Status.SEARCHING, 4);
        assertFalse(helper.isBackingOff());
        assertFalse(helper.consumeBackoffSkip());

        helper.recordOutcome(Status.THROTTLED, 4);
        assertFalse(helper.isBackingOff());

        helper.recordOutcome(Status.DISABLED, 4);
        assertFalse(helper.isBackingOff());

        helper.recordOutcome(Status.UNMANAGED, 4);
        assertFalse(helper.isBackingOff());

        helper.recordOutcome(Status.NOTHING_FOUND, 4);
        assertTrue(helper.isBackingOff());
        assertTrue(helper.consumeBackoffSkip());
        assertFalse(helper.consumeBackoffSkip());

        helper.recordOutcome(Status.NOTHING_FOUND, 4);
        assertTrue(helper.consumeBackoffSkip());
        assertTrue(helper.consumeBackoffSkip());
        assertFalse(helper.consumeBackoffSkip());

        helper.recordOutcome(Status.NOTHING_FOUND, 4);
        for (int i = 0; i < 4; i++) {
            assertTrue(helper.consumeBackoffSkip());
        }
        assertFalse(helper.consumeBackoffSkip());

        helper.recordOutcome(Status.NOTHING_FOUND, 4);
        helper.recordOutcome(Status.DRAINED, 4);
        assertFalse(helper.isBackingOff());
    }

    @Test
    void zeroMaxBackoffNeverSkips() {
        PumpSweepHelper helper = new PumpSweepHelper();
        helper.recordOutcome(Status.NOTHING_FOUND, 0);
        assertFalse(helper.isBackingOff());
        assertFalse(helper.consumeBackoffSkip());
    }
}
