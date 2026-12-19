package me.thanhtnt2.fluidcompat.compat.pneumaticcraft.hopper.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.PneumaticHopperPuller;
import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.PneumaticHopperState;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "me.desht.pneumaticcraft.common.block.entity.hopper.LiquidHopperBlockEntity", remap = false)
public class LiquidHopperBlockEntityMixin {

    @Unique
    private PneumaticHopperState fluidcompat$hopperState;

    @Inject(method = "doImport(I)Z", at = @At("RETURN"), cancellable = true, remap = false)
    private void fluidcompat$pullLeftoverFluid(int rateUnits, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ()) {
            return;
        }
        if (this.fluidcompat$hopperState == null) {
            this.fluidcompat$hopperState = new PneumaticHopperState();
        }
        if (PneumaticHopperPuller.tryPullLeftover((BlockEntity) (Object) this, this.fluidcompat$hopperState, rateUnits)) {
            callback.setReturnValue(Boolean.TRUE);
        }
    }
}
