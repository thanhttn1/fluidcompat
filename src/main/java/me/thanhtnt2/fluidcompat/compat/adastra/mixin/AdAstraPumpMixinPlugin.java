package me.thanhtnt2.fluidcompat.compat.adastra.mixin;

import me.thanhtnt2.fluidcompat.compat.GuardedCompatMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.adastra.guard.AdAstraPumpShapes;

/** Applies the charge hook only while the Water Pump still adds its water with exactly one insert. */
public final class AdAstraPumpMixinPlugin extends GuardedCompatMixinPlugin {

    public static final String MODULE_ID = "ad_astra_pump";
    public static final String TARGET = "earth.terrarium.adastra.common.blockentities.machines.WaterPumpBlockEntity";

    public AdAstraPumpMixinPlugin() {
        super(MODULE_ID, TARGET, AdAstraPumpShapes::isChargeHookable);
    }
}
