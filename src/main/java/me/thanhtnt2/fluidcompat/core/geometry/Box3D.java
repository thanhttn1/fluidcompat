package me.thanhtnt2.fluidcompat.core.geometry;

import net.minecraft.world.phys.AABB;

public record Box3D(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {

    public static Box3D fromAabb(AABB aabb) {
        return new Box3D(aabb.minX, aabb.minY, aabb.minZ, aabb.maxX, aabb.maxY, aabb.maxZ);
    }

    public static Box3D pixels(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return new Box3D(minX / 16.0, minY / 16.0, minZ / 16.0, maxX / 16.0, maxY / 16.0, maxZ / 16.0);
    }
}
