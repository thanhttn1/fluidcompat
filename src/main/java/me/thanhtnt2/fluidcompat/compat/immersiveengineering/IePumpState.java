package me.thanhtnt2.fluidcompat.compat.immersiveengineering;

import me.thanhtnt2.fluidcompat.api.accounting.FluidCreditLedger;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

public final class IePumpState {

    private final FluidCreditLedger ledger = new FluidCreditLedger();
    private @Nullable Fluid ledgerFluid;

    FluidCreditLedger ledger() {
        return ledger;
    }

    void syncLedgerFluid(@Nullable Fluid fluid) {
        Fluid normalized = ThinFluidPolicy.normalize(fluid);
        if (normalized == null) {
            return;
        }
        if (ledgerFluid != null && !ledgerFluid.isSame(normalized)) {
            ledger.reset();
        }
        ledgerFluid = normalized;
    }
}
