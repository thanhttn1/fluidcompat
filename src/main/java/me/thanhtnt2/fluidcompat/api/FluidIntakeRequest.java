package me.thanhtnt2.fluidcompat.api;

import java.util.List;
import java.util.Objects;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;

// holds ServerLevel: never cache past the current tick; requestedLevels is in 1/8-bucket levels
public record FluidIntakeRequest(
        ServerLevel level,
        BlockPos machinePos,
        ResourceLocation machineId,
        Fluid fluid,
        int requestedLevels,
        List<BlockPos> sourcePositions) {

    public FluidIntakeRequest {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(machinePos, "machinePos");
        Objects.requireNonNull(machineId, "machineId");
        Objects.requireNonNull(fluid, "fluid");
        if (requestedLevels < 0) {
            throw new IllegalArgumentException("requestedLevels must not be negative");
        }
        machinePos = machinePos.immutable();
        sourcePositions = List.copyOf(sourcePositions);
    }
}
