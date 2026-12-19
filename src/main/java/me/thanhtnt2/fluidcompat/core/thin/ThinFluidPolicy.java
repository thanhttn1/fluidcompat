package me.thanhtnt2.fluidcompat.core.thin;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

public final class ThinFluidPolicy {

    private ThinFluidPolicy() {
    }

    public static @Nullable Fluid normalize(@Nullable Fluid fluid) {
        if (fluid == null) {
            return null;
        }
        return fluid instanceof FlowingFluid flowing ? flowing.getSource() : fluid;
    }

    public static boolean matchesFluid(FluidState state, @Nullable Fluid expected) {
        if (state.isEmpty() || expected == null) {
            return false;
        }
        Fluid actual = normalize(state.getType());
        Fluid target = normalize(expected);
        return actual != null && target != null && actual.isSame(target);
    }

    public static boolean isDrainableThinLevel(int levels) {
        return levels >= 1 && levels < FluidCompatApi.LEVELS_PER_BUCKET;
    }

    public static boolean isDrainableLevel(int levels) {
        return levels >= 1;
    }

    public static boolean isLiquidBlockCell(BlockState state) {
        return state.getBlock() instanceof LiquidBlock;
    }

    public static boolean isThinState(FluidState fluidState, Fluid expectedFluid) {
        return !fluidState.isEmpty()
                && !fluidState.isSource()
                && isDrainableLevel(fluidState.getAmount())
                && matchesFluid(fluidState, expectedFluid);
    }

    public static boolean isThinFluidCell(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (!isLiquidBlockCell(state)) {
            return false;
        }
        FluidState fluidState = state.getFluidState();
        return !fluidState.isEmpty() && !fluidState.isSource() && isDrainableLevel(fluidState.getAmount());
    }

    public static boolean isThinFluidCell(Level level, BlockPos pos, Fluid expectedFluid) {
        if (!level.hasChunkAt(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (!isLiquidBlockCell(state)) {
            return false;
        }
        return isThinState(state.getFluidState(), expectedFluid);
    }

    public static boolean isThinManagedCell(Level level, BlockPos pos) {
        if (!FluidCompatApi.isReady() || !level.hasChunkAt(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (!isLiquidBlockCell(state)) {
            return false;
        }
        FluidState fluidState = state.getFluidState();
        if (fluidState.isEmpty() || fluidState.isSource() || !isDrainableLevel(fluidState.getAmount())) {
            return false;
        }
        Fluid normalized = normalize(fluidState.getType());
        return normalized != null && FluidCompatApi.service().isFinite(normalized);
    }

    public static boolean isPumpableFluidCell(Level level, BlockPos pos, Fluid expectedFluid, boolean allowThin) {
        if (!level.hasChunkAt(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (!isLiquidBlockCell(state)) {
            return false;
        }
        FluidState fluidState = state.getFluidState();
        if (!matchesFluid(fluidState, expectedFluid) || !isDrainableLevel(fluidState.getAmount())) {
            return false;
        }
        return fluidState.isSource() || allowThin;
    }

    public static boolean isPumpableManagedCell(Level level, BlockPos pos, boolean allowThin) {
        return finiteLiquidAt(level, pos, allowThin) != null;
    }

    public static int liquidLevelsAt(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) {
            return 0;
        }
        BlockState state = level.getBlockState(pos);
        if (!isLiquidBlockCell(state)) {
            return 0;
        }
        FluidState fluidState = state.getFluidState();
        return fluidState.isEmpty() ? 0 : fluidState.getAmount();
    }

    public static int liquidLevelsAt(Level level, BlockPos pos, Fluid expectedFluid) {
        if (!level.hasChunkAt(pos)) {
            return 0;
        }
        BlockState state = level.getBlockState(pos);
        if (!isLiquidBlockCell(state)) {
            return 0;
        }
        FluidState fluidState = state.getFluidState();
        return matchesFluid(fluidState, expectedFluid) ? fluidState.getAmount() : 0;
    }

    public static @Nullable Fluid finiteLiquidAt(Level level, BlockPos pos, boolean allowThin) {
        if (!FluidCompatApi.isReady() || !level.hasChunkAt(pos)) {
            return null;
        }
        BlockState state = level.getBlockState(pos);
        if (!isLiquidBlockCell(state)) {
            return null;
        }
        FluidState fluidState = state.getFluidState();
        if (fluidState.isEmpty() || !isDrainableLevel(fluidState.getAmount())) {
            return null;
        }
        if (!fluidState.isSource() && !allowThin) {
            return null;
        }
        Fluid normalized = normalize(fluidState.getType());
        return normalized != null && FluidCompatApi.service().isFinite(normalized) ? normalized : null;
    }
}
