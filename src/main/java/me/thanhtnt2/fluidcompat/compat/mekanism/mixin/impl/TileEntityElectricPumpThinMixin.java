package me.thanhtnt2.fluidcompat.compat.mekanism.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.mekanism.MekanismPumpBridge;
import me.thanhtnt2.fluidcompat.compat.mekanism.MekanismPumpState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "mekanism.common.tile.machine.TileEntityElectricPump", remap = false)
public class TileEntityElectricPumpThinMixin {

    @Unique
    private MekanismPumpState fluidcompat$pumpState;

    @Inject(method = "suck(Lnet/minecraft/core/BlockPos;ZZ)Z", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void fluidcompat$suckManagedCell(BlockPos pos, boolean filter, boolean add, CallbackInfoReturnable<Boolean> cir) {
        Boolean handled = MekanismPumpBridge.trySuckManagedCell(
                (BlockEntity) (Object) this, pos, filter, add, fluidcompat$state());
        if (handled != null) {
            cir.setReturnValue(handled);
        }
    }

    @Inject(method = "suck()Z", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void fluidcompat$sweepLeftovers(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()
                && MekanismPumpBridge.tryThinSweep((BlockEntity) (Object) this, fluidcompat$state())) {
            cir.setReturnValue(Boolean.TRUE);
        }
    }

    @Unique
    private MekanismPumpState fluidcompat$state() {
        if (this.fluidcompat$pumpState == null) {
            this.fluidcompat$pumpState = new MekanismPumpState();
        }
        return this.fluidcompat$pumpState;
    }
}
