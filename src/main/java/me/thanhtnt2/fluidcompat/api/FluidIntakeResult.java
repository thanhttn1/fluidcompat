package me.thanhtnt2.fluidcompat.api;

// managed=false means fluid is unmanaged or bypassed (machine runs vanilla logic)
public record FluidIntakeResult(int requestedLevels, int drainedLevels, boolean managed) {

    public static FluidIntakeResult unmanaged(int requestedLevels) {
        return new FluidIntakeResult(requestedLevels, requestedLevels, false);
    }

    public boolean isFullyServed() {
        return drainedLevels >= requestedLevels;
    }
}
