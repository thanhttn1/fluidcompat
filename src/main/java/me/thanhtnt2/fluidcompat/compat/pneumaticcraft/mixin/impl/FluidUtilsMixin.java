package me.thanhtnt2.fluidcompat.compat.pneumaticcraft.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.PneumaticPickupBridge;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "me.desht.pneumaticcraft.common.util.FluidUtils", remap = false)
public class FluidUtilsMixin {

    @Redirect(
            method = "tryPickupFluid(Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;ZLnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/neoforged/neoforge/fluids/FluidStack;",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/common/ModConfigSpec$BooleanValue;get()Ljava/lang/Object;",
                    remap = false),
            remap = false)
    private static Object fluidcompat$ignoreInfiniteWaterRule(ModConfigSpec.BooleanValue pneumaticCraftOption) {
        return PneumaticPickupBridge.dontUpdateInfiniteWaterSources(pneumaticCraftOption);
    }
}
