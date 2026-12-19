package me.thanhtnt2.fluidcompat.compat.enderio;

import java.util.List;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.api.FluidIntakeRequest;
import me.thanhtnt2.fluidcompat.api.FluidIntakeResult;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.IFluidTank;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.jetbrains.annotations.Nullable;

public final class EnderIoThinLayer {

    private static final String HOOK_ID = "enderio.drain";
    private static final String SWEEP_HOOK_ID = "enderio.drain.sweep";
    private static final int ENERGY_PER_BUCKET = 1500;
    private static final int MIN_SWEEP_ENERGY = 188;

    private static final CompatCircuitBreaker BREAKER = CompatCircuitBreaker.create("enderio.drain", 5);

    private EnderIoThinLayer() {
    }

    public static boolean isSourceForDrain(FluidState state, @Nullable BlockState blockState) {
        if (state.isSource()) {
            return true;
        }
        // reject waterlogged non-liquid blocks (e.g. FF 2.0.3 leveled pipes) so ordinal-1 setBlock is never misused
        if (blockState != null && !ThinFluidPolicy.isLiquidBlockCell(blockState)) {
            return false;
        }
        return isThinLayer(state);
    }

    // always normalize FLOWING_* -> getSource() so Ender IO's FluidStack matches tank contents
    public static Fluid fluidForDrain(FluidState state) {
        Fluid type = state.getType();
        if (state.isEmpty()) {
            return type;
        }
        Fluid normalized = ThinFluidPolicy.normalize(type);
        return normalized != null ? normalized : type;
    }

    public static FluidStack normalizeStack(FluidStack stack) {
        if (stack.isEmpty()) {
            return stack;
        }
        Fluid normalized = ThinFluidPolicy.normalize(stack.getFluid());
        if (normalized == null || normalized == stack.getFluid()) {
            return stack;
        }
        return new FluidStack(normalized, stack.getAmount());
    }

    static boolean isThinLayer(FluidState state) {
        if (BREAKER.isTripped() || state.isEmpty() || state.isSource()
                || !ThinFluidPolicy.isDrainableLevel(state.getAmount())) {
            return false;
        }
        Fluid normalized = ThinFluidPolicy.normalize(state.getType());
        if (normalized == null) {
            return false;
        }
        try {
            return isEnabled() && FluidCompatApi.service().isFinite(normalized);
        } catch (RuntimeException | LinkageError error) {
            BREAKER.recordFailure("Drain thin-layer check failed", error);
            return false;
        }
    }

    public static int takeLayer(
            BlockEntity drain,
            Level level,
            BlockPos cellPos,
            ResourceLocation machineId,
            EnderIoDrainState state) {
        if (BREAKER.isTripped() || !(level instanceof ServerLevel serverLevel) || !isEnabled()) {
            return 0;
        }
        try {
            BlockState blockState = level.getBlockState(cellPos);
            if (!ThinFluidPolicy.isLiquidBlockCell(blockState)) {
                return 0;
            }
            FluidState fluidState = blockState.getFluidState();
            if (!isThinLayer(fluidState)) {
                return 0;
            }
            Fluid normalized = ThinFluidPolicy.normalize(fluidState.getType());
            if (normalized == null) {
                return 0;
            }
            if (CompatMixinState.markHookReached(HOOK_ID)) {
                FluidCompatLog.info("[enderio] Drain took thin layer at {}", cellPos.toShortString());
            }

            int roomMb = simulatedTankRoom(drain, normalized);
            int availableMb = fluidState.getAmount() * FluidCompatApi.MILLIBUCKETS_PER_LEVEL;
            int requestedMb = Math.min(availableMb, roomMb);
            if (requestedMb <= 0) {
                return 0;
            }

            state.syncLedgerFluid(normalized);
            BlockPos machinePos = drain.getBlockPos();
            int drainPercent = FluidCompatConfig.DRAIN_PERCENT.get();
            int[] drainedTotal = {0};
            long paid = state.ledger().settle(requestedMb, roomMb, drainPercent, levels -> {
                FluidIntakeResult result = FluidCompatApi.service().requestIntake(new FluidIntakeRequest(
                        serverLevel, machinePos, machineId, normalized, levels, List.of(cellPos.immutable())));
                if (!result.managed()) {
                    return 0;
                }
                int taken = Math.max(0, result.drainedLevels());
                drainedTotal[0] += taken;
                return taken;
            });

            state.sweep().setLastFluid(normalized);
            if (drainedTotal[0] > 0) {
                FluidCompatAttachments.recordIntake(drain, drainedTotal[0], paid >= requestedMb, serverLevel.getGameTime());
            }
            return (int) Math.min(paid, roomMb);
        } catch (RuntimeException | LinkageError error) {
            BREAKER.recordFailure("Drain thin-layer intake failed at " + cellPos.toShortString(), error);
            return 0;
        }
    }

    public static void trySweepTick(BlockEntity drain, ResourceLocation machineId, EnderIoDrainState state) {
        if (BREAKER.isTripped() || !(drain.getLevel() instanceof ServerLevel serverLevel)
                || !isEnabled() || !FluidCompatModulesConfig.SWEEP_ENABLED.get()) {
            return;
        }
        try {
            EnderIoDrainAccess access = EnderIoDrainAccess.of(drain);
            if (access == null || !access.canAct(drain)) {
                return;
            }
            IFluidTank tank = access.tank(drain);
            IEnergyStorage energy = access.energyStorage(drain);
            if (tank == null || energy == null) {
                return;
            }

            int room = tank.getCapacity() - tank.getFluidAmount();
            if (room < FluidCompatApi.MILLIBUCKETS_PER_LEVEL) {
                return;
            }

            int consumed = access.consumed(drain);
            if (consumed + energy.getEnergyStored() < MIN_SWEEP_ENERGY) {
                return;
            }

            Fluid inTank = !tank.getFluid().isEmpty() ? ThinFluidPolicy.normalize(tank.getFluid().getFluid()) : null;
            Fluid preferred = inTank != null
                    ? inTank
                    : (state.sweep().lastFluid() != null ? state.sweep().lastFluid() : state.ledgerFluid());
            if (preferred != null && !FluidCompatApi.service().isFinite(preferred)) {
                return;
            }

            BlockPos machinePos = drain.getBlockPos();
            int drainPercent = FluidCompatConfig.DRAIN_PERCENT.get();
            int maxMb = Math.min(1000, room);
            Fluid matched;
            int drainedTotal;
            long granted;

            if (preferred != null) {
                state.syncLedgerFluid(preferred);
                Fluid[] matchedOut = {preferred};
                int[] drainedOut = {0};
                granted = state.ledger().settle(maxMb, room, drainPercent, levels -> {
                    FluidSweepResult swept = state.sweep().sweep(
                            serverLevel, machinePos, machineId, preferred, levels, machinePos.below());
                    if (!swept.drained()) {
                        return 0;
                    }
                    if (swept.matchedFluid() != null) {
                        matchedOut[0] = ThinFluidPolicy.normalize(swept.matchedFluid());
                    }
                    drainedOut[0] += swept.drainedLevels();
                    return swept.drainedLevels();
                });
                matched = matchedOut[0];
                drainedTotal = drainedOut[0];
            } else {
                // empty tank with no known fluid or credit: discover first before touching ledger
                int askLevels = Math.max(1, (int) Math.ceilDiv((long) maxMb * drainPercent, FluidCreditLedger.SCALED_PER_LEVEL));
                FluidSweepResult swept = state.sweep().sweep(
                        serverLevel, machinePos, machineId, null, askLevels, machinePos.below());
                if (!swept.drained() || swept.matchedFluid() == null) {
                    return;
                }
                matched = ThinFluidPolicy.normalize(swept.matchedFluid());
                if (matched == null) {
                    return;
                }
                drainedTotal = swept.drainedLevels();
                state.syncLedgerFluid(matched);
                state.ledger().setCreditScaled(state.ledger().creditScaled()
                        + (long) drainedTotal * FluidCreditLedger.SCALED_PER_LEVEL);
                granted = state.ledger().settle(maxMb, room, drainPercent, ignored -> 0);
            }

            if (granted <= 0 || matched == null) {
                return;
            }

            // Drain's tank validator checks `this.type.isSame(stack.getFluid())`; set type if tank is empty
            if (tank.getFluid().isEmpty()) {
                access.setType(drain, matched);
            }
            int filled = tank.fill(new FluidStack(matched, (int) granted), FluidAction.EXECUTE);
            if (filled < granted) {
                long refundScaled = (granted - filled) * drainPercent;
                state.ledger().setCreditScaled(state.ledger().creditScaled() + refundScaled);
            }
            if (filled <= 0) {
                return;
            }

            int energyCost = Math.max(1, (int) ((ENERGY_PER_BUCKET * (long) filled + 999L) / 1000L));
            int fromBuffer = Math.min(consumed, energyCost);
            int remaining = energyCost - fromBuffer;
            if (remaining > 0) {
                access.consumeEnergy(energy, remaining);
            }
            access.setConsumed(drain, consumed - fromBuffer);

            if (CompatMixinState.markHookReached(SWEEP_HOOK_ID)) {
                FluidCompatLog.info("[enderio] Drain swept leftover fluid at {}", machinePos.toShortString());
            }
            if (drainedTotal > 0) {
                FluidCompatAttachments.recordIntake(drain, drainedTotal, true, serverLevel.getGameTime());
            }
        } catch (RuntimeException | LinkageError error) {
            BREAKER.recordFailure("Drain sweep failed at " + drain.getBlockPos().toShortString(), error);
        }
    }

    private static int simulatedTankRoom(BlockEntity drain, Fluid fluid) {
        EnderIoDrainAccess access = EnderIoDrainAccess.of(drain);
        if (access == null) {
            return 1000;
        }
        IFluidTank tank = access.tank(drain);
        if (tank == null) {
            return 1000;
        }
        int simulated = tank.fill(new FluidStack(fluid, 1000), FluidAction.SIMULATE);
        return Math.max(0, simulated);
    }

    private static boolean isEnabled() {
        return CompatGate.masterEnabled()
                && FluidCompatModulesConfig.ENDERIO_ENABLED.get()
                && FluidCompatModulesConfig.ENDERIO_DRAIN_THIN_WATER.get()
                && FluidCompatApi.isReady();
    }
}
