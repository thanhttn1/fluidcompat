package me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators;

import java.util.List;

import me.thanhtnt2.fluidcompat.FluidCompat;
import me.thanhtnt2.fluidcompat.api.FiniteFluidService;
import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.api.FluidIntakeRequest;
import me.thanhtnt2.fluidcompat.api.FluidIntakeResult;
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
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

public final class MdgPumpBridge {

    private static final String HOOK_ID = "mekanism_diesel_generators.aux_pump";
    private static final String THIN_HOOK_ID = "mekanism_diesel_generators.aux_thin";
    private static final int DRY_RECHECK_TICKS = 20;

    private static final CompatCircuitBreaker BREAKER =
            CompatCircuitBreaker.create("mekanism_diesel_generators", 5);

    private MdgPumpBridge() {
    }

    public static FluidState fluidStateForDraw(
            BlockEntity pump,
            Level level,
            BlockPos inletCell,
            MdgPumpState state) {
        if (BREAKER.isTripped()
                || !(level instanceof ServerLevel serverLevel)
                || !FluidCompatApi.isReady()
                || !CompatGate.masterEnabled()
                || !FluidCompatModulesConfig.MDG_PUMPS_ENABLED.get()
                || !FluidCompatApi.service().isFinite(Fluids.WATER)) {
            return level.getFluidState(inletCell);
        }
        try {
            BlockState blockState = serverLevel.getBlockState(inletCell);
            if (ThinFluidPolicy.isLiquidBlockCell(blockState)) {
                FluidState fs = blockState.getFluidState();
                if (fs.isSource() && fs.getType() == Fluids.WATER) {
                    state.setDryCooldown(0);
                    return fs;
                }
                if (FluidCompatModulesConfig.MDG_PUMPS_DRAIN_THIN_WATER.get()
                        && ThinFluidPolicy.isThinState(fs, Fluids.WATER)) {
                    state.setDryCooldown(0);
                    if (CompatMixinState.markHookReached(THIN_HOOK_ID)) {
                        FluidCompatLog.info("[mekanism_diesel_generators] AuxDrive pump thin-water drain reached at "
                                + pump.getBlockPos().toShortString());
                    }
                    return Fluids.WATER.defaultFluidState();
                }
                return fs;
            }
            // air at inlet: flush paid credit or trigger sweep fallback; non-air pipes/tanks fall through to MDG pipe/cap branch
            if (blockState.isAir() && FluidCompatModulesConfig.MDG_PUMPS_DRAIN_THIN_WATER.get()) {
                int drainPercent = FluidCompatConfig.DRAIN_PERCENT.get();
                if (state.ledger().creditMillibuckets(drainPercent) > 0L) {
                    return Fluids.WATER.defaultFluidState();
                }
                if (FluidCompatModulesConfig.SWEEP_ENABLED.get() && !state.consumeDryCooldown()) {
                    return Fluids.WATER.defaultFluidState();
                }
            }
            return Fluids.EMPTY.defaultFluidState();
        } catch (RuntimeException | LinkageError error) {
            BREAKER.recordFailure("AuxDrive inlet check failed at " + pump.getBlockPos().toShortString(), error);
            return level.getFluidState(inletCell);
        }
    }

    public static FluidStack payForDrawnWater(
            BlockEntity pump,
            @Nullable BlockPos inletCell,
            MdgPumpState state,
            FluidStack requested) {
        if (BREAKER.isTripped() || requested.isEmpty() || !FluidCompatApi.isReady()) {
            return requested;
        }
        try {
            return payInsideLevel(pump, inletCell, state, requested);
        } catch (RuntimeException | LinkageError error) {
            BREAKER.recordFailure("AuxDrive pump hook failed at " + pump.getBlockPos().toShortString(), error);
            return requested;
        }
    }

    private static FluidStack payInsideLevel(
            BlockEntity pump,
            @Nullable BlockPos inletCell,
            MdgPumpState state,
            FluidStack requested) {
        if (!CompatGate.masterEnabled()
                || !FluidCompatModulesConfig.MDG_PUMPS_ENABLED.get()
                || !(pump.getLevel() instanceof ServerLevel level)) {
            return requested;
        }
        Fluid fluid = ThinFluidPolicy.normalize(requested.getFluid());
        FiniteFluidService service = FluidCompatApi.service();
        if (fluid == null || !service.isFinite(fluid)) {
            return requested;
        }
        if (inletCell == null) {
            FluidCompatLog.errorThrottled("mdg-pump-inlet",
                    "MDG pump hook missing inlet cell at " + pump.getBlockPos().toShortString(),
                    new IllegalStateException("inlet cell not captured"));
            return requested;
        }
        if (CompatMixinState.markHookReached(HOOK_ID)) {
            FluidCompatLog.info("[mekanism_diesel_generators] AuxDrive pump hook reached for the first time at "
                    + pump.getBlockPos().toShortString());
        }

        long gameTime = level.getGameTime();
        PumpStatistics stats = pump.getData(FluidCompatAttachments.PUMP_STATISTICS.get());
        if (stats.isCoolingDown(gameTime, FluidCompatConfig.MIN_TICKS_BETWEEN_INTAKES.get())) {
            return FluidStack.EMPTY;
        }

        BlockPos pumpPos = pump.getBlockPos();
        ResourceLocation machineId = machineIdOf(pump);
        boolean allowThin = FluidCompatModulesConfig.MDG_PUMPS_DRAIN_THIN_WATER.get();
        boolean allowSweep = allowThin && FluidCompatModulesConfig.SWEEP_ENABLED.get();
        List<BlockPos> directSources = ThinFluidPolicy.isPumpableFluidCell(level, inletCell, fluid, allowThin)
                ? List.of(inletCell)
                : List.of();
        int drainPercent = FluidCompatConfig.DRAIN_PERCENT.get();
        int wanted = requested.getAmount();

        int[] totalDrained = {0};
        boolean[] unmanaged = {false};
        boolean[] dryPass = {false};

        long granted = state.ledger().settle(
                wanted,
                wanted,
                drainPercent,
                ShortfallBehavior.SCALE_DOWN,
                null,
                levels -> drainLevels(
                        level, pumpPos, inletCell, machineId, fluid, directSources, allowSweep, state, levels,
                        totalDrained, unmanaged, dryPass));

        if (unmanaged[0]) {
            return requested;
        }
        if (dryPass[0] && totalDrained[0] == 0 && granted == 0L) {
            state.setDryCooldown(DRY_RECHECK_TICKS);
        } else if (totalDrained[0] > 0) {
            state.setDryCooldown(0);
        }

        if (totalDrained[0] > 0 || granted > 0L || !directSources.isEmpty()) {
            FluidCompatAttachments.recordIntake(pump, totalDrained[0], granted >= wanted, gameTime);
        }
        if (granted <= 0L) {
            return FluidStack.EMPTY;
        }
        return granted >= wanted ? requested : requested.copyWithAmount((int) granted);
    }

    private static int drainLevels(
            ServerLevel level,
            BlockPos pumpPos,
            BlockPos inletCell,
            ResourceLocation machineId,
            Fluid fluid,
            List<BlockPos> directSources,
            boolean allowSweep,
            MdgPumpState state,
            int maxLevels,
            int[] totalDrained,
            boolean[] unmanaged,
            boolean[] dryPass) {
        if (!allowSweep) {
            if (directSources.isEmpty()) {
                return 0;
            }
            FluidIntakeResult direct = FluidCompatApi.service().requestIntake(
                    new FluidIntakeRequest(level, pumpPos, machineId, fluid, maxLevels, directSources));
            if (!direct.managed()) {
                unmanaged[0] = true;
                return maxLevels;
            }
            int drained = Math.max(0, direct.drainedLevels());
            totalDrained[0] += drained;
            return drained;
        }

        FluidSweepResult result = state.sweep().drainDirectThenSweep(
                level, pumpPos, machineId, fluid, maxLevels, directSources, inletCell);
        if (result.status() == Status.UNMANAGED) {
            unmanaged[0] = true;
            return maxLevels;
        }
        if (result.shouldBackOff()) {
            dryPass[0] = true;
        }
        int drained = result.drainedLevels();
        totalDrained[0] += drained;
        return drained;
    }

    private static ResourceLocation machineIdOf(BlockEntity pump) {
        ResourceLocation key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(pump.getType());
        return key != null ? key : ResourceLocation.fromNamespaceAndPath(FluidCompat.MODID, "unknown_pump");
    }
}
