package me.thanhtnt2.fluidcompat.compat.enderio.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.enderio.EnderIoNiardRefund;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.enderio.enderio.content.machines.niard.NiardBlockEntity", remap = false)
public class NiardBlockEntityMixin {

    private static final String HOOK_ID = "enderio.niard";

    @Unique
    private Fluid fluidcompat$placedFluid;

    @Unique
    private int fluidcompat$heldLevels;

    @Inject(method = "placeFluid(Lnet/minecraft/core/BlockPos;)V", at = @At("HEAD"), remap = false)
    private void fluidcompat$resetBeforePlace(BlockPos pos, CallbackInfo ci) {
        this.fluidcompat$placedFluid = null;
        this.fluidcompat$heldLevels = 0;
    }

    @Redirect(
            method = "placeFluid(Lnet/minecraft/core/BlockPos;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/Fluid;defaultFluidState()Lnet/minecraft/world/level/material/FluidState;", remap = false),
            remap = false)
    private FluidState fluidcompat$notePlacedFluid(Fluid fluid) {
        this.fluidcompat$placedFluid = fluid;
        return fluid.defaultFluidState();
    }

    // only credit held levels when setBlock actually succeeds; failed placement must not grant a refund
    @Redirect(
            method = "placeFluid(Lnet/minecraft/core/BlockPos;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z", remap = false),
            remap = false)
    private boolean fluidcompat$replaceCell(Level level, BlockPos pos, BlockState placed, int flags) {
        int held = EnderIoNiardRefund.levelsHeldBeforeReplacing(level, pos, this.fluidcompat$placedFluid);
        boolean placedOk = level.setBlock(pos, placed, flags);
        this.fluidcompat$heldLevels = placedOk ? held : 0;
        return placedOk;
    }

    @ModifyArg(
            method = "consumeResources()V",
            at = @At(value = "INVOKE", target = "Lcom/enderio/enderio/foundation/io/fluid/TankAccess;drain(Lcom/enderio/enderio/foundation/attachment/FluidTankUser;ILnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/neoforged/neoforge/fluids/FluidStack;", remap = false),
            index = 1,
            remap = false)
    private int fluidcompat$chargeOnlyTheGain(int bucket) {
        int held = this.fluidcompat$heldLevels;
        this.fluidcompat$heldLevels = 0;
        this.fluidcompat$placedFluid = null;
        if (held <= 0) {
            return bucket;
        }
        if (CompatMixinState.markHookReached(HOOK_ID)) {
            FluidCompatLog.info("[enderio] Niard refunded existing thin layer");
        }
        return Math.min(bucket, EnderIoNiardRefund.chargeMillibuckets(held));
    }

    @Inject(method = "consumeResources()V", at = @At("RETURN"), remap = false)
    private void fluidcompat$clearAfterConsume(CallbackInfo ci) {
        this.fluidcompat$heldLevels = 0;
        this.fluidcompat$placedFluid = null;
    }

    @Inject(method = "tryPlaceFluid()V", at = @At("RETURN"), require = 0, remap = false)
    private void fluidcompat$clearAfterTryPlace(CallbackInfo ci) {
        this.fluidcompat$heldLevels = 0;
        this.fluidcompat$placedFluid = null;
    }
}
