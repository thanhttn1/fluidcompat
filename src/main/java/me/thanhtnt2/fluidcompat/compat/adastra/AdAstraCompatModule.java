package me.thanhtnt2.fluidcompat.compat.adastra;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.adastra.mixin.AdAstraPumpMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.adastra.mixin.AdAstraPumpThinWaterMixinPlugin;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

/**
 * Ad Astra (1.16.26, license Terrarium License; Fluid Compat contains none of its code, hooks reference class names
 * and descriptors only). Its Water Pump is the only machine that makes water: it adds fluid to its tank every tick
 * without taking anything from the world. See {@link AdAstraPumpBridge}.
 */
public final class AdAstraCompatModule implements CompatModule {

    public static final String ID = "ad_astra";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "ad_astra";
    }

    @Override
    public String displayName() {
        return "Ad Astra (Water Pump)";
    }

    @Override
    public void initialize() {
        NeoForge.EVENT_BUS.addListener((ServerStartingEvent event) -> AdAstraPumpBridge.resetForNewServer());
        // Loading the pump class (without running anything in it) makes Mixin ask the guards now, so the verdicts are
        // known at report time; "allowed" only says the guard accepted the code, the hooks log "reached" when used
        try {
            Class.forName(AdAstraPumpMixinPlugin.TARGET, false, AdAstraCompatModule.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError error) {
            FluidCompatLog.warn("[ad_astra] could not load the Water Pump class: " + error);
        }
        report("Water Pump charge", AdAstraPumpMixinPlugin.MODULE_ID,
                "the pump keeps making water out of nothing");
        report("Water Pump thin water", AdAstraPumpThinWaterMixinPlugin.MODULE_ID,
                "the pump stops as soon as the water below it is no longer a full source");
    }

    private static void report(String hook, String verdictId, String consequence) {
        if (CompatMixinState.isApplied(verdictId)) {
            FluidCompatLog.info("[ad_astra] " + hook + " hook allowed");
        } else if (CompatMixinState.hasVerdict(verdictId)) {
            FluidCompatLog.warn("[ad_astra] " + hook + " hook NOT allowed (see 'guard refused' in latest.log); " + consequence);
        } else {
            FluidCompatLog.warn("[ad_astra] " + hook + " hook was never asked (its mixin config did not load)");
        }
    }
}
