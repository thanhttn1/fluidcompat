package me.thanhtnt2.fluidcompat.compat.adastra.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.adastra.AdAstraPumpBridge;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Lets the Ad Astra Water Pump accept thin Flowing Fluids water below it. Without it the pump stops as soon as the
 * world has paid for its water out of the cell below, which leaves a flowing layer instead of a source block.
 */
@Pseudo
@Mixin(targets = "earth.terrarium.adastra.common.blockentities.machines.WaterPumpBlockEntity", remap = false)
public class WaterPumpThinWaterMixin {

    @Redirect(
            method = "canPump",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;is(Lnet/minecraft/world/level/material/Fluid;)Z", ordinal = 0, remap = false),
            remap = false,
            require = 0)
    private boolean fluidcompat$isWaterBelow(FluidState state, Fluid expected) {
        return AdAstraPumpBridge.isWaterForPump(state, expected);
    }
}
