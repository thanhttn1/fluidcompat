package me.thanhtnt2.fluidcompat.compat.fluidlogged;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.PipeBlockMatcher;
import me.thanhtnt2.fluidcompat.compat.fluidlogged.mixin.FluidloggedSyncMixinPlugin;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;

public final class FluidloggedCompatModule implements CompatModule {

    public static final String ID = "fluidlogged";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "fluidlogged";
    }

    @Override
    public String displayName() {
        return "Fluidlogged (sync bridge & pipes)";
    }

    @Override
    public void initialize() {
        if (!FluidCompatModulesConfig.FLUIDLOGGED_ENABLED.get()) {
            FluidCompatLog.info("[fluidlogged] disabled in config");
            return;
        }
        FluidloggedSyncBridge.configurePipes(PipeBlockMatcher.collectBlockSet(), PipeBlockMatcher.collectTags());
        forceLoad("traben.flowing_fluids.FFFluidUtils");
        forceLoad("de.leximon.fluidlogged.Fluidlogged");

        boolean bridgeConfig = FluidCompatModulesConfig.FLUIDLOGGED_SYNC_BRIDGE.get();
        boolean bridgeActive = bridgeConfig
                && FluidloggedSyncBridge.isAvailable()
                && (CompatMixinState.isApplied(FluidloggedSyncMixinPlugin.FF_SYNC_ID)
                || CompatMixinState.isApplied(FluidloggedSyncMixinPlugin.SET_FLUID_GUARD_ID)
                || CompatMixinState.isApplied(FluidloggedSyncMixinPlugin.CAN_PLACE_GUARD_ID));
        FluidCompatLog.info("[fluidlogged] FF<->Fluidlogged syncBridge: config={} active={} (ffSync={} setFluidGuard={} canPlaceGuard={})",
                bridgeConfig, bridgeActive,
                CompatMixinState.isApplied(FluidloggedSyncMixinPlugin.FF_SYNC_ID),
                CompatMixinState.isApplied(FluidloggedSyncMixinPlugin.SET_FLUID_GUARD_ID),
                CompatMixinState.isApplied(FluidloggedSyncMixinPlugin.CAN_PLACE_GUARD_ID));

        if (!FluidCompatModulesConfig.FLUIDLOGGED_ACCEPT_DUPLICATION_RISK.get()) {
            FluidCompatLog.info("[fluidlogged] passable_pipes addon not registered (acceptDuplicationRisk=false)");
            return;
        }
        FluidloggedAddonRegistrar.register();
    }

    private static void forceLoad(String className) {
        try {
            Class.forName(className, false, FluidloggedCompatModule.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError ignored) {
        }
    }
}
