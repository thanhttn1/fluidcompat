package me.thanhtnt2.fluidcompat.compat.mekanism;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

final class MekanismPumpAccess {

    private static final String UPGRADE_CLASS = "mekanism.api.Upgrade";

    private final VarHandle fluidTankField;
    private final VarHandle activeTypeField;
    private final VarHandle upgradeComponentField;
    private final MethodHandle hasFilterUpgrade;
    private final MethodHandle tankIsEmpty;
    private final MethodHandle tankGetFluid;
    private final MethodHandle tankGetNeeded;
    private final MethodHandle tankIsFluidEqual;
    private final MethodHandle getOutputHandle;
    private final MethodHandle suckOutputHandle;

    private static volatile MekanismPumpAccess instance;
    private static volatile boolean failed;

    private MekanismPumpAccess(Class<?> pumpClass) throws ReflectiveOperationException {
        this(pumpClass, Class.forName(UPGRADE_CLASS, true, pumpClass.getClassLoader()));
    }

    MekanismPumpAccess(Class<?> pumpClass, Class<?> upgradeClass) throws ReflectiveOperationException {
        MethodHandles.Lookup lookup = MethodHandles.lookup();

        Field fluidTank = findField(pumpClass, "fluidTank");
        fluidTankField = MethodHandles.privateLookupIn(fluidTank.getDeclaringClass(), lookup).unreflectVarHandle(fluidTank);

        Field activeType = findField(pumpClass, "activeType");
        activeTypeField = MethodHandles.privateLookupIn(activeType.getDeclaringClass(), lookup).unreflectVarHandle(activeType);

        Field upgradeComp = findField(pumpClass, "upgradeComponent");
        upgradeComponentField = MethodHandles.privateLookupIn(upgradeComp.getDeclaringClass(), lookup)
                .unreflectVarHandle(upgradeComp);

        Object filterEnum = upgradeClass.getField("FILTER").get(null);
        Method isInstalled = upgradeComp.getType().getMethod("isUpgradeInstalled", upgradeClass);
        hasFilterUpgrade = MethodHandles.insertArguments(lookup.unreflect(isInstalled), 1, filterEnum)
                .asType(MethodType.methodType(boolean.class, Object.class));

        Class<?> tankClass = fluidTank.getType();
        tankIsEmpty = lookup.unreflect(tankClass.getMethod("isEmpty"))
                .asType(MethodType.methodType(boolean.class, Object.class));
        tankGetFluid = lookup.unreflect(tankClass.getMethod("getFluid"))
                .asType(MethodType.methodType(FluidStack.class, Object.class));
        tankGetNeeded = lookup.unreflect(tankClass.getMethod("getNeeded"))
                .asType(MethodType.methodType(int.class, Object.class));
        tankIsFluidEqual = lookup.unreflect(tankClass.getMethod("isFluidEqual", FluidStack.class))
                .asType(MethodType.methodType(boolean.class, Object.class, FluidStack.class));

        Method getOutput = findDeclaredMethod(pumpClass, "getOutput", Fluid.class, boolean.class);
        getOutputHandle = MethodHandles.privateLookupIn(getOutput.getDeclaringClass(), lookup).unreflect(getOutput)
                .asType(MethodType.methodType(FluidStack.class, Object.class, Fluid.class, boolean.class));

        Method suckOut = findDeclaredMethod(pumpClass, "suck", FluidStack.class, BlockPos.class, boolean.class);
        suckOutputHandle = MethodHandles.privateLookupIn(suckOut.getDeclaringClass(), lookup).unreflect(suckOut)
                .asType(MethodType.methodType(void.class, Object.class, FluidStack.class, BlockPos.class, boolean.class));
    }

    static MekanismPumpAccess of(Object pump) {
        if (failed) {
            return null;
        }
        MekanismPumpAccess ready = instance;
        if (ready != null) {
            return ready;
        }
        try {
            ready = new MekanismPumpAccess(pump.getClass());
            instance = ready;
            return ready;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            failed = true;
            FluidCompatLog.warn("[mekanism] cannot bind Electric Pump handles ({}); thin-water sweep disabled",
                    String.valueOf(error));
            return null;
        }
    }

    boolean hasFilterUpgrade(Object pump) throws Throwable {
        Object comp = upgradeComponentField.get(pump);
        return comp != null && (boolean) hasFilterUpgrade.invokeExact(comp);
    }

    FluidStack activeType(Object pump) {
        FluidStack active = (FluidStack) activeTypeField.get(pump);
        return active == null ? FluidStack.EMPTY : active;
    }

    boolean tankIsEmpty(Object pump) throws Throwable {
        Object tank = fluidTankField.get(pump);
        return tank == null || (boolean) tankIsEmpty.invokeExact(tank);
    }

    FluidStack tankFluid(Object pump) throws Throwable {
        Object tank = fluidTankField.get(pump);
        if (tank == null) {
            return FluidStack.EMPTY;
        }
        FluidStack fluid = (FluidStack) tankGetFluid.invokeExact(tank);
        return fluid == null ? FluidStack.EMPTY : fluid;
    }

    int tankNeeded(Object pump) throws Throwable {
        Object tank = fluidTankField.get(pump);
        return tank == null ? 0 : (int) tankGetNeeded.invokeExact(tank);
    }

    boolean tankAcceptsFluid(Object pump, FluidStack stack) throws Throwable {
        Object tank = fluidTankField.get(pump);
        if (tank == null) {
            return false;
        }
        if ((boolean) tankIsEmpty.invokeExact(tank)) {
            return true;
        }
        return (boolean) tankIsFluidEqual.invokeExact(tank, stack);
    }

    FluidStack getOutput(Object pump, Fluid fluid, boolean filter) throws Throwable {
        return (FluidStack) getOutputHandle.invokeExact(pump, fluid, filter);
    }

    void suckOutput(Object pump, FluidStack stack, BlockPos pos, boolean add) throws Throwable {
        suckOutputHandle.invokeExact(pump, stack, pos, add);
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

    private static Method findDeclaredMethod(Class<?> type, String name, Class<?>... params)
            throws NoSuchMethodException {
        for (Class<?> cur = type; cur != null; cur = cur.getSuperclass()) {
            try {
                return cur.getDeclaredMethod(name, params);
            } catch (NoSuchMethodException ignored) {
            }
        }
        throw new NoSuchMethodException(type.getName() + "." + name);
    }
}
