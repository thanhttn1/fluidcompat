package me.thanhtnt2.fluidcompat.compat.pneumaticcraft;

import me.thanhtnt2.fluidcompat.api.accounting.FluidCreditLedger;
import me.thanhtnt2.fluidcompat.core.compat.PumpSweepHelper;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

public final class PneumaticHopperState {

    private long idleUntil;
    private final PumpSweepHelper sweep = new PumpSweepHelper();
    private final FluidCreditLedger ledger = new FluidCreditLedger();
    private @Nullable Fluid ledgerFluid;

    long idleUntil() {
        return idleUntil;
    }

    void setIdleUntil(long gameTime) {
        this.idleUntil = gameTime;
    }

    PumpSweepHelper sweep() {
        return sweep;
    }

    FluidCreditLedger ledger() {
        return ledger;
    }

    @Nullable Fluid ledgerFluid() {
        return ledger.creditScaled() > 0L ? ledgerFluid : null;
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
