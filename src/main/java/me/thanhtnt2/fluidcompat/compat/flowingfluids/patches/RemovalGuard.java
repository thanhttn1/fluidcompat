package me.thanhtnt2.fluidcompat.compat.flowingfluids.patches;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

final class RemovalGuard {

    enum Decision {
        ALLOW_ORIGINAL,
        CLEAR_HIDDEN_FLUID,
        REFUSE_ERASE
    }

    private RemovalGuard() {
    }

    static Decision decide(boolean stateIsAir, boolean stateFluidEmpty, boolean worldFluidEmpty) {
        if (stateIsAir || !stateFluidEmpty) {
            return Decision.ALLOW_ORIGINAL;
        }
        return worldFluidEmpty ? Decision.REFUSE_ERASE : Decision.CLEAR_HIDDEN_FLUID;
    }

    static Decision evaluate(LevelAccessor level, BlockPos pos, BlockState state) {
        return decide(state.isAir(), state.getFluidState().isEmpty(), level.getFluidState(pos).isEmpty());
    }

    static boolean wouldEraseABlockWithoutFluid(LevelAccessor level, BlockPos pos, BlockState state) {
        return evaluate(level, pos, state) == Decision.REFUSE_ERASE;
    }
}
