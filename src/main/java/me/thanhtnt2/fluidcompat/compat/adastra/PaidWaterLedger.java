package me.thanhtnt2.fluidcompat.compat.adastra;

import java.util.function.IntUnaryOperator;

/**
 * Exact accounting for a pump that makes fluid every tick: the world pays in whole levels (125 mB each), the pump
 * wants a few millibuckets per call. A level the world paid for but the pump did not use yet stays here as credit and
 * pays the next call, so over any number of calls the pump never receives more than the world gave up. Free of Minecraft
 * types so it can be unit tested.
 *
 * <p>Order on every call: decide what the pump may take, make the world pay, then hand over. A failure in between can
 * only lose fluid (credit that is dropped with the machine), never create it.
 */
public final class PaidWaterLedger {

    static final int MILLIBUCKETS_PER_LEVEL = 125;
    // A guard against an absurd generation setting: never ask the world for more than a bucket's worth in one call
    private static final int MAX_LEVELS_PER_CALL = 8;

    private long creditMillibuckets;

    /**
     * @param requestedMillibuckets what the pump wants to make this call
     * @param roomMillibuckets      what its tank can still take
     * @param payLevels             asks the world for that many levels, returns how many it really gave up
     * @return what the pump may put in its tank now, never more than the world paid for
     */
    public long settle(long requestedMillibuckets, long roomMillibuckets, IntUnaryOperator payLevels) {
        long wanted = Math.min(requestedMillibuckets, roomMillibuckets);
        if (wanted <= 0) {
            return 0;
        }
        if (creditMillibuckets < wanted) {
            long missing = wanted - creditMillibuckets;
            int levels = (int) Math.min(MAX_LEVELS_PER_CALL, (missing + MILLIBUCKETS_PER_LEVEL - 1) / MILLIBUCKETS_PER_LEVEL);
            int paid = Math.max(0, Math.min(levels, payLevels.applyAsInt(levels)));
            creditMillibuckets += (long) paid * MILLIBUCKETS_PER_LEVEL;
        }
        long give = Math.min(wanted, creditMillibuckets);
        creditMillibuckets -= give;
        return give;
    }

    public long creditMillibuckets() {
        return creditMillibuckets;
    }
}
