package me.thanhtnt2.fluidcompat.compat.gtceu;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.util.Collection;

import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

final class GtPumpAccess {

    private static final String GT_VALUES_CLASS = "com.gregtechceu.gtceu.api.GTValues";

    private static volatile @Nullable GtPumpAccess instance;
    private static volatile boolean failed;

    private final VarHandle pumpQueueField;
    private final VarHandle cacheField;
    private final VarHandle energyContainerField;
    private final MethodHandle queueAccessor;
    private final MethodHandle getPumpHeadY;
    private final MethodHandle fillInternal;
    private final MethodHandle getFluidInTank;
    private final MethodHandle getTankCapacity;
    private final MethodHandle getTier;
    private final MethodHandle getPos;
    private final MethodHandle getLevel;
    private final MethodHandle getHolder;
    private final MethodHandle holderSelf;
    private final MethodHandle getEnergyStored;
    private final MethodHandle changeEnergy;
    private final long[] voltages;

    private GtPumpAccess(Class<?> machine) throws ReflectiveOperationException {
        MethodHandles.Lookup publicLookup = MethodHandles.publicLookup();
        MethodHandles.Lookup callerLookup = MethodHandles.lookup();

        Field pqField = findField(machine, "pumpQueue");
        Field cacheF = findField(machine, "cache");
        Field energyF = findField(machine, "energyContainer");

        pumpQueueField = varHandle(pqField, callerLookup);
        cacheField = varHandle(cacheF, callerLookup);
        energyContainerField = varHandle(energyF, callerLookup);

        Class<?> pqType = pqField.getType();
        Class<?> queueReturn = pqType.getMethod("queue").getReturnType();
        queueAccessor = MethodHandles.privateLookupIn(pqType, callerLookup)
                .findVirtual(pqType, "queue", MethodType.methodType(queueReturn))
                .asType(MethodType.methodType(Object.class, Object.class));

        getPumpHeadY = publicLookup.findVirtual(machine, "getPumpHeadY", MethodType.methodType(int.class))
                .asType(MethodType.methodType(int.class, Object.class));

        Class<?> cacheType = cacheF.getType();
        fillInternal = publicLookup.findVirtual(
                cacheType, "fillInternal", MethodType.methodType(int.class, FluidStack.class, IFluidHandler.FluidAction.class))
                .asType(MethodType.methodType(int.class, Object.class, FluidStack.class, IFluidHandler.FluidAction.class));
        getFluidInTank = publicLookup.findVirtual(
                cacheType, "getFluidInTank", MethodType.methodType(FluidStack.class, int.class))
                .asType(MethodType.methodType(FluidStack.class, Object.class, int.class));
        getTankCapacity = publicLookup.findVirtual(
                cacheType, "getTankCapacity", MethodType.methodType(int.class, int.class))
                .asType(MethodType.methodType(int.class, Object.class, int.class));

        getTier = publicLookup.findVirtual(machine, "getTier", MethodType.methodType(int.class))
                .asType(MethodType.methodType(int.class, Object.class));
        getPos = publicLookup.findVirtual(machine, "getPos", MethodType.methodType(BlockPos.class))
                .asType(MethodType.methodType(BlockPos.class, Object.class));
        getLevel = publicLookup.findVirtual(machine, "getLevel", MethodType.methodType(Level.class))
                .asType(MethodType.methodType(Level.class, Object.class));

        Class<?> holderType = machine.getMethod("getHolder").getReturnType();
        getHolder = publicLookup.findVirtual(machine, "getHolder", MethodType.methodType(holderType))
                .asType(MethodType.methodType(Object.class, Object.class));
        holderSelf = publicLookup.findVirtual(holderType, "self", MethodType.methodType(BlockEntity.class))
                .asType(MethodType.methodType(BlockEntity.class, Object.class));

        Class<?> energyType = energyF.getType();
        getEnergyStored = publicLookup.findVirtual(energyType, "getEnergyStored", MethodType.methodType(long.class))
                .asType(MethodType.methodType(long.class, Object.class));
        changeEnergy = publicLookup.findVirtual(energyType, "changeEnergy", MethodType.methodType(long.class, long.class))
                .asType(MethodType.methodType(long.class, Object.class, long.class));

        voltages = (long[]) Class.forName(GT_VALUES_CLASS, true, machine.getClassLoader()).getField("V").get(null);
        if (voltages == null || voltages.length == 0) {
            throw new IllegalStateException("GTValues.V is empty");
        }
    }

    static @Nullable GtPumpAccess of(Object machine) {
        if (failed) {
            return null;
        }
        GtPumpAccess ready = instance;
        if (ready != null) {
            return ready;
        }
        return resolveOnce(machine.getClass());
    }

    private static synchronized @Nullable GtPumpAccess resolveOnce(Class<?> machineClass) {
        if (failed) {
            return null;
        }
        if (instance != null) {
            return instance;
        }
        try {
            instance = new GtPumpAccess(machineClass);
            return instance;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            failed = true;
            FluidCompatLog.warn("[gtceu] pump leftover sweep unavailable: {}", String.valueOf(error));
            return null;
        }
    }

    private static Field findField(Class<?> start, String name) throws NoSuchFieldException {
        for (Class<?> type = start; type != null; type = type.getSuperclass()) {
            try {
                return type.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static VarHandle varHandle(Field field, MethodHandles.Lookup callerLookup) throws IllegalAccessException {
        return MethodHandles.privateLookupIn(field.getDeclaringClass(), callerLookup).unreflectVarHandle(field);
    }

    BlockPos pos(Object machine) throws Throwable {
        return (BlockPos) getPos.invokeExact(machine);
    }

    Level level(Object machine) throws Throwable {
        return (Level) getLevel.invokeExact(machine);
    }

    @Nullable BlockEntity blockEntity(Object machine) {
        try {
            Object holder = getHolder.invokeExact(machine);
            return holder != null ? (BlockEntity) holderSelf.invokeExact(holder) : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    int pumpHeadY(Object machine) throws Throwable {
        return (int) getPumpHeadY.invokeExact(machine);
    }

    boolean queueIsEmpty(Object machine) throws Throwable {
        Object queue = pumpQueueField.get(machine);
        if (queue == null) {
            return true;
        }
        Object inner = queueAccessor.invokeExact(queue);
        return inner instanceof Collection<?> collection && collection.isEmpty();
    }

    int fill(Object machine, FluidStack stack, IFluidHandler.FluidAction action) throws Throwable {
        Object cache = cacheField.get(machine);
        return (int) fillInternal.invokeExact(cache, stack, action);
    }

    FluidStack tankFluid(Object machine) throws Throwable {
        Object cache = cacheField.get(machine);
        return (FluidStack) getFluidInTank.invokeExact(cache, 0);
    }

    int tankCapacity(Object machine) throws Throwable {
        Object cache = cacheField.get(machine);
        return (int) getTankCapacity.invokeExact(cache, 0);
    }

    long cycleCost(Object machine) throws Throwable {
        int tier = (int) getTier.invokeExact(machine);
        int clamped = Math.max(0, Math.min(tier, voltages.length - 1));
        return voltages[clamped] * 2L;
    }

    long energyStored(Object machine) throws Throwable {
        Object energy = energyContainerField.get(machine);
        return (long) getEnergyStored.invokeExact(energy);
    }

    void spendEnergy(Object machine, long amount) throws Throwable {
        Object energy = energyContainerField.get(machine);
        long ignored = (long) changeEnergy.invokeExact(energy, -amount);
    }
}
