package me.thanhtnt2.fluidcompat.compat.immersiveengineering.guard;

public final class PumpGuardStatus {

    private static volatile String disabledReason;

    private PumpGuardStatus() {
    }

    public static void disable(String reason) {
        disabledReason = reason;
    }

    public static String disabledReason() {
        return disabledReason;
    }
}
