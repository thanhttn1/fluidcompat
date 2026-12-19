package me.thanhtnt2.fluidcompat.compat.flowingfluids.patches.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.flowingfluids.patches.PatchHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "traben.flowing_fluids.api.FlowingFluidsApiImpl", remap = false)
public class FlowingFluidsApiNegativeRemovalMixin {

    @Inject(
            method = "removeFluidAmountFromPos(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/level/material/Fluid;II)I",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private void fluidcompat$refuseNegativeRemoval(
            LevelAccessor level, BlockPos pos, Fluid fluid, int minAmount, int maxAmount, CallbackInfoReturnable<Integer> callback) {
        if (PatchHooks.isNegativeRemoval(pos, maxAmount)) {
            callback.setReturnValue(0);
        }
    }
}
