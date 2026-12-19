package me.thanhtnt2.fluidcompat.core.sweep;

public final class SweepGovernor {

    public record Settings(
            boolean enabled,
            int maxSweepsPerTick,
            long maxNanosPerTick,
            double emergencyMspt,
            int tripCooldownTicks,
            int maxTripsPerSession) {
    }

    public enum Decision { ALLOW, THROTTLED, DISABLED }

    public enum WindowEvent { NONE, TRIPPED_COST, TRIPPED_EMERGENCY }

    static final int WINDOW_TICKS = 20;

    private long windowStartTick = Long.MIN_VALUE;
    private long windowNanos;
    private int windowSweeps;

    private long currentTick = Long.MIN_VALUE;
    private int sweepsThisTick;

    private long disabledUntilTick = Long.MIN_VALUE;
    private int tripCount;
    private int emergencyPauseCount;
    private boolean permanentlyOff;

    private WindowEvent pendingEvent = WindowEvent.NONE;
    private double pendingAverageMicros;

    private long totalSweeps;
    private long totalDrainedLevels;
    private long totalThrottled;
    private long totalNanos;

    public boolean windowDue(long tick) {
        return windowStartTick == Long.MIN_VALUE || tick < windowStartTick || tick - windowStartTick >= WINDOW_TICKS;
    }

    public Decision acquire(long tick, double serverMspt, int slowdown, Settings settings) {
        if (windowDue(tick)) {
            closeWindow(tick, serverMspt, settings);
        }
        if (!settings.enabled() || permanentlyOff || tick < disabledUntilTick) {
            return Decision.DISABLED;
        }
        if (tick != currentTick) {
            currentTick = tick;
            sweepsThisTick = 0;
        }
        int cap = Math.max(1, settings.maxSweepsPerTick() / Math.max(1, slowdown));
        if (sweepsThisTick >= cap) {
            totalThrottled++;
            return Decision.THROTTLED;
        }
        sweepsThisTick++;
        return Decision.ALLOW;
    }

    public void record(long nanos, int drainedLevels) {
        windowNanos += Math.max(0L, nanos);
        windowSweeps++;
        totalSweeps++;
        totalNanos += Math.max(0L, nanos);
        totalDrainedLevels += Math.max(0, drainedLevels);
    }

    public WindowEvent consumeEvent() {
        WindowEvent event = pendingEvent;
        pendingEvent = WindowEvent.NONE;
        return event;
    }

    public double lastTripAverageMicros() {
        return pendingAverageMicros;
    }

    public boolean isPermanentlyOff() {
        return permanentlyOff;
    }

    public int tripCount() {
        return tripCount;
    }

    public int emergencyPauseCount() {
        return emergencyPauseCount;
    }

    public long totalSweeps() {
        return totalSweeps;
    }

    public long totalDrainedLevels() {
        return totalDrainedLevels;
    }

    public long totalThrottled() {
        return totalThrottled;
    }

    public long totalNanos() {
        return totalNanos;
    }

    public void reset() {
        windowStartTick = Long.MIN_VALUE;
        windowNanos = 0L;
        windowSweeps = 0;
        currentTick = Long.MIN_VALUE;
        sweepsThisTick = 0;
        disabledUntilTick = Long.MIN_VALUE;
        tripCount = 0;
        emergencyPauseCount = 0;
        permanentlyOff = false;
        pendingEvent = WindowEvent.NONE;
        pendingAverageMicros = 0.0D;
        totalSweeps = 0L;
        totalDrainedLevels = 0L;
        totalThrottled = 0L;
        totalNanos = 0L;
    }

    private void closeWindow(long tick, double serverMspt, Settings settings) {
        boolean sweptInWindow = windowSweeps > 0;
        long elapsedTicks = (windowStartTick == Long.MIN_VALUE || tick <= windowStartTick)
                ? WINDOW_TICKS
                : Math.max(WINDOW_TICKS, tick - windowStartTick);
        double averageNanosPerTick = (double) windowNanos / elapsedTicks;
        windowStartTick = tick;
        windowNanos = 0L;
        windowSweeps = 0;
        if (!sweptInWindow) {
            return;
        }
        if (averageNanosPerTick > settings.maxNanosPerTick()) {
            tripCost(tick, settings, averageNanosPerTick / 1000.0D);
        } else if (serverMspt > settings.emergencyMspt()) {
            pauseForServerLag(tick, settings, averageNanosPerTick / 1000.0D);
        }
    }

    private void tripCost(long tick, Settings settings, double averageMicros) {
        tripCount++;
        disabledUntilTick = tick + settings.tripCooldownTicks();
        permanentlyOff = tripCount >= settings.maxTripsPerSession();
        pendingEvent = WindowEvent.TRIPPED_COST;
        pendingAverageMicros = averageMicros;
    }

    // unrelated GC/worldgen MSPT spikes only pause temporarily and auto-recover after cooldown
    private void pauseForServerLag(long tick, Settings settings, double averageMicros) {
        emergencyPauseCount++;
        disabledUntilTick = tick + settings.tripCooldownTicks();
        pendingEvent = WindowEvent.TRIPPED_EMERGENCY;
        pendingAverageMicros = averageMicros;
    }
}
