package me.thanhtnt2.fluidcompat.compat.alexscaves;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;

final class DrainFillPlan {

    private static final int MAX_DROP_SCAN = 256;
    private static final int MAX_CELLS_PER_LAYER = 256;
    private static final int MAX_TOTAL_VISITED = 2048;
    private static final int MAX_RESTORE_VISITED = 256;
    private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final Direction[] RESTORE_DIRS = {
            Direction.UP, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.DOWN};

    interface CellAccess {
        // 0 = air, 1..8 = matching plain liquid levels, -1 = blocked / foreign fluid / unloaded
        int liveLevels(BlockPos pos);

        boolean writeLevels(BlockPos pos, int newLevels);
    }

    record Step(BlockPos pos, int plannedCurrentLevels, int plannedAddedLevels) {
    }

    private final List<Step> steps;
    private final int totalLevels;

    private DrainFillPlan(List<Step> steps, int totalLevels) {
        this.steps = steps;
        this.totalLevels = totalLevels;
    }

    int totalLevels() {
        return totalLevels;
    }

    boolean isEmpty() {
        return steps.isEmpty();
    }

    List<Step> steps() {
        return steps;
    }

    static int levelsAt(ServerLevel level, BlockPos pos, FlowingFluid fluid) {
        if (!level.hasChunkAt(pos) || level.isOutsideBuildHeight(pos)) {
            return -1;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return 0;
        }
        if (!ThinFluidPolicy.isLiquidBlockCell(state)) {
            return -1;
        }
        FluidState fluidState = state.getFluidState();
        return ThinFluidPolicy.matchesFluid(fluidState, fluid) ? fluidState.getAmount() : -1;
    }

    static DrainFillPlan create(ServerLevel level, BlockPos drainPos, FlowingFluid fluid, int maxLevels, int maxSpread) {
        return create(drainPos, maxLevels, maxSpread, serverAccess(level, fluid));
    }

    static DrainFillPlan create(BlockPos drainPos, int maxLevels, int maxSpread, CellAccess world) {
        if (maxLevels <= 0) {
            return new DrainFillPlan(List.of(), 0);
        }
        BlockPos firstBelow = drainPos.below();
        if (world.liveLevels(firstBelow) < 0) {
            return new DrainFillPlan(List.of(), 0);
        }
        BlockPos floor = findFloor(firstBelow, world);

        List<Step> steps = new ArrayList<>();
        int budget = maxLevels;
        int visitedTotal = 0;
        int lastScannedY = floor.getY() - 1;

        // scan bottom-up from floor so unfilled side pockets below a full center column are never skipped
        for (int y = floor.getY(); y <= firstBelow.getY() && budget > 0 && visitedTotal < MAX_TOTAL_VISITED; y++) {
            BlockPos column = new BlockPos(drainPos.getX(), y, drainPos.getZ());
            int[] visitedOut = {visitedTotal};
            budget -= collectLayer(column, maxSpread, budget, steps, world, visitedOut);
            visitedTotal = visitedOut[0];
            lastScannedY = y;
        }

        // fallback for very deep completely-full shafts: check top unfilled layers if bottom-up hit cell budget
        if (budget > 0 && lastScannedY < firstBelow.getY()) {
            int topStart = findTopUnfilledStart(firstBelow, lastScannedY + 1, world);
            int extraBudget = MAX_TOTAL_VISITED;
            int[] extraVisited = {0};
            for (int y = topStart; y <= firstBelow.getY() && budget > 0 && extraVisited[0] < extraBudget; y++) {
                BlockPos column = new BlockPos(drainPos.getX(), y, drainPos.getZ());
                budget -= collectLayer(column, maxSpread, budget, steps, world, extraVisited);
            }
        }
        return new DrainFillPlan(List.copyOf(steps), maxLevels - budget);
    }

    private static int findTopUnfilledStart(BlockPos firstBelow, int minY, CellAccess world) {
        BlockPos.MutableBlockPos cursor = firstBelow.mutable();
        while (cursor.getY() > minY) {
            if (world.liveLevels(cursor) == FluidCompatApi.LEVELS_PER_BUCKET) {
                return cursor.getY();
            }
            cursor.move(Direction.DOWN);
        }
        return minY;
    }

    private static BlockPos findFloor(BlockPos start, CellAccess world) {
        BlockPos.MutableBlockPos cursor = start.mutable();
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        for (int scanned = 0; scanned < MAX_DROP_SCAN; scanned++) {
            probe.set(cursor.getX(), cursor.getY() - 1, cursor.getZ());
            if (world.liveLevels(probe) < 0) {
                break;
            }
            cursor.setY(probe.getY());
        }
        return cursor.immutable();
    }

    private static int collectLayer(
            BlockPos column, int maxSpread, int budget, List<Step> steps, CellAccess world, int[] totalVisited) {
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        LongOpenHashSet visited = new LongOpenHashSet();
        queue.add(column);
        visited.add(column.asLong());

        int reserved = 0;
        int visitedCells = 0;
        while (!queue.isEmpty() && visitedCells < MAX_CELLS_PER_LAYER && reserved < budget) {
            BlockPos pos = queue.poll();
            visitedCells++;
            totalVisited[0]++;
            int current = world.liveLevels(pos);
            if (current < 0) {
                continue;
            }
            int space = FluidCompatApi.LEVELS_PER_BUCKET - current;
            if (space > 0) {
                int added = Math.min(space, budget - reserved);
                steps.add(new Step(pos, current, added));
                reserved += added;
            }
            enqueueNeighbours(pos, column, maxSpread, queue, visited);
        }
        return reserved;
    }

    private static void enqueueNeighbours(
            BlockPos pos, BlockPos column, int maxSpread, ArrayDeque<BlockPos> queue, LongOpenHashSet visited) {
        for (Direction direction : HORIZONTAL) {
            BlockPos next = pos.relative(direction);
            int distance = Math.abs(next.getX() - column.getX()) + Math.abs(next.getZ() - column.getZ());
            if (distance <= maxSpread && visited.add(next.asLong())) {
                queue.add(next);
            }
        }
    }

    int apply(ServerLevel level, FlowingFluid fluid, int levelsToPlace) {
        return apply(levelsToPlace, serverAccess(level, fluid));
    }

    // re-read live state per write to guard against TOCTOU
    int apply(int levelsToPlace, CellAccess world) {
        int remaining = Math.max(0, levelsToPlace);
        int placed = 0;
        for (Step step : steps) {
            if (remaining <= 0) {
                break;
            }
            int live = world.liveLevels(step.pos());
            if (live < 0 || live >= FluidCompatApi.LEVELS_PER_BUCKET) {
                continue;
            }
            int room = FluidCompatApi.LEVELS_PER_BUCKET - live;
            int added = Math.min(room, remaining);
            if (added <= 0) {
                continue;
            }
            if (world.writeLevels(step.pos(), live + added)) {
                remaining -= added;
                placed += added;
            }
        }
        return placed;
    }

    static int restoreLevels(ServerLevel level, BlockPos origin, FlowingFluid fluid, int levels) {
        return restoreLevels(origin, levels, serverAccess(level, fluid));
    }

    // BFS restore so >8 TOCTOU leftover isn't truncated to 1 cell
    static int restoreLevels(BlockPos origin, int levels, CellAccess world) {
        int remaining = Math.max(0, levels);
        if (remaining == 0) {
            return 0;
        }
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        LongOpenHashSet visited = new LongOpenHashSet();
        BlockPos start = origin.immutable();
        queue.add(start);
        visited.add(start.asLong());

        int restored = 0;
        int examined = 0;
        while (!queue.isEmpty() && remaining > 0 && examined < MAX_RESTORE_VISITED) {
            BlockPos pos = queue.poll();
            examined++;
            int live = world.liveLevels(pos);
            if (live < 0) {
                continue;
            }
            if (live < FluidCompatApi.LEVELS_PER_BUCKET) {
                int add = Math.min(FluidCompatApi.LEVELS_PER_BUCKET - live, remaining);
                if (world.writeLevels(pos, live + add)) {
                    remaining -= add;
                    restored += add;
                }
            }
            if (remaining <= 0) {
                break;
            }
            for (Direction dir : RESTORE_DIRS) {
                BlockPos next = pos.relative(dir);
                if (visited.add(next.asLong())) {
                    queue.add(next);
                }
            }
        }
        return restored;
    }

    private static CellAccess serverAccess(ServerLevel level, FlowingFluid fluid) {
        return new CellAccess() {
            @Override
            public int liveLevels(BlockPos pos) {
                return levelsAt(level, pos, fluid);
            }

            @Override
            public boolean writeLevels(BlockPos pos, int newLevels) {
                return level.setBlockAndUpdate(pos, stateWithLevels(fluid, newLevels));
            }
        };
    }

    private static BlockState stateWithLevels(FlowingFluid fluid, int levels) {
        FluidState fluidState = levels >= FluidCompatApi.LEVELS_PER_BUCKET
                ? fluid.getSource(false)
                : fluid.getFlowing(levels, false);
        return fluidState.createLegacyBlock();
    }
}
