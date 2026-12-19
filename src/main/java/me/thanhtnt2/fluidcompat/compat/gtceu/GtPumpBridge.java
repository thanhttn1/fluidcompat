package me.thanhtnt2.fluidcompat.compat.gtceu;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.jetbrains.annotations.Nullable;

public final class GtPumpBridge {

    private static final String FIRST_USE_HOOK = "gtceu.pump.sweep";
    private static final CompatCircuitBreaker BREAKER = CompatCircuitBreaker.create("gtceu.pump", 5);

    private GtPumpBridge() {
    }

    public static void afterPumpCycle(Object machine, GtPumpState state) {
        if (BREAKER.isTripped()) {
            return;
        }
        try {
            sweep(machine, state);
        } catch (Throwable error) {
            BREAKER.recordFailure("GregTech pump leftover sweep failed", error);
        }
    }

    private static void sweep(Object machine, GtPumpState state) throws Throwable {
        if (!CompatGate.masterEnabled() || !FluidCompatApi.isReady()
                || !FluidCompatModulesConfig.GTCEU_PUMP_ENABLED.get()
                || !FluidCompatModulesConfig.GTCEU_PUMP_DRAIN_LEFTOVERS.get()
                || !FluidCompatModulesConfig.SWEEP_ENABLED.get()) {
            return;
        }
        GtPumpAccess access = GtPumpAccess.of(machine);
        if (access == null || !(access.level(machine) instanceof ServerLevel level) || !access.queueIsEmpty(machine)) {
            return;
        }

        BlockPos pumpPos = access.pos(machine);
        BlockPos head = pumpPos.below(access.pumpHeadY(machine) + 1);
        BlockEntity be = access.blockEntity(machine);
        ResourceLocation machineId = machineIdOf(be);

        Fluid atHead = ThinFluidPolicy.finiteLiquidAt(level, head, true);
        if (atHead != null) {
            state.sweep().setLastFluid(atHead);
        }

        FluidStack tankContent = access.tankFluid(machine);
        Fluid inTank = !tankContent.isEmpty() ? ThinFluidPolicy.normalize(tankContent.getFluid()) : null;
        if (inTank != null && !FluidCompatApi.service().isFinite(inTank)) {
            return;
        }

        // do not return early when head is empty: ring sweep around head needs to run using lastFluid or discovery
        @Nullable Fluid preferred = inTank != null
                ? inTank
                : (atHead != null ? atHead : (state.sweep().lastFluid() != null ? state.sweep().lastFluid() : state.ledgerFluid()));

        int roomMb = preferred != null
                ? access.fill(machine, new FluidStack(preferred, 1000), FluidAction.SIMULATE)
                : Math.min(1000, Math.max(0, access.tankCapacity(machine) - tankContent.getAmount()));
        if (roomMb < FluidCompatApi.MILLIBUCKETS_PER_LEVEL) {
            return;
        }

        long cycleCost = Math.max(1L, access.cycleCost(machine));
        long minLevelCost = Math.max(1L, cycleCost / FluidCompatApi.LEVELS_PER_BUCKET);
        long energyStored = access.energyStored(machine);
        if (energyStored < minLevelCost) {
            return;
        }

        int affordableMb = energyStored >= cycleCost
                ? 1000
                : (int) Math.min(1000L, (energyStored * FluidCompatApi.LEVELS_PER_BUCKET / cycleCost) * FluidCompatApi.MILLIBUCKETS_PER_LEVEL);
        int requestedMb = Math.min(roomMb, affordableMb);
        if (requestedMb < FluidCompatApi.MILLIBUCKETS_PER_LEVEL) {
            return;
        }

        int drainPercent = FluidCompatConfig.DRAIN_PERCENT.get();
        Fluid matched;
        int drainedLevels;
        long grantedMb;

        if (preferred != null) {
            state.syncLedgerFluid(preferred);
            int[] drainedOut = {0};
            Fluid[] matchedOut = {preferred};
            grantedMb = state.ledger().settle(requestedMb, roomMb, drainPercent, levels -> {
                FluidSweepResult result = state.sweep().sweep(level, pumpPos, machineId, preferred, levels, head);
                if (!result.drained()) {
                    return 0;
                }
                if (result.matchedFluid() != null) {
                    matchedOut[0] = ThinFluidPolicy.normalize(result.matchedFluid());
                }
                drainedOut[0] += result.drainedLevels();
                return result.drainedLevels();
            });
            matched = matchedOut[0];
            drainedLevels = drainedOut[0];
        } else {
            int askLevels = Math.max(1, Math.min(FluidCompatApi.LEVELS_PER_BUCKET,
                    (int) Math.ceilDiv((long) requestedMb * drainPercent, FluidCreditLedger.SCALED_PER_LEVEL)));
            FluidSweepResult result = state.sweep().sweep(level, pumpPos, machineId, null, askLevels, head);
            if (!result.drained() || result.matchedFluid() == null) {
                return;
            }
            matched = ThinFluidPolicy.normalize(result.matchedFluid());
            if (matched == null) {
                return;
            }
            drainedLevels = result.drainedLevels();
            state.syncLedgerFluid(matched);
            int actualRoom = access.fill(machine, new FluidStack(matched, requestedMb), FluidAction.SIMULATE);
            state.ledger().setCreditScaled(state.ledger().creditScaled() + (long) drainedLevels * FluidCreditLedger.SCALED_PER_LEVEL);
            grantedMb = state.ledger().settle(Math.min(requestedMb, actualRoom), actualRoom, drainPercent, ignored -> 0);
        }

        if (grantedMb <= 0 || matched == null) {
            return;
        }

        int accepted = access.fill(machine, new FluidStack(matched, (int) grantedMb), FluidAction.EXECUTE);
        if (accepted < grantedMb) {
            state.ledger().setCreditScaled(state.ledger().creditScaled() + (grantedMb - accepted) * drainPercent);
        }
        if (accepted <= 0) {
            return;
        }

        long energyCost = drainedLevels > 0
                ? Math.max(1L, cycleCost * drainedLevels / FluidCompatApi.LEVELS_PER_BUCKET)
                : Math.max(1L, cycleCost * accepted / 1000L);
        access.spendEnergy(machine, Math.min(energyStored, energyCost));

        if (be != null && drainedLevels > 0) {
            FluidCompatAttachments.recordIntake(be, drainedLevels, true, level.getGameTime());
        }
        if (CompatMixinState.markHookReached(FIRST_USE_HOOK)) {
            FluidCompatLog.info("[gtceu] Pump leftover sweep reached at {} ({} mB)", pumpPos.toShortString(), accepted);
        }
    }

    private static ResourceLocation machineIdOf(@Nullable BlockEntity entity) {
        if (entity != null) {
            ResourceLocation key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType());
            if (key != null) {
                return key;
            }
        }
        return ResourceLocation.fromNamespaceAndPath("gtceu", "pump");
    }
}
