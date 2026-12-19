package me.thanhtnt2.fluidcompat.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record PumpStatistics(
        long totalDrainedLevels,
        long completedIntakes,
        long starvedIntakes,
        long lastIntakeGameTime) {

    public static final long SET_CHANGED_INTERVAL_TICKS = 20L;
    public static final PumpStatistics EMPTY = new PumpStatistics(0L, 0L, 0L, -1L);

    public static final Codec<PumpStatistics> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.optionalFieldOf("total_drained_levels", 0L).forGetter(PumpStatistics::totalDrainedLevels),
            Codec.LONG.optionalFieldOf("completed_intakes", 0L).forGetter(PumpStatistics::completedIntakes),
            Codec.LONG.optionalFieldOf("starved_intakes", 0L).forGetter(PumpStatistics::starvedIntakes),
            Codec.LONG.optionalFieldOf("last_intake_game_time", -1L).forGetter(PumpStatistics::lastIntakeGameTime)
    ).apply(instance, PumpStatistics::new));

    public PumpStatistics withIntake(int drainedLevels, boolean fullyServed, long gameTime) {
        int clamped = Math.max(0, drainedLevels);
        long starved = fullyServed ? starvedIntakes : starvedIntakes + 1L;
        // advance lastIntakeGameTime only on real drain so starved ticks don't suppress setChanged or trigger cooldown
        long nextTime = clamped > 0 ? gameTime : lastIntakeGameTime;
        return new PumpStatistics(totalDrainedLevels + clamped, completedIntakes + 1L, starved, nextTime);
    }

    public boolean isCoolingDown(long gameTime, int minTicksBetweenIntakes) {
        if (minTicksBetweenIntakes <= 0 || lastIntakeGameTime < 0L) {
            return false;
        }
        return gameTime - lastIntakeGameTime < minTicksBetweenIntakes;
    }

    // mark chunk dirty only when fluid moved, at most once per 20-tick bucket
    public boolean shouldMarkChanged(int drainedLevels, long gameTime) {
        if (drainedLevels <= 0) {
            return false;
        }
        if (lastIntakeGameTime < 0L || gameTime < lastIntakeGameTime) {
            return true;
        }
        return (gameTime / SET_CHANGED_INTERVAL_TICKS) != (lastIntakeGameTime / SET_CHANGED_INTERVAL_TICKS);
    }
}
