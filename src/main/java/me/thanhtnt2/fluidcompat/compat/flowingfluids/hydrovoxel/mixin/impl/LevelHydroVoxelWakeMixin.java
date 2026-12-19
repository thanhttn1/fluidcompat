package me.thanhtnt2.fluidcompat.compat.flowingfluids.hydrovoxel.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.flowingfluids.hydrovoxel.HydroVoxelEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.minecraft.world.level.Level", remap = false)
public abstract class LevelHydroVoxelWakeMixin {

    @Inject(
            method = "updateNeighborsAt(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;)V",
            at = @At("TAIL"),
            remap = false,
            require = 0)
    private void fluidcompat$hydroVoxelNeighborWake(BlockPos pos, Block block, CallbackInfo ci) {
        HydroVoxelEngine.onNeighborsUpdated((Level) (Object) this, pos);
    }
}
