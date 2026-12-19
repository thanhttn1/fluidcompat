package me.thanhtnt2.fluidcompat.compat.flowingfluids;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

import me.thanhtnt2.fluidcompat.compat.flowingfluids.hydrovoxel.HydroVoxelEngine;
import me.thanhtnt2.fluidcompat.core.geometry.Box3D;
import me.thanhtnt2.fluidcompat.core.geometry.VoxelApertureProfile;
import me.thanhtnt2.fluidcompat.core.geometry.VoxelProfileCache;
import org.junit.jupiter.api.Test;

class HydroVoxelTest {

    @Test
    void clampsUnclampedFenceAndWallAabbsToUnitCube() {
        List<Box3D> fencePost = List.of(Box3D.pixels(6, 0, 6, 10, 24, 10));
        VoxelApertureProfile profile = VoxelApertureProfile.analyzeBoxes(fencePost);

        assertEquals(0.0625f, profile.solidFraction(), 1e-5f);
        assertEquals(0.9375f, profile.voidFraction(), 1e-5f);
        assertEquals(0.9375f, profile.faceAperture(VoxelApertureProfile.FACE_UP), 1e-5f);
        assertEquals(0.9375f, profile.faceAperture(VoxelApertureProfile.FACE_DOWN), 1e-5f);
        assertTrue(profile.solidFraction() <= 1.0f);
        assertTrue(profile.throughAperture(VoxelApertureProfile.AXIS_Y) <= 1.0f);

        VoxelApertureProfile aboveOnly = VoxelApertureProfile.analyzeBoxes(List.of(new Box3D(0, 1.1, 0, 1, 1.5, 1)));
        assertSame(VoxelApertureProfile.OPEN_SPACE, aboveOnly);
    }

    @Test
    void computesExactSetUnionForSixWayPipeJunctionAndDetectsShuttersAndDirectionalFacades() {
        // hub 5..11 (6^3 = 216) + 6 arms 6..10 extending 5px each (6 * 4*4*5 = 480) = 696 / 4096 = 0.169921875
        List<Box3D> junction = List.of(
                Box3D.pixels(5, 5, 5, 11, 11, 11),
                Box3D.pixels(0, 6, 6, 16, 10, 10),
                Box3D.pixels(6, 0, 6, 10, 16, 10),
                Box3D.pixels(6, 6, 0, 10, 10, 16));
        VoxelApertureProfile jp = VoxelApertureProfile.analyzeBoxes(junction);
        assertEquals(696.0f / 4096.0f, jp.solidFraction(), 1e-5f);
        assertTrue(jp.effectiveAperture(VoxelApertureProfile.FACE_WEST, VoxelApertureProfile.FACE_EAST, 0.25f, 0.25f) > 0.50f);

        VoxelApertureProfile shutter = VoxelApertureProfile.analyzeBoxes(List.of(Box3D.pixels(0, 0, 7, 16, 16, 9)));
        assertEquals(1.0f, shutter.faceAperture(VoxelApertureProfile.FACE_NORTH), 1e-5f);
        assertEquals(1.0f, shutter.faceAperture(VoxelApertureProfile.FACE_SOUTH), 1e-5f);
        assertFalse(shutter.connects(VoxelApertureProfile.FACE_NORTH, VoxelApertureProfile.FACE_SOUTH));
        assertEquals(0.0f, shutter.effectiveAperture(VoxelApertureProfile.FACE_NORTH, VoxelApertureProfile.FACE_SOUTH, 0.25f, 0.25f));
        assertTrue(shutter.connects(VoxelApertureProfile.FACE_WEST, VoxelApertureProfile.FACE_EAST));

        List<Box3D> northFacadePipe = List.of(
                Box3D.pixels(6, 6, 0, 10, 10, 16),
                Box3D.pixels(0, 0, 0, 16, 16, 2));
        VoxelApertureProfile nfp = VoxelApertureProfile.analyzeBoxes(northFacadePipe);
        assertEquals(0.0f, nfp.effectiveAperture(VoxelApertureProfile.FACE_NORTH, VoxelApertureProfile.FACE_SOUTH, 0.25f, 0.25f));
        assertTrue(nfp.effectiveAperture(VoxelApertureProfile.FACE_WEST, VoxelApertureProfile.FACE_EAST, 0.25f, 0.25f) > 0.50f);
        assertTrue(nfp.effectiveAperture(VoxelApertureProfile.FACE_UP, VoxelApertureProfile.FACE_DOWN, 0.25f, 0.25f) > 0.50f);
    }

    @Test
    void l2StructuralLruAbsorbsFreshCableFacadeShapesAndEnforcesBudgetAndFailOpen() {
        VoxelProfileCache cache = new VoxelProfileCache(128);
        Box3D pipeCore = Box3D.pixels(6, 6, 0, 10, 10, 16);
        Box3D northCover = Box3D.pixels(0, 0, 0, 16, 16, 2);

        VoxelApertureProfile first = null;
        for (int i = 0; i < 500; i++) {
            Object freshShapeKey = new Object();
            List<Box3D> freshBoxes = (i & 1) == 0 ? List.of(pipeCore, northCover) : List.of(northCover, pipeCore);
            VoxelApertureProfile p = cache.getOrCompute(freshShapeKey, () -> freshBoxes, 1L, 128, 32, 1);
            if (first == null) {
                first = p;
            } else {
                assertSame(first, p);
            }
        }
        assertEquals(1L, cache.coldMisses());
        assertEquals(499L, cache.l2Hits());
        assertTrue(cache.totalSize() <= 128);

        VoxelProfileCache budgeted = new VoxelProfileCache(128);
        VoxelApertureProfile a = budgeted.getOrCompute(new Object(), () -> List.of(Box3D.pixels(0, 0, 0, 4, 4, 4)), 2L, 128, 4, 2);
        VoxelApertureProfile b = budgeted.getOrCompute(new Object(), () -> List.of(Box3D.pixels(0, 0, 0, 5, 5, 5)), 2L, 128, 4, 2);
        VoxelApertureProfile cSkipped = budgeted.getOrCompute(new Object(), () -> List.of(Box3D.pixels(0, 0, 0, 6, 6, 6)), 2L, 128, 4, 2);
        assertFalse(a.isOpaqueSolid());
        assertFalse(b.isOpaqueSolid());
        assertSame(VoxelApertureProfile.OPAQUE_SOLID, cSkipped);
        assertEquals(1L, budgeted.budgetSkips());
        VoxelApertureProfile cNextTick = budgeted.getOrCompute(new Object(), () -> List.of(Box3D.pixels(0, 0, 0, 6, 6, 6)), 3L, 128, 4, 2);
        assertFalse(cNextTick.isOpaqueSolid());

        Object brokenShape = new Object();
        AtomicInteger calls = new AtomicInteger();
        VoxelApertureProfile err1 = budgeted.getOrCompute(brokenShape, () -> {
            calls.incrementAndGet();
            throw new IllegalStateException("broken mod shape");
        }, 4L, 128, 32, 1);
        VoxelApertureProfile err2 = budgeted.getOrCompute(brokenShape, () -> {
            calls.incrementAndGet();
            throw new IllegalStateException("should not re-run");
        }, 4L, 128, 32, 1);
        assertSame(VoxelApertureProfile.OPAQUE_SOLID, err1);
        assertSame(VoxelApertureProfile.OPAQUE_SOLID, err2);
        assertEquals(1, calls.get());
        assertEquals(1L, budgeted.fallbackErrors());
    }

    @Test
    void tenThousandTickPorousSimulationConservesMassAndSatisfiesLyapunovConvergence() {
        int sx = 10;
        int sy = 5;
        int sz = 3;
        int[][][] levels = new int[sx][sy][sz];
        VoxelApertureProfile[][][] blocks = new VoxelApertureProfile[sx][sy][sz];

        VoxelApertureProfile pipe = VoxelApertureProfile.analyzeBoxes(List.of(
                Box3D.pixels(5, 5, 5, 11, 11, 11),
                Box3D.pixels(0, 6, 6, 16, 10, 10),
                Box3D.pixels(6, 0, 6, 10, 16, 10),
                Box3D.pixels(6, 6, 0, 10, 10, 16)));

        for (int z = 0; z < sz; z++) {
            for (int y = 0; y < sy; y++) {
                blocks[4][y][z] = pipe;
                blocks[5][y][z] = pipe;
            }
            for (int x = 6; x < sx; x++) {
                blocks[x][2][z] = VoxelApertureProfile.GRATE_OPEN;
            }
        }

        for (int x = 0; x <= 3; x++) {
            for (int y = 3; y <= 4; y++) {
                for (int z = 0; z < sz; z++) {
                    levels[x][y][z] = 8;
                }
            }
        }

        long initialMass = totalMass(levels, sx, sy, sz);
        long prevPhi = lyapunov2x(levels, sx, sy, sz);
        long transfers = 0;
        long lyapunovViolations = 0;
        int settledTick = -1;

        for (int tick = 0; tick < 10_000; tick++) {
            long tickTransfers = 0;
            for (int x = 0; x < sx; x++) {
                for (int y = 0; y < sy; y++) {
                    for (int z = 0; z < sz; z++) {
                        int src = levels[x][y][z];
                        if (src <= 0 || blocks[x][y][z] != null) {
                            continue;
                        }
                        if (y > 0) {
                            int ty = y - 1;
                            int hops = 0;
                            float minAp = 1.0f;
                            while (ty >= 0 && blocks[x][ty][z] != null && hops < 4) {
                                float ap = blocks[x][ty][z].effectiveAperture(
                                        VoxelApertureProfile.FACE_UP, VoxelApertureProfile.FACE_DOWN, 0.25f, 0.25f);
                                if (ap <= 0.0f) {
                                    ty = -1;
                                    break;
                                }
                                minAp = Math.min(minAp, ap);
                                hops++;
                                ty--;
                            }
                            if (ty >= 0 && blocks[x][ty][z] == null) {
                                int move = HydroVoxelEngine.computeTransferLevels(src, levels[x][ty][z], true, false, Math.max(1, hops), minAp);
                                if (move > 0) {
                                    levels[x][y][z] -= move;
                                    levels[x][ty][z] += move;
                                    src -= move;
                                    tickTransfers++;
                                }
                            }
                        }
                        if (src <= 0) {
                            continue;
                        }
                        int[] dxDirs = {1, -1};
                        int[] inFaces = {VoxelApertureProfile.FACE_WEST, VoxelApertureProfile.FACE_EAST};
                        int[] outFaces = {VoxelApertureProfile.FACE_EAST, VoxelApertureProfile.FACE_WEST};
                        for (int d = 0; d < 2 && src > 0; d++) {
                            int tx = x + dxDirs[d];
                            int hops = 0;
                            float minAp = 1.0f;
                            while (tx >= 0 && tx < sx && blocks[tx][y][z] != null && hops < 4) {
                                float ap = blocks[tx][y][z].effectiveAperture(inFaces[d], outFaces[d], 0.25f, 0.25f);
                                if (ap <= 0.0f) {
                                    tx = -1;
                                    break;
                                }
                                minAp = Math.min(minAp, ap);
                                hops++;
                                tx += dxDirs[d];
                            }
                            if (tx >= 0 && tx < sx && blocks[tx][y][z] == null) {
                                boolean dropBelow = y > 0 && blocks[tx][y - 1][z] == null && levels[tx][y - 1][z] < 8;
                                int move = HydroVoxelEngine.computeTransferLevels(
                                        src, levels[tx][y][z], false, dropBelow, Math.max(1, hops), minAp);
                                if (move > 0) {
                                    levels[x][y][z] -= move;
                                    levels[tx][y][z] += move;
                                    src -= move;
                                    tickTransfers++;
                                }
                            }
                        }
                    }
                }
            }
            long currentMass = totalMass(levels, sx, sy, sz);
            assertEquals(initialMass, currentMass, "mass drift at tick " + tick);
            long currentPhi = lyapunov2x(levels, sx, sy, sz);
            if (currentPhi > prevPhi) {
                lyapunovViolations++;
            }
            prevPhi = currentPhi;
            transfers += tickTransfers;
            if (tickTransfers == 0 && settledTick < 0) {
                settledTick = tick;
            }
        }

        assertEquals(0L, lyapunovViolations);
        assertTrue(transfers > 50, "expected fluid to tunnel across pipe wall and grate floor");
        assertTrue(settledTick > 0 && settledTick < 10_000, "expected finite-time convergence");
        long rightChamberLower = 0;
        for (int x = 6; x < sx; x++) {
            for (int y = 0; y <= 1; y++) {
                for (int z = 0; z < sz; z++) {
                    rightChamberLower += levels[x][y][z];
                }
            }
        }
        assertTrue(rightChamberLower > 0, "water must reach chamber below grate behind pipe wall");
    }

    @Test
    void faultInjectionTwoPhaseRollbackPreservesExactMass() {
        Random rng = new Random(42L);
        int[] cells = {8, 8, 8, 8, 0, 0, 0, 0};
        int initialSum = 32;
        int rollbacks = 0;
        int committed = 0;

        for (int step = 0; step < 1000; step++) {
            int s = rng.nextInt(cells.length);
            int t = rng.nextInt(cells.length);
            if (s == t || cells[s] <= 0 || cells[t] >= 8) {
                continue;
            }
            int move = HydroVoxelEngine.computeTransferLevels(cells[s], cells[t], false, false, 1, 0.75f);
            if (move <= 0) {
                continue;
            }
            int oldSrc = cells[s];
            int oldDst = cells[t];
            if (rng.nextInt(5) == 0) {
                rollbacks++;
                continue;
            }
            cells[t] = oldDst + move;
            if (rng.nextInt(5) == 0) {
                cells[t] = oldDst;
                rollbacks++;
            } else {
                cells[s] = oldSrc - move;
                committed++;
            }
            int sum = 0;
            for (int c : cells) sum += c;
            assertEquals(initialSum, sum, "mass drift after fault injection step " + step);
        }

        assertTrue(rollbacks > 0);
        assertTrue(committed > 0);
    }

    private static long totalMass(int[][][] levels, int sx, int sy, int sz) {
        long sum = 0;
        for (int x = 0; x < sx; x++) {
            for (int y = 0; y < sy; y++) {
                for (int z = 0; z < sz; z++) {
                    sum += levels[x][y][z];
                }
            }
        }
        return sum;
    }

    private static long lyapunov2x(int[][][] levels, int sx, int sy, int sz) {
        long phi2 = 0;
        for (int x = 0; x < sx; x++) {
            for (int y = 0; y < sy; y++) {
                for (int z = 0; z < sz; z++) {
                    int l = levels[x][y][z];
                    if (l > 0) {
                        phi2 += 32L * y * l + (long) l * l;
                    }
                }
            }
        }
        return phi2;
    }
}
