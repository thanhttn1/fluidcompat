package me.thanhtnt2.fluidcompat.compat.flowingfluids.patches;

import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.material.Fluid;
import traben.flowing_fluids.FFFlowListenerLevel;
import traben.flowing_fluids.IFFFlowListener;

final class FlowListenerDispatch {

    private FlowListenerDispatch() {
    }

    static void notifyListeners(LevelAccessor level, BlockPos fluidPos, Direction direction, Fluid fluid, boolean downAlso) {
        if (!(level instanceof FFFlowListenerLevel listenerLevel)) {
            return;
        }
        Map<BlockPos, Set<BlockPos>> listenersByFluidPos = listenerLevel.ff$getFlowListenerPositions();
        Set<BlockPos> listenerPositions = listenersByFluidPos.get(fluidPos);
        if (listenerPositions == null || listenerPositions.isEmpty()) {
            return;
        }
        for (BlockPos listenerPos : listenerPositions) {
            if (!level.hasChunkAt(listenerPos)) {
                continue;
            }
            if (level.getBlockEntity(listenerPos) instanceof IFFFlowListener listener) {
                listener.ff$acceptRecentFlow(fluidPos, direction, fluid, downAlso);
            }
        }
    }
}
