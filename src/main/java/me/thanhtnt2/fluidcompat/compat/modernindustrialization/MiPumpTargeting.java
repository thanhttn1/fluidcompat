package me.thanhtnt2.fluidcompat.compat.modernindustrialization;

import net.minecraft.world.level.block.entity.BlockEntity;

public final class MiPumpTargeting {

    private MiPumpTargeting() {
    }

    public static boolean isWaterPump(BlockEntity blockEntity) {
        if (blockEntity == null) {
            return false;
        }
        for (Class<?> type = blockEntity.getClass(); type != null; type = type.getSuperclass()) {
            if (ModernIndustrializationCompatModule.PUMP_CLASS.equals(type.getName())) {
                return true;
            }
        }
        return false;
    }
}
