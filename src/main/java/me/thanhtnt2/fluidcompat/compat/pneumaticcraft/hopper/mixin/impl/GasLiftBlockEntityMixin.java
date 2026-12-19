package me.thanhtnt2.fluidcompat.compat.pneumaticcraft.hopper.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.PneumaticGasLiftBridge;
import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.PneumaticGasLiftState;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "me.desht.pneumaticcraft.common.block.entity.utility.GasLiftBlockEntity", remap = false)
public class GasLiftBlockEntityMixin {

    @Unique
    private PneumaticGasLiftState fluidcompat$gasLiftState;

    @Inject(method = "suckLiquid()Z", at = @At("RETURN"), cancellable = true, remap = false)
    private void fluidcompat$handleThinFluid(CallbackInfoReturnable<Boolean> callback) {
        if (this.fluidcompat$gasLiftState == null) {
            this.fluidcompat$gasLiftState = new PneumaticGasLiftState();
        }
        boolean vanillaResult = callback.getReturnValueZ();
        boolean adjusted = PneumaticGasLiftBridge.afterSuckLiquid(
                (BlockEntity) (Object) this, this.fluidcompat$gasLiftState, vanillaResult);
        if (adjusted != vanillaResult) {
            callback.setReturnValue(adjusted);
        }
    }
}
