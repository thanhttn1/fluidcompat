package me.thanhtnt2.fluidcompat.core.balance;

import java.lang.reflect.Field;
import java.util.OptionalDouble;

import me.thanhtnt2.fluidcompat.core.OptionalBackends;

final class FlowingFluidsBalanceProbe {

    private static final double MILLIS_PER_TICK_AT_FULL_SPEED = 50.0D;

    private static volatile boolean resolved;
    private static volatile boolean unavailable;
    private static volatile Field modeField;
    private static volatile Field multiplierField;

    private FlowingFluidsBalanceProbe() {
    }

    static OptionalDouble targetMillis() {
        if (unavailable || !OptionalBackends.isFlowingFluidsLoaded()) {
            return OptionalDouble.empty();
        }
        try {
            Object config = OptionalBackends.FlowingFluids.api().getConfig();
            if (config == null) {
                return OptionalDouble.empty();
            }
            ensureFields(config.getClass());
            if (unavailable) {
                return OptionalDouble.empty();
            }
            Object mode = modeField.get(config);
            if (mode == null || "OFF".equals(mode.toString())) {
                return OptionalDouble.empty();
            }
            double multiplier = ((Number) multiplierField.get(config)).doubleValue();
            double target = MILLIS_PER_TICK_AT_FULL_SPEED * multiplier;
            return Double.isFinite(target) && target > 0.0D ? OptionalDouble.of(target) : OptionalDouble.empty();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            unavailable = true;
            return OptionalDouble.empty();
        }
    }

    private static void ensureFields(Class<?> configClass) {
        if (resolved) {
            return;
        }
        synchronized (FlowingFluidsBalanceProbe.class) {
            if (resolved) {
                return;
            }
            try {
                Field mode = configClass.getField("autoPerformanceMode");
                Field mult = configClass.getField("autoPerformanceMSPTargetMultiplier");
                modeField = mode;
                multiplierField = mult;
            } catch (NoSuchFieldException | RuntimeException failure) {
                unavailable = true;
            } finally {
                resolved = true;
            }
        }
    }
}
