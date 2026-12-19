package me.thanhtnt2.fluidcompat.compat.mekanismelements.mixin;

import me.thanhtnt2.fluidcompat.compat.GuardedCompatMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.mekanismelements.MekanismElementsCompatModule;
import me.thanhtnt2.fluidcompat.compat.mekanismelements.guard.SeawaterWaterCheckShape;

public final class MekanismElementsMixinPlugin extends GuardedCompatMixinPlugin {

    public MekanismElementsMixinPlugin() {
        super(MekanismElementsCompatModule.ID,
                MekanismElementsCompatModule.PUMP_CLASS,
                SeawaterWaterCheckShape::isChargeHookable);
    }
}
