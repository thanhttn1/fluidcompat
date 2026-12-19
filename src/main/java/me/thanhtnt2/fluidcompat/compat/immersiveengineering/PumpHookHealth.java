package me.thanhtnt2.fluidcompat.compat.immersiveengineering;

import me.thanhtnt2.fluidcompat.core.compat.CompatCircuitBreaker;

public final class PumpHookHealth {

    private static final CompatCircuitBreaker BREAKER =
            CompatCircuitBreaker.create("immersiveengineering.pump", 5);

    private PumpHookHealth() {
    }

    public static boolean isTripped() {
        return BREAKER.isTripped();
    }

    public static void recordFailure(Throwable error) {
        BREAKER.recordFailure("Immersive Engineering pump hook failed", error);
    }
}
