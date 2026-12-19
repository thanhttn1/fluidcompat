package me.thanhtnt2.fluidcompat.core.backend;

import java.util.List;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import me.thanhtnt2.fluidcompat.api.DrainBackend;
import me.thanhtnt2.fluidcompat.api.DrainBackendIds;
import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

public final class VanillaDrainBackend implements DrainBackend {

    private static final int PRIORITY = 0;

    @Override
    public ResourceLocation id() {
        return DrainBackendIds.VANILLA;
    }

    @Override
    public int priority() {
        return PRIORITY;
    }

    @Override
    public boolean supportsThinLayers() {
        return false;
    }

    @Override
    public boolean supports(ServerLevel level, Fluid fluid) {
        return true;
    }

    @Override
    public int drain(ServerLevel level, BlockPos sourcePos, Fluid fluid, int maxLevels) {
        if (maxLevels <= 0 || !level.hasChunkAt(sourcePos)) {
            return 0;
        }
        Fluid target = ThinFluidPolicy.normalize(fluid);
        BlockState state = level.getBlockState(sourcePos);
        FluidState fluidState = state.getFluidState();
        if (!fluidState.isSource() || !ThinFluidPolicy.matchesFluid(fluidState, target)) {
            return 0;
        }
        if (!(state.getBlock() instanceof BucketPickup bucketPickup)) {
            return 0;
        }
        // return full 8 levels actually removed so callers/ledgers bank excess credit instead of voiding it
        boolean removed = !bucketPickup.pickupBlock(null, level, sourcePos, state).isEmpty();
        return removed ? FluidCompatApi.LEVELS_PER_BUCKET : 0;
    }

    @Override
    public int probeAvailable(ServerLevel level, BlockPos sourcePos, Fluid fluid, int maxLevels) {
        if (maxLevels <= 0 || !level.hasChunkAt(sourcePos)) {
            return 0;
        }
        Fluid target = ThinFluidPolicy.normalize(fluid);
        BlockState state = level.getBlockState(sourcePos);
        FluidState fluidState = state.getFluidState();
        if (!fluidState.isSource() || !ThinFluidPolicy.matchesFluid(fluidState, target)) {
            return 0;
        }
        if (!(state.getBlock() instanceof BucketPickup)) {
            return 0;
        }
        return Math.min(maxLevels, FluidCompatApi.LEVELS_PER_BUCKET);
    }

    @Override
    public int probeAvailable(ServerLevel level, List<BlockPos> sourcePositions, Fluid fluid, int maxLevels) {
        if (maxLevels <= 0 || sourcePositions.isEmpty()) {
            return 0;
        }
        if (sourcePositions.size() == 1) {
            return probeAvailable(level, sourcePositions.get(0), fluid, maxLevels);
        }
        LongOpenHashSet seen = new LongOpenHashSet(sourcePositions.size());
        int total = 0;
        for (BlockPos pos : sourcePositions) {
            if (total >= maxLevels) {
                break;
            }
            if (seen.add(pos.asLong())) {
                total += probeAvailable(level, pos, fluid, maxLevels - total);
            }
        }
        return Math.min(total, maxLevels);
    }
}
