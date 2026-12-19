package me.thanhtnt2.fluidcompat.compat.flowingfluids.patches;

import me.thanhtnt2.fluidcompat.compat.fluidlogged.FluidloggedSyncBridge;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

public final class PatchHooks {

    private PatchHooks() {
    }

    public static boolean notifyFlowListeners(
            LevelAccessor level, BlockPos fluidPos, Direction direction, Fluid fluid, boolean downAlso) {
        try {
            FlowListenerDispatch.notifyListeners(level, fluidPos, direction, fluid, downAlso);
            return true;
        } catch (RuntimeException | LinkageError error) {
            FluidCompatLog.errorThrottled("ff-patch-flow-listeners",
                    "Flowing Fluids flow listener patch failed; running original", error);
            return false;
        }
    }

    public static boolean canSkipInteractionCheckForNeighbour(
            BlockState state, Level level, Block neighbourBefore, BlockPos neighbourPos) {
        try {
            Block thisLiquid = state.getBlock();
            return thisLiquid == neighbourBefore
                    && InteractionShortcut.neighbourOnlyChangedItsLevel(thisLiquid, neighbourBefore, level.getBlockState(neighbourPos).getBlock());
        } catch (RuntimeException | LinkageError error) {
            return false;
        }
    }

    public static boolean canSkipInteractionCheckForPlacement(BlockState newState, BlockState oldState) {
        return InteractionShortcut.placementOnlyChangedTheLevel(oldState.getBlock(), newState.getBlock());
    }

    // null = let FF run; TRUE = cleared hidden Fluidlogged side-channel fluid; FALSE = refused erasing dry block
    public static Boolean handleRemoveAllFluid(LevelAccessor level, BlockPos pos, Fluid fluid) {
        try {
            BlockState state = level.getBlockState(pos);
            RemovalGuard.Decision decision = RemovalGuard.evaluate(level, pos, state);
            if (decision == RemovalGuard.Decision.ALLOW_ORIGINAL) {
                return null;
            }
            if (decision == RemovalGuard.Decision.CLEAR_HIDDEN_FLUID) {
                return FluidloggedSyncBridge.clearHiddenFluid(level, pos);
            }
            FluidCompatLog.errorThrottled("ff-patch-erase-nonfluid",
                    "Flowing Fluids asked to remove all " + fluid + " at " + pos.toShortString() + " but the block there ("
                            + state.getBlock() + ") holds no fluid; keeping block",
                    new IllegalStateException("removeAllFluidAtPos on a block without fluid"));
            return Boolean.FALSE;
        } catch (RuntimeException | LinkageError error) {
            return null;
        }
    }

    public static boolean isNegativeRemoval(BlockPos pos, int maxAmount) {
        if (maxAmount >= 0) {
            return false;
        }
        FluidCompatLog.errorThrottled("ff-patch-negative-removal",
                "Refused negative Flowing Fluids removal (" + maxAmount + ") at "
                        + (pos == null ? "unknown" : pos.toShortString()),
                new IllegalArgumentException("negative maxAmount " + maxAmount));
        return true;
    }
}
