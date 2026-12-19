package me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators;

import me.thanhtnt2.fluidcompat.api.accounting.FluidCreditLedger;
import me.thanhtnt2.fluidcompat.core.compat.PumpSweepHelper;

public final class MdgPumpState {

    private final FluidCreditLedger ledger = new FluidCreditLedger();
    private final PumpSweepHelper sweep = new PumpSweepHelper();
    private int dryCooldown;

    public FluidCreditLedger ledger() {
        return ledger;
    }

    public PumpSweepHelper sweep() {
        return sweep;
    }

    public int dryCooldown() {
        return dryCooldown;
    }

    public void setDryCooldown(int ticks) {
        this.dryCooldown = Math.max(0, ticks);
    }

    public boolean consumeDryCooldown() {
        if (dryCooldown > 0) {
            dryCooldown--;
            return true;
        }
        return false;
    }
}
