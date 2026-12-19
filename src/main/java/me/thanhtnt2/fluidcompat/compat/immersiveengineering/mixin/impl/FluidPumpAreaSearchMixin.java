package me.thanhtnt2.fluidcompat.compat.immersiveengineering.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.immersiveengineering.ThinFluidDrain;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "blusunrize.immersiveengineering.common.blocks.metal.FluidPumpBlockEntity", remap = false)
public class FluidPumpAreaSearchMixin {

    @Inject(method = "checkAreaTick()V", at = @At("HEAD"), remap = false)
    private void fluidcompat$enterAreaSearch(CallbackInfo ci) {
        ThinFluidDrain.enterPumpContext((BlockEntity) (Object) this, null);
    }

    @Inject(method = "checkAreaTick()V", at = @At("RETURN"), remap = false)
    private void fluidcompat$exitAreaSearch(CallbackInfo ci) {
        ThinFluidDrain.exitPumpContext();
    }

    @Redirect(
            method = "checkAreaTick()V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/material/FluidState;getType()Lnet/minecraft/world/level/material/Fluid;",
                    remap = false),
            remap = false)
    private Fluid fluidcompat$thinFluidCountsAsSourceFluid(FluidState fluidState) {
        return ThinFluidDrain.normalizedType(fluidState);
    }

    @Redirect(
            method = "checkAreaTick()V",
            at = @At(value = "INVOKE",
                    target = "Lblusunrize/immersiveengineering/common/util/Utils;getRelatedFluid(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/Fluid;",
                    remap = false),
            remap = false)
    private Fluid fluidcompat$neighbourThinFluidCountsAsSourceFluid(Level level, BlockPos pos) {
        return ThinFluidDrain.normalizedType(level.getFluidState(pos));
    }
}
