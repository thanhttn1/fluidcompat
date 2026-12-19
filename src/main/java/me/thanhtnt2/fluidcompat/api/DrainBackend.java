package me.thanhtnt2.fluidcompat.api;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;

public interface DrainBackend {

    ResourceLocation id();

    int priority();

    boolean supports(ServerLevel level, Fluid fluid);

    int drain(ServerLevel level, BlockPos sourcePos, Fluid fluid, int maxLevels);

    default boolean supportsThinLayers() {
        return false;
    }

    default int probeAvailable(ServerLevel level, BlockPos sourcePos, Fluid fluid, int maxLevels) {
        return 0;
    }

    default int probeAvailable(ServerLevel level, List<BlockPos> sourcePositions, Fluid fluid, int maxLevels) {
        if (maxLevels <= 0 || sourcePositions.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (BlockPos pos : sourcePositions) {
            if (total >= maxLevels) {
                break;
            }
            total += Math.max(0, probeAvailable(level, pos, fluid, maxLevels - total));
        }
        return Math.min(total, maxLevels);
    }
}
