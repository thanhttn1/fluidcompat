package me.thanhtnt2.fluidcompat.compat.adastra.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.adastra.AdAstraPumpBridge;
import me.thanhtnt2.fluidcompat.compat.adastra.PaidWaterLedger;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Makes the world pay for the water the Ad Astra Water Pump adds to its tank. Its own mixin and config on purpose: the
 * thin water hook and this one apply or fail independently. The pump's ledger is a field added to the machine, so
 * nothing needs cleaning up when it is removed. Mojang names at runtime on NeoForge 1.21.1, so nothing is remapped.
 */
@Pseudo
@Mixin(targets = "earth.terrarium.adastra.common.blockentities.machines.WaterPumpBlockEntity", remap = false)
public class WaterPumpChargeMixin {

    @Unique
    private PaidWaterLedger fluidcompat$ledger;

    /** The amount handed to the tank's insert: what Ad Astra wanted, cut down to what the world paid for. */
    @ModifyArg(
            method = "pump",
            at = @At(value = "INVOKE",
                    target = "Learth/terrarium/common_storage_lib/fluid/impl/SimpleFluidStorage;insert(Learth/terrarium/common_storage_lib/resources/fluid/FluidResource;JZ)J",
                    remap = false),
            index = 1,
            remap = false,
            require = 0)
    private long fluidcompat$onlyWhatTheWorldPaid(long amount) {
        if (this.fluidcompat$ledger == null) {
            this.fluidcompat$ledger = new PaidWaterLedger();
        }
        return AdAstraPumpBridge.amountTheWorldPaidFor((BlockEntity) (Object) this, this.fluidcompat$ledger, amount);
    }
}
