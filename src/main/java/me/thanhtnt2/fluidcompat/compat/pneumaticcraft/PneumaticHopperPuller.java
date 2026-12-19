package me.thanhtnt2.fluidcompat.compat.pneumaticcraft;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import java.util.function.Supplier;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.api.FluidIntakeRequest;
import me.thanhtnt2.fluidcompat.api.sweep.FluidSweepResult;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.CompatGate;
import me.thanhtnt2.fluidcompat.config.FluidCompatConfig;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.core.FluidCompatAttachments;
import me.thanhtnt2.fluidcompat.core.balance.AutoBalance;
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
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.jetbrains.annotations.Nullable;

public final class PneumaticHopperPuller {

    private static final String HOOK_ID = "pneumaticcraft.hopper.pull";
    private static final String MOD_UPGRADES_CLASS = "me.desht.pneumaticcraft.common.upgrades.ModUpgrades";
    private static final String PNC_UPGRADE_CLASS = "me.desht.pneumaticcraft.api.upgrade.PNCUpgrade";
    private static final int[] PROBE_Y_OFFSETS = {0, -1, 1};

    private static final CompatCircuitBreaker BREAKER = CompatCircuitBreaker.create("pneumaticcraft.hopper", 5);

    private static final ClassValue<MethodHandle> INPUT_GETTER = new ClassValue<>() {
        @Override
        protected @Nullable MethodHandle computeValue(Class<?> type) {
            return findDirectionGetter(type, "getInputDirection");
        }
    };
    private static final ClassValue<MethodHandle> OUTPUT_GETTER = new ClassValue<>() {
        @Override
        protected @Nullable MethodHandle computeValue(Class<?> type) {
            return findDirectionGetter(type, "getRotation");
        }
    };
    private static final ClassValue<MethodHandle> DISPENSER_UPGRADE_GETTER = new ClassValue<>() {
        @Override
        protected @Nullable MethodHandle computeValue(Class<?> type) {
            return buildDispenserUpgradeGetter(type);
        }
    };

    private PneumaticHopperPuller() {
    }

    public static boolean tryPullLeftover(BlockEntity hopper, PneumaticHopperState state, int rateUnits) {
        if (BREAKER.isTripped() || !(hopper.getLevel() instanceof ServerLevel level) || !FluidCompatApi.isReady()) {
            return false;
        }
        try {
            return pull(level, hopper, state, rateUnits);
        } catch (Throwable error) {
            BREAKER.recordFailure("Liquid Hopper leftover pull failed at " + hopper.getBlockPos().toShortString(), error);
            return false;
        }
    }

    private static boolean pull(ServerLevel level, BlockEntity hopper, PneumaticHopperState state, int rateUnits)
            throws Throwable {
        if (!CompatGate.masterEnabled() || !FluidCompatModulesConfig.PNC_LEFTOVER_WATER.get()) {
            return false;
        }
        HopperPullSettings settings = settingsOf(hopper);
        long now = level.getGameTime();
        if (!settings.enabled() || now < settings.nextAttemptGameTime() || now < state.idleUntil()) {
            return false;
        }

        Direction input = directionOf(INPUT_GETTER.get(hopper.getClass()), hopper);
        Direction output = directionOf(OUTPUT_GETTER.get(hopper.getClass()), hopper);
        if (input == null || output == null) {
            return false;
        }

        boolean hasUpgrade = hasDispenserUpgrade(hopper);
        if (!hasUpgrade && !FluidCompatModulesConfig.PNC_LEFTOVER_WITHOUT_UPGRADE.get()) {
            return false;
        }

        BlockPos hopperPos = hopper.getBlockPos();
        BlockPos inputPos = hopperPos.relative(input);
        IFluidHandler hopperTank = level.getCapability(Capabilities.FluidHandler.BLOCK, hopperPos, input);
        if (hopperTank == null) {
            return false;
        }

        Fluid directFluid = ThinFluidPolicy.finiteLiquidAt(level, inputPos, true);
        int directLevels = directFluid != null ? ThinFluidPolicy.liquidLevelsAt(level, inputPos, directFluid) : 0;
        if (!hasUpgrade && directLevels >= FluidCompatApi.LEVELS_PER_BUCKET) {
            // without Dispenser Upgrade never pull full source blocks
            directFluid = null;
            directLevels = 0;
        }

        Fluid tankFluid = firstTankFluid(hopperTank);
        if (tankFluid != null && !FluidCompatApi.service().isFinite(tankFluid)) {
            return false;
        }
        if (directFluid != null && tankFluid != null && !directFluid.isSame(tankFluid)) {
            directFluid = null;
            directLevels = 0;
        }

        boolean canSweep = FluidCompatModulesConfig.SWEEP_ENABLED.get() && hasUpgrade;
        if (directFluid == null && !canSweep) {
            idleFor(level, state);
            return false;
        }

        int requestedMb = Math.max(100, Math.max(1, rateUnits) * 100);
        @Nullable Fluid preferred = tankFluid != null
                ? tankFluid
                : (directFluid != null ? directFluid : (state.sweep().lastFluid() != null ? state.sweep().lastFluid() : state.ledgerFluid()));

        // when fluid is unknown, read-only probe first so we verify tank + connected output BEFORE draining a drop
        if (preferred == null) {
            preferred = probeAcceptableFluid(level, hopperPos, inputPos, output, hopperTank, requestedMb);
            if (preferred == null) {
                idleFor(level, state);
                return false;
            }
        }

        int roomMb = hopperTank.fill(new FluidStack(preferred, requestedMb), FluidAction.SIMULATE);
        if (roomMb <= 0) {
            return false;
        }
        if (!hasConnectedOutput(level, hopperPos, output, preferred)) {
            return false;
        }

        state.syncLedgerFluid(preferred);
        ResourceLocation machineId = machineIdOf(hopper);
        int drainPercent = FluidCompatConfig.DRAIN_PERCENT.get();
        FluidSweepResult.Status[] lastStatus = {FluidSweepResult.Status.NOTHING_FOUND};
        int[] drainedLevels = {0};

        int maxMb = hasUpgrade ? requestedMb : Math.min(requestedMb, directLevels * FluidCompatApi.MILLIBUCKETS_PER_LEVEL);
        Fluid targetFluid = preferred;
        Fluid finalDirect = directFluid != null && directFluid.isSame(targetFluid) ? directFluid : null;

        long grantedMb = state.ledger().settle(maxMb, roomMb, drainPercent, levels -> {
            FluidSweepResult res;
            if (finalDirect != null && canSweep) {
                res = state.sweep().drainDirectThenSweep(
                        level, hopperPos, machineId, targetFluid, levels, List.of(inputPos), inputPos);
            } else if (finalDirect != null) {
                res = drainSingle(level, hopperPos, machineId, targetFluid, levels, inputPos);
            } else {
                res = state.sweep().sweep(level, hopperPos, machineId, targetFluid, levels, inputPos);
            }
            lastStatus[0] = res.status();
            if (!res.drained()) {
                return 0;
            }
            drainedLevels[0] += res.drainedLevels();
            return res.drainedLevels();
        });

        if (grantedMb <= 0) {
            if (lastStatus[0] == FluidSweepResult.Status.NOTHING_FOUND) {
                idleFor(level, state);
            }
            return false;
        }

        int filled = hopperTank.fill(new FluidStack(targetFluid, (int) grantedMb), FluidAction.EXECUTE);
        if (filled < grantedMb) {
            state.ledger().setCreditScaled(state.ledger().creditScaled() + (grantedMb - filled) * drainPercent);
        }
        if (filled <= 0) {
            return false;
        }
        state.sweep().setLastFluid(targetFluid);
        if (drainedLevels[0] > 0) {
            FluidCompatAttachments.recordIntake(hopper, drainedLevels[0], true, now);
        }
        if (CompatMixinState.markHookReached(HOOK_ID)) {
            FluidCompatLog.info("[pneumaticcraft] Liquid Hopper pulled finite fluid at {}", hopperPos.toShortString());
        }
        return true;
    }

    private static @Nullable Fluid probeAcceptableFluid(
            ServerLevel level,
            BlockPos hopperPos,
            BlockPos origin,
            Direction output,
            IFluidHandler hopperTank,
            int requestedMb) {
        int reach = Math.max(1, FluidCompatModulesConfig.SWEEP_REACH.get());
        int maxCells = Math.max(16, FluidCompatModulesConfig.SWEEP_SCAN_CELLS_PER_CALL.get());
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();

        int checked = 0;
        for (int dy : PROBE_Y_OFFSETS) {
            probe.set(origin.getX(), origin.getY() + dy, origin.getZ());
            Fluid candidate = checkProbeCell(level, probe, hopperPos, output, hopperTank, requestedMb);
            if (candidate != null) {
                return candidate;
            }
        }
        int reachSq = reach * reach;
        for (int r = 1; r <= reach && checked < maxCells; r++) {
            for (int dx = -r; dx <= r && checked < maxCells; dx++) {
                for (int dz = -r; dz <= r && checked < maxCells; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r || dx * dx + dz * dz > reachSq) {
                        continue;
                    }
                    for (int dy : PROBE_Y_OFFSETS) {
                        if (checked++ >= maxCells) {
                            break;
                        }
                        probe.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                        Fluid candidate = checkProbeCell(level, probe, hopperPos, output, hopperTank, requestedMb);
                        if (candidate != null) {
                            return candidate;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static @Nullable Fluid checkProbeCell(
            ServerLevel level,
            BlockPos pos,
            BlockPos hopperPos,
            Direction output,
            IFluidHandler hopperTank,
            int requestedMb) {
        Fluid found = ThinFluidPolicy.finiteLiquidAt(level, pos, true);
        if (found == null) {
            return null;
        }
        if (hopperTank.fill(new FluidStack(found, requestedMb), FluidAction.SIMULATE) <= 0) {
            return null;
        }
        return hasConnectedOutput(level, hopperPos, output, found) ? found : null;
    }

    private static FluidSweepResult drainSingle(
            ServerLevel level, BlockPos hopperPos, ResourceLocation machineId, Fluid fluid, int levels, BlockPos inputPos) {
        var result = FluidCompatApi.service().requestIntake(
                new FluidIntakeRequest(level, hopperPos, machineId, fluid, levels, List.of(inputPos)));
        if (!result.managed()) {
            return FluidSweepResult.of(FluidSweepResult.Status.UNMANAGED);
        }
        return result.drainedLevels() > 0
                ? FluidSweepResult.drained(result.drainedLevels(), fluid, inputPos)
                : FluidSweepResult.of(FluidSweepResult.Status.NOTHING_FOUND);
    }

    private static HopperPullSettings settingsOf(BlockEntity hopper) {
        AttachmentType<HopperPullSettings> type = PneumaticAttachments.HOPPER_PULL_SETTINGS.get();
        return hopper.hasData(type) ? hopper.getData(type) : HopperPullSettings.DEFAULT;
    }

    private static void idleFor(ServerLevel level, PneumaticHopperState state) {
        int waitTicks = AutoBalance.scaleTicks(level.getServer(), FluidCompatModulesConfig.PNC_EMPTY_RETRY_TICKS.get());
        state.setIdleUntil(level.getGameTime() + waitTicks);
    }

    private static @Nullable Fluid firstTankFluid(IFluidHandler handler) {
        for (int i = 0; i < handler.getTanks(); i++) {
            FluidStack stack = handler.getFluidInTank(i);
            if (!stack.isEmpty()) {
                return ThinFluidPolicy.normalize(stack.getFluid());
            }
        }
        return null;
    }

    private static boolean hasConnectedOutput(ServerLevel level, BlockPos hopperPos, Direction output, Fluid fluid) {
        if (!FluidCompatModulesConfig.PNC_LEFTOVER_NEEDS_OUTPUT.get()) {
            return true;
        }
        IFluidHandler container = level.getCapability(
                Capabilities.FluidHandler.BLOCK, hopperPos.relative(output), output.getOpposite());
        return container != null
                && container.fill(new FluidStack(fluid, FluidCompatApi.MILLIBUCKETS_PER_LEVEL), FluidAction.SIMULATE) > 0;
    }

    private static boolean hasDispenserUpgrade(BlockEntity hopper) {
        MethodHandle getter = DISPENSER_UPGRADE_GETTER.get(hopper.getClass());
        if (getter == null) {
            return false;
        }
        try {
            return ((int) getter.invokeExact((Object) hopper)) > 0;
        } catch (Throwable error) {
            return false;
        }
    }

    private static @Nullable Direction directionOf(@Nullable MethodHandle getter, BlockEntity hopper) {
        if (getter == null) {
            return null;
        }
        try {
            return (Direction) getter.invokeExact((Object) hopper);
        } catch (Throwable error) {
            return null;
        }
    }

    private static @Nullable MethodHandle findDirectionGetter(Class<?> type, String name) {
        try {
            return MethodHandles.publicLookup()
                    .findVirtual(type, name, MethodType.methodType(Direction.class))
                    .asType(MethodType.methodType(Direction.class, Object.class));
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return null;
        }
    }

    private static @Nullable MethodHandle buildDispenserUpgradeGetter(Class<?> type) {
        try {
            ClassLoader cl = type.getClassLoader();
            Class<?> modUpgrades = Class.forName(MOD_UPGRADES_CLASS, true, cl);
            Object supplier = modUpgrades.getField("DISPENSER").get(null);
            Object dispenser = ((Supplier<?>) supplier).get();
            Class<?> upgradeClass = Class.forName(PNC_UPGRADE_CLASS, false, cl);
            MethodHandle raw = MethodHandles.publicLookup()
                    .findVirtual(type, "getUpgrades", MethodType.methodType(int.class, upgradeClass));
            return MethodHandles.insertArguments(raw, 1, dispenser)
                    .asType(MethodType.methodType(int.class, Object.class));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            FluidCompatLog.warn("[pneumaticcraft] Dispenser Upgrade handle unavailable: {}", error.toString());
            return null;
        }
    }

    private static ResourceLocation machineIdOf(BlockEntity hopper) {
        ResourceLocation key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(hopper.getType());
        return key != null ? key : ResourceLocation.fromNamespaceAndPath("pneumaticcraft", "liquid_hopper");
    }
}
