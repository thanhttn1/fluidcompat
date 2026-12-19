package me.thanhtnt2.fluidcompat.compat.fluidlogged.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.fluidlogged.FluidloggedSyncBridge;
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
public class FFFluidUtilsFluidloggedSyncMixin {

    @Inject(
            method = "setFluidStateAtPosToNewAmount(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/level/material/Fluid;I)Z",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0)
    private static void fluidcompat$interceptHiddenSetAmount(
            LevelAccessor level, BlockPos pos, Fluid fluid, int newAmount, CallbackInfoReturnable<Boolean> cir) {
        Boolean handled = FluidloggedSyncBridge.tryInterceptHiddenFluidWrite(level, pos, fluid, newAmount);
        if (handled != null) {
            cir.setReturnValue(handled);
        }
    }

    @Inject(
            method = "setFluidStateAtPosToNewAmount(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/level/material/Fluid;I)Z",
            at = @At("TAIL"),
            remap = false,
            require = 0)
    private static void fluidcompat$syncAfterSetAmount(
            LevelAccessor level, BlockPos pos, Fluid fluid, int newAmount, CallbackInfoReturnable<Boolean> cir) {
        FluidloggedSyncBridge.syncAfterFlowingFluidsWrite(level, pos, fluid, newAmount);
    }

    @Inject(
            method = "removeAllFluidAtPos(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/level/material/Fluid;)Z",
            at = @At("TAIL"),
            remap = false,
            require = 0)
    private static void fluidcompat$syncAfterRemoveAll(
            LevelAccessor level, BlockPos pos, Fluid fluid, CallbackInfoReturnable<Boolean> cir) {
        FluidloggedSyncBridge.syncAfterFlowingFluidsWrite(level, pos, fluid, 0);
    }

    // FF 2.0.3+ helper; silently skipped on FF 1.0.x via require = 0
    @Inject(
            method = "setFluidAmountInPlace(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/level/material/Fluid;I)Z",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0)
    private static void fluidcompat$interceptHiddenSetInPlace(
            LevelAccessor level, BlockPos pos, Fluid fluid, int newAmount, CallbackInfoReturnable<Boolean> cir) {
        Boolean handled = FluidloggedSyncBridge.tryInterceptHiddenFluidWrite(level, pos, fluid, newAmount);
        if (handled != null) {
            cir.setReturnValue(handled);
        }
    }

    @Inject(
            method = "setFluidAmountInPlace(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/level/material/Fluid;I)Z",
            at = @At("TAIL"),
            remap = false,
            require = 0)
    private static void fluidcompat$syncAfterSetInPlace(
            LevelAccessor level, BlockPos pos, Fluid fluid, int newAmount, CallbackInfoReturnable<Boolean> cir) {
        FluidloggedSyncBridge.syncAfterFlowingFluidsWrite(level, pos, fluid, newAmount);
    }
}
