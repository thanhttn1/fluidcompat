package me.thanhtnt2.fluidcompat.core.sweep;

import java.util.Arrays;

final class ReachTable {

    private static final int MAX_REACH = 63;
    private static final ReachTable EMPTY = new ReachTable(0, new byte[0], new byte[0]);
    private static volatile ReachTable current = EMPTY;

    private final int reach;
    private final byte[] dx;
    private final byte[] dz;

    private ReachTable(int reach, byte[] dx, byte[] dz) {
        this.reach = reach;
        this.dx = dx;
        this.dz = dz;
    }

    static ReachTable forReach(int reach) {
        int clamped = Math.max(0, Math.min(reach, MAX_REACH));
        if (clamped <= 1) {
            return EMPTY;
        }
        ReachTable table = current;
        if (table.reach != clamped) {
            table = build(clamped);
            current = table;
        }
        return table;
    }

    int reach() {
        return reach;
    }

    int size() {
        return dx.length;
    }

    int dx(int index) {
        return dx[index];
    }

    int dz(int index) {
        return dz[index];
    }

    private static ReachTable build(int reach) {
        int maxCells = (2 * reach + 1) * (2 * reach + 1);
        long[] keyed = new long[maxCells];
        int count = 0;
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                int squared = x * x + z * z;
                if (squared > reach * reach || Math.abs(x) + Math.abs(z) <= 1) {
                    continue;
                }
                // pack distance in high bits so one sort orders nearest-first
                keyed[count++] = ((long) squared << 16) | ((x + 64L) << 8) | (z + 64L);
            }
        }
        long[] used = Arrays.copyOf(keyed, count);
        Arrays.sort(used);
        byte[] dx = new byte[count];
        byte[] dz = new byte[count];
        for (int index = 0; index < count; index++) {
            dx[index] = (byte) (((used[index] >> 8) & 0xFF) - 64);
            dz[index] = (byte) ((used[index] & 0xFF) - 64);
        }
        return new ReachTable(reach, dx, dz);
    }
}
