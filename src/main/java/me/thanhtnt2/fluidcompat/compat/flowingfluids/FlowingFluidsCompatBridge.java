package me.thanhtnt2.fluidcompat.compat.flowingfluids;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;

import me.thanhtnt2.fluidcompat.config.WaterlogFlowOverride;
import me.thanhtnt2.fluidcompat.core.OptionalBackends;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import traben.flowing_fluids.config.FFConfig;

public final class FlowingFluidsCompatBridge {

    private static final Field WATERLOG_MODE_FIELD;
    private static final String WATERLOG_MODE_FIELD_NAME;
    private static final MethodHandle IS_LEVELED_HANDLE;
    private static final MethodHandle SET_AMOUNT_HANDLE;

    static {
        Field modeField = findField(FFConfig.class, "waterLogFlowModeV2");
        if (modeField != null) {
            WATERLOG_MODE_FIELD_NAME = "waterLogFlowModeV2";
        } else {
            modeField = findField(FFConfig.class, "waterLogFlowMode");
            WATERLOG_MODE_FIELD_NAME = modeField != null ? "waterLogFlowMode" : "<missing>";
        }
        WATERLOG_MODE_FIELD = modeField;

        MethodHandle isLeveled = null;
        MethodHandle setAmount = null;
        try {
            Class<?> waterlogging = Class.forName("traben.flowing_fluids.FFWaterlogging");
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            isLeveled = lookup.findStatic(waterlogging, "isLeveled",
                    MethodType.methodType(boolean.class, BlockState.class));
            setAmount = lookup.findStatic(waterlogging, "setAmount",
                    MethodType.methodType(boolean.class, LevelAccessor.class, BlockPos.class, BlockState.class, int.class));
        } catch (Throwable ignored) {
            // FF 1.0.x has no FFWaterlogging class
        }
        IS_LEVELED_HANDLE = isLeveled;
        SET_AMOUNT_HANDLE = setAmount;
    }

    private FlowingFluidsCompatBridge() {
    }

    public static String waterlogModeFieldName() {
        return WATERLOG_MODE_FIELD_NAME;
    }

    public static boolean hasWaterlogModeField() {
        return WATERLOG_MODE_FIELD != null;
    }

    public static Enum<?> readWaterlogFlowMode(FFConfig config) {
        if (config == null || WATERLOG_MODE_FIELD == null) {
            return null;
        }
        try {
            Object value = WATERLOG_MODE_FIELD.get(config);
            return value instanceof Enum<?> mode ? mode : null;
        } catch (IllegalAccessException | RuntimeException error) {
            return null;
        }
    }

    public static String readWaterlogFlowModeName(FFConfig config) {
        Enum<?> mode = readWaterlogFlowMode(config);
        return mode == null ? "<unavailable>" : mode.name();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Enum<?> writeWaterlogFlowMode(FFConfig config, WaterlogFlowOverride requested)
            throws IllegalAccessException, IllegalArgumentException {
        if (WATERLOG_MODE_FIELD == null) {
            throw new IllegalStateException("FFConfig has neither waterLogFlowModeV2 nor waterLogFlowMode");
        }
        Class<?> fieldType = WATERLOG_MODE_FIELD.getType();
        if (!fieldType.isEnum()) {
            throw new IllegalStateException("FFConfig." + WATERLOG_MODE_FIELD_NAME + " is not an enum: " + fieldType.getName());
        }
        Enum<?> target = Enum.valueOf((Class<? extends Enum>) fieldType, requested.name());
        WATERLOG_MODE_FIELD.set(config, target);
        return target;
    }

    public static boolean isWaterlogModeIgnore() {
        if (!OptionalBackends.isFlowingFluidsLoaded()) {
            return false;
        }
        try {
            FFConfig config = OptionalBackends.FlowingFluids.api().getConfig();
            Enum<?> mode = readWaterlogFlowMode(config);
            return mode != null && "IGNORE".equals(mode.name());
        } catch (RuntimeException | LinkageError error) {
            return false;
        }
    }

    public static boolean isLeveledWaterloggable(BlockState state) {
        if (IS_LEVELED_HANDLE == null || state == null) {
            return false;
        }
        try {
            return (boolean) IS_LEVELED_HANDLE.invokeExact(state);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean clearLeveledWaterlog(LevelAccessor level, BlockPos pos, BlockState state) {
        if (SET_AMOUNT_HANDLE == null || !isLeveledWaterloggable(state)) {
            return false;
        }
        try {
            return (boolean) SET_AMOUNT_HANDLE.invokeExact(level, pos, state, 0);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Field findField(Class<?> owner, String name) {
        try {
            Field field = owner.getField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException | RuntimeException ignored) {
            return null;
        }
    }
}
