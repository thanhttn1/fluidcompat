package me.thanhtnt2.fluidcompat.compat.immersiveengineering.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.immersiveengineering.FinitePumpRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "blusunrize.immersiveengineering.common.blocks.metal.FluidPumpBlockEntity", remap = false)
public class FluidPumpBlockEntityMixin {

    @Redirect(
            method = {"gatherInfiniteFluidFromWorld(Lnet/minecraft/core/Direction;)V", "checkAreaTick()V"},
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/material/FluidState;canConvertToSource(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z",
                    remap = false),
            remap = false)
    private boolean fluidcompat$finiteFluidIsNoEndlessSource(FluidState fluidState, Level level, BlockPos pos) {
        return FinitePumpRules.mayConvertToSource(fluidState, level, pos);
    }
}
