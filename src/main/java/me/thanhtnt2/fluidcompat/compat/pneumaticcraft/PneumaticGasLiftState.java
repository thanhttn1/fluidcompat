package me.thanhtnt2.fluidcompat.compat.pneumaticcraft;

import me.thanhtnt2.fluidcompat.api.accounting.FluidCreditLedger;
import me.thanhtnt2.fluidcompat.core.compat.PumpSweepHelper;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

public final class PneumaticGasLiftState {

    private int lastDepth = Integer.MIN_VALUE;
    private boolean sawFluidAtCurrentDepth;
    private final PumpSweepHelper sweep = new PumpSweepHelper();
    private final FluidCreditLedger ledger = new FluidCreditLedger();
    private @Nullable Fluid ledgerFluid;

    int lastDepth() {
        return lastDepth;
    }

    void resetForDepth(int depth) {
        this.lastDepth = depth;
        this.sawFluidAtCurrentDepth = false;
        this.sweep.cursor().restart();
        this.sweep.resetBackoff();
    }

    void markFluidSeen(int depth, @Nullable Fluid fluid) {
        if (depth != lastDepth) {
            resetForDepth(depth);
        }
        this.sawFluidAtCurrentDepth = true;
        if (fluid != null) {
            this.sweep.setLastFluid(fluid);
        }
    }

    boolean sawFluidAt(int depth) {
        return depth == lastDepth && sawFluidAtCurrentDepth;
    }

    void clearFluidSeen(int depth) {
        if (depth == lastDepth) {
            this.sawFluidAtCurrentDepth = false;
            this.sweep.setLastFluid(null);
        }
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
