package me.thanhtnt2.fluidcompat.compat.enderio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import org.junit.jupiter.api.Test;

class ThinLayerRuleTest {

    @Test
    void everyFlowingLevelIsUsableAndEmptyIsNot() {
        for (int levels = 1; levels <= 7; levels++) {
            assertTrue(ThinFluidPolicy.isDrainableLevel(levels));
        }
        assertFalse(ThinFluidPolicy.isDrainableLevel(0));
    }

    @Test
    void niardIsChargedExactlyGainOverLayer() {
        for (int held = 0; held <= 7; held++) {
            assertEquals((8 - held) * 125, EnderIoNiardRefund.chargeMillibuckets(held), "held " + held);
        }
    }

    @Test
    void niardChargeStaysInsideOneBucketAndNeverBelowOneLevel() {
        assertEquals(1000, EnderIoNiardRefund.chargeMillibuckets(-3));
        assertEquals(125, EnderIoNiardRefund.chargeMillibuckets(8));
        assertEquals(125, EnderIoNiardRefund.chargeMillibuckets(100));
    }
}
