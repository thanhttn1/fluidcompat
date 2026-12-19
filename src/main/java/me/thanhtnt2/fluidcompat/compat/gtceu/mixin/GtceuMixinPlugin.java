package me.thanhtnt2.fluidcompat.compat.gtceu.mixin;

import me.thanhtnt2.fluidcompat.compat.GuardedCompatMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.gtceu.guard.PumpMachineShape;

public final class GtceuMixinPlugin extends GuardedCompatMixinPlugin {

    public GtceuMixinPlugin() {
        super("gtceu_pump",
                "com.gregtechceu.gtceu.common.machine.electric.PumpMachine",
                PumpMachineShape::isSweepable);
    }
}
