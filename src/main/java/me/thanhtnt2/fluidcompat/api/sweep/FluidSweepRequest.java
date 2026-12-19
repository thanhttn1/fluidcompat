package me.thanhtnt2.fluidcompat.api.sweep;

import java.util.Objects;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

public record FluidSweepRequest(
        ServerLevel level,
        BlockPos machinePos,
        ResourceLocation machineId,
        @Nullable Fluid fluid,
        int maxLevels,
        BlockPos origin,
        @Nullable SweepCursor cursor,
        boolean excludeNonLiquidBlocks) {

    public FluidSweepRequest {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(machinePos, "machinePos");
        Objects.requireNonNull(machineId, "machineId");
        Objects.requireNonNull(origin, "origin");
        if (maxLevels < 0) {
            throw new IllegalArgumentException("maxLevels must not be negative");
        }
        machinePos = machinePos.immutable();
        origin = origin.immutable();
    }

    public FluidSweepRequest(
            ServerLevel level,
            BlockPos machinePos,
            ResourceLocation machineId,
            @Nullable Fluid fluid,
            int maxLevels,
            BlockPos origin,
            @Nullable SweepCursor cursor) {
        this(level, machinePos, machineId, fluid, maxLevels, origin, cursor, true);
    }

    public static FluidSweepRequest of(
            ServerLevel level,
            BlockPos machinePos,
            ResourceLocation machineId,
            @Nullable Fluid fluid,
            int maxLevels,
            BlockPos origin,
            @Nullable SweepCursor cursor) {
        return new FluidSweepRequest(level, machinePos, machineId, fluid, maxLevels, origin, cursor, true);
    }

    public static FluidSweepRequest discover(
            ServerLevel level,
            BlockPos machinePos,
            ResourceLocation machineId,
            int maxLevels,
            BlockPos origin,
            @Nullable SweepCursor cursor) {
        return new FluidSweepRequest(level, machinePos, machineId, null, maxLevels, origin, cursor, true);
    }
}
