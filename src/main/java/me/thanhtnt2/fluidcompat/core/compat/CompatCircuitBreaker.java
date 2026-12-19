package me.thanhtnt2.fluidcompat.core.compat;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;

public final class CompatCircuitBreaker {

    private static final List<CompatCircuitBreaker> REGISTERED = new CopyOnWriteArrayList<>();

    private final String id;
    private final int maxFailures;
    private final AtomicInteger failureCount = new AtomicInteger();
    private volatile boolean tripped;

    private CompatCircuitBreaker(String id, int maxFailures) {
        this.id = Objects.requireNonNull(id, "id");
        this.maxFailures = Math.max(1, maxFailures);
    }

    public static CompatCircuitBreaker create(String id) {
        return create(id, 1);
    }

    public static CompatCircuitBreaker create(String id, int maxFailures) {
        CompatCircuitBreaker breaker = new CompatCircuitBreaker(id, maxFailures);
        REGISTERED.add(breaker);
        return breaker;
    }

    public static void resetAll() {
        for (CompatCircuitBreaker breaker : REGISTERED) {
            breaker.reset();
        }
    }

    public String id() {
        return id;
    }

    public boolean isTripped() {
        return tripped;
    }

    public int failureCount() {
        return failureCount.get();
    }

    public boolean recordFailure(String message, Throwable error) {
        int count = failureCount.incrementAndGet();
        if (count >= maxFailures && !tripped) {
            tripped = true;
            FluidCompatLog.error("[" + id + "] circuit breaker tripped after " + count + " failure(s): " + message, error);
            return true;
        }
        FluidCompatLog.errorThrottled("breaker-" + id, "[" + id + "] " + message, error);
        return false;
    }

    public void trip(String message, Throwable error) {
        failureCount.incrementAndGet();
        if (!tripped) {
            tripped = true;
            FluidCompatLog.error("[" + id + "] circuit breaker tripped: " + message, error);
        }
    }

    public void reset() {
        tripped = false;
        failureCount.set(0);
    }
}
