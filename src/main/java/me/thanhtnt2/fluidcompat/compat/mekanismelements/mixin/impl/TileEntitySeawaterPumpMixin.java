package me.thanhtnt2.fluidcompat.compat.mekanismelements.mixin.impl;

import me.thanhtnt2.fluidcompat.api.accounting.FluidCreditLedger;
import me.thanhtnt2.fluidcompat.compat.mekanismelements.SeawaterPumpBridge;
import me.thanhtnt2.fluidcompat.compat.mekanismelements.SeawaterPumpStateAccess;
import me.thanhtnt2.fluidcompat.core.compat.PumpSweepHelper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "fixdol.mekanismelements.common.tile.machine.TileEntitySeawaterPump", remap = false)
public class TileEntitySeawaterPumpMixin implements SeawaterPumpStateAccess {

    @Unique
    private FluidCreditLedger fluidcompat$ledger;

    @Unique
    private PumpSweepHelper fluidcompat$sweep;

    @ModifyArg(
            method = "onUpdateServer",
            at = @At(
                    value = "INVOKE",
                    target = "Lmekanism/common/capabilities/fluid/BasicFluidTank;insert(Lnet/neoforged/neoforge/fluids/FluidStack;Lmekanism/api/Action;Lmekanism/api/AutomationType;)Lnet/neoforged/neoforge/fluids/FluidStack;",
                    remap = false),
            index = 0,
            require = 0,
            remap = false)
    private FluidStack fluidcompat$chargeWorldForSeawater(FluidStack seawater) {
        if (this.fluidcompat$ledger == null) {
            this.fluidcompat$ledger = new FluidCreditLedger();
        }
        if (this.fluidcompat$sweep == null) {
            this.fluidcompat$sweep = new PumpSweepHelper();
        }
        return SeawaterPumpBridge.chargeWorld(
                (BlockEntity) (Object) this, this.fluidcompat$ledger, this.fluidcompat$sweep, seawater);
    }

    @Override
    public boolean fluidcompat$hasCreditFor(long requestedMb, int drainPercent) {
        return this.fluidcompat$ledger != null && this.fluidcompat$ledger.hasCreditFor(requestedMb, drainPercent);
    }
}
