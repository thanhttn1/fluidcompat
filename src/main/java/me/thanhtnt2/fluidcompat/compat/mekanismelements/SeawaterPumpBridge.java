package me.thanhtnt2.fluidcompat.compat.mekanismelements;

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
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

public final class SeawaterPumpBridge {

    private static final Fluid CONSUMED_FLUID = Fluids.WATER;
    private static final String HOOK_ID = "mekanism_elements.charge";
    private static final int MAX_SWEEP_STEPS_PER_CYCLE = 4;

    private static final CompatCircuitBreaker BREAKER =
            CompatCircuitBreaker.create("mekanism_elements", 5);

    private SeawaterPumpBridge() {
    }

    public static FluidStack chargeWorld(
            BlockEntity pump,
            FluidCreditLedger ledger,
            PumpSweepHelper sweep,
            FluidStack producedSeawater) {
        if (BREAKER.isTripped() || producedSeawater.isEmpty() || !FluidCompatApi.isReady()) {
            return producedSeawater;
        }
        try {
            return charge(pump, ledger, sweep, producedSeawater);
        } catch (RuntimeException | LinkageError error) {
            BREAKER.recordFailure("Seawater pump hook failed at " + pump.getBlockPos().toShortString(), error);
            return producedSeawater;
        }
    }

    private static FluidStack charge(
            BlockEntity pump,
            FluidCreditLedger ledger,
            PumpSweepHelper sweep,
            FluidStack producedSeawater) {
        if (!(pump.getLevel() instanceof ServerLevel level)
                || !CompatGate.masterEnabled()
                || !FluidCompatModulesConfig.SEAWATER_PUMP_ENABLED.get()) {
            return producedSeawater;
        }
        FiniteFluidService service = FluidCompatApi.service();
        if (!service.isFinite(CONSUMED_FLUID)) {
            return producedSeawater;
        }
        if (CompatMixinState.markHookReached(HOOK_ID)) {
            FluidCompatLog.info("[mekanism_elements] Seawater Pump hook reached for the first time at "
                    + pump.getBlockPos().toShortString());
        }

        long gameTime = level.getGameTime();
        PumpStatistics stats = pump.getData(FluidCompatAttachments.PUMP_STATISTICS.get());
        if (stats.isCoolingDown(gameTime, FluidCompatModulesConfig.SEAWATER_MIN_TICKS_BETWEEN_INTAKES.get())) {
            return FluidStack.EMPTY;
        }

        BlockPos pumpPos = pump.getBlockPos();
        BlockPos below = pumpPos.below();
        ResourceLocation machineId = machineIdOf(pump);
        int drainPercent = FluidCompatModulesConfig.SEAWATER_DRAIN_PERCENT.get();
        ShortfallBehavior shortfall = FluidCompatModulesConfig.SEAWATER_SHORTFALL.get();
        boolean allowThin = FluidCompatModulesConfig.SEAWATER_DRAIN_THIN_WATER.get();
        boolean allowSweep = allowThin && FluidCompatModulesConfig.SWEEP_ENABLED.get();

        List<BlockPos> directSources = ThinFluidPolicy.isPumpableFluidCell(level, below, CONSUMED_FLUID, allowThin)
                ? List.of(below.immutable())
                : List.of();

        int requestedMb = producedSeawater.getAmount();
        int[] totalDrained = {0};
        boolean[] unmanaged = {false};

        long granted = ledger.settle(
                requestedMb,
                requestedMb,
                drainPercent,
                shortfall,
                ask -> probeAvailableLevels(level, below, directSources, allowSweep, service, ask),
                levels -> drainLevels(level, pumpPos, below, machineId, directSources, allowSweep, sweep, levels, totalDrained, unmanaged));

        if (unmanaged[0]) {
            return producedSeawater;
        }

        FluidCompatAttachments.recordIntake(pump, totalDrained[0], granted >= requestedMb, gameTime);
        if (granted <= 0L) {
            return FluidStack.EMPTY;
        }
        return granted >= requestedMb ? producedSeawater : producedSeawater.copyWithAmount((int) granted);
    }

    private static int probeAvailableLevels(
            ServerLevel level,
            BlockPos below,
            List<BlockPos> directSources,
            boolean allowSweep,
            FiniteFluidService service,
            int maxLevels) {
        int available = 0;
        if (!directSources.isEmpty()) {
            available = service.probeAvailable(level, CONSUMED_FLUID, directSources, maxLevels);
            if (available >= maxLevels) {
                return maxLevels;
            }
        }
        if (!allowSweep) {
            return available;
        }
        // read-only disc scan so STOP never drains levels it would hold back
        int reach = Math.min(FluidCompatModulesConfig.SWEEP_REACH.get(), 12);
        return Math.max(available, SeawaterThinWater.countWaterLevelsInReach(level, below, reach, maxLevels));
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
                    new FluidIntakeRequest(level, pumpPos, machineId, CONSUMED_FLUID, maxLevels, directSources));
            if (!direct.managed()) {
                unmanaged[0] = true;
                return maxLevels;
            }
            int drained = Math.max(0, direct.drainedLevels());
            totalDrained[0] += drained;
            return drained;
        }

        FluidSweepResult result = sweep.drainDirectThenSweep(
                level, pumpPos, machineId, CONSUMED_FLUID, maxLevels, directSources, below);
        if (result.status() == Status.UNMANAGED) {
            unmanaged[0] = true;
            return maxLevels;
        }
        int drained = result.drainedLevels();
        if (drained == 0 && result.status() == Status.SEARCHING && directSources.isEmpty()) {
            for (int step = 1; step < MAX_SWEEP_STEPS_PER_CYCLE && result.status() == Status.SEARCHING; step++) {
                result = sweep.sweep(level, pumpPos, machineId, CONSUMED_FLUID, maxLevels, below);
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

    private static ResourceLocation machineIdOf(BlockEntity pump) {
        ResourceLocation key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(pump.getType());
        return key != null ? key : ResourceLocation.fromNamespaceAndPath(FluidCompat.MODID, "unknown_seawater_pump");
    }
}
