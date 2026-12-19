package me.thanhtnt2.fluidcompat.core.backend;

import java.util.List;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import me.thanhtnt2.fluidcompat.api.DrainBackend;
import me.thanhtnt2.fluidcompat.api.DrainBackendIds;
import me.thanhtnt2.fluidcompat.core.OptionalBackends;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import traben.flowing_fluids.api.FlowingFluidsAPI;

public final class FlowingFluidsDrainBackend implements DrainBackend {

    private static final int PRIORITY = 1000;
    private static final int MAX_FLUID_CELLS = 128;
    private static final Direction[] DIRECTIONS = Direction.values();

    private final FlowingFluidsAPI flowingFluidsApi = OptionalBackends.FlowingFluids.api();

    @Override
    public ResourceLocation id() {
        return DrainBackendIds.FLOWING_FLUIDS;
    }

    @Override
    public int priority() {
        return PRIORITY;
    }

    @Override
    public boolean supportsThinLayers() {
        return true;
    }

    @Override
    public boolean supports(ServerLevel level, Fluid fluid) {
        Fluid target = ThinFluidPolicy.normalize(fluid);
        return target != null && flowingFluidsApi.isModEnabled() && flowingFluidsApi.doesModifyThisFluid(target);
    }

    @Override
    public int drain(ServerLevel level, BlockPos sourcePos, Fluid fluid, int maxLevels) {
        if (maxLevels <= 0 || !level.hasChunkAt(sourcePos)) {
            return 0;
        }
        Fluid target = ThinFluidPolicy.normalize(fluid);
        if (target == null) {
            return 0;
        }

        BlockState startState = level.getBlockState(sourcePos);
        FluidState startFluid = level.getFluidState(sourcePos);
        if (!ThinFluidPolicy.matchesFluid(startFluid, target) || startFluid.getAmount() <= 0) {
            return 0;
        }

        int startAmt = startFluid.getAmount();
        if (!(startState.getBlock() instanceof LiquidBlock)) {
            return drainNonLiquidCell(level, sourcePos, startState, target, startAmt, maxLevels);
        }

        if (startAmt >= maxLevels) {
            int removed = flowingFluidsApi.removeFluidAmountFromPos(level, sourcePos, target, 1, maxLevels);
            if (removed > 0) {
                return Math.min(removed, maxLevels);
            }
            return modifyLiquidCell(level, sourcePos, target, startAmt, maxLevels);
        }

        // fluid-only BFS: skips air cells and FF 2.0.3 bs.getFluidState() quirk
        long[] collected = new long[MAX_FLUID_CELLS];
        int[] stats = collectLiquidBody(level, sourcePos, target, maxLevels, collected);
        int cellCount = stats[0];
        int available = stats[1];

        if (available >= maxLevels) {
            return drainCollectedReverse(level, target, collected, cellCount, maxLevels);
        }

        // let FF run first when local liquid body is smaller than requested so HydroVoxel porous suction can bridge gaps
        int ffRemoved = flowingFluidsApi.removeFluidAmountFromPos(level, sourcePos, target, 1, maxLevels);
        int drained = Math.max(0, Math.min(ffRemoved, maxLevels));
        int remaining = maxLevels - drained;
        if (remaining > 0 && cellCount > 0) {
            drained += drainCollectedReverse(level, target, collected, cellCount, remaining);
        }
        return drained;
    }

    @Override
    public int probeAvailable(ServerLevel level, BlockPos sourcePos, Fluid fluid, int maxLevels) {
        return probeAvailable(level, List.of(sourcePos), fluid, maxLevels);
    }

    @Override
    public int probeAvailable(ServerLevel level, List<BlockPos> sourcePositions, Fluid fluid, int maxLevels) {
        if (maxLevels <= 0 || sourcePositions.isEmpty()) {
            return 0;
        }
        Fluid target = ThinFluidPolicy.normalize(fluid);
        if (target == null) {
            return 0;
        }

        LongOpenHashSet visited = new LongOpenHashSet(32);
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue(32);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int total = 0;
        int fluidCells = 0;

        for (BlockPos seed : sourcePositions) {
            if (total >= maxLevels || fluidCells >= MAX_FLUID_CELLS) {
                break;
            }
            long packed = seed.asLong();
            if (!visited.add(packed) || !level.hasChunkAt(seed)) {
                continue;
            }
            BlockState bs = level.getBlockState(seed);
            FluidState fs = bs.getBlock() instanceof LiquidBlock ? bs.getFluidState() : level.getFluidState(seed);
            if (!ThinFluidPolicy.matchesFluid(fs, target) || fs.getAmount() <= 0) {
                continue;
            }
            total += fs.getAmount();
            fluidCells++;
            if (bs.getBlock() instanceof LiquidBlock) {
                queue.enqueue(packed);
            }
        }

        while (!queue.isEmpty() && total < maxLevels && fluidCells < MAX_FLUID_CELLS) {
            long current = queue.dequeueLong();
            int cx = BlockPos.getX(current);
            int cy = BlockPos.getY(current);
            int cz = BlockPos.getZ(current);
            for (Direction dir : DIRECTIONS) {
                int nx = cx + dir.getStepX();
                int ny = cy + dir.getStepY();
                int nz = cz + dir.getStepZ();
                long nextPacked = BlockPos.asLong(nx, ny, nz);
                if (!visited.add(nextPacked)) {
                    continue;
                }
                cursor.set(nx, ny, nz);
                if (!level.hasChunkAt(cursor)) {
                    continue;
                }
                BlockState bs = level.getBlockState(cursor);
                if (!(bs.getBlock() instanceof LiquidBlock)) {
                    continue;
                }
                FluidState fs = bs.getFluidState();
                if (!ThinFluidPolicy.matchesFluid(fs, target) || fs.getAmount() <= 0) {
                    continue;
                }
                total += fs.getAmount();
                fluidCells++;
                if (total >= maxLevels || fluidCells >= MAX_FLUID_CELLS) {
                    break;
                }
                queue.enqueue(nextPacked);
            }
        }
        return Math.min(total, maxLevels);
    }

    // hidden Fluidlogged fluid only allows full clear via SyncBridge; BucketPickup > startAmt may BFS-drain neighbors
    private int drainNonLiquidCell(
            ServerLevel level,
            BlockPos pos,
            BlockState startState,
            Fluid target,
            int startAmt,
            int maxLevels) {
        BlockPos immutablePos = pos.immutable();
        if (startState.getFluidState().isEmpty()) {
            if (maxLevels < startAmt) {
                return 0;
            }
            flowingFluidsApi.modifyFluidAmountAtPos(level, immutablePos, target, 0);
            return Math.max(0, startAmt - matchingAmountAt(level, immutablePos, target));
        }
        if (!(startState.getBlock() instanceof BucketPickup)) {
            return 0;
        }
        int ffRemoved = flowingFluidsApi.removeFluidAmountFromPos(level, immutablePos, target, 1, maxLevels);
        int localDelta = Math.max(0, startAmt - matchingAmountAt(level, immutablePos, target));
        if (maxLevels > startAmt && ffRemoved > 0) {
            return Math.max(Math.min(ffRemoved, maxLevels), localDelta);
        }
        if (localDelta > 0) {
            return localDelta;
        }
        if (maxLevels < startAmt) {
            return 0;
        }
        flowingFluidsApi.modifyFluidAmountAtPos(level, immutablePos, target, 0);
        return Math.max(0, startAmt - matchingAmountAt(level, immutablePos, target));
    }

    private static int matchingAmountAt(ServerLevel level, BlockPos pos, Fluid target) {
        FluidState fs = level.getFluidState(pos);
        return ThinFluidPolicy.matchesFluid(fs, target) ? fs.getAmount() : 0;
    }

    private int[] collectLiquidBody(
            ServerLevel level,
            BlockPos startPos,
            Fluid target,
            int maxLevels,
            long[] outCells) {
        LongOpenHashSet visited = new LongOpenHashSet(64);
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue(64);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        long startPacked = startPos.asLong();
        int startAmt = level.getBlockState(startPos).getFluidState().getAmount();
        visited.add(startPacked);
        queue.enqueue(startPacked);
        outCells[0] = startPacked;
        int cellCount = 1;
        int total = startAmt;

        while (!queue.isEmpty() && total < maxLevels && cellCount < outCells.length) {
            long current = queue.dequeueLong();
            int cx = BlockPos.getX(current);
            int cy = BlockPos.getY(current);
            int cz = BlockPos.getZ(current);
            for (Direction dir : DIRECTIONS) {
                int nx = cx + dir.getStepX();
                int ny = cy + dir.getStepY();
                int nz = cz + dir.getStepZ();
                long nextPacked = BlockPos.asLong(nx, ny, nz);
                if (!visited.add(nextPacked)) {
                    continue;
                }
                cursor.set(nx, ny, nz);
                if (!level.hasChunkAt(cursor)) {
                    continue;
                }
                BlockState bs = level.getBlockState(cursor);
                if (!(bs.getBlock() instanceof LiquidBlock)) {
                    continue;
                }
                FluidState fs = bs.getFluidState();
                if (!ThinFluidPolicy.matchesFluid(fs, target) || fs.getAmount() <= 0) {
                    continue;
                }
                outCells[cellCount++] = nextPacked;
                total += fs.getAmount();
                if (total >= maxLevels || cellCount >= outCells.length) {
                    break;
                }
                queue.enqueue(nextPacked);
            }
        }
        return new int[] {cellCount, total};
    }

    private int drainCollectedReverse(
            ServerLevel level,
            Fluid target,
            long[] collected,
            int cellCount,
            int maxLevels) {
        int remaining = maxLevels;
        // drain farthest-first so startPos stays connected to the body as long as possible
        for (int i = cellCount - 1; i >= 0 && remaining > 0; i--) {
            BlockPos pos = BlockPos.of(collected[i]);
            if (!level.hasChunkAt(pos)) {
                continue;
            }
            BlockState bs = level.getBlockState(pos);
            if (!(bs.getBlock() instanceof LiquidBlock)) {
                continue;
            }
            FluidState fs = bs.getFluidState();
            if (!ThinFluidPolicy.matchesFluid(fs, target) || fs.getAmount() <= 0) {
                continue;
            }
            int removed = modifyLiquidCell(level, pos, target, fs.getAmount(), remaining);
            remaining -= Math.min(removed, remaining);
        }
        return maxLevels - remaining;
    }

    private int modifyLiquidCell(ServerLevel level, BlockPos pos, Fluid target, int liveAmt, int maxTake) {
        int take = Math.min(liveAmt, maxTake);
        int newAmt = liveAmt - take;
        BlockPos immutablePos = pos.immutable();
        flowingFluidsApi.modifyFluidAmountAtPos(level, immutablePos, target, newAmt);
        int after = ThinFluidPolicy.liquidLevelsAt(level, immutablePos, target);
        return Math.max(0, liveAmt - after);
    }
}
