package me.thanhtnt2.fluidcompat.compat.adastra.mixin;

import me.thanhtnt2.fluidcompat.compat.GuardedCompatMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.adastra.guard.AdAstraPumpShapes;

/** Applies the thin water hook only while canPump still asks the fluid below exactly once. */
public final class AdAstraPumpThinWaterMixinPlugin extends GuardedCompatMixinPlugin {

    public static final String MODULE_ID = "ad_astra_pump_thin";

    public AdAstraPumpThinWaterMixinPlugin() {
        super(MODULE_ID, AdAstraPumpMixinPlugin.TARGET, AdAstraPumpShapes::isThinWaterHookable);
    }
}
