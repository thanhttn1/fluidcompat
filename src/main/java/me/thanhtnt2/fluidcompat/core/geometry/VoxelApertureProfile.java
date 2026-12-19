package me.thanhtnt2.fluidcompat.core.geometry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class VoxelApertureProfile {

    // face indices match net.minecraft.core.Direction.get3DDataValue()
    public static final int FACE_DOWN = 0;
    public static final int FACE_UP = 1;
    public static final int FACE_NORTH = 2;
    public static final int FACE_SOUTH = 3;
    public static final int FACE_WEST = 4;
    public static final int FACE_EAST = 5;

    // axis indices match net.minecraft.core.Direction.Axis.ordinal()
    public static final int AXIS_X = 0;
    public static final int AXIS_Y = 1;
    public static final int AXIS_Z = 2;

    private static final double EPS = 1e-6;
    private static final double FACE_SLAB = 1e-4;
    private static final int[] FACE_TO_AXIS = {AXIS_Y, AXIS_Y, AXIS_Z, AXIS_Z, AXIS_X, AXIS_X};

    public static final VoxelApertureProfile OPAQUE_SOLID = new VoxelApertureProfile(
            1.0f, new float[]{0, 0, 0, 0, 0, 0}, new float[]{0, 0, 0}, 0L, 0);

    public static final VoxelApertureProfile OPEN_SPACE = new VoxelApertureProfile(
            0.0f, new float[]{1, 1, 1, 1, 1, 1}, new float[]{1, 1, 1}, allPairsMask(), 0x3F);

    public static final VoxelApertureProfile GRATE_OPEN = new VoxelApertureProfile(
            0.25f, new float[]{0.75f, 0.75f, 0.75f, 0.75f, 0.75f, 0.75f},
            new float[]{0.75f, 0.75f, 0.75f}, allPairsMask(), 0x3F);

    private final float solidFraction;
    private final float[] faceAperture;
    private final float[] throughAperture;
    private final long connectivityMatrix;
    private final int openFaceMask;

    private VoxelApertureProfile(
            float solidFraction,
            float[] faceAperture,
            float[] throughAperture,
            long connectivityMatrix,
            int openFaceMask) {
        this.solidFraction = solidFraction;
        this.faceAperture = faceAperture;
        this.throughAperture = throughAperture;
        this.connectivityMatrix = connectivityMatrix;
        this.openFaceMask = openFaceMask;
    }

    private static long allPairsMask() {
        long mask = 0L;
        for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 6; j++) {
                mask |= 1L << (i * 6 + j);
            }
        }
        return mask;
    }

    public float solidFraction() {
        return solidFraction;
    }

    public float voidFraction() {
        return 1.0f - solidFraction;
    }

    public float faceAperture(Direction face) {
        return faceAperture[face.get3DDataValue()];
    }

    public float faceAperture(int faceIndex) {
        return faceAperture[faceIndex];
    }

    public float throughAperture(Direction.Axis axis) {
        return throughAperture[axis.ordinal()];
    }

    public float throughAperture(int axisIndex) {
        return throughAperture[axisIndex];
    }

    public int openFaceMask() {
        return openFaceMask;
    }

    public boolean isOpaqueSolid() {
        return connectivityMatrix == 0L || solidFraction >= 1.0f - 1e-5f;
    }

    public boolean connects(Direction inFace, Direction outFace) {
        return connects(inFace.get3DDataValue(), outFace.get3DDataValue());
    }

    public boolean connects(int inFaceIndex, int outFaceIndex) {
        return ((connectivityMatrix >>> (inFaceIndex * 6 + outFaceIndex)) & 1L) != 0L;
    }

    public float effectiveAperture(Direction inFace, Direction outFace, float minFaceThreshold, float minVoidThreshold) {
        return effectiveAperture(inFace.get3DDataValue(), outFace.get3DDataValue(), minFaceThreshold, minVoidThreshold);
    }

    public float effectiveAperture(int inFaceIdx, int outFaceIdx, float minFaceThreshold, float minVoidThreshold) {
        if (voidFraction() < minVoidThreshold || !connects(inFaceIdx, outFaceIdx)) {
            return 0.0f;
        }
        float aIn = faceAperture[inFaceIdx];
        float aOut = faceAperture[outFaceIdx];
        if (aIn < minFaceThreshold || aOut < minFaceThreshold) {
            return 0.0f;
        }
        float bottleneck = Math.min(aIn, aOut);
        if ((inFaceIdx ^ 1) == outFaceIdx) {
            float thru = throughAperture[FACE_TO_AXIS[inFaceIdx]];
            float clearance = Math.max(thru, Math.min(bottleneck, voidFraction() * 0.5f));
            bottleneck = Math.min(bottleneck, thru > EPS ? thru : clearance);
        } else {
            bottleneck = Math.min(bottleneck, voidFraction());
        }
        return bottleneck >= minFaceThreshold ? bottleneck : 0.0f;
    }

    public static VoxelApertureProfile analyze(VoxelShape shape) {
        if (shape == null) {
            return OPAQUE_SOLID;
        }
        if (shape.isEmpty()) {
            return OPEN_SPACE;
        }
        return analyzeAabbs(shape.toAabbs());
    }

    public static VoxelApertureProfile analyzeAabbs(List<AABB> aabbs) {
        if (aabbs == null || aabbs.isEmpty()) {
            return OPEN_SPACE;
        }
        List<Box3D> boxes = new ArrayList<>(aabbs.size());
        for (int i = 0; i < aabbs.size(); i++) {
            boxes.add(Box3D.fromAabb(aabbs.get(i)));
        }
        return analyzeBoxes(boxes);
    }

    public static VoxelApertureProfile analyzeBoxes(List<Box3D> rawBoxes) {
        if (rawBoxes == null || rawBoxes.isEmpty()) {
            return OPEN_SPACE;
        }

        // clamp unclamped MC AABBs (e.g. fences/walls with maxY=1.5) into [0, 1]^3 inside analyze()
        double[] clamped = new double[rawBoxes.size() * 6];
        int boxCount = 0;
        for (int i = 0; i < rawBoxes.size(); i++) {
            Box3D b = rawBoxes.get(i);
            double x0 = clamp01d(b.minX());
            double y0 = clamp01d(b.minY());
            double z0 = clamp01d(b.minZ());
            double x1 = clamp01d(b.maxX());
            double y1 = clamp01d(b.maxY());
            double z1 = clamp01d(b.maxZ());
            if (x1 - x0 <= EPS || y1 - y0 <= EPS || z1 - z0 <= EPS) {
                continue;
            }
            int off = boxCount * 6;
            clamped[off] = x0;
            clamped[off + 1] = y0;
            clamped[off + 2] = z0;
            clamped[off + 3] = x1;
            clamped[off + 4] = y1;
            clamped[off + 5] = z1;
            boxCount++;
        }

        if (boxCount == 0) {
            return OPEN_SPACE;
        }
        if (boxCount == 1
                && clamped[0] <= EPS && clamped[1] <= EPS && clamped[2] <= EPS
                && clamped[3] >= 1.0 - EPS && clamped[4] >= 1.0 - EPS && clamped[5] >= 1.0 - EPS) {
            return OPAQUE_SOLID;
        }

        double[] xs = uniqueCoords(clamped, boxCount, 0);
        double[] ys = uniqueCoords(clamped, boxCount, 1);
        double[] zs = uniqueCoords(clamped, boxCount, 2);

        int nx = xs.length - 1;
        int ny = ys.length - 1;
        int nz = zs.length - 1;
        int totalCells = nx * ny * nz;
        boolean[] solid = new boolean[totalCells];

        for (int bi = 0; bi < boxCount; bi++) {
            int off = bi * 6;
            double bx0 = clamped[off];
            double by0 = clamped[off + 1];
            double bz0 = clamped[off + 2];
            double bx1 = clamped[off + 3];
            double by1 = clamped[off + 4];
            double bz1 = clamped[off + 5];
            for (int ix = 0; ix < nx; ix++) {
                double mx = 0.5 * (xs[ix] + xs[ix + 1]);
                if (mx < bx0 || mx > bx1) continue;
                for (int iy = 0; iy < ny; iy++) {
                    double my = 0.5 * (ys[iy] + ys[iy + 1]);
                    if (my < by0 || my > by1) continue;
                    int base = (ix * ny + iy) * nz;
                    for (int iz = 0; iz < nz; iz++) {
                        double mz = 0.5 * (zs[iz] + zs[iz + 1]);
                        if (mz >= bz0 && mz <= bz1) {
                            solid[base + iz] = true;
                        }
                    }
                }
            }
        }

        double solidVol = 0.0;
        for (int ix = 0; ix < nx; ix++) {
            double dx = xs[ix + 1] - xs[ix];
            for (int iy = 0; iy < ny; iy++) {
                double dxdy = dx * (ys[iy + 1] - ys[iy]);
                int base = (ix * ny + iy) * nz;
                for (int iz = 0; iz < nz; iz++) {
                    if (solid[base + iz]) {
                        solidVol += dxdy * (zs[iz + 1] - zs[iz]);
                    }
                }
            }
        }
        float solidFrac = clamp01f(solidVol);

        float[] faceAp = new float[6];
        double downOpen = 0.0;
        double upOpen = 0.0;
        for (int ix = 0; ix < nx; ix++) {
            double dx = xs[ix + 1] - xs[ix];
            for (int iz = 0; iz < nz; iz++) {
                double area = dx * (zs[iz + 1] - zs[iz]);
                if (!solid[(ix * ny) * nz + iz]) downOpen += area;
                if (!solid[(ix * ny + (ny - 1)) * nz + iz]) upOpen += area;
            }
        }
        double northOpen = 0.0;
        double southOpen = 0.0;
        for (int ix = 0; ix < nx; ix++) {
            double dx = xs[ix + 1] - xs[ix];
            for (int iy = 0; iy < ny; iy++) {
                double area = dx * (ys[iy + 1] - ys[iy]);
                int base = (ix * ny + iy) * nz;
                if (!solid[base]) northOpen += area;
                if (!solid[base + (nz - 1)]) southOpen += area;
            }
        }
        double westOpen = 0.0;
        double eastOpen = 0.0;
        for (int iy = 0; iy < ny; iy++) {
            double dy = ys[iy + 1] - ys[iy];
            for (int iz = 0; iz < nz; iz++) {
                double area = dy * (zs[iz + 1] - zs[iz]);
                if (!solid[iy * nz + iz]) westOpen += area;
                if (!solid[((nx - 1) * ny + iy) * nz + iz]) eastOpen += area;
            }
        }
        faceAp[FACE_DOWN] = clamp01f(downOpen);
        faceAp[FACE_UP] = clamp01f(upOpen);
        faceAp[FACE_NORTH] = clamp01f(northOpen);
        faceAp[FACE_SOUTH] = clamp01f(southOpen);
        faceAp[FACE_WEST] = clamp01f(westOpen);
        faceAp[FACE_EAST] = clamp01f(eastOpen);

        float[] thruAp = new float[3];
        double openX = 0.0;
        for (int iy = 0; iy < ny; iy++) {
            double dy = ys[iy + 1] - ys[iy];
            for (int iz = 0; iz < nz; iz++) {
                boolean blocked = false;
                for (int ix = 0; ix < nx; ix++) {
                    if (solid[(ix * ny + iy) * nz + iz]) {
                        blocked = true;
                        break;
                    }
                }
                if (!blocked) openX += dy * (zs[iz + 1] - zs[iz]);
            }
        }
        double openY = 0.0;
        for (int ix = 0; ix < nx; ix++) {
            double dx = xs[ix + 1] - xs[ix];
            for (int iz = 0; iz < nz; iz++) {
                boolean blocked = false;
                for (int iy = 0; iy < ny; iy++) {
                    if (solid[(ix * ny + iy) * nz + iz]) {
                        blocked = true;
                        break;
                    }
                }
                if (!blocked) openY += dx * (zs[iz + 1] - zs[iz]);
            }
        }
        double openZ = 0.0;
        for (int ix = 0; ix < nx; ix++) {
            double dx = xs[ix + 1] - xs[ix];
            for (int iy = 0; iy < ny; iy++) {
                boolean blocked = false;
                int base = (ix * ny + iy) * nz;
                for (int iz = 0; iz < nz; iz++) {
                    if (solid[base + iz]) {
                        blocked = true;
                        break;
                    }
                }
                if (!blocked) openZ += dx * (ys[iy + 1] - ys[iy]);
            }
        }
        thruAp[AXIS_X] = clamp01f(openX);
        thruAp[AXIS_Y] = clamp01f(openY);
        thruAp[AXIS_Z] = clamp01f(openZ);

        // intra-voxel 3D connected components -> 36-bit face-to-face connectivity matrix
        int[] component = new int[totalCells];
        int[] queue = new int[totalCells];
        int compId = 0;
        long connMatrix = 0L;

        for (int start = 0; start < totalCells; start++) {
            if (solid[start] || component[start] != 0) continue;
            compId++;
            int head = 0;
            int tail = 0;
            queue[tail++] = start;
            component[start] = compId;
            int touchedFaces = 0;

            while (head < tail) {
                int idx = queue[head++];
                int iz = idx % nz;
                int rem = idx / nz;
                int iy = rem % ny;
                int ix = rem / ny;

                if (iy == 0) touchedFaces |= 1 << FACE_DOWN;
                if (iy == ny - 1) touchedFaces |= 1 << FACE_UP;
                if (iz == 0) touchedFaces |= 1 << FACE_NORTH;
                if (iz == nz - 1) touchedFaces |= 1 << FACE_SOUTH;
                if (ix == 0) touchedFaces |= 1 << FACE_WEST;
                if (ix == nx - 1) touchedFaces |= 1 << FACE_EAST;

                if (ix > 0) {
                    int n = ((ix - 1) * ny + iy) * nz + iz;
                    if (!solid[n] && component[n] == 0) { component[n] = compId; queue[tail++] = n; }
                }
                if (ix + 1 < nx) {
                    int n = ((ix + 1) * ny + iy) * nz + iz;
                    if (!solid[n] && component[n] == 0) { component[n] = compId; queue[tail++] = n; }
                }
                if (iy > 0) {
                    int n = (ix * ny + (iy - 1)) * nz + iz;
                    if (!solid[n] && component[n] == 0) { component[n] = compId; queue[tail++] = n; }
                }
                if (iy + 1 < ny) {
                    int n = (ix * ny + (iy + 1)) * nz + iz;
                    if (!solid[n] && component[n] == 0) { component[n] = compId; queue[tail++] = n; }
                }
                if (iz > 0) {
                    int n = (ix * ny + iy) * nz + (iz - 1);
                    if (!solid[n] && component[n] == 0) { component[n] = compId; queue[tail++] = n; }
                }
                if (iz + 1 < nz) {
                    int n = (ix * ny + iy) * nz + (iz + 1);
                    if (!solid[n] && component[n] == 0) { component[n] = compId; queue[tail++] = n; }
                }
            }

            for (int f1 = 0; f1 < 6; f1++) {
                if ((touchedFaces & (1 << f1)) == 0) continue;
                for (int f2 = 0; f2 < 6; f2++) {
                    if ((touchedFaces & (1 << f2)) != 0) {
                        connMatrix |= 1L << (f1 * 6 + f2);
                    }
                }
            }
        }

        int openMask = 0;
        for (int f = 0; f < 6; f++) {
            if (faceAp[f] > FACE_SLAB) {
                openMask |= 1 << f;
            }
        }
        return new VoxelApertureProfile(solidFrac, faceAp, thruAp, connMatrix, openMask);
    }

    private static double[] uniqueCoords(double[] clamped, int boxCount, int axis) {
        double[] raw = new double[boxCount * 2 + 2];
        int k = 0;
        raw[k++] = 0.0;
        raw[k++] = 1.0;
        for (int i = 0; i < boxCount; i++) {
            int off = i * 6 + axis;
            raw[k++] = clamped[off];
            raw[k++] = clamped[off + 3];
        }
        Arrays.sort(raw, 0, k);
        double[] unique = new double[k];
        int u = 0;
        for (int i = 0; i < k; i++) {
            if (u == 0 || raw[i] - unique[u - 1] > EPS) {
                unique[u++] = raw[i];
            }
        }
        return Arrays.copyOf(unique, u);
    }

    private static double clamp01d(double value) {
        if (Double.isNaN(value) || value <= 0.0) return 0.0;
        return Math.min(1.0, value);
    }

    private static float clamp01f(double value) {
        return (float) clamp01d(value);
    }

    @Override
    public String toString() {
        return String.format(
                "Profile[solid=%.1f%%, void=%.1f%%, faces(D=%.2f,U=%.2f,N=%.2f,S=%.2f,W=%.2f,E=%.2f), thru(X=%.2f,Y=%.2f,Z=%.2f)]",
                solidFraction * 100f, voidFraction() * 100f,
                faceAperture[0], faceAperture[1], faceAperture[2], faceAperture[3], faceAperture[4], faceAperture[5],
                throughAperture[0], throughAperture[1], throughAperture[2]);
    }
}
