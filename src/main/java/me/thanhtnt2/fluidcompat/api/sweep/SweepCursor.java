package me.thanhtnt2.fluidcompat.api.sweep;

public final class SweepCursor {

    private int nextOffset;

    public int nextOffset() {
        return nextOffset;
    }

    public void advanceTo(int offset) {
        this.nextOffset = Math.max(0, offset);
    }

    public void restart() {
        this.nextOffset = 0;
    }
}
