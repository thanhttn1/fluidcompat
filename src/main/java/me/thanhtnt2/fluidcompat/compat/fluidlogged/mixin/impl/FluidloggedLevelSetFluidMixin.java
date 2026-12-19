package me.thanhtnt2.fluidcompat.compat.fluidlogged.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.fluidlogged.FluidloggedSyncBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// priority 1500 runs after Fluidlogged's storing_and_access.LevelMixin (priority 1000) adds fluidlogged$setFluid
@Pseudo
@Mixin(value = Level.class, priority = 1500)
public abstract class FluidloggedLevelSetFluidMixin {

    @Inject(
            method = "fluidlogged$setFluid(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/FluidState;II)Z",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0)
    private void fluidcompat$guardSideChannelSetFluid(
            BlockPos pos, FluidState fluidState, int flags, int recursionLeft, CallbackInfoReturnable<Boolean> cir) {
        if (FluidloggedSyncBridge.shouldRejectSideChannelWrite((Level) (Object) this, pos, fluidState)) {
            cir.setReturnValue(false);
        }
    }
}
