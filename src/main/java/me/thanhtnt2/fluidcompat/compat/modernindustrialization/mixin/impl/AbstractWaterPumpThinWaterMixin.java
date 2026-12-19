package me.thanhtnt2.fluidcompat.compat.modernindustrialization.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.modernindustrialization.MiPumpBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "aztech.modern_industrialization.machines.blockentities.AbstractWaterPumpBlockEntity", remap = false)
public class AbstractWaterPumpThinWaterMixin {

    @Redirect(
            method = "getWaterSourceCount()I",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;",
                    remap = false),
            require = 0,
            remap = false)
    private FluidState fluidcompat$readLiquidCellForPump(Level level, BlockPos cell) {
        return MiPumpBridge.fluidStateForSourceCount(level, cell);
    }

    @Inject(method = "getWaterSourceCount()I", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void fluidcompat$fallbackCornersAndSweep(CallbackInfoReturnable<Integer> cir) {
        if (cir.getReturnValueI() == 0) {
            int fallback = MiPumpBridge.fallbackWaterSourceCount((BlockEntity) (Object) this);
            if (fallback > 0) {
                cir.setReturnValue(fallback);
            }
        }
    }
}
