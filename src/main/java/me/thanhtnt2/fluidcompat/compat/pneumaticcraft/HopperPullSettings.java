package me.thanhtnt2.fluidcompat.compat.pneumaticcraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record HopperPullSettings(boolean enabled, long nextAttemptGameTime) {

    public static final HopperPullSettings DEFAULT = new HopperPullSettings(true, 0L);

    // nextAttemptGameTime kept in codec for backwards save compatibility with 1.x worlds
    public static final Codec<HopperPullSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("enabled", true).forGetter(HopperPullSettings::enabled),
            Codec.LONG.optionalFieldOf("next_attempt_game_time", 0L).forGetter(HopperPullSettings::nextAttemptGameTime)
    ).apply(instance, HopperPullSettings::new));

    public HopperPullSettings withEnabled(boolean newEnabled) {
        return new HopperPullSettings(newEnabled, nextAttemptGameTime);
    }
}
