package me.thanhtnt2.fluidcompat.core.balance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AutoBalanceTest {

    @Test
    void slowdownStaysOneAtOrBelowTarget() {
        assertEquals(1, AutoBalance.computeSlowdown(10.0D, 45.0D, 8));
        assertEquals(1, AutoBalance.computeSlowdown(45.0D, 45.0D, 8));
    }

    @Test
    void slowdownCeilsRatioAndRespectsMaxCap() {
        assertEquals(2, AutoBalance.computeSlowdown(45.1D, 45.0D, 8));
        assertEquals(2, AutoBalance.computeSlowdown(90.0D, 45.0D, 8));
        assertEquals(3, AutoBalance.computeSlowdown(91.0D, 45.0D, 8));
        assertEquals(8, AutoBalance.computeSlowdown(1000.0D, 45.0D, 8));
    }

    @Test
    void invalidInputsFallBackToOne() {
        assertEquals(1, AutoBalance.computeSlowdown(Double.NaN, 45.0D, 8));
        assertEquals(1, AutoBalance.computeSlowdown(80.0D, 0.0D, 8));
        assertEquals(1, AutoBalance.computeSlowdown(80.0D, -10.0D, 8));
        assertEquals(1, AutoBalance.computeSlowdown(80.0D, 45.0D, 0));
    }

    @Test
    void scaleTicksClampsOverflow() {
        assertEquals(0, AutoBalance.scaleTicks(0, 4));
        assertEquals(160, AutoBalance.scaleTicks(40, 4));
        assertEquals(Integer.MAX_VALUE, AutoBalance.scaleTicks(Integer.MAX_VALUE / 2, 8));
    }
}
