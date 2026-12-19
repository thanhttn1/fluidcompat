package me.thanhtnt2.fluidcompat.core.geometry;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class VoxelProfileCache {

    private int maxTotalEntries;
    private int l1Cap;
    private int l2Cap;
    private final IdentityHashMap<Object, VoxelApertureProfile> l1Identity;
    private final LinkedHashMap<ShapeFingerprint, VoxelApertureProfile> l2Structural;

    private long lastTick = Long.MIN_VALUE;
    private int coldAnalysesThisTick;

    private long l1Hits;
    private long l2Hits;
    private long coldMisses;
    private long budgetSkips;
    private long l1Clears;
    private long fallbackErrors;

    public VoxelProfileCache(int maxTotalEntries) {
        setMaxTotalEntries(maxTotalEntries);
        this.l1Identity = new IdentityHashMap<>(Math.min(1024, this.l1Cap));
        this.l2Structural = new LinkedHashMap<>(Math.min(1024, this.l2Cap), 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<ShapeFingerprint, VoxelApertureProfile> eldest) {
                return size() > VoxelProfileCache.this.l2Cap;
            }
        };
    }

    public synchronized void setMaxTotalEntries(int maxEntries) {
        int clamped = Math.max(64, maxEntries);
        this.maxTotalEntries = clamped;
        this.l1Cap = Math.max(32, clamped / 2);
        this.l2Cap = Math.max(32, clamped - this.l1Cap);
    }

    public VoxelApertureProfile getOrCompute(
            VoxelShape shape, long gameTick, int maxCachedShapes, int maxColdPerTick, int slowdown) {
        if (shape == null || shape == Shapes.block()) {
            synchronized (this) {
                l1Hits++;
            }
            return VoxelApertureProfile.OPAQUE_SOLID;
        }
        if (shape == Shapes.empty() || shape.isEmpty()) {
            synchronized (this) {
                l1Hits++;
            }
            return VoxelApertureProfile.OPEN_SPACE;
        }
        return getOrCompute(shape, () -> extractBoxes(shape), gameTick, maxCachedShapes, maxColdPerTick, slowdown);
    }

    public synchronized VoxelApertureProfile getOrCompute(
            Object shapeKey,
            Supplier<List<Box3D>> boxExtractor,
            long gameTick,
            int maxCachedShapes,
            int maxColdPerTick,
            int slowdown) {
        if (shapeKey == null) {
            l1Hits++;
            return VoxelApertureProfile.OPAQUE_SOLID;
        }
        if (maxCachedShapes != maxTotalEntries) {
            setMaxTotalEntries(maxCachedShapes);
        }

        VoxelApertureProfile fromL1 = l1Identity.get(shapeKey);
        if (fromL1 != null) {
            l1Hits++;
            return fromL1;
        }

        List<Box3D> boxes;
        try {
            boxes = boxExtractor.get();
        } catch (RuntimeException ex) {
            fallbackErrors++;
            putL1(shapeKey, VoxelApertureProfile.OPAQUE_SOLID);
            return VoxelApertureProfile.OPAQUE_SOLID;
        }

        // L2 structural LRU absorbs fresh Shapes.or allocations (cable_facades) and per-BE MI shapes without spending cold budget
        ShapeFingerprint fingerprint = ShapeFingerprint.fromBoxes(boxes);
        VoxelApertureProfile fromL2 = l2Structural.get(fingerprint);
        if (fromL2 != null) {
            l2Hits++;
            putL1(shapeKey, fromL2);
            return fromL2;
        }

        if (gameTick != lastTick) {
            lastTick = gameTick;
            coldAnalysesThisTick = 0;
        }
        int effectiveBudget = Math.max(1, Math.max(1, maxColdPerTick) / Math.max(1, slowdown));
        if (coldAnalysesThisTick >= effectiveBudget) {
            budgetSkips++;
            return VoxelApertureProfile.OPAQUE_SOLID;
        }
        coldAnalysesThisTick++;
        coldMisses++;

        VoxelApertureProfile computed;
        try {
            computed = VoxelApertureProfile.analyzeBoxes(boxes);
        } catch (RuntimeException ex) {
            fallbackErrors++;
            computed = VoxelApertureProfile.OPAQUE_SOLID;
        }
        l2Structural.put(fingerprint, computed);
        putL1(shapeKey, computed);
        return computed;
    }

    private void putL1(Object key, VoxelApertureProfile value) {
        if (l1Identity.size() >= l1Cap) {
            l1Identity.clear();
            l1Clears++;
        }
        l1Identity.put(key, value);
    }

    private static List<Box3D> extractBoxes(VoxelShape shape) {
        List<AABB> aabbs = shape.toAabbs();
        if (aabbs.isEmpty()) {
            return List.of();
        }
        List<Box3D> out = new ArrayList<>(aabbs.size());
        for (int i = 0; i < aabbs.size(); i++) {
            out.add(Box3D.fromAabb(aabbs.get(i)));
        }
        return out;
    }

    public synchronized void clear() {
        l1Identity.clear();
        l2Structural.clear();
        lastTick = Long.MIN_VALUE;
        coldAnalysesThisTick = 0;
    }

    public synchronized int l1Size() {
        return l1Identity.size();
    }

    public synchronized int l2Size() {
        return l2Structural.size();
    }

    public synchronized int totalSize() {
        return l1Identity.size() + l2Structural.size();
    }

    public synchronized long l1Hits() {
        return l1Hits;
    }

    public synchronized long l2Hits() {
        return l2Hits;
    }

    public synchronized long coldMisses() {
        return coldMisses;
    }

    public synchronized long budgetSkips() {
        return budgetSkips;
    }

    public synchronized long l1Clears() {
        return l1Clears;
    }

    public synchronized long fallbackErrors() {
        return fallbackErrors;
    }
}
