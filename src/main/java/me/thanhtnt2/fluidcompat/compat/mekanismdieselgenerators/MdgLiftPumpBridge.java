package me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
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
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

public final class MdgLiftPumpBridge {

    private static final String HOOK_ID = "mekanism_diesel_generators.lift_pump";
    private static final int DRY_RECHECK_TICKS = 20;

    private static final CompatCircuitBreaker BREAKER =
            CompatCircuitBreaker.create("mekanism_diesel_generators_lift", 5);

    private static volatile VarHandle controllerTypeHandle;
    private static volatile boolean typeLookupFailed;

    private MdgLiftPumpBridge() {
    }

    public static FluidState fluidStateForSeaBelow(
            BlockEntity controller,
            Level level,
            BlockPos intakePos,
            MdgPumpState state) {
        if (BREAKER.isTripped()
                || !(level instanceof ServerLevel serverLevel)
                || !FluidCompatApi.isReady()
                || !CompatGate.masterEnabled()
                || !FluidCompatModulesConfig.MDG_FINITE_LIFT_PUMP.get()
                || !FluidCompatApi.service().isFinite(Fluids.WATER)) {
            return level.getFluidState(intakePos);
        }
        try {
            BlockState blockState = serverLevel.getBlockState(intakePos);
            if (ThinFluidPolicy.isPumpableFluidCell(serverLevel, intakePos, Fluids.WATER, true)) {
                state.setDryCooldown(0);
                return Fluids.WATER.defaultFluidState();
            }
            if (blockState.isAir()) {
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
            BREAKER.recordFailure("OFS_LIFT_PUMP seaBelow check failed at " + controller.getBlockPos().toShortString(), error);
            return level.getFluidState(intakePos);
        }
    }

    public static FluidStack payForLiftSeawater(
            BlockEntity controller,
            @Nullable BlockPos intakePos,
            MdgPumpState state,
            FluidStack requested,
            int roomMb) {
        if (BREAKER.isTripped() || requested.isEmpty() || !FluidCompatApi.isReady()) {
            return requested;
        }
        try {
            return payInsideLevel(controller, intakePos, state, requested, roomMb);
        } catch (RuntimeException | LinkageError error) {
            BREAKER.recordFailure("OFS_LIFT_PUMP charge failed at " + controller.getBlockPos().toShortString(), error);
            return requested;
        }
    }

    static boolean isLiftPumpBlockEntity(BlockEntity blockEntity) {
        if (blockEntity == null
                || !MekanismDieselGeneratorsCompatModule.CONTROLLER_CLASS.equals(blockEntity.getClass().getName())) {
            return false;
        }
        VarHandle handle = resolveTypeHandle(blockEntity.getClass());
        if (handle == null) {
            return false;
        }
        Object machineType = handle.get(blockEntity);
        return machineType instanceof Enum<?> e && "OFS_LIFT_PUMP".equals(e.name());
    }

    private static FluidStack payInsideLevel(
            BlockEntity controller,
            @Nullable BlockPos intakePos,
            MdgPumpState state,
            FluidStack requested,
            int roomMb) {
        if (!CompatGate.masterEnabled()
                || !FluidCompatModulesConfig.MDG_FINITE_LIFT_PUMP.get()
                || !(controller.getLevel() instanceof ServerLevel level)) {
            return requested;
        }
        if (roomMb <= 0) {
            return FluidStack.EMPTY;
        }
        FiniteFluidService service = FluidCompatApi.service();
        if (!service.isFinite(Fluids.WATER)) {
            return requested;
        }
        if (intakePos == null) {
            return requested;
        }
        if (CompatMixinState.markHookReached(HOOK_ID)) {
            FluidCompatLog.info("[mekanism_diesel_generators] OFS_LIFT_PUMP finite hook reached for the first time at "
                    + controller.getBlockPos().toShortString());
        }

        long gameTime = level.getGameTime();
        PumpStatistics stats = controller.getData(FluidCompatAttachments.PUMP_STATISTICS.get());
        if (stats.isCoolingDown(gameTime, FluidCompatConfig.MIN_TICKS_BETWEEN_INTAKES.get())) {
            return FluidStack.EMPTY;
        }

        BlockPos machinePos = controller.getBlockPos();
        ResourceLocation machineId = machineIdOf(controller);
        boolean allowSweep = FluidCompatModulesConfig.SWEEP_ENABLED.get();
        List<BlockPos> directSources = ThinFluidPolicy.isPumpableFluidCell(level, intakePos, Fluids.WATER, true)
                ? List.of(intakePos)
                : List.of();
        int drainPercent = FluidCompatConfig.DRAIN_PERCENT.get();
        int wanted = requested.getAmount();
        int targetMb = Math.min(wanted, roomMb);

        int[] totalDrained = {0};
        boolean[] unmanaged = {false};
        boolean[] dryPass = {false};

        long granted = state.ledger().settle(
                wanted,
                roomMb,
                drainPercent,
                ShortfallBehavior.SCALE_DOWN,
                null,
                levels -> drainLevels(
                        level, machinePos, intakePos, machineId, directSources, allowSweep, state, levels,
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
            FluidCompatAttachments.recordIntake(controller, totalDrained[0], granted >= targetMb, gameTime);
        }
        if (granted <= 0L) {
            return FluidStack.EMPTY;
        }
        return granted >= wanted ? requested : requested.copyWithAmount((int) granted);
    }

    private static int drainLevels(
            ServerLevel level,
            BlockPos machinePos,
            BlockPos intakePos,
            ResourceLocation machineId,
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
                    new FluidIntakeRequest(level, machinePos, machineId, Fluids.WATER, maxLevels, directSources));
            if (!direct.managed()) {
                unmanaged[0] = true;
                return maxLevels;
            }
            int drained = Math.max(0, direct.drainedLevels());
            totalDrained[0] += drained;
            return drained;
        }
        FluidSweepResult result = state.sweep().drainDirectThenSweep(
                level, machinePos, machineId, Fluids.WATER, maxLevels, directSources, intakePos);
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

    private static VarHandle resolveTypeHandle(Class<?> controllerClass) {
        if (typeLookupFailed) {
            return null;
        }
        VarHandle ready = controllerTypeHandle;
        if (ready != null) {
            return ready;
        }
        try {
            Field typeField = controllerClass.getField("type");
            ready = MethodHandles.privateLookupIn(typeField.getDeclaringClass(), MethodHandles.lookup())
                    .unreflectVarHandle(typeField);
            controllerTypeHandle = ready;
            return ready;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            typeLookupFailed = true;
            return null;
        }
    }

    private static ResourceLocation machineIdOf(BlockEntity controller) {
        ResourceLocation key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(controller.getType());
        return key != null ? key : ResourceLocation.fromNamespaceAndPath(FluidCompat.MODID, "mdg_ofs_lift_pump");
    }
}
