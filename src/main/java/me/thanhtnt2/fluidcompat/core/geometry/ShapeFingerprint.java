package me.thanhtnt2.fluidcompat.core.geometry;

import java.util.Arrays;
import java.util.List;

public final class ShapeFingerprint {

    private static final double SCALE = 100_000.0;
    private static final ShapeFingerprint EMPTY = new ShapeFingerprint(new int[0]);

    private final int[] quantized;
    private final int hash;

    private ShapeFingerprint(int[] quantized) {
        this.quantized = quantized;
        this.hash = Arrays.hashCode(quantized);
    }

    public static ShapeFingerprint fromBoxes(List<Box3D> boxes) {
        if (boxes == null || boxes.isEmpty()) {
            return EMPTY;
        }
        int n = boxes.size();
        int[] raw = new int[n * 6];
        int count = 0;
        for (int i = 0; i < n; i++) {
            Box3D b = boxes.get(i);
            int x0 = quantize(b.minX());
            int y0 = quantize(b.minY());
            int z0 = quantize(b.minZ());
            int x1 = quantize(b.maxX());
            int y1 = quantize(b.maxY());
            int z1 = quantize(b.maxZ());
            if (x1 <= x0 || y1 <= y0 || z1 <= z0) {
                continue;
            }
            int base = count * 6;
            raw[base] = x0;
            raw[base + 1] = y0;
            raw[base + 2] = z0;
            raw[base + 3] = x1;
            raw[base + 4] = y1;
            raw[base + 5] = z1;
            count++;
        }
        if (count == 0) {
            return EMPTY;
        }
        if (count == 1) {
            return new ShapeFingerprint(Arrays.copyOf(raw, 6));
        }
        // canonical insertion sort on 6-tuples so Shapes.or(a, b) and Shapes.or(b, a) share L2 entry
        int[] sorted = count == n ? raw : Arrays.copyOf(raw, count * 6);
        for (int i = 1; i < count; i++) {
            int iBase = i * 6;
            int x0 = sorted[iBase];
            int y0 = sorted[iBase + 1];
            int z0 = sorted[iBase + 2];
            int x1 = sorted[iBase + 3];
            int y1 = sorted[iBase + 4];
            int z1 = sorted[iBase + 5];
            int j = i - 1;
            while (j >= 0 && compareTuple(sorted, j * 6, x0, y0, z0, x1, y1, z1) > 0) {
                System.arraycopy(sorted, j * 6, sorted, (j + 1) * 6, 6);
                j--;
            }
            int dst = (j + 1) * 6;
            sorted[dst] = x0;
            sorted[dst + 1] = y0;
            sorted[dst + 2] = z0;
            sorted[dst + 3] = x1;
            sorted[dst + 4] = y1;
            sorted[dst + 5] = z1;
        }
        return new ShapeFingerprint(sorted);
    }

    private static int quantize(double value) {
        double clamped = Math.max(0.0, Math.min(1.0, value));
        return (int) Math.round(clamped * SCALE);
    }

    private static int compareTuple(int[] arr, int off, int x0, int y0, int z0, int x1, int y1, int z1) {
        int c = Integer.compare(arr[off], x0);
        if (c != 0) return c;
        c = Integer.compare(arr[off + 1], y0);
        if (c != 0) return c;
        c = Integer.compare(arr[off + 2], z0);
        if (c != 0) return c;
        c = Integer.compare(arr[off + 3], x1);
        if (c != 0) return c;
        c = Integer.compare(arr[off + 4], y1);
        if (c != 0) return c;
        return Integer.compare(arr[off + 5], z1);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ShapeFingerprint that)) {
            return false;
        }
        return this.hash == that.hash && Arrays.equals(this.quantized, that.quantized);
    }
}
