package me.thanhtnt2.fluidcompat.compat.adastra;

import java.util.List;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.api.FluidIntakeRequest;
import me.thanhtnt2.fluidcompat.api.FluidIntakeResult;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.CompatGate;
import me.thanhtnt2.fluidcompat.compat.enderio.ThinLayerRule;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * Ad Astra's Water Pump makes water out of nothing: it only checks that there is water under it and adds a fixed
 * amount (50 mB by default) to its tank every tick, without ever taking anything from the world. While water is finite
 * that is an endless source, so the world now pays for every millibucket the pump makes, through the finite fluid
 * service and in whole levels, with {@link PaidWaterLedger} carrying the rest of a level from one tick to the next.
 *
 * <p>Two separate hooks use this class: the charge (the amount the pump adds to its tank) and the thin water check
 * (the pump only accepted a full source block, which a pump that takes water out of the world never keeps). Both fail
 * open to Ad Astra's own behaviour and log through {@code errorThrottled}.
 */
public final class AdAstraPumpBridge {

    private static final String CHARGE_HOOK_ID = "ad_astra.charge";
    private static final String THIN_HOOK_ID = "ad_astra.thin_water";
    private static final int BREAKER_LIMIT = 5;

    private static int consecutiveFailures;
    private static boolean switchedOff;

    private AdAstraPumpBridge() {
    }

    /** Server start: a pump hook that tripped in one world must not stay off in the next one. */
    static void resetForNewServer() {
        if (switchedOff) {
            FluidCompatLog.info("[ad_astra] a new server started, the Water Pump hook is switched on again");
        }
        consecutiveFailures = 0;
        switchedOff = false;
    }

    /**
     * What the pump may add to its tank this tick.
     *
     * @param requestedMillibuckets the amount Ad Astra wanted to add
     * @return that amount, or less when the world could not pay for all of it
     */
    public static long amountTheWorldPaidFor(BlockEntity pump, PaidWaterLedger ledger, long requestedMillibuckets) {
        if (switchedOff || !isChargeEnabled() || !(pump.getLevel() instanceof ServerLevel level)) {
            return requestedMillibuckets;
        }
        try {
            if (CompatMixinState.markHookReached(CHARGE_HOOK_ID)) {
                FluidCompatLog.info("[ad_astra] Water Pump hook reached for the first time at " + pump.getBlockPos().toShortString());
            }
            long paid = charge(pump, level, ledger, requestedMillibuckets);
            consecutiveFailures = 0;
            return paid;
        } catch (RuntimeException | LinkageError error) {
            FluidCompatLog.errorThrottled("adastra-charge", "Ad Astra Water Pump accounting failed, the pump keeps Ad Astra's own behaviour", error);
            if (++consecutiveFailures >= BREAKER_LIMIT) {
                switchedOff = true;
                FluidCompatLog.warn("[ad_astra] Water Pump hook switched off after {} failures in a row", consecutiveFailures);
            }
            return requestedMillibuckets;
        }
    }

    private static long charge(BlockEntity pump, ServerLevel level, PaidWaterLedger ledger, long requested) {
        BlockPos below = pump.getBlockPos().below();
        AdAstraPumpAccess access = AdAstraPumpAccess.of(pump);
        long room = access == null ? Long.MAX_VALUE : access.roomOf(pump);
        ResourceLocation machineId = machineId(pump);
        return ledger.settle(requested, room, levels -> payFromWorld(level, below, machineId, levels));
    }

    private static int payFromWorld(ServerLevel level, BlockPos below, ResourceLocation machineId, int levels) {
        FluidIntakeResult result = FluidCompatApi.service().requestIntake(
                new FluidIntakeRequest(level, below, machineId, Fluids.WATER, levels, List.of(below.immutable())));
        // An unmanaged fluid means water is not finite here: then Ad Astra's own behaviour is exactly what is wanted
        return result.managed() ? Math.max(0, result.drainedLevels()) : levels;
    }

    /** What the pump's "is there water under me?" question gets: thin Flowing Fluids water counts too. */
    public static boolean isWaterForPump(FluidState state, Fluid expected) {
        if (state.is(expected)) {
            return true;
        }
        try {
            if (expected != Fluids.WATER || state.getType() != Fluids.FLOWING_WATER || !isThinWaterEnabled()) {
                return false;
            }
            if (!ThinLayerRule.isUsableLayer(state.getAmount())) {
                return false;
            }
            if (CompatMixinState.markHookReached(THIN_HOOK_ID)) {
                FluidCompatLog.info("[ad_astra] Water Pump kept running on a thin water layer for the first time");
            }
            return true;
        } catch (RuntimeException | LinkageError error) {
            FluidCompatLog.errorThrottled("adastra-thin", "Ad Astra Water Pump thin water check failed", error);
            return false;
        }
    }

    private static boolean isChargeEnabled() {
        try {
            return FluidCompatApi.isReady() && CompatGate.masterEnabled() && FluidCompatModulesConfig.ADASTRA_PUMP_ENABLED.get()
                    && FluidCompatApi.service().isFinite(Fluids.WATER);
        } catch (RuntimeException | LinkageError error) {
            return false;
        }
    }

    // The thin water hook only helps while the world pays: with the charge off the pump would run on thin water for free
    private static boolean isThinWaterEnabled() {
        return isChargeEnabled() && !switchedOff && FluidCompatModulesConfig.ADASTRA_PUMP_DRAIN_THIN_WATER.get();
    }

    private static ResourceLocation machineId(BlockEntity pump) {
        ResourceLocation key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(pump.getType());
        return key != null ? key : ResourceLocation.fromNamespaceAndPath("ad_astra", "water_pump");
    }
}
