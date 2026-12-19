package me.thanhtnt2.fluidcompat.compat.mekanismelements;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import me.thanhtnt2.fluidcompat.api.accounting.FluidCreditLedger;
import me.thanhtnt2.fluidcompat.config.ShortfallBehavior;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import org.junit.jupiter.api.Test;

class ThinWaterRuleTest {

    @Test
    void everyFlowingLevelCountsForThePump() {
        for (int levels = 1; levels <= 7; levels++) {
            assertTrue(ThinFluidPolicy.isDrainableThinLevel(levels), "level " + levels);
        }
        assertFalse(ThinFluidPolicy.isDrainableThinLevel(0));
        assertFalse(ThinFluidPolicy.isDrainableThinLevel(8));
    }

    @Test
    void fiveSeawaterCyclesConserveExactWaterWithZeroVoiding() {
        FluidCreditLedger ledger = new FluidCreditLedger();
        int[] drainedTotal = {0};
        long producedTotal = 0L;
        for (int op = 0; op < 5; op++) {
            producedTotal += ledger.settle(200L, 200L, 100, ShortfallBehavior.SCALE_DOWN, null, levels -> {
                drainedTotal[0] += levels;
                return levels;
            });
        }
        assertEquals(1000L, producedTotal);
        assertEquals(8, drainedTotal[0]);
        assertEquals(0L, ledger.creditScaled());
    }

    @Test
    void shortfallStopNeverDrainsWhenProbeShowsTooFewLevels() {
        FluidCreditLedger ledger = new FluidCreditLedger();
        int[] drained = {0};
        long granted = ledger.settle(200L, 200L, 100, ShortfallBehavior.STOP, ask -> 1, levels -> {
            drained[0] += levels;
            return levels;
        });
        assertEquals(0L, granted);
        assertEquals(0, drained[0]);
        assertEquals(0L, ledger.creditScaled());
    }
}
