package me.thanhtnt2.fluidcompat.core.thin;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ThinFluidPolicyTest {

    @Test
    void drainableThinLevelsCoversOneThroughSevenOnly() {
        assertFalse(ThinFluidPolicy.isDrainableThinLevel(-1));
        assertFalse(ThinFluidPolicy.isDrainableThinLevel(0));
        for (int level = 1; level <= 7; level++) {
            assertTrue(ThinFluidPolicy.isDrainableThinLevel(level), "level " + level + " must be thin drainable");
        }
        assertFalse(ThinFluidPolicy.isDrainableThinLevel(8));
        assertFalse(ThinFluidPolicy.isDrainableThinLevel(9));
    }

    @Test
    void drainableLevelsCoversOneAndAbove() {
        assertFalse(ThinFluidPolicy.isDrainableLevel(-5));
        assertFalse(ThinFluidPolicy.isDrainableLevel(0));
        for (int level = 1; level <= 8; level++) {
            assertTrue(ThinFluidPolicy.isDrainableLevel(level));
        }
    }

    @Test
    void normalizeHandlesNullSafely() {
        assertNull(ThinFluidPolicy.normalize(null));
    }
}
