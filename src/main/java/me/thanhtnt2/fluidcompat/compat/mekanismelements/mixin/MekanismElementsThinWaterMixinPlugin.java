package me.thanhtnt2.fluidcompat.compat.mekanismelements.mixin;

import me.thanhtnt2.fluidcompat.compat.GuardedCompatMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.mekanismelements.MekanismElementsCompatModule;
import me.thanhtnt2.fluidcompat.compat.mekanismelements.guard.SeawaterWaterCheckShape;

public final class MekanismElementsThinWaterMixinPlugin extends GuardedCompatMixinPlugin {

    public MekanismElementsThinWaterMixinPlugin() {
        super(MekanismElementsCompatModule.THIN_WATER_ID,
                MekanismElementsCompatModule.PUMP_CLASS,
                SeawaterWaterCheckShape::isThinWaterHookable);
    }
}
