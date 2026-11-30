package me.thanhtnt2.fluidcompat.compat.adastra;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;

/**
 * Reads how much room the Ad Astra Water Pump's tank has left, by name, so Fluid Compat has no compile-time link to Ad
 * Astra or its storage library. Without it the world could be charged for water that does not fit. If anything is not
 * as expected the room is reported as unknown (the caller then asks for the whole amount) and one line is logged.
 */
final class AdAstraPumpAccess {

    private static final String RESOURCE_CLASS = "earth.terrarium.common_storage_lib.resources.fluid.FluidResource";

    private final Field tankField;
    private final Method getAmount;
    private final Method getLimit;
    private final Object blankResource;

    private static volatile AdAstraPumpAccess instance;
    private static volatile boolean failed;

    private AdAstraPumpAccess(Class<?> pump) throws ReflectiveOperationException {
        tankField = pump.getDeclaredField("fluid");
        tankField.setAccessible(true);
        Class<?> tankType = tankField.getType();
        getAmount = findMethod(tankType, "getAmount", 1);
        getLimit = findMethod(tankType, "getLimit", 2);
        blankResource = Class.forName(RESOURCE_CLASS, true, pump.getClassLoader()).getField("BLANK").get(null);
    }

    /** @return the access, or null when the pump is not shaped as expected */
    static AdAstraPumpAccess of(Object pump) {
        if (failed) {
            return null;
        }
        AdAstraPumpAccess ready = instance;
        if (ready != null) {
            return ready;
        }
        try {
            ready = new AdAstraPumpAccess(pump.getClass());
            instance = ready;
            return ready;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            failed = true;
            FluidCompatLog.warn("[ad_astra] cannot read the Water Pump tank ({}); the world may be charged for water that does not fit",
                    String.valueOf(error));
            return null;
        }
    }

    /** Free room in the tank in millibuckets (the platform amount on NeoForge), or Long.MAX_VALUE when unknown. */
    long roomOf(Object pump) {
        try {
            Object tank = tankField.get(pump);
            long amount = (Long) getAmount.invoke(tank, 0);
            long limit = (Long) getLimit.invoke(tank, 0, blankResource);
            return Math.max(0L, limit - amount);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            FluidCompatLog.errorThrottled("adastra-tank-room", "Ad Astra Water Pump tank room could not be read", error);
            return Long.MAX_VALUE;
        }
    }

    private static Method findMethod(Class<?> type, String name, int parameters) /* first parameter is the slot index */ throws NoSuchMethodException {
        for (Method method : type.getMethods()) {
            if (name.equals(method.getName()) && method.getParameterCount() == parameters && method.getParameterTypes()[0] == int.class) {
                return method;
            }
        }
        throw new NoSuchMethodException(type.getName() + "." + name);
    }
}
