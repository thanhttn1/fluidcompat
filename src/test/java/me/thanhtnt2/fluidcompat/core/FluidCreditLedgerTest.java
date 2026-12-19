package me.thanhtnt2.fluidcompat.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import me.thanhtnt2.fluidcompat.api.accounting.FluidCreditLedger;
import me.thanhtnt2.fluidcompat.config.ShortfallBehavior;
import org.junit.jupiter.api.Test;

class FluidCreditLedgerTest {

    @Test
    void seawaterPump200MbConservesZeroVoidAcrossFiveCycles() {
        FluidCreditLedger ledger = new FluidCreditLedger();
        long totalGranted = 0L;
        long totalLevels = 0L;
        for (int i = 0; i < 5; i++) {
            long[] paid = {0L};
            totalGranted += ledger.settle(200L, 10_000L, 100, ShortfallBehavior.SCALE_DOWN, levels -> {
                paid[0] = levels;
                return levels;
            });
            totalLevels += paid[0];
        }
        assertEquals(1000L, totalGranted);
        assertEquals(8L, totalLevels);
        assertEquals(0L, ledger.creditScaled());
    }

    @Test
    void bronzePump50PercentDrainsOneLevelPerTwoCycles() {
        FluidCreditLedger ledger = new FluidCreditLedger();
        long[] calls = {0L};
        long g1 = ledger.settle(125L, 1000L, 50, levels -> {
            calls[0] += levels;
            return levels;
        });
        long g2 = ledger.settle(125L, 1000L, 50, levels -> {
            calls[0] += levels;
            return levels;
        });
        assertEquals(125L, g1);
        assertEquals(125L, g2);
        assertEquals(1L, calls[0]);
        assertEquals(0L, ledger.creditScaled());
    }

    @Test
    void atomicVanillaSourceOverDrainBanksAllEightLevelsWithZeroVoid() {
        FluidCreditLedger ledger = new FluidCreditLedger();
        int[] worldCalls = {0};
        int[] askedFirst = {0};
        long g1 = ledger.settle(200L, 1000L, 100, ShortfallBehavior.SCALE_DOWN, ask -> {
            worldCalls[0]++;
            askedFirst[0] = ask;
            return 8;
        });
        assertEquals(2, askedFirst[0]);
        assertEquals(200L, g1);
        assertEquals(80_000L, ledger.creditScaled());

        long total = g1;
        for (int i = 0; i < 4; i++) {
            total += ledger.settle(200L, 1000L, 100, ask -> {
                worldCalls[0]++;
                return 8;
            });
        }
        assertEquals(1000L, total);
        assertEquals(1, worldCalls[0]);
        assertEquals(0L, ledger.creditScaled());
    }

    @Test
    void stopWithProbeNeverDrainsWorldOnShortfall() {
        FluidCreditLedger ledger = new FluidCreditLedger();
        boolean[] payCalled = {false};
        long granted = ledger.settle(
                200L,
                1000L,
                100,
                ShortfallBehavior.STOP,
                ask -> 1,
                ask -> {
                    payCalled[0] = true;
                    return 1;
                });
        assertEquals(0L, granted);
        assertFalse(payCalled[0], "payLevels must not run when probe reports insufficient levels");
        assertEquals(0L, ledger.creditScaled());
    }

    @Test
    void stopWithoutProbeRetainsPartialCreditInsteadOfVoiding() {
        FluidCreditLedger ledger = new FluidCreditLedger();
        long g1 = ledger.settle(200L, 1000L, 100, ShortfallBehavior.STOP, null, ask -> 1);
        assertEquals(0L, g1);
        assertEquals(FluidCreditLedger.SCALED_PER_LEVEL, ledger.creditScaled());

        int[] asked = {0};
        long g2 = ledger.settle(200L, 1000L, 100, ShortfallBehavior.STOP, ask -> 1, ask -> {
            asked[0] = ask;
            return 1;
        });
        assertEquals(1, asked[0]);
        assertEquals(200L, g2);
        assertEquals(5_000L, ledger.creditScaled());
    }

    @Test
    void randomizedFuzz100kCyclesExactConservationIncludingAtomicOverDrain() {
        Random rng = new Random(0x300_F101DL);
        int[] percents = {1, 7, 33, 50, 75, 100, 125, 137, 200, 333, 500, 999, 1000};
        int cyclesPerConfig = 100_000 / percents.length;

        for (int drainPercent : percents) {
            FluidCreditLedger ledger = new FluidCreditLedger(512);
            long totalGrantedMb = 0L;
            long totalDrainedLevels = 0L;

            for (int c = 0; c < cyclesPerConfig; c++) {
                long requested = 1L + rng.nextInt(4000);
                long room = rng.nextInt(8) == 0 ? rng.nextInt(300) : 64_000L;
                ShortfallBehavior mode = rng.nextBoolean() ? ShortfallBehavior.SCALE_DOWN : ShortfallBehavior.STOP;
                int worldAvailable = rng.nextInt(5) == 0 ? rng.nextInt(16) : 512;
                boolean atomicVanillaBucket = rng.nextInt(6) == 0;
                boolean useProbe = rng.nextBoolean();

                long[] drainedThisCycle = {0L};
                long granted = ledger.settle(
                        requested,
                        room,
                        drainPercent,
                        mode,
                        useProbe ? ask -> Math.min(ask, worldAvailable) : null,
                        ask -> {
                            int actual;
                            if (atomicVanillaBucket && worldAvailable >= 8 && ask < 8) {
                                actual = 8;
                            } else {
                                actual = Math.min(ask, worldAvailable);
                            }
                            drainedThisCycle[0] += actual;
                            return actual;
                        });

                totalGrantedMb += granted;
                totalDrainedLevels += drainedThisCycle[0];

                assertTrue(granted >= 0L && granted <= Math.min(requested, room));
                if (mode == ShortfallBehavior.STOP) {
                    assertTrue(granted == 0L || granted == Math.min(requested, room));
                }
                assertEquals(
                        totalDrainedLevels * FluidCreditLedger.SCALED_PER_LEVEL,
                        totalGrantedMb * drainPercent + ledger.creditScaled(),
                        "conservation violated at drainPercent=" + drainPercent + " cycle=" + c);
            }
        }
    }

    @Test
    void capsLevelsAndHandlesExtremeValuesSafely() {
        FluidCreditLedger ledger = new FluidCreditLedger(512);
        int[] asked = {0};
        long granted = ledger.settle(Long.MAX_VALUE, Long.MAX_VALUE, 100, levels -> {
            asked[0] = levels;
            return levels;
        });
        assertEquals(512, asked[0]);
        assertEquals(512L * 125L, granted);
        assertEquals(0L, ledger.creditScaled());
    }

    @Test
    void validationCopyAndCreditHelpersWork() {
        FluidCreditLedger ledger = new FluidCreditLedger(16, 12_500L);
        assertTrue(ledger.hasCreditFor(125L, 100));
        assertFalse(ledger.hasCreditFor(126L, 100));
        assertEquals(125L, ledger.creditMillibuckets(100));
        assertEquals(250L, ledger.creditMillibuckets(50));

        FluidCreditLedger copy = ledger.copy();
        assertEquals(ledger.creditScaled(), copy.creditScaled());
        ledger.reset();
        assertEquals(0L, ledger.creditScaled());
        assertEquals(12_500L, copy.creditScaled());

        assertThrows(IllegalArgumentException.class, () -> ledger.settle(100, 100, 0, l -> l));
        assertThrows(IllegalArgumentException.class, () -> ledger.settle(100, 100, 1001, l -> l));
        assertThrows(IllegalArgumentException.class, () -> new FluidCreditLedger(0));
    }
}
