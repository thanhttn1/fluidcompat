package me.thanhtnt2.fluidcompat.compat.alexscaves.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.alexscaves.AlexsCavesDrainBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.server.block.DrainBlock", remap = false)
public class DrainBlockMixin {

    @Inject(
            method = "drainLogic(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private void fluidcompat$takeOverFiniteDrain(BlockState state, Level level, BlockPos pos, CallbackInfo callback) {
        if (AlexsCavesDrainBridge.tryHandle(state, level, pos)) {
            callback.cancel();
        }
    }
}
