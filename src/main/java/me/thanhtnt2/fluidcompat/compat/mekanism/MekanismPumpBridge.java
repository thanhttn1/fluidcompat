package me.thanhtnt2.fluidcompat.compat.mekanism;

import java.util.List;

import me.thanhtnt2.fluidcompat.FluidCompat;
import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.api.FluidCompatTags;
import me.thanhtnt2.fluidcompat.api.FluidIntakeRequest;
import me.thanhtnt2.fluidcompat.api.FluidIntakeResult;
import me.thanhtnt2.fluidcompat.api.sweep.FluidSweepResult;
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
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

public final class MekanismPumpBridge {

    private static final String HOOK_ID = "mekanism.electric_pump";
    private static final String THIN_HOOK_ID = "mekanism.electric_pump_thin";
    private static final int[] PROBE_LAYERS = {0, -1, 1};

    private static final CompatCircuitBreaker BREAKER = CompatCircuitBreaker.create("mekanism_electric_pump", 5);

    private MekanismPumpBridge() {
    }

    public static boolean shouldForceSourceRemoval(Level level, Fluid fluid) {
        if (level.isClientSide() || !FluidCompatApi.isReady()) {
            return false;
        }
        try {
            return isManagedForElectricPump(fluid);
        } catch (RuntimeException | LinkageError error) {
            FluidCompatLog.errorThrottled("mekanism-electric-pump",
                    "Mekanism electric pump hook failed for fluid " + BuiltInRegistries.FLUID.getKey(fluid), error);
            return false;
        }
    }

    // returns null to fall back to vanilla Mekanism, TRUE/FALSE to short-circuit suck(BlockPos, Z, Z)
    public static @Nullable Boolean trySuckManagedCell(
            BlockEntity pump,
            BlockPos pos,
            boolean filter,
            boolean add,
            MekanismPumpState state) {
        if (BREAKER.isTripped()
                || !(pump.getLevel() instanceof ServerLevel level)
                || !FluidCompatApi.isReady()
                || !CompatGate.masterEnabled()
                || !FluidCompatModulesConfig.ELECTRIC_PUMP_ENABLED.get()) {
            return null;
        }
        try {
            return suckCellInsideLevel(pump, level, pos, filter, add, state);
        } catch (Throwable error) {
            BREAKER.recordFailure("Electric Pump cell hook failed at " + pump.getBlockPos().toShortString(), error);
            return null;
        }
    }

    public static boolean tryThinSweep(BlockEntity pump, MekanismPumpState state) {
        if (BREAKER.isTripped()
                || !(pump.getLevel() instanceof ServerLevel level)
                || !FluidCompatApi.isReady()
                || !CompatGate.masterEnabled()
                || !FluidCompatModulesConfig.ELECTRIC_PUMP_ENABLED.get()
                || !FluidCompatModulesConfig.ELECTRIC_PUMP_DRAIN_THIN_WATER.get()
                || !FluidCompatModulesConfig.SWEEP_ENABLED.get()) {
            return false;
        }
        try {
            return sweepInsideLevel(pump, level, state);
        } catch (Throwable error) {
            BREAKER.recordFailure("Electric Pump sweep hook failed at " + pump.getBlockPos().toShortString(), error);
            return false;
        }
    }

    static Fluid displayFluidOf(BlockEntity pump) {
        MekanismPumpAccess access = MekanismPumpAccess.of(pump);
        if (access == null) {
            return Fluids.WATER;
        }
        try {
            FluidStack active = access.activeType(pump);
            if (!active.isEmpty()) {
                return active.getFluid();
            }
            FluidStack tank = access.tankFluid(pump);
            if (!tank.isEmpty()) {
                return tank.getFluid();
            }
        } catch (Throwable ignored) {
        }
        return Fluids.WATER;
    }

    private static @Nullable Boolean suckCellInsideLevel(
            BlockEntity pump,
            ServerLevel level,
            BlockPos pos,
            boolean filter,
            boolean add,
            MekanismPumpState state) throws Throwable {
        if (!level.hasChunkAt(pos)) {
            return Boolean.FALSE;
        }
        BlockState blockState = level.getBlockState(pos);
        // never un-waterlog pipes/transmitters (e.g. BlockTransmitter + Fluidlogged double storage)
        if (!ThinFluidPolicy.isLiquidBlockCell(blockState)) {
            FluidState fs = blockState.getFluidState();
            if (!fs.isEmpty() && isManagedForElectricPump(fs.getType())) {
                return Boolean.FALSE;
            }
            return null;
        }

        FluidState fs = blockState.getFluidState();
        if (fs.isEmpty() || !ThinFluidPolicy.isDrainableLevel(fs.getAmount())) {
            return Boolean.FALSE;
        }
        Fluid fluid = ThinFluidPolicy.normalize(fs.getType());
        if (fluid == null || !isManagedForElectricPump(fluid)) {
            return null;
        }
        boolean allowThin = FluidCompatModulesConfig.ELECTRIC_PUMP_DRAIN_THIN_WATER.get();
        if (!fs.isSource() && !allowThin) {
            return Boolean.FALSE;
        }

        MekanismPumpAccess access = MekanismPumpAccess.of(pump);
        if (access == null) {
            return null;
        }
        long gameTime = level.getGameTime();
        PumpStatistics stats = pump.getData(FluidCompatAttachments.PUMP_STATISTICS.get());
        if (stats.isCoolingDown(gameTime, FluidCompatConfig.MIN_TICKS_BETWEEN_INTAKES.get())) {
            return Boolean.FALSE;
        }

        FluidStack template = access.getOutput(pump, fluid, filter);
        if (template.isEmpty() || !isOutputCompatible(pump, access, template)) {
            return Boolean.FALSE;
        }
        int tankNeeded = access.tankNeeded(pump);
        if (tankNeeded <= 0) {
            return Boolean.FALSE;
        }

        if (CompatMixinState.markHookReached(HOOK_ID)) {
            FluidCompatLog.info("[mekanism] Electric Pump finite hook reached for the first time at "
                    + pump.getBlockPos().toShortString());
        }
        if (!fs.isSource() && CompatMixinState.markHookReached(THIN_HOOK_ID)) {
            FluidCompatLog.info("[mekanism] Electric Pump thin-water drain reached for the first time at "
                    + pump.getBlockPos().toShortString());
        }

        boolean isHeavy = isHeavyWaterOutput(fluid, filter, template);
        state.syncFluid(fluid);
        long roomWaterMb = isHeavy
                ? MekanismPumpState.waterRoomForHeavyWater(tankNeeded, template.getAmount(), state.heavyWaterRemainder())
                : tankNeeded;
        if (roomWaterMb <= 0L) {
            return Boolean.FALSE;
        }
        long requestedWaterMb = Math.min(MekanismPumpState.BUCKET_MB, roomWaterMb);

        BlockPos pumpPos = pump.getBlockPos();
        ResourceLocation machineId = machineIdOf(pump);
        BlockPos immutablePos = pos.immutable();
        int drainPercent = FluidCompatConfig.DRAIN_PERCENT.get();
        int[] totalDrained = {0};
        boolean[] unmanaged = {false};

        long grantedWaterMb = state.ledger().settle(
                requestedWaterMb,
                roomWaterMb,
                drainPercent,
                ShortfallBehavior.SCALE_DOWN,
                null,
                levels -> {
                    FluidIntakeResult res = FluidCompatApi.service().requestIntake(
                            new FluidIntakeRequest(level, pumpPos, machineId, fluid, levels, List.of(immutablePos)));
                    if (!res.managed()) {
                        unmanaged[0] = true;
                        return levels;
                    }
                    int drained = Math.max(0, res.drainedLevels());
                    totalDrained[0] += drained;
                    return drained;
                });

        if (unmanaged[0]) {
            return null;
        }
        return finishOutput(pump, access, state, fluid, template, isHeavy, grantedWaterMb, requestedWaterMb,
                totalDrained[0], immutablePos, add, gameTime);
    }

    private static boolean sweepInsideLevel(BlockEntity pump, ServerLevel level, MekanismPumpState state) throws Throwable {
        MekanismPumpAccess access = MekanismPumpAccess.of(pump);
        if (access == null) {
            return false;
        }
        long gameTime = level.getGameTime();
        PumpStatistics stats = pump.getData(FluidCompatAttachments.PUMP_STATISTICS.get());
        if (stats.isCoolingDown(gameTime, FluidCompatConfig.MIN_TICKS_BETWEEN_INTAKES.get())) {
            return false;
        }
        int tankNeeded = access.tankNeeded(pump);
        if (tankNeeded <= 0) {
            return false;
        }

        boolean filter = access.hasFilterUpgrade(pump);
        BlockPos pumpPos = pump.getBlockPos();
        BlockPos origin = pumpPos.below();
        Fluid preferred = resolvePreferredFluid(pump, access, state, filter);
        if (preferred == null) {
            int reach = Math.min(FluidCompatModulesConfig.SWEEP_REACH.get(), 12);
            preferred = discoverManagedFluidInReach(level, origin, reach, pump, access, filter);
        }
        if (preferred == null || !isManagedForElectricPump(preferred)) {
            return false;
        }

        FluidStack template = access.getOutput(pump, preferred, filter);
        if (template.isEmpty() || !isOutputCompatible(pump, access, template)) {
            return false;
        }
        boolean isHeavy = isHeavyWaterOutput(preferred, filter, template);
        state.syncFluid(preferred);
        long roomWaterMb = isHeavy
                ? MekanismPumpState.waterRoomForHeavyWater(tankNeeded, template.getAmount(), state.heavyWaterRemainder())
                : tankNeeded;
        if (roomWaterMb <= 0L) {
            return false;
        }
        long requestedWaterMb = Math.min(MekanismPumpState.BUCKET_MB, roomWaterMb);
        ResourceLocation machineId = machineIdOf(pump);
        int drainPercent = FluidCompatConfig.DRAIN_PERCENT.get();
        Fluid targetFluid = preferred;
        int[] totalDrained = {0};
        BlockPos[] drainedPos = {origin};

        long grantedWaterMb = state.ledger().settle(
                requestedWaterMb,
                roomWaterMb,
                drainPercent,
                ShortfallBehavior.SCALE_DOWN,
                null,
                levels -> {
                    FluidSweepResult res = state.sweep().sweep(level, pumpPos, machineId, targetFluid, levels, origin);
                    if (res.drained()) {
                        totalDrained[0] += res.drainedLevels();
                        if (res.drainedPos() != null) {
                            drainedPos[0] = res.drainedPos();
                        }
                        return res.drainedLevels();
                    }
                    return 0;
                });

        if (totalDrained[0] <= 0 && grantedWaterMb <= 0L) {
            return false;
        }
        if (CompatMixinState.markHookReached(THIN_HOOK_ID)) {
            FluidCompatLog.info("[mekanism] Electric Pump thin-water sweep reached for the first time at "
                    + pumpPos.toShortString());
        }
        return finishOutput(pump, access, state, targetFluid, template, isHeavy, grantedWaterMb, requestedWaterMb,
                totalDrained[0], drainedPos[0], false, gameTime);
    }

    // read-only discovery so disabled or tank-incompatible fluids are never drained
    private static @Nullable Fluid discoverManagedFluidInReach(
            ServerLevel level,
            BlockPos origin,
            int reach,
            BlockEntity pump,
            MekanismPumpAccess access,
            boolean filter) throws Throwable {
        if (reach <= 0) {
            return null;
        }
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int r2 = reach * reach;
        Fluid lastRejected = null;
        for (int r = 0; r <= reach; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r || dx * dx + dz * dz > r2) {
                        continue;
                    }
                    for (int dy : PROBE_LAYERS) {
                        cursor.set(ox + dx, oy + dy, oz + dz);
                        Fluid candidate = ThinFluidPolicy.finiteLiquidAt(level, cursor, true);
                        if (candidate == null || candidate == lastRejected) {
                            continue;
                        }
                        if (!isManagedForElectricPump(candidate)) {
                            lastRejected = candidate;
                            continue;
                        }
                        FluidStack template = access.getOutput(pump, candidate, filter);
                        if (!template.isEmpty() && isOutputCompatible(pump, access, template)) {
                            return candidate;
                        }
                        lastRejected = candidate;
                    }
                }
            }
        }
        return null;
    }

    private static boolean finishOutput(
            BlockEntity pump,
            MekanismPumpAccess access,
            MekanismPumpState state,
            Fluid sourceFluid,
            FluidStack template,
            boolean isHeavy,
            long grantedWaterMb,
            long requestedWaterMb,
            int drainedLevels,
            BlockPos pos,
            boolean add,
            long gameTime) throws Throwable {
        if (drainedLevels <= 0 && grantedWaterMb <= 0L) {
            return false;
        }
        state.sweep().setLastFluid(sourceFluid);
        long outputMb = isHeavy
                ? state.produceHeavyWater(grantedWaterMb, template.getAmount())
                : grantedWaterMb;
        if (outputMb > 0L) {
            FluidStack stack = isHeavy
                    ? template.copyWithAmount((int) outputMb)
                    : new FluidStack(sourceFluid, (int) outputMb);
            access.suckOutput(pump, stack, pos, add);
        }
        FluidCompatAttachments.recordIntake(pump, drainedLevels, grantedWaterMb >= requestedWaterMb, gameTime);
        return true;
    }

    private static @Nullable Fluid resolvePreferredFluid(
            BlockEntity pump,
            MekanismPumpAccess access,
            MekanismPumpState state,
            boolean filter) throws Throwable {
        FluidStack active = access.activeType(pump);
        if (!active.isEmpty()) {
            return mapOutputStackToWorldFluid(pump, access, active, filter);
        }
        FluidStack inTank = access.tankFluid(pump);
        if (!inTank.isEmpty()) {
            return mapOutputStackToWorldFluid(pump, access, inTank, filter);
        }
        if (state.sweep().lastFluid() != null) {
            return state.sweep().lastFluid();
        }
        if (!FluidCompatModulesConfig.ELECTRIC_PUMP_LAVA.get()
                && !FluidCompatModulesConfig.ELECTRIC_PUMP_TAGGED_FLUIDS.get()
                && FluidCompatModulesConfig.ELECTRIC_PUMP_WATER.get()) {
            return Fluids.WATER;
        }
        return null;
    }

    private static @Nullable Fluid mapOutputStackToWorldFluid(
            BlockEntity pump,
            MekanismPumpAccess access,
            FluidStack stack,
            boolean filter) throws Throwable {
        if (filter) {
            FluidStack heavyTemplate = access.getOutput(pump, Fluids.WATER, true);
            if (!heavyTemplate.isEmpty() && FluidStack.isSameFluidSameComponents(stack, heavyTemplate)) {
                return Fluids.WATER;
            }
        }
        return ThinFluidPolicy.normalize(stack.getFluid());
    }

    private static boolean isOutputCompatible(BlockEntity pump, MekanismPumpAccess access, FluidStack template) throws Throwable {
        FluidStack active = access.activeType(pump);
        if (!active.isEmpty() && !FluidStack.isSameFluidSameComponents(active, template)) {
            return false;
        }
        return access.tankAcceptsFluid(pump, template);
    }

    private static boolean isHeavyWaterOutput(Fluid worldFluid, boolean filter, FluidStack template) {
        return filter && worldFluid.isSame(Fluids.WATER) && !template.getFluid().isSame(Fluids.WATER);
    }

    static boolean isManagedForElectricPump(@Nullable Fluid rawFluid) {
        Fluid fluid = ThinFluidPolicy.normalize(rawFluid);
        if (fluid == null || !CompatGate.masterEnabled() || !FluidCompatModulesConfig.ELECTRIC_PUMP_ENABLED.get()) {
            return false;
        }
        if (!FluidCompatApi.service().isFinite(fluid)) {
            return false;
        }
        if (fluid.is(FluidTags.WATER)) {
            return FluidCompatModulesConfig.ELECTRIC_PUMP_WATER.get();
        }
        if (fluid.is(FluidTags.LAVA)) {
            return FluidCompatModulesConfig.ELECTRIC_PUMP_LAVA.get();
        }
        return fluid.is(FluidCompatTags.MANAGED_FLUIDS) && FluidCompatModulesConfig.ELECTRIC_PUMP_TAGGED_FLUIDS.get();
    }

    private static ResourceLocation machineIdOf(BlockEntity pump) {
        ResourceLocation key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(pump.getType());
        return key != null ? key : ResourceLocation.fromNamespaceAndPath(FluidCompat.MODID, "mekanism_electric_pump");
    }
}
