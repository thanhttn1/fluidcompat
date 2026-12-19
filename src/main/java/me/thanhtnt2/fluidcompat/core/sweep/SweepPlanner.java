package me.thanhtnt2.fluidcompat.core.sweep;

import me.thanhtnt2.fluidcompat.api.DrainBackend;
import me.thanhtnt2.fluidcompat.api.FiniteFluidService;
import me.thanhtnt2.fluidcompat.api.sweep.SweepCursor;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

final class SweepPlanner {

    @FunctionalInterface
    interface CellProbe<T> {
        @Nullable T fluidAt(int x, int y, int z);
    }

    record Search<T>(
            int x,
            int y,
            int z,
            @Nullable T fluid,
            boolean passComplete,
            boolean fromRing,
            int foundIndex) {

        boolean found() {
            return fluid != null;
        }

        BlockPos toBlockPos() {
            return new BlockPos(x, y, z);
        }

        static <T> Search<T> found(int x, int y, int z, T fluid, boolean fromRing, int foundIndex) {
            return new Search<>(x, y, z, fluid, false, fromRing, foundIndex);
        }

        static <T> Search<T> nothing(boolean passComplete) {
            return new Search<>(0, 0, 0, null, passComplete, false, -1);
        }
    }

    private static final int[][] SEEDS = {
            {0, 0, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, -1, 0}, {0, 1, 0}
    };
    static final int[] RING_LAYERS = {0, -1, 1};

    private SweepPlanner() {
    }

    static Search<Fluid> search(
            ServerLevel level,
            BlockPos origin,
            @Nullable Fluid requestedFluid,
            boolean excludeNonLiquidBlocks,
            FiniteFluidService fluids,
            @Nullable SweepCursor cursor,
            int reach,
            int scanBudget) {
        CellProbe<Fluid> probe = levelProbe(level, requestedFluid, excludeNonLiquidBlocks, fluids);
        return search(origin.getX(), origin.getY(), origin.getZ(), cursor, reach, scanBudget, probe);
    }

    static Search<Fluid> searchRingOnly(
            ServerLevel level,
            BlockPos origin,
            @Nullable Fluid requestedFluid,
            boolean excludeNonLiquidBlocks,
            FiniteFluidService fluids,
            SweepCursor cursor,
            int reach,
            int scanBudget) {
        CellProbe<Fluid> probe = levelProbe(level, requestedFluid, excludeNonLiquidBlocks, fluids);
        return scanRing(origin.getX(), origin.getY(), origin.getZ(), cursor, ReachTable.forReach(reach), scanBudget, probe);
    }

    static <T> Search<T> search(
            int originX,
            int originY,
            int originZ,
            @Nullable SweepCursor cursor,
            int reach,
            int scanBudget,
            CellProbe<T> probe) {
        for (int[] offset : SEEDS) {
            int x = originX + offset[0];
            int y = originY + offset[1];
            int z = originZ + offset[2];
            T found = probe.fluidAt(x, y, z);
            if (found != null) {
                return Search.found(x, y, z, found, false, -1);
            }
        }
        if (cursor == null) {
            return Search.nothing(true);
        }
        return scanRing(originX, originY, originZ, cursor, ReachTable.forReach(reach), scanBudget, probe);
    }

    static <T> Search<T> scanRing(
            int originX,
            int originY,
            int originZ,
            SweepCursor cursor,
            ReachTable table,
            int scanBudget,
            CellProbe<T> probe) {
        int size = table.size();
        if (size == 0 || scanBudget <= 0) {
            cursor.restart();
            return Search.nothing(true);
        }
        int index = cursor.nextOffset();
        if (index < 0 || index >= size) {
            index = 0;
        }
        for (int looked = 0; looked < scanBudget; looked++) {
            for (int layer : RING_LAYERS) {
                int x = originX + table.dx(index);
                int y = originY + layer;
                int z = originZ + table.dz(index);
                T found = probe.fluidAt(x, y, z);
                if (found != null) {
                    // always advance past index so undrainable cells never pin the cursor
                    int next = index + 1 >= size ? 0 : index + 1;
                    cursor.advanceTo(next);
                    return Search.found(x, y, z, found, true, index);
                }
            }
            index++;
            if (index >= size) {
                cursor.restart();
                return Search.nothing(true);
            }
        }
        cursor.advanceTo(index);
        return Search.nothing(false);
    }

    static boolean isDrainableCell(boolean isSource, boolean backendSupportsThinLayers) {
        return isSource || backendSupportsThinLayers;
    }

    private static CellProbe<Fluid> levelProbe(
            ServerLevel level,
            @Nullable Fluid requestedFluid,
            boolean excludeNonLiquidBlocks,
            FiniteFluidService fluids) {
        BlockPos.MutableBlockPos probePos = new BlockPos.MutableBlockPos();
        Fluid target = ThinFluidPolicy.normalize(requestedFluid);
        Fluid[] cachedFluid = {target};
        boolean[] cachedThin = {target != null && backendSupportsThin(level, target, fluids)};
        return (x, y, z) -> {
            probePos.set(x, y, z);
            return probeFluid(level, probePos, target, excludeNonLiquidBlocks, fluids, cachedFluid, cachedThin);
        };
    }

    private static @Nullable Fluid probeFluid(
            ServerLevel level,
            BlockPos.MutableBlockPos pos,
            @Nullable Fluid targetFluid,
            boolean excludeNonLiquidBlocks,
            FiniteFluidService fluids,
            Fluid[] cachedFluid,
            boolean[] cachedThin) {
        if (!level.hasChunkAt(pos)) {
            return null;
        }
        BlockState blockState = level.getBlockState(pos);
        if (excludeNonLiquidBlocks && !(blockState.getBlock() instanceof LiquidBlock)) {
            return null;
        }
        FluidState fluidState = excludeNonLiquidBlocks ? blockState.getFluidState() : level.getFluidState(pos);
        if (fluidState.isEmpty() || fluidState.getAmount() <= 0) {
            return null;
        }
        Fluid normalized = ThinFluidPolicy.normalize(fluidState.getType());
        if (normalized == null) {
            return null;
        }
        Fluid matched;
        if (targetFluid != null) {
            if (!normalized.isSame(targetFluid)) {
                return null;
            }
            matched = targetFluid;
        } else {
            if (!fluids.isFinite(normalized)) {
                return null;
            }
            matched = normalized;
        }
        if (!fluidState.isSource()) {
            boolean supportsThin;
            if (cachedFluid[0] != null && matched.isSame(cachedFluid[0])) {
                supportsThin = cachedThin[0];
            } else {
                supportsThin = backendSupportsThin(level, matched, fluids);
                cachedFluid[0] = matched;
                cachedThin[0] = supportsThin;
            }
            if (!isDrainableCell(false, supportsThin)) {
                return null;
            }
        }
        return matched;
    }

    private static boolean backendSupportsThin(ServerLevel level, Fluid fluid, FiniteFluidService fluids) {
        return fluids.activeBackendFor(level, fluid)
                .map(DrainBackend::supportsThinLayers)
                .orElse(false);
    }
}
