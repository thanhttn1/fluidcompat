package me.thanhtnt2.fluidcompat.compat.adastra;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;

final class AdAstraPumpAccess {

    private static final String RESOURCE_CLASS = "earth.terrarium.common_storage_lib.resources.fluid.FluidResource";

    private final VarHandle tankField;
    private final MethodHandle getAmount;
    private final MethodHandle getLimit;

    private static volatile AdAstraPumpAccess instance;
    private static volatile boolean failed;

    private AdAstraPumpAccess(Class<?> pumpClass) throws ReflectiveOperationException {
        this(pumpClass, Class.forName(RESOURCE_CLASS, true, pumpClass.getClassLoader()).getField("BLANK").get(null));
    }

    AdAstraPumpAccess(Class<?> pumpClass, Object blankResource) throws ReflectiveOperationException {
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        Field field = findField(pumpClass, "fluid");
        tankField = MethodHandles.privateLookupIn(field.getDeclaringClass(), lookup).unreflectVarHandle(field);

        Class<?> tankType = field.getType();
        Method rawAmount = findSlotMethod(tankType, "getAmount", 1);
        Method rawLimit = findSlotMethod(tankType, "getLimit", 2);

        getAmount = lookup.unreflect(rawAmount)
                .asType(MethodType.methodType(long.class, Object.class, int.class));
        getLimit = MethodHandles.insertArguments(lookup.unreflect(rawLimit), 2, blankResource)
                .asType(MethodType.methodType(long.class, Object.class, int.class));
    }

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
            FluidCompatLog.warn("[ad_astra] cannot bind Water Pump tank handles ({}); room falls back to unbounded",
                    String.valueOf(error));
            return null;
        }
    }

    long roomOf(Object pump) {
        try {
            Object tank = tankField.get(pump);
            if (tank == null) {
                return Long.MAX_VALUE;
            }
            long amount = (long) getAmount.invokeExact(tank, 0);
            long limit = (long) getLimit.invokeExact(tank, 0);
            return Math.max(0L, limit - amount);
        } catch (Throwable error) {
            FluidCompatLog.errorThrottled("adastra-tank-room", "Ad Astra Water Pump tank room could not be read", error);
            return Long.MAX_VALUE;
        }
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> cur = type; cur != null; cur = cur.getSuperclass()) {
            try {
                return cur.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(type.getName() + "." + name);
    }

    private static Method findSlotMethod(Class<?> type, String name, int parameterCount) throws NoSuchMethodException {
        for (Method method : type.getMethods()) {
            if (name.equals(method.getName())
                    && method.getParameterCount() == parameterCount
                    && method.getParameterTypes()[0] == int.class) {
                return method;
            }
        }
        throw new NoSuchMethodException(type.getName() + "." + name);
    }
}
