package me.thanhtnt2.fluidcompat.compat.alexscaves;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class DrainFillPlanTest {

    private static final class MapWorld implements DrainFillPlan.CellAccess {
        private final Map<BlockPos, Integer> cells = new HashMap<>();
        private final Map<BlockPos, Integer> writes = new HashMap<>();

        MapWorld put(int x, int y, int z, int levels) {
            cells.put(new BlockPos(x, y, z), levels);
            return this;
        }

        int at(int x, int y, int z) {
            return cells.getOrDefault(new BlockPos(x, y, z), -1);
        }

        boolean wasWritten(int x, int y, int z) {
            return writes.containsKey(new BlockPos(x, y, z));
        }

        @Override
        public int liveLevels(BlockPos pos) {
            return cells.getOrDefault(pos, -1);
        }

        @Override
        public boolean writeLevels(BlockPos pos, int newLevels) {
            if (liveLevels(pos) < 0) {
                return false;
            }
            cells.put(pos.immutable(), newLevels);
            writes.put(pos.immutable(), newLevels);
            return true;
        }
    }

    @Test
    void preventsToctouDuplicationWhenStepDrainsBeforeApply() {
        BlockPos drain = new BlockPos(0, 5, 0);
        MapWorld world = new MapWorld()
                .put(0, 4, 0, 5);

        DrainFillPlan plan = DrainFillPlan.create(drain, 3, 4, world);
        assertEquals(3, plan.totalLevels());

        // U-tube TOCTOU: requestIntake also drained 3 levels from (0,4,0), dropping live 5 -> 2
        world.put(0, 4, 0, 2);

        int placed = plan.apply(3, world);
        assertEquals(3, placed);
        assertEquals(5, world.at(0, 4, 0));
    }

    @Test
    void neverOverwritesSolidOrForeignBlockOnToctouChange() {
        BlockPos drain = new BlockPos(0, 5, 0);
        MapWorld world = new MapWorld()
                .put(0, 4, 0, 0)
                .put(1, 4, 0, 0);

        DrainFillPlan plan = DrainFillPlan.create(drain, 16, 4, world);
        assertEquals(16, plan.totalLevels());

        world.put(0, 4, 0, -1);

        int placed = plan.apply(8, world);
        assertEquals(8, placed);
        assertFalse(world.wasWritten(0, 4, 0));
        assertEquals(-1, world.at(0, 4, 0));
        assertEquals(8, world.at(1, 4, 0));
    }

    @Test
    void returnsExactPlacedCountWhenSinglePlannedCellTurnsSolid() {
        BlockPos drain = new BlockPos(0, 5, 0);
        MapWorld world = new MapWorld().put(0, 4, 0, 0);

        DrainFillPlan plan = DrainFillPlan.create(drain, 8, 4, world);
        world.put(0, 4, 0, -1);

        int placed = plan.apply(8, world);
        assertEquals(0, placed);
        assertFalse(world.wasWritten(0, 4, 0));
    }

    @Test
    void capsWriteToLiveFreeRoomAndCarriesRemainderToNextStep() {
        BlockPos drain = new BlockPos(0, 5, 0);
        MapWorld world = new MapWorld()
                .put(0, 4, 0, 2)
                .put(1, 4, 0, 0);

        DrainFillPlan plan = DrainFillPlan.create(drain, 14, 4, world);
        assertEquals(14, plan.totalLevels());

        world.put(0, 4, 0, 6);

        int placed = plan.apply(6, world);
        assertEquals(6, placed);
        assertEquals(8, world.at(0, 4, 0));
        assertEquals(4, world.at(1, 4, 0));
    }

    @Test
    void fillsUnfilledSidePocketsBelowFullCenterColumn() {
        BlockPos drain = new BlockPos(0, 6, 0);
        MapWorld world = new MapWorld()
                .put(0, 5, 0, 8)
                .put(0, 4, 0, 8)
                .put(0, 3, 0, 8)
                .put(1, 3, 0, 0)
                .put(2, 3, 0, 3);

        DrainFillPlan plan = DrainFillPlan.create(drain, 16, 4, world);
        assertFalse(plan.isEmpty());
        assertEquals(13, plan.totalLevels());

        int placed = plan.apply(13, world);
        assertEquals(13, placed);
        assertEquals(8, world.at(1, 3, 0));
        assertEquals(8, world.at(2, 3, 0));
        assertTrue(world.at(0, 3, 0) == 8);
    }

    @Test
    void restoresLargeToctouLeftoverAcrossMultipleCellsSkippingSolid() {
        MapWorld world = new MapWorld()
                .put(0, 6, 0, 2)
                .put(0, 7, 0, 0)
                .put(1, 6, 0, -1)
                .put(-1, 6, 0, 0);

        int restored = DrainFillPlan.restoreLevels(new BlockPos(0, 6, 0), 20, world);
        assertEquals(20, restored);
        assertEquals(8, world.at(0, 6, 0));
        assertEquals(8, world.at(0, 7, 0));
        assertEquals(6, world.at(-1, 6, 0));
        assertFalse(world.wasWritten(1, 6, 0));
    }
}
