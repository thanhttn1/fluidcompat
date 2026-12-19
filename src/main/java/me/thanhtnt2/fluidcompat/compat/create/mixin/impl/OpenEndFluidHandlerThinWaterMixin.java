package me.thanhtnt2.fluidcompat.compat.create.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.create.CreateOpenPipeThinWaterBridge;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.fluids.OpenEndedPipe$OpenEndFluidHandler", remap = false)
public abstract class OpenEndFluidHandlerThinWaterMixin {

    @Inject(
            method = "drainInner(ILnet/neoforged/neoforge/fluids/FluidStack;"
                    + "Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)"
                    + "Lnet/neoforged/neoforge/fluids/FluidStack;",
            at = @At("RETURN"),
            cancellable = true,
            remap = false,
            require = 0)
    private void fluidcompat$pullThinFluidIfEmpty(
            int maxDrain,
            FluidStack resource,
            IFluidHandler.FluidAction action,
            CallbackInfoReturnable<FluidStack> cir) {
        FluidStack current = cir.getReturnValue();
        if (current == null || !current.isEmpty()) {
            return;
        }
        FluidStack pulled = CreateOpenPipeThinWaterBridge.tryDrainThinWater(this, maxDrain, resource, action);
        if (!pulled.isEmpty()) {
            cir.setReturnValue(pulled);
        }
    }
}
