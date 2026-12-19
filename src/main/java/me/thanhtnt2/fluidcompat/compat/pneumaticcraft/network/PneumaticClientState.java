package me.thanhtnt2.fluidcompat.compat.pneumaticcraft.network;

import java.util.Objects;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class PneumaticClientState {

    private record Snapshot(@Nullable ResourceKey<Level> dimension, long posLong, boolean enabled) {
    }

    private static volatile @Nullable Snapshot current;

    private PneumaticClientState() {
    }

    public static void update(@Nullable ResourceKey<Level> dimension, BlockPos pos, boolean enabled) {
        current = new Snapshot(dimension, pos.asLong(), enabled);
    }

    public static void clear() {
        current = null;
    }

    public static boolean isEnabled(@Nullable ResourceKey<Level> dimension, BlockPos pos) {
        Snapshot snap = current;
        if (snap == null || snap.posLong() != pos.asLong() || !Objects.equals(snap.dimension(), dimension)) {
            return true;
        }
        return snap.enabled();
    }
}
