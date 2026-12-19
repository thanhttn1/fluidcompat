package me.thanhtnt2.fluidcompat.compat.flowingfluids.patches.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.flowingfluids.patches.PatchHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "traben.flowing_fluids.FFFluidUtils", remap = false)
public class FluidUtilsFlowListenerMixin {

    @Inject(
            method = "notifyListeners(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/material/Fluid;Z)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private static void fluidcompat$notifyTheRealListeners(
            LevelAccessor level, BlockPos fluidPos, Direction direction, Fluid fluid, boolean downAlso, CallbackInfo callback) {
        if (PatchHooks.notifyFlowListeners(level, fluidPos, direction, fluid, downAlso)) {
            callback.cancel();
        }
    }
}
