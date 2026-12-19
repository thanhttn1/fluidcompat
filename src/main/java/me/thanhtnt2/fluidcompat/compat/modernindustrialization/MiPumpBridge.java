package me.thanhtnt2.fluidcompat.compat.modernindustrialization;

import java.util.ArrayList;
import java.util.List;

import me.thanhtnt2.fluidcompat.FluidCompat;
import me.thanhtnt2.fluidcompat.api.FiniteFluidService;
import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.api.FluidIntakeRequest;
import me.thanhtnt2.fluidcompat.api.FluidIntakeResult;
import me.thanhtnt2.fluidcompat.api.accounting.FluidCreditLedger;
import me.thanhtnt2.fluidcompat.api.sweep.FluidSweepResult;
import me.thanhtnt2.fluidcompat.api.sweep.FluidSweepResult.Status;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.CompatGate;
import me.thanhtnt2.fluidcompat.config.FluidCompatConfig;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.config.ShortfallBehavior;
import me.thanhtnt2.fluidcompat.core.FluidCompatAttachments;
import me.thanhtnt2.fluidcompat.core.PumpStatistics;
import me.thanhtnt2.fluidcompat.core.compat.CompatCircuitBreaker;
import me.thanhtnt2.fluidcompat.core.compat.PumpSweepHelper;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

public final class MiPumpBridge {

    // matches DX/DZ ring order in AbstractWaterPumpBlockEntity
    private static final int[] RING_DX = {-1, 0, 1, 1, 1, 0, -1, -1};
    private static final int[] RING_DZ = {-1, -1, -1, 0, 1, 1, 1, 0};
    private static final int[] PROBE_LAYERS = {0, -1, 1};
    private static final int MAX_SWEEP_STEPS_PER_CYCLE = 4;
    private static final Fluid PUMPED_FLUID = Fluids.WATER;
    private static final String HOOK_ID = "modern_industrialization.charge";

    private static final CompatCircuitBreaker BREAKER =
            CompatCircuitBreaker.create("modern_industrialization", 5);

    private MiPumpBridge() {
    }

    public static long limitPumpedMillibuckets(
            BlockEntity pump,
            FluidCreditLedger ledger,
            PumpSweepHelper sweep,
            long requestedMillibuckets) {
        if (requestedMillibuckets <= 0L || BREAKER.isTripped() || !FluidCompatApi.isReady()) {
            return requestedMillibuckets;
        }
        try {
            return limitInsideLevel(pump, ledger, sweep, requestedMillibuckets);
        } catch (RuntimeException | LinkageError error) {
            BREAKER.recordFailure("pump hook failed at " + pump.getBlockPos().toShortString(), error);
            return requestedMillibuckets;
        }
    }

    private static long limitInsideLevel(
            BlockEntity pump,
            FluidCreditLedger ledger,
            PumpSweepHelper sweep,
            long requestedMillibuckets) {
        if (!(pump.getLevel() instanceof ServerLevel level) || !CompatGate.masterEnabled()) {
            return requestedMillibuckets;
        }
        FiniteFluidService service = FluidCompatApi.service();
        if (!service.isFinite(PUMPED_FLUID)) {
            return requestedMillibuckets;
        }
        if (CompatMixinState.markHookReached(HOOK_ID)) {
            FluidCompatLog.info("[modern_industrialization] Water Pump hook reached for the first time at "
                    + pump.getBlockPos().toShortString());
        }

        long gameTime = level.getGameTime();
        PumpStatistics stats = pump.getData(FluidCompatAttachments.PUMP_STATISTICS.get());
        if (stats.isCoolingDown(gameTime, FluidCompatConfig.MIN_TICKS_BETWEEN_INTAKES.get())) {
            return 0L;
        }

        BlockPos pumpPos = pump.getBlockPos();
        ResourceLocation machineId = machineIdOf(pump);
        boolean allowThin = FluidCompatModulesConfig.MI_PUMP_DRAIN_THIN_WATER.get();
        boolean allowSweep = allowThin && FluidCompatModulesConfig.SWEEP_ENABLED.get();
        List<BlockPos> ringSources = findSourcePositions(level, pumpPos, allowThin);
        int drainPercent = FluidCompatConfig.DRAIN_PERCENT.get();

        int[] totalDrained = {0};
        boolean[] unmanaged = {false};

        long granted = ledger.settle(
                requestedMillibuckets,
                requestedMillibuckets,
                drainPercent,
                ShortfallBehavior.SCALE_DOWN,
                null,
                levels -> drainLevels(level, pumpPos, machineId, ringSources, allowSweep, sweep, levels, totalDrained, unmanaged));

        if (unmanaged[0]) {
            return requestedMillibuckets;
        }

        FluidCompatAttachments.recordIntake(pump, totalDrained[0], granted >= requestedMillibuckets, gameTime);
        return granted;
    }

    private static int drainLevels(
            ServerLevel level,
            BlockPos pumpPos,
            ResourceLocation machineId,
            List<BlockPos> ringSources,
            boolean allowSweep,
            PumpSweepHelper sweep,
            int maxLevels,
            int[] totalDrained,
            boolean[] unmanaged) {
        if (!allowSweep) {
            if (ringSources.isEmpty()) {
                return 0;
            }
            FluidIntakeResult direct = FluidCompatApi.service().requestIntake(
                    new FluidIntakeRequest(level, pumpPos, machineId, PUMPED_FLUID, maxLevels, ringSources));
            if (!direct.managed()) {
                unmanaged[0] = true;
                return maxLevels;
            }
            int drained = Math.max(0, direct.drainedLevels());
            totalDrained[0] += drained;
            return drained;
        }

        FluidSweepResult result = sweep.drainDirectThenSweep(
                level, pumpPos, machineId, PUMPED_FLUID, maxLevels, ringSources, pumpPos);
        if (result.status() == Status.UNMANAGED) {
            unmanaged[0] = true;
            return maxLevels;
        }
        int drained = result.drainedLevels();
        // MI ticks once per 100t; advance up to a few search chunks in one cycle so sweeps don't crawl
        if (drained == 0 && result.status() == Status.SEARCHING && ringSources.isEmpty()) {
            for (int step = 1; step < MAX_SWEEP_STEPS_PER_CYCLE && result.status() == Status.SEARCHING; step++) {
                result = sweep.sweep(level, pumpPos, machineId, PUMPED_FLUID, maxLevels, pumpPos);
                if (result.status() == Status.UNMANAGED) {
                    unmanaged[0] = true;
                    return maxLevels;
                }
                if (result.drained()) {
                    drained = result.drainedLevels();
                    break;
                }
            }
        }
        totalDrained[0] += drained;
        return drained;
    }

    public static FluidState fluidStateForSourceCount(Level level, BlockPos cell) {
        if (BREAKER.isTripped()
                || !(level instanceof ServerLevel)
                || !FluidCompatApi.isReady()
                || !CompatGate.masterEnabled()
                || !FluidCompatApi.service().isFinite(PUMPED_FLUID)) {
            return level.getFluidState(cell);
        }
        if (!level.hasChunkAt(cell)) {
            return Fluids.EMPTY.defaultFluidState();
        }
        BlockState blockState = level.getBlockState(cell);
        // exclude FF 2.0.3 leveled-waterlogged pipes and non-LiquidBlock containers
        if (!ThinFluidPolicy.isLiquidBlockCell(blockState)) {
            return Fluids.EMPTY.defaultFluidState();
        }
        FluidState fluidState = blockState.getFluidState();
        if (fluidState.isSource() && fluidState.getType() == PUMPED_FLUID) {
            return fluidState;
        }
        if (FluidCompatModulesConfig.MI_PUMP_DRAIN_THIN_WATER.get()
                && ThinFluidPolicy.isThinState(fluidState, PUMPED_FLUID)) {
            return Fluids.WATER.defaultFluidState();
        }
        return fluidState;
    }

    // breaks MI's corner-connectivity deadlock and triggers sweep fallback when the 3x3 ring empties
    public static int fallbackWaterSourceCount(BlockEntity pump) {
        if (BREAKER.isTripped()
                || !(pump.getLevel() instanceof ServerLevel level)
                || !FluidCompatApi.isReady()
                || !CompatGate.masterEnabled()
                || !FluidCompatApi.service().isFinite(PUMPED_FLUID)) {
            return 0;
        }
        boolean allowThin = FluidCompatModulesConfig.MI_PUMP_DRAIN_THIN_WATER.get();
        int ringCount = countPumpableRingCells(level, pump.getBlockPos(), allowThin);
        if (ringCount > 0) {
            return ringCount;
        }
        int drainPercent = FluidCompatConfig.DRAIN_PERCENT.get();
        if (pump instanceof MiPumpStateAccess access && access.fluidcompat$hasCredit(drainPercent)) {
            return 1;
        }
        if (allowThin && FluidCompatModulesConfig.SWEEP_ENABLED.get()) {
            int reach = Math.min(FluidCompatModulesConfig.SWEEP_REACH.get(), 12);
            if (hasWaterInReach(level, pump.getBlockPos(), reach)) {
                return 1;
            }
        }
        return 0;
    }

    private static boolean hasWaterInReach(ServerLevel level, BlockPos origin, int reach) {
        if (reach <= 0) {
            return false;
        }
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int r2 = reach * reach;
        for (int r = 0; r <= reach; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r || dx * dx + dz * dz > r2) {
                        continue;
                    }
                    for (int dy : PROBE_LAYERS) {
                        cursor.set(ox + dx, oy + dy, oz + dz);
                        if (ThinFluidPolicy.liquidLevelsAt(level, cursor, PUMPED_FLUID) > 0) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private static int countPumpableRingCells(ServerLevel level, BlockPos pumpPos, boolean allowThin) {
        int count = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < RING_DX.length; i++) {
            cursor.set(pumpPos.getX() + RING_DX[i], pumpPos.getY(), pumpPos.getZ() + RING_DZ[i]);
            if (ThinFluidPolicy.isPumpableFluidCell(level, cursor, PUMPED_FLUID, allowThin)) {
                count++;
            }
        }
        return count;
    }

    private static List<BlockPos> findSourcePositions(ServerLevel level, BlockPos pumpPos, boolean allowThin) {
        List<BlockPos> sources = new ArrayList<>(RING_DX.length);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < RING_DX.length; i++) {
            cursor.set(pumpPos.getX() + RING_DX[i], pumpPos.getY(), pumpPos.getZ() + RING_DZ[i]);
            if (ThinFluidPolicy.isPumpableFluidCell(level, cursor, PUMPED_FLUID, allowThin)) {
                sources.add(cursor.immutable());
            }
        }
        return sources;
    }

    private static ResourceLocation machineIdOf(BlockEntity pump) {
        ResourceLocation key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(pump.getType());
        return key != null ? key : ResourceLocation.fromNamespaceAndPath(FluidCompat.MODID, "unknown_pump");
    }
}
