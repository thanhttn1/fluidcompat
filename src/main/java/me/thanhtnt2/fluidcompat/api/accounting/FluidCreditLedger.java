package me.thanhtnt2.fluidcompat.api.accounting;

import java.util.Objects;
import java.util.function.IntUnaryOperator;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.config.ShortfallBehavior;
import org.jetbrains.annotations.Nullable;

public final class FluidCreditLedger {

    public static final long PERCENT_SCALE = 100L;
    public static final long SCALED_PER_LEVEL = FluidCompatApi.MILLIBUCKETS_PER_LEVEL * PERCENT_SCALE;
    public static final int DEFAULT_MAX_LEVELS_PER_CALL = 512;
    public static final int MIN_DRAIN_PERCENT = 1;
    public static final int MAX_DRAIN_PERCENT = 1000;

    private final int maxLevelsPerCall;
    private long creditScaled;

    public FluidCreditLedger() {
        this(DEFAULT_MAX_LEVELS_PER_CALL, 0L);
    }

    public FluidCreditLedger(int maxLevelsPerCall) {
        this(maxLevelsPerCall, 0L);
    }

    public FluidCreditLedger(int maxLevelsPerCall, long initialCreditScaled) {
        if (maxLevelsPerCall < 1) {
            throw new IllegalArgumentException("maxLevelsPerCall must be >= 1: " + maxLevelsPerCall);
        }
        if (initialCreditScaled < 0L) {
            throw new IllegalArgumentException("initialCreditScaled must be >= 0: " + initialCreditScaled);
        }
        this.maxLevelsPerCall = maxLevelsPerCall;
        this.creditScaled = initialCreditScaled;
    }

    public long settle(long requestedMb, long roomMb, IntUnaryOperator payLevels) {
        return settle(requestedMb, roomMb, 100, ShortfallBehavior.SCALE_DOWN, null, payLevels);
    }

    public long settle(long requestedMb, long roomMb, int drainPercent, IntUnaryOperator payLevels) {
        return settle(requestedMb, roomMb, drainPercent, ShortfallBehavior.SCALE_DOWN, null, payLevels);
    }

    public long settle(
            long requestedMb,
            long roomMb,
            int drainPercent,
            ShortfallBehavior shortfall,
            IntUnaryOperator payLevels) {
        return settle(requestedMb, roomMb, drainPercent, shortfall, null, payLevels);
    }

    // invariant: totalGrantedMb * drainPercent + creditScaled == totalDrainedLevels * 12_500L
    public long settle(
            long requestedMb,
            long roomMb,
            int drainPercent,
            ShortfallBehavior shortfall,
            @Nullable IntUnaryOperator probeLevels,
            IntUnaryOperator payLevels) {
        validateDrainPercent(drainPercent);
        Objects.requireNonNull(shortfall, "shortfall");
        Objects.requireNonNull(payLevels, "payLevels");

        long wanted = Math.min(requestedMb, roomMb);
        if (wanted <= 0L) {
            return 0L;
        }
        long maxSafeWanted = Long.MAX_VALUE / drainPercent;
        if (wanted > maxSafeWanted) {
            wanted = maxSafeWanted;
        }

        long neededScaled = wanted * drainPercent;
        if (creditScaled < neededScaled) {
            long missingScaled = neededScaled - creditScaled;
            long exactLevels = Math.ceilDiv(missingScaled, SCALED_PER_LEVEL);
            if (shortfall == ShortfallBehavior.STOP) {
                if (exactLevels > maxLevelsPerCall) {
                    return 0L;
                }
                int ask = (int) exactLevels;
                if (probeLevels != null && probeLevels.applyAsInt(ask) < ask) {
                    return 0L;
                }
                addPaidLevels(payLevels.applyAsInt(ask));
                if (creditScaled < neededScaled) {
                    // keep drained credit instead of voiding it on partial STOP drain
                    return 0L;
                }
            } else {
                int ask = (int) Math.min(maxLevelsPerCall, exactLevels);
                addPaidLevels(payLevels.applyAsInt(ask));
            }
        }

        if (shortfall == ShortfallBehavior.STOP && creditScaled < neededScaled) {
            return 0L;
        }
        long affordableMb = creditScaled / drainPercent;
        long give = Math.min(wanted, affordableMb);
        if (give <= 0L) {
            return 0L;
        }
        creditScaled -= give * drainPercent;
        return give;
    }

    public boolean hasCreditFor(long requestedMb, int drainPercent) {
        validateDrainPercent(drainPercent);
        if (requestedMb <= 0L) {
            return true;
        }
        return creditScaled / drainPercent >= requestedMb;
    }

    public long creditScaled() {
        return creditScaled;
    }

    public long creditMillibuckets(int drainPercent) {
        validateDrainPercent(drainPercent);
        return creditScaled / drainPercent;
    }

    public int maxLevelsPerCall() {
        return maxLevelsPerCall;
    }

    public void setCreditScaled(long creditScaled) {
        if (creditScaled < 0L) {
            throw new IllegalArgumentException("creditScaled must be >= 0: " + creditScaled);
        }
        this.creditScaled = creditScaled;
    }

    public void reset() {
        this.creditScaled = 0L;
    }

    public FluidCreditLedger copy() {
        return new FluidCreditLedger(maxLevelsPerCall, creditScaled);
    }

    // bank full rawPaid (even when > asked, e.g. atomic 8-level vanilla source drain) to prevent voiding
    private void addPaidLevels(int rawPaid) {
        if (rawPaid <= 0) {
            return;
        }
        long maxAddable = (Long.MAX_VALUE - creditScaled) / SCALED_PER_LEVEL;
        long safePaid = Math.min(rawPaid, maxAddable);
        creditScaled += safePaid * SCALED_PER_LEVEL;
    }

    private static void validateDrainPercent(int drainPercent) {
        if (drainPercent < MIN_DRAIN_PERCENT || drainPercent > MAX_DRAIN_PERCENT) {
            throw new IllegalArgumentException("drainPercent out of range [1, 1000]: " + drainPercent);
        }
    }
}
