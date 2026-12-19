package me.thanhtnt2.fluidcompat.compat.fluidlogged.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.fluidlogged.FluidloggedSyncBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "de.leximon.fluidlogged.Fluidlogged", remap = false)
public class FluidloggedCanPlaceFluidMixin {

    @Inject(
            method = "canPlaceFluid(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/Fluid;)Z",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0)
    private static void fluidcompat$guardCanPlaceFluid(
            BlockGetter level, BlockPos pos, BlockState state, Fluid fluid, CallbackInfoReturnable<Boolean> cir) {
        if (FluidloggedSyncBridge.shouldRejectCanPlaceFluid(level, pos, state, fluid)) {
            cir.setReturnValue(false);
        }
    }
}
