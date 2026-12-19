package me.thanhtnt2.fluidcompat.compat.modernindustrialization.mixin.impl;

import me.thanhtnt2.fluidcompat.api.accounting.FluidCreditLedger;
import me.thanhtnt2.fluidcompat.compat.modernindustrialization.MiPumpBridge;
import me.thanhtnt2.fluidcompat.compat.modernindustrialization.MiPumpStateAccess;
import me.thanhtnt2.fluidcompat.core.compat.PumpSweepHelper;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "aztech.modern_industrialization.machines.blockentities.AbstractWaterPumpBlockEntity", remap = false)
public class AbstractWaterPumpBlockEntityMixin implements MiPumpStateAccess {

    @Unique
    private FluidCreditLedger fluidcompat$ledger;

    @Unique
    private PumpSweepHelper fluidcompat$sweep;

    @ModifyArg(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Laztech/modern_industrialization/inventory/ConfigurableFluidStack;increment(J)V",
                    remap = false),
            index = 0,
            require = 0,
            remap = false)
    private long fluidcompat$limitPumpedAmount(long requestedMillibuckets) {
        if (this.fluidcompat$ledger == null) {
            this.fluidcompat$ledger = new FluidCreditLedger();
        }
        if (this.fluidcompat$sweep == null) {
            this.fluidcompat$sweep = new PumpSweepHelper();
        }
        return MiPumpBridge.limitPumpedMillibuckets(
                (BlockEntity) (Object) this, this.fluidcompat$ledger, this.fluidcompat$sweep, requestedMillibuckets);
    }

    @Override
    public boolean fluidcompat$hasCredit(int drainPercent) {
        return this.fluidcompat$ledger != null && this.fluidcompat$ledger.creditMillibuckets(drainPercent) > 0L;
    }
}
