package me.thanhtnt2.fluidcompat.core.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CompatCircuitBreakerTest {

    @Test
    void tripsAtThresholdAndResetsAcrossWorldReload() {
        CompatCircuitBreaker breaker = CompatCircuitBreaker.create("test-breaker", 2);
        assertFalse(breaker.isTripped());

        assertFalse(breaker.recordFailure("first", new RuntimeException("boom")));
        assertFalse(breaker.isTripped());
        assertEquals(1, breaker.failureCount());

        assertTrue(breaker.recordFailure("second", new RuntimeException("boom")));
        assertTrue(breaker.isTripped());
        assertEquals(2, breaker.failureCount());

        CompatCircuitBreaker.resetAll();
        assertFalse(breaker.isTripped());
        assertEquals(0, breaker.failureCount());
    }
}
