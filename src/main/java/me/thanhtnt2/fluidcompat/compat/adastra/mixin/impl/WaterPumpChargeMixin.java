package me.thanhtnt2.fluidcompat.compat.adastra.mixin.impl;

import me.thanhtnt2.fluidcompat.api.accounting.FluidCreditLedger;
import me.thanhtnt2.fluidcompat.compat.adastra.AdAstraPumpBridge;
import me.thanhtnt2.fluidcompat.compat.adastra.AdAstraPumpStateAccess;
import me.thanhtnt2.fluidcompat.core.compat.PumpSweepHelper;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "earth.terrarium.adastra.common.blockentities.machines.WaterPumpBlockEntity", remap = false)
public class WaterPumpChargeMixin implements AdAstraPumpStateAccess {

    @Unique
    private FluidCreditLedger fluidcompat$ledger;

    @Unique
    private PumpSweepHelper fluidcompat$sweep;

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
            this.fluidcompat$ledger = new FluidCreditLedger();
        }
        if (this.fluidcompat$sweep == null) {
            this.fluidcompat$sweep = new PumpSweepHelper();
        }
        return AdAstraPumpBridge.amountTheWorldPaidFor(
                (BlockEntity) (Object) this, this.fluidcompat$ledger, this.fluidcompat$sweep, amount);
    }

    @Override
    public boolean fluidcompat$hasCredit(int drainPercent) {
        return this.fluidcompat$ledger != null && this.fluidcompat$ledger.creditMillibuckets(drainPercent) > 0L;
    }
}
