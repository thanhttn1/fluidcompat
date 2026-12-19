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
@Mixin(targets = "traben.flowing_fluids.FFFluidUtils", remap = false)
public class FluidUtilsEraseOnlyFluidBlocksMixin {

    @Inject(
            method = "removeAllFluidAtPos(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/level/material/Fluid;)Z",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private static void fluidcompat$keepBlocksThatHoldNoFluid(
            LevelAccessor level, BlockPos pos, Fluid fluid, CallbackInfoReturnable<Boolean> callback) {
        Boolean override = PatchHooks.handleRemoveAllFluid(level, pos, fluid);
        if (override != null) {
            callback.setReturnValue(override);
        }
    }
}
