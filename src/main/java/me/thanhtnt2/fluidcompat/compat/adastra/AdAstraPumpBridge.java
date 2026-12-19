package me.thanhtnt2.fluidcompat.compat.adastra;

import java.util.List;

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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

public final class AdAstraPumpBridge {

    private static final String CHARGE_HOOK_ID = "ad_astra.charge";
    private static final String THIN_HOOK_ID = "ad_astra.thin_water";
    private static final int MAX_SWEEP_STEPS_PER_TICK = 4;
    private static final int[] PROBE_LAYERS = {0, -1, 1};

    private static final CompatCircuitBreaker BREAKER = CompatCircuitBreaker.create("ad_astra", 5);

    private AdAstraPumpBridge() {
    }

    public static long amountTheWorldPaidFor(
            BlockEntity pump,
            FluidCreditLedger ledger,
            PumpSweepHelper sweep,
            long requestedMillibuckets) {
        if (BREAKER.isTripped()
                || requestedMillibuckets <= 0L
                || !isChargeEnabled()
                || !(pump.getLevel() instanceof ServerLevel level)) {
            return requestedMillibuckets;
        }
        try {
            if (CompatMixinState.markHookReached(CHARGE_HOOK_ID)) {
                FluidCompatLog.info("[ad_astra] Water Pump hook reached for the first time at "
                        + pump.getBlockPos().toShortString());
            }
            return charge(pump, level, ledger, sweep, requestedMillibuckets);
        } catch (RuntimeException | LinkageError error) {
            BREAKER.recordFailure("Water Pump accounting failed at " + pump.getBlockPos().toShortString(), error);
            return requestedMillibuckets;
        }
    }

    private static long charge(
            BlockEntity pump,
            ServerLevel level,
            FluidCreditLedger ledger,
            PumpSweepHelper sweep,
            long requested) {
        long gameTime = level.getGameTime();
        PumpStatistics stats = pump.getData(FluidCompatAttachments.PUMP_STATISTICS.get());
        if (stats.isCoolingDown(gameTime, FluidCompatConfig.MIN_TICKS_BETWEEN_INTAKES.get())) {
            return 0L;
        }

        BlockPos pumpPos = pump.getBlockPos();
        BlockPos below = pumpPos.below();
        AdAstraPumpAccess access = AdAstraPumpAccess.of(pump);
        long room = access == null ? Long.MAX_VALUE : access.roomOf(pump);
        ResourceLocation machineId = machineId(pump);
        int drainPercent = FluidCompatConfig.DRAIN_PERCENT.get();
        boolean allowThin = isThinWaterEnabled();
        boolean allowSweep = allowThin && FluidCompatModulesConfig.SWEEP_ENABLED.get();

        List<BlockPos> directSources = ThinFluidPolicy.isPumpableFluidCell(level, below, Fluids.WATER, allowThin)
                ? List.of(below.immutable())
                : List.of();

        int[] totalDrained = {0};
        boolean[] unmanaged = {false};

        long granted = ledger.settle(
                requested,
                room,
                drainPercent,
                ShortfallBehavior.SCALE_DOWN,
                null,
                levels -> drainLevels(
                        level, pumpPos, below, machineId, directSources, allowSweep, sweep, levels, totalDrained, unmanaged));

        if (unmanaged[0]) {
            return requested;
        }

        long wanted = Math.min(requested, room);
        FluidCompatAttachments.recordIntake(pump, totalDrained[0], granted >= wanted, gameTime);
        return granted;
    }

    private static int drainLevels(
            ServerLevel level,
            BlockPos pumpPos,
            BlockPos below,
            ResourceLocation machineId,
            List<BlockPos> directSources,
            boolean allowSweep,
            PumpSweepHelper sweep,
            int maxLevels,
            int[] totalDrained,
            boolean[] unmanaged) {
        if (!allowSweep) {
            if (directSources.isEmpty()) {
                return 0;
            }
            FluidIntakeResult direct = FluidCompatApi.service().requestIntake(
                    new FluidIntakeRequest(level, pumpPos, machineId, Fluids.WATER, maxLevels, directSources));
            if (!direct.managed()) {
                unmanaged[0] = true;
                return maxLevels;
            }
            int drained = Math.max(0, direct.drainedLevels());
            totalDrained[0] += drained;
            return drained;
        }

        FluidSweepResult result = sweep.drainDirectThenSweep(
                level, pumpPos, machineId, Fluids.WATER, maxLevels, directSources, below);
        if (result.status() == Status.UNMANAGED) {
            unmanaged[0] = true;
            return maxLevels;
        }
        int drained = result.drainedLevels();
        if (drained == 0 && result.status() == Status.SEARCHING && directSources.isEmpty()) {
            for (int step = 1; step < MAX_SWEEP_STEPS_PER_TICK && result.status() == Status.SEARCHING; step++) {
                result = sweep.sweep(level, pumpPos, machineId, Fluids.WATER, maxLevels, below);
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

    // pre-check in canPump() so pump() doesn't burn 20 FE/t on dry cells or waterlogged pipes
    public static boolean canPumpWater(
            BlockEntity pump, FluidState state, Fluid expected, boolean probeDue, boolean cachedSweepFound) {
        if (expected != Fluids.WATER
                || BREAKER.isTripped()
                || !isChargeEnabled()
                || !(pump.getLevel() instanceof ServerLevel level)) {
            return state.is(expected);
        }
        try {
            long gameTime = level.getGameTime();
            PumpStatistics stats = pump.getData(FluidCompatAttachments.PUMP_STATISTICS.get());
            if (stats.isCoolingDown(gameTime, FluidCompatConfig.MIN_TICKS_BETWEEN_INTAKES.get())) {
                return false;
            }

            BlockPos below = pump.getBlockPos().below();
            if (!level.hasChunkAt(below)) {
                return false;
            }
            BlockState belowState = level.getBlockState(below);
            boolean allowThin = isThinWaterEnabled();
            if (ThinFluidPolicy.isLiquidBlockCell(belowState)) {
                if (state.is(Fluids.WATER)) {
                    return true;
                }
                if (allowThin && ThinFluidPolicy.isThinState(state, Fluids.WATER)) {
                    markThinUsed();
                    return true;
                }
                return false;
            }

            int drainPercent = FluidCompatConfig.DRAIN_PERCENT.get();
            if (pump instanceof AdAstraPumpStateAccess access && access.fluidcompat$hasCredit(drainPercent)) {
                return true;
            }
            if (allowThin && FluidCompatModulesConfig.SWEEP_ENABLED.get()) {
                if (!probeDue) {
                    return cachedSweepFound;
                }
                int reach = Math.min(FluidCompatModulesConfig.SWEEP_REACH.get(), 12);
                if (hasWaterInReach(level, below, reach)) {
                    markThinUsed();
                    return true;
                }
            }
            return false;
        } catch (RuntimeException | LinkageError error) {
            FluidCompatLog.errorThrottled("adastra-thin", "Ad Astra Water Pump thin water check failed", error);
            return state.is(expected);
        }
    }

    public static boolean isLiquidBelow(BlockEntity pump) {
        if (!(pump.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        BlockPos below = pump.getBlockPos().below();
        return level.hasChunkAt(below) && ThinFluidPolicy.isLiquidBlockCell(level.getBlockState(below));
    }

    public static boolean isCoolingDown(BlockEntity pump) {
        if (!(pump.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        PumpStatistics stats = pump.getData(FluidCompatAttachments.PUMP_STATISTICS.get());
        return stats.isCoolingDown(level.getGameTime(), FluidCompatConfig.MIN_TICKS_BETWEEN_INTAKES.get());
    }

    public static boolean isChargeEnabled() {
        try {
            return FluidCompatApi.isReady()
                    && CompatGate.masterEnabled()
                    && FluidCompatModulesConfig.ADASTRA_PUMP_ENABLED.get()
                    && FluidCompatApi.service().isFinite(Fluids.WATER);
        } catch (RuntimeException | LinkageError error) {
            return false;
        }
    }

    private static boolean isThinWaterEnabled() {
        return isChargeEnabled() && !BREAKER.isTripped() && FluidCompatModulesConfig.ADASTRA_PUMP_DRAIN_THIN_WATER.get();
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
                        if (ThinFluidPolicy.liquidLevelsAt(level, cursor, Fluids.WATER) > 0) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private static void markThinUsed() {
        if (CompatMixinState.markHookReached(THIN_HOOK_ID)) {
            FluidCompatLog.info("[ad_astra] Water Pump kept running on thin/swept water for the first time");
        }
    }

    private static ResourceLocation machineId(BlockEntity pump) {
        ResourceLocation key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(pump.getType());
        return key != null ? key : ResourceLocation.fromNamespaceAndPath("ad_astra", "water_pump");
    }
}
