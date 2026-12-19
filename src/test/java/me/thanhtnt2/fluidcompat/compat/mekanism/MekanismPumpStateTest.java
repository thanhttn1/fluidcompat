package me.thanhtnt2.fluidcompat.compat.mekanism;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

class MekanismPumpStateTest {

    @Test
    void eightThinLevelsConserveHeavyWaterExactly() {
        MekanismPumpState state = new MekanismPumpState();
        long totalHeavy = 0L;
        for (int i = 0; i < 8; i++) {
            totalHeavy += state.produceHeavyWater(125L, 10);
        }
        assertEquals(10L, totalHeavy);
        assertEquals(0L, state.heavyWaterRemainder());
    }

    @Test
    void randomHeavyWaterCyclesNeverLoseOrOverflow() {
        Random rng = new Random(42);
        MekanismPumpState state = new MekanismPumpState();
        int heavyPerBucket = 10;
        long totalWater = 0L;
        long totalHeavy = 0L;
        for (int i = 0; i < 10_000; i++) {
            long tankRoom = 1 + rng.nextInt(50);
            long maxWater = MekanismPumpState.waterRoomForHeavyWater(tankRoom, heavyPerBucket, state.heavyWaterRemainder());
            long water = maxWater == 0L ? 0L : Math.min(maxWater, 125L * (1 + rng.nextInt(8)));
            long produced = state.produceHeavyWater(water, heavyPerBucket);
            assertTrue(produced <= tankRoom, "heavy water overflowed tank room");
            totalWater += water;
            totalHeavy += produced;
            assertEquals(totalWater * heavyPerBucket, totalHeavy * MekanismPumpState.BUCKET_MB + state.heavyWaterRemainder());
        }
    }
}
