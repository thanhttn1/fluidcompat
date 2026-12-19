package me.thanhtnt2.fluidcompat.compat.pneumaticcraft;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.util.List;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.api.FluidIntakeRequest;
import me.thanhtnt2.fluidcompat.api.accounting.FluidCreditLedger;
import me.thanhtnt2.fluidcompat.api.sweep.FluidSweepResult;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.CompatGate;
import me.thanhtnt2.fluidcompat.config.FluidCompatConfig;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.core.FluidCompatAttachments;
import me.thanhtnt2.fluidcompat.core.compat.CompatCircuitBreaker;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.IFluidTank;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.jetbrains.annotations.Nullable;

public final class PneumaticGasLiftBridge {

    private static final String HOOK_ID = "pneumaticcraft.gas_lift.thin";
    private static final CompatCircuitBreaker BREAKER = CompatCircuitBreaker.create("pneumaticcraft.gas_lift", 5);

    private static volatile @Nullable GasLiftAccess cachedAccess;
    private static volatile boolean accessAttempted;

    private PneumaticGasLiftBridge() {
    }

    public static boolean afterSuckLiquid(BlockEntity lift, PneumaticGasLiftState state, boolean vanillaResult) {
        if (BREAKER.isTripped() || !(lift.getLevel() instanceof ServerLevel level) || !FluidCompatApi.isReady()) {
            return vanillaResult;
        }
        if (!CompatGate.masterEnabled()
                || !FluidCompatModulesConfig.PNC_PICKUP_ENABLED.get()
                || !FluidCompatModulesConfig.PNC_GAS_LIFT_THIN_WATER.get()) {
            return vanillaResult;
        }
        try {
            return handle(level, lift, state, vanillaResult);
        } catch (Throwable error) {
            BREAKER.recordFailure("Gas Lift thin-fluid sweep failed at " + lift.getBlockPos().toShortString(), error);
            return vanillaResult;
        }
    }

    private static boolean handle(
            ServerLevel level, BlockEntity lift, PneumaticGasLiftState state, boolean vanillaResult) throws Throwable {
        GasLiftAccess access = accessOf(lift);
        if (access == null || access.isRetracting(lift)) {
            return vanillaResult;
        }
        IFluidTank tank = access.tank(lift);
        if (tank == null) {
            return vanillaResult;
        }

        int depth = access.currentDepth(lift);
        if (depth != state.lastDepth()) {
            state.resetForDepth(depth);
        }

        // vanilla already pumped a full source block: record fluid & depth for when sources run out
        if (access.isPumping(lift)) {
            Fluid inTank = !tank.getFluid().isEmpty() ? ThinFluidPolicy.normalize(tank.getFluid().getFluid()) : null;
            state.markFluidSeen(depth, inTank);
            return true;
        }

        BlockPos headPos = lift.getBlockPos().relative(Direction.DOWN, depth + 1);
        Fluid atHead = ThinFluidPolicy.finiteLiquidAt(level, headPos, true);
        Fluid inTank = !tank.getFluid().isEmpty() ? ThinFluidPolicy.normalize(tank.getFluid().getFluid()) : null;
        if (inTank != null && !FluidCompatApi.service().isFinite(inTank)) {
            return vanillaResult;
        }
        if (atHead != null) {
            state.markFluidSeen(depth, atHead);
        }

        // if headPos is empty and no finite lake was active at this depth, let tryDigDown() dig immediately
        if (!vanillaResult && !state.sawFluidAt(depth)) {
            return false;
        }

        boolean canSweep = FluidCompatModulesConfig.SWEEP_ENABLED.get();
        if (atHead == null && !canSweep) {
            return !level.getFluidState(headPos).isEmpty() && vanillaResult;
        }

        @Nullable Fluid preferred = inTank != null
                ? inTank
                : (atHead != null ? atHead : (state.sweep().lastFluid() != null ? state.sweep().lastFluid() : state.ledgerFluid()));
        int roomMb = preferred != null
                ? tank.fill(new FluidStack(preferred, 1000), FluidAction.SIMULATE)
                : Math.min(1000, Math.max(0, tank.getCapacity() - tank.getFluidAmount()));
        if (roomMb < FluidCompatApi.MILLIBUCKETS_PER_LEVEL) {
            // tank full or incompatible fluid: hold depth instead of digging past the lake
            return true;
        }

        BlockPos machinePos = lift.getBlockPos();
        ResourceLocation machineId = machineIdOf(lift);
        int drainPercent = FluidCompatConfig.DRAIN_PERCENT.get();
        FluidSweepResult.Status[] lastStatus = {FluidSweepResult.Status.NOTHING_FOUND};
        Fluid[] matched = {preferred};
        int[] drainedLevels = {0};

        long grantedMb;
        if (preferred != null) {
            state.syncLedgerFluid(preferred);
            Fluid finalAtHead = atHead != null && atHead.isSame(preferred) ? atHead : null;
            grantedMb = state.ledger().settle(Math.min(1000, roomMb), roomMb, drainPercent, levels -> {
                FluidSweepResult res;
                if (finalAtHead != null && canSweep) {
                    res = state.sweep().drainDirectThenSweep(
                            level, machinePos, machineId, preferred, levels, List.of(headPos), headPos);
                } else if (finalAtHead != null) {
                    var direct = FluidCompatApi.service().requestIntake(
                            new FluidIntakeRequest(level, machinePos, machineId, preferred, levels, List.of(headPos)));
                    res = !direct.managed()
                            ? FluidSweepResult.of(FluidSweepResult.Status.UNMANAGED)
                            : (direct.drainedLevels() > 0
                                    ? FluidSweepResult.drained(direct.drainedLevels(), preferred, headPos)
                                    : FluidSweepResult.of(FluidSweepResult.Status.NOTHING_FOUND));
                } else {
                    res = state.sweep().sweep(level, machinePos, machineId, preferred, levels, headPos);
                }
                lastStatus[0] = res.status();
                if (!res.drained()) {
                    return 0;
                }
                if (res.matchedFluid() != null) {
                    matched[0] = ThinFluidPolicy.normalize(res.matchedFluid());
                }
                drainedLevels[0] += res.drainedLevels();
                return res.drainedLevels();
            });
        } else {
            int askLevels = Math.max(1, (int) Math.ceilDiv(
                    (long) Math.min(1000, roomMb) * drainPercent, FluidCreditLedger.SCALED_PER_LEVEL));
            FluidSweepResult res = state.sweep().sweep(level, machinePos, machineId, null, askLevels, headPos);
            lastStatus[0] = res.status();
            if (!res.drained() || res.matchedFluid() == null) {
                return finishIdle(level, headPos, state, depth, lastStatus[0], vanillaResult);
            }
            Fluid discovered = ThinFluidPolicy.normalize(res.matchedFluid());
            if (discovered == null) {
                return finishIdle(level, headPos, state, depth, lastStatus[0], vanillaResult);
            }
            matched[0] = discovered;
            drainedLevels[0] = res.drainedLevels();
            state.syncLedgerFluid(discovered);
            int actualRoom = tank.fill(new FluidStack(discovered, 1000), FluidAction.SIMULATE);
            state.ledger().setCreditScaled(state.ledger().creditScaled()
                    + (long) res.drainedLevels() * FluidCreditLedger.SCALED_PER_LEVEL);
            grantedMb = state.ledger().settle(Math.min(1000, actualRoom), actualRoom, drainPercent, ignored -> 0);
        }

        if (grantedMb > 0 && matched[0] != null) {
            int filled = tank.fill(new FluidStack(matched[0], (int) grantedMb), FluidAction.EXECUTE);
            if (filled < grantedMb) {
                state.ledger().setCreditScaled(state.ledger().creditScaled() + (grantedMb - filled) * drainPercent);
            }
            if (filled > 0) {
                int airCost = Math.max(1, (int) Math.round(100.0 * filled / 1000.0));
                access.addAir(lift, -airCost);
                access.setStatusPumping(lift);
                if (drainedLevels[0] > 0) {
                    FluidCompatAttachments.recordIntake(lift, drainedLevels[0], true, level.getGameTime());
                }
                if (CompatMixinState.markHookReached(HOOK_ID)) {
                    FluidCompatLog.info("[pneumaticcraft] Gas Lift drained thin fluid at {}", machinePos.toShortString());
                }
                return true;
            }
        }
        return finishIdle(level, headPos, state, depth, lastStatus[0], vanillaResult);
    }

    private static boolean finishIdle(
            ServerLevel level,
            BlockPos headPos,
            PneumaticGasLiftState state,
            int depth,
            FluidSweepResult.Status status,
            boolean vanillaResult) {
        if (status == FluidSweepResult.Status.SEARCHING || status == FluidSweepResult.Status.THROTTLED) {
            return true;
        }
        if (level.getFluidState(headPos).isEmpty()) {
            state.clearFluidSeen(depth);
            return false;
        }
        return vanillaResult;
    }

    private static @Nullable GasLiftAccess accessOf(BlockEntity lift) {
        if (!accessAttempted) {
            resolveAccess(lift.getClass());
        }
        return cachedAccess;
    }

    private static synchronized void resolveAccess(Class<?> liftClass) {
        if (accessAttempted) {
            return;
        }
        try {
            MethodHandles.Lookup pub = MethodHandles.publicLookup();
            MethodHandles.Lookup caller = MethodHandles.lookup();

            Field depthF = findField(liftClass, "currentDepth");
            Field modeF = findField(liftClass, "pumpMode");
            Field statusF = findField(liftClass, "status");

            VarHandle depthVh = MethodHandles.privateLookupIn(depthF.getDeclaringClass(), caller).unreflectVarHandle(depthF);
            VarHandle modeVh = MethodHandles.privateLookupIn(modeF.getDeclaringClass(), caller).unreflectVarHandle(modeF);
            VarHandle statusVh = MethodHandles.privateLookupIn(statusF.getDeclaringClass(), caller).unreflectVarHandle(statusF);

            MethodHandle getTank = pub.findVirtual(liftClass, "getTank", MethodType.methodType(IFluidTank.class))
                    .asType(MethodType.methodType(IFluidTank.class, Object.class));
            MethodHandle addAir = pub.findVirtual(liftClass, "addAir", MethodType.methodType(void.class, int.class))
                    .asType(MethodType.methodType(void.class, Object.class, int.class));

            @SuppressWarnings({"unchecked", "rawtypes"})
            Object statusPumping = Enum.valueOf((Class<? extends Enum>) statusF.getType(), "PUMPING");
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object modeRetract = Enum.valueOf((Class<? extends Enum>) modeF.getType(), "RETRACT");

            cachedAccess = new GasLiftAccess(depthVh, modeVh, statusVh, getTank, addAir, statusPumping, modeRetract);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            FluidCompatLog.warn("[pneumaticcraft] Gas Lift thin-fluid access unavailable: {}", error.toString());
            cachedAccess = null;
        } finally {
            accessAttempted = true;
        }
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> cur = type; cur != null; cur = cur.getSuperclass()) {
            try {
                return cur.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static ResourceLocation machineIdOf(BlockEntity lift) {
        ResourceLocation key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(lift.getType());
        return key != null ? key : ResourceLocation.fromNamespaceAndPath("pneumaticcraft", "gas_lift");
    }

    private record GasLiftAccess(
            VarHandle currentDepth,
            VarHandle pumpMode,
            VarHandle status,
            MethodHandle getTank,
            MethodHandle addAir,
            Object statusPumping,
            Object modeRetract) {

        int currentDepth(BlockEntity lift) {
            return (int) currentDepth.get(lift);
        }

        boolean isRetracting(BlockEntity lift) {
            return pumpMode.get(lift) == modeRetract;
        }

        boolean isPumping(BlockEntity lift) {
            return status.get(lift) == statusPumping;
        }

        void setStatusPumping(BlockEntity lift) {
            status.set(lift, statusPumping);
        }

        @Nullable IFluidTank tank(BlockEntity lift) throws Throwable {
            return (IFluidTank) getTank.invokeExact((Object) lift);
        }

        void addAir(BlockEntity lift, int amount) throws Throwable {
            addAir.invokeExact((Object) lift, amount);
        }
    }
}
