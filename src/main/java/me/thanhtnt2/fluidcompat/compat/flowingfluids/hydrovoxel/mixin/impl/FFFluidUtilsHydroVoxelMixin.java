package me.thanhtnt2.fluidcompat.compat.flowingfluids.hydrovoxel.mixin.impl;

import it.unimi.dsi.fastutil.Pair;
import me.thanhtnt2.fluidcompat.compat.flowingfluids.hydrovoxel.HydroVoxelEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FlowingFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "traben.flowing_fluids.FFFluidUtils", remap = false)
public class FFFluidUtilsHydroVoxelMixin {

    @Inject(
            method = "collectConnectedFluidAmountAndRemoveAction(Lnet/minecraft/world/level/LevelAccessor;"
                    + "Lnet/minecraft/core/BlockPos;IILnet/minecraft/world/level/material/FlowingFluid;I)"
                    + "Lit/unimi/dsi/fastutil/Pair;",
            at = @At("RETURN"),
            cancellable = true,
            remap = false,
            require = 0)
    private static void fluidcompat$hydroVoxelPorousSuction(
            LevelAccessor level,
            BlockPos pos,
            int minAmount,
            int maxAmount,
            FlowingFluid fluid,
            int maxCells,
            CallbackInfoReturnable<Pair<Integer, Runnable>> cir) {
        Pair<Integer, Runnable> original = cir.getReturnValue();
        Pair<Integer, Runnable> augmented = HydroVoxelEngine.augmentConnectedCollection(
                level, pos, minAmount, maxAmount, fluid, maxCells, original);
        if (augmented != original) {
            cir.setReturnValue(augmented);
        }
    }

    @Inject(
            method = "displaceFluids(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/level/block/state/BlockState;ILnet/minecraft/world/level/chunk/LevelChunk;"
                    + "Lnet/minecraft/world/level/block/state/BlockState;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0)
    private static void fluidcompat$hydroVoxelPorousDisplacement(
            Level level,
            BlockPos pos,
            BlockState newState,
            int flags,
            LevelChunk chunk,
            BlockState originalState,
            CallbackInfo ci) {
        if (HydroVoxelEngine.tryPorousDisplacement(level, pos, newState, flags, chunk, originalState)) {
            ci.cancel();
        }
    }
}
