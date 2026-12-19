package me.thanhtnt2.fluidcompat.core.balance;

import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import net.minecraft.server.MinecraftServer;

public final class AutoBalance {

    private static final long REFRESH_INTERVAL_TICKS = 20L;
    private static final double NANOS_PER_MILLI = 1_000_000.0D;

    private static volatile int cachedSlowdown = 1;
    private static volatile long refreshedAtTick = Long.MIN_VALUE;

    private AutoBalance() {
    }

    public static void reset() {
        cachedSlowdown = 1;
        refreshedAtTick = Long.MIN_VALUE;
    }

    public static int slowdown(MinecraftServer server) {
        if (!FluidCompatModulesConfig.AUTO_BALANCED_ENABLED.get()) {
            return 1;
        }
        long tick = server.getTickCount();
        boolean fresh = tick >= refreshedAtTick && tick - refreshedAtTick < REFRESH_INTERVAL_TICKS;
        if (fresh) {
            return cachedSlowdown;
        }
        int factor = computeSlowdown(averageTickMillis(server), targetMillis(), FluidCompatModulesConfig.AUTO_BALANCED_MAX_SLOWDOWN.get());
        cachedSlowdown = factor;
        refreshedAtTick = tick;
        return factor;
    }

    public static int scaleTicks(MinecraftServer server, int baseTicks) {
        return scaleTicks(baseTicks, slowdown(server));
    }

    public static double averageTickMillis(MinecraftServer server) {
        return server.getAverageTickTimeNanos() / NANOS_PER_MILLI;
    }

    static int computeSlowdown(double averageMillis, double targetMillis, int maxSlowdown) {
        int clampedMax = Math.max(1, maxSlowdown);
        if (!Double.isFinite(averageMillis) || !Double.isFinite(targetMillis) || targetMillis <= 0.0D || averageMillis <= targetMillis) {
            return 1;
        }
        double ratio = Math.ceil(averageMillis / targetMillis);
        if (ratio >= clampedMax) {
            return clampedMax;
        }
        return Math.max(1, (int) ratio);
    }

    static int scaleTicks(int baseTicks, int slowdownFactor) {
        if (baseTicks <= 0) {
            return 0;
        }
        long scaled = (long) baseTicks * Math.max(1, slowdownFactor);
        return (int) Math.min(scaled, Integer.MAX_VALUE);
    }

    private static double targetMillis() {
        double configured = FluidCompatModulesConfig.AUTO_BALANCED_TARGET_MSPT.get();
        if (!FluidCompatModulesConfig.AUTO_BALANCED_FOLLOW_FLOWING_FLUIDS.get()) {
            return configured;
        }
        return FlowingFluidsBalanceProbe.targetMillis().orElse(configured);
    }
}
