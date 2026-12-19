package me.thanhtnt2.fluidcompat.compat.mekanism;

import me.thanhtnt2.fluidcompat.api.accounting.FluidCreditLedger;
import me.thanhtnt2.fluidcompat.core.compat.PumpSweepHelper;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

public final class MekanismPumpState {

    public static final long BUCKET_MB = 1000L;

    private final FluidCreditLedger ledger = new FluidCreditLedger();
    private final PumpSweepHelper sweep = new PumpSweepHelper();
    private @Nullable Fluid ledgerFluid;
    // fractional heavy water in 1/1000 mB units: totalHeavyMb * 1000 + heavyRemainder == totalWaterMb * heavyPerBucket
    private long heavyWaterRemainder;

    public FluidCreditLedger ledger() {
        return ledger;
    }

    public PumpSweepHelper sweep() {
        return sweep;
    }

    public long heavyWaterRemainder() {
        return heavyWaterRemainder;
    }

    public void syncFluid(@Nullable Fluid fluid) {
        Fluid normalized = ThinFluidPolicy.normalize(fluid);
        if (normalized == null) {
            return;
        }
        if (ledgerFluid != null && !ledgerFluid.isSame(normalized)) {
            ledger.reset();
            heavyWaterRemainder = 0L;
        }
        ledgerFluid = normalized;
    }

    public static long waterRoomForHeavyWater(long heavyRoomMb, int heavyPerBucket, long heavyRemainder) {
        if (heavyRoomMb <= 0L || heavyPerBucket <= 0) {
            return 0L;
        }
        long maxNumerator = heavyRoomMb * BUCKET_MB - heavyRemainder;
        if (maxNumerator <= 0L) {
            return 0L;
        }
        return Math.min(BUCKET_MB, maxNumerator / heavyPerBucket);
    }

    public long produceHeavyWater(long grantedWaterMb, int heavyPerBucket) {
        if (grantedWaterMb <= 0L || heavyPerBucket <= 0) {
            return 0L;
        }
        long total = grantedWaterMb * heavyPerBucket + heavyWaterRemainder;
        long give = total / BUCKET_MB;
        heavyWaterRemainder = total % BUCKET_MB;
        return give;
    }
}
