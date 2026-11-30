package me.thanhtnt2.fluidcompat.compat.adastra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

/** The accounting of a pump that makes fluid every tick. */
class PaidWaterLedgerTest {

    @Test
    void aPumpThatWants50PerTickGetsExactlyWhatTheWorldPaid() {
        PaidWaterLedger ledger = new PaidWaterLedger();
        long given = 0;
        long levelsPaid = 0;
        for (int tick = 0; tick < 4000; tick++) {
            final long[] paidNow = {0};
            given += ledger.settle(50, 10_000, levels -> {
                paidNow[0] += levels;
                return levels;
            });
            levelsPaid += paidNow[0];
        }
        assertEquals(4000 * 50, given);
        assertEquals(levelsPaid * 125, given + ledger.creditMillibuckets());
        assertTrue(ledger.creditMillibuckets() < 125);
    }

    @Test
    void randomShortfallsAndFullTanksNeverGiveTheWorldsFluidTwice() {
        Random random = new Random(11);
        for (int run = 0; run < 200; run++) {
            PaidWaterLedger ledger = new PaidWaterLedger();
            long given = 0;
            long paidMillibuckets = 0;
            for (int tick = 0; tick < 500; tick++) {
                long requested = 1 + random.nextInt(400);
                long room = random.nextInt(5) == 0 ? random.nextInt(60) : 10_000;
                final long[] paidNow = {0};
                long handed = ledger.settle(requested, room, levels -> {
                    int paid = random.nextInt(4) == 0 ? random.nextInt(levels + 1) : levels;
                    paidNow[0] += paid;
                    return paid;
                });
                paidMillibuckets += paidNow[0] * 125;
                given += handed;
                assertTrue(handed <= requested && handed <= room);
                assertTrue(given <= paidMillibuckets, "the pump got more than the world paid");
                assertEquals(paidMillibuckets - given, ledger.creditMillibuckets());
            }
        }
    }

    @Test
    void aWorldThatCannotPayGivesTheNextCallNothingForFree() {
        PaidWaterLedger ledger = new PaidWaterLedger();
        assertEquals(0, ledger.settle(50, 1000, levels -> 0));
        assertEquals(0, ledger.settle(50, 1000, levels -> 0));
        assertEquals(0, ledger.creditMillibuckets());
    }

    @Test
    void aFullTankAsksTheWorldForNothing() {
        PaidWaterLedger ledger = new PaidWaterLedger();
        assertEquals(0, ledger.settle(50, 0, levels -> {
            throw new AssertionError("the world must not be asked");
        }));
    }

    @Test
    void anAbsurdGenerationSettingIsCappedPerCall() {
        PaidWaterLedger ledger = new PaidWaterLedger();
        final int[] asked = {0};
        long handed = ledger.settle(1_000_000, Long.MAX_VALUE, levels -> {
            asked[0] = levels;
            return levels;
        });
        assertEquals(8, asked[0]);
        assertEquals(1000, handed);
    }
}
