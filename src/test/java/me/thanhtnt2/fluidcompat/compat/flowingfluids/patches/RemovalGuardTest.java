package me.thanhtnt2.fluidcompat.compat.flowingfluids.patches;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RemovalGuardTest {

    @Test
    void refusesErasingSolidBlockHoldingNoFluidAnywhere() {
        assertEquals(RemovalGuard.Decision.REFUSE_ERASE, RemovalGuard.decide(false, true, true));
    }

    @Test
    void clearsFluidloggedHiddenFluidInsteadOfErasingPipeOrReturningFalse() {
        assertEquals(RemovalGuard.Decision.CLEAR_HIDDEN_FLUID, RemovalGuard.decide(false, true, false));
    }

    @Test
    void allowsOriginalForAirBlocks() {
        assertEquals(RemovalGuard.Decision.ALLOW_ORIGINAL, RemovalGuard.decide(true, true, true));
        assertEquals(RemovalGuard.Decision.ALLOW_ORIGINAL, RemovalGuard.decide(true, true, false));
    }

    @Test
    void allowsOriginalWhenBlockStateItselfHoldsFluid() {
        assertEquals(RemovalGuard.Decision.ALLOW_ORIGINAL, RemovalGuard.decide(false, false, false));
        assertEquals(RemovalGuard.Decision.ALLOW_ORIGINAL, RemovalGuard.decide(false, false, true));
    }
}
