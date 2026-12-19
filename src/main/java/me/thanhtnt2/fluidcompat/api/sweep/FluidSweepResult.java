package me.thanhtnt2.fluidcompat.api.sweep;

import java.util.Objects;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

public record FluidSweepResult(
        Status status,
        int drainedLevels,
        @Nullable Fluid matchedFluid,
        @Nullable BlockPos drainedPos) {

    public enum Status {
        DRAINED,
        NOTHING_FOUND,
        SEARCHING,
        THROTTLED,
        DISABLED,
        UNMANAGED
    }

    public FluidSweepResult {
        Objects.requireNonNull(status, "status");
        if (drainedLevels < 0) {
            throw new IllegalArgumentException("drainedLevels must not be negative");
        }
        drainedPos = drainedPos != null ? drainedPos.immutable() : null;
    }

    public FluidSweepResult(Status status, int drainedLevels) {
        this(status, drainedLevels, null, null);
    }

    public static FluidSweepResult of(Status status) {
        return new FluidSweepResult(status, 0, null, null);
    }

    public static FluidSweepResult drained(int drainedLevels, @Nullable Fluid matchedFluid, @Nullable BlockPos drainedPos) {
        return new FluidSweepResult(Status.DRAINED, drainedLevels, matchedFluid, drainedPos);
    }

    public boolean drained() {
        return status == Status.DRAINED && drainedLevels > 0;
    }

    public boolean shouldBackOff() {
        return status == Status.NOTHING_FOUND;
    }
}
