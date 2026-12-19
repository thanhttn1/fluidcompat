package me.thanhtnt2.fluidcompat.compat.flowingfluids.hydrovoxel.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.flowingfluids.hydrovoxel.HydroVoxelEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.minecraft.server.level.ServerLevel", remap = false)
public abstract class ServerLevelHydroVoxelMixin {

    @Inject(
            method = "tickFluid(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/Fluid;)V",
            at = @At("TAIL"),
            remap = false,
            require = 0)
    private void fluidcompat$hydroVoxelTickTail(BlockPos pos, Fluid fluid, CallbackInfo ci) {
        HydroVoxelEngine.onFluidTickTail((ServerLevel) (Object) this, pos, fluid);
    }
}
