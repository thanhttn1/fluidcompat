package me.thanhtnt2.fluidcompat.compat.enderio;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;

import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.IFluidTank;
import org.jetbrains.annotations.Nullable;

final class EnderIoDrainAccess {

    private static volatile @Nullable EnderIoDrainAccess cached;
    private static volatile boolean attempted;

    private final MethodHandle canAct;
    private final MethodHandle getFluidTank;
    private final MethodHandle getEnergyStorage;
    private final MethodHandle consumeEnergy;
    private final VarHandle consumedField;
    private final VarHandle typeField;

    private EnderIoDrainAccess(
            MethodHandle canAct,
            MethodHandle getFluidTank,
            MethodHandle getEnergyStorage,
            MethodHandle consumeEnergy,
            VarHandle consumedField,
            VarHandle typeField) {
        this.canAct = canAct;
        this.getFluidTank = getFluidTank;
        this.getEnergyStorage = getEnergyStorage;
        this.consumeEnergy = consumeEnergy;
        this.consumedField = consumedField;
        this.typeField = typeField;
    }

    static @Nullable EnderIoDrainAccess of(BlockEntity drain) {
        if (!attempted) {
            resolveOnce(drain.getClass());
        }
        return cached;
    }

    private static synchronized void resolveOnce(Class<?> drainClass) {
        if (attempted) {
            return;
        }
        try {
            MethodHandles.Lookup publicLookup = MethodHandles.publicLookup();
            MethodHandles.Lookup privateLookup = MethodHandles.privateLookupIn(drainClass, MethodHandles.lookup());

            MethodHandle canActHandle = publicLookup.findVirtual(
                    drainClass, "canAct", MethodType.methodType(boolean.class))
                    .asType(MethodType.methodType(boolean.class, Object.class));

            Class<?> tankClass = drainClass.getMethod("getFluidTank").getReturnType();
            MethodHandle tankHandle = publicLookup.findVirtual(
                    drainClass, "getFluidTank", MethodType.methodType(tankClass))
                    .asType(MethodType.methodType(IFluidTank.class, Object.class));

            Class<?> energyClass = drainClass.getMethod("getEnergyStorage").getReturnType();
            MethodHandle energyHandle = publicLookup.findVirtual(
                    drainClass, "getEnergyStorage", MethodType.methodType(energyClass))
                    .asType(MethodType.methodType(IEnergyStorage.class, Object.class));

            MethodHandle consumeHandle = publicLookup.findVirtual(
                    energyClass, "consumeEnergy", MethodType.methodType(int.class, int.class, boolean.class))
                    .asType(MethodType.methodType(int.class, Object.class, int.class, boolean.class));

            VarHandle consumed = privateLookup.findVarHandle(drainClass, "consumed", int.class);
            VarHandle type = privateLookup.findVarHandle(drainClass, "type", Fluid.class);

            cached = new EnderIoDrainAccess(canActHandle, tankHandle, energyHandle, consumeHandle, consumed, type);
        } catch (ReflectiveOperationException | LinkageError error) {
            FluidCompatLog.warn("[enderio] Drain sweep access unavailable: {}", error.toString());
            cached = null;
        } finally {
            attempted = true;
        }
    }

    boolean canAct(BlockEntity drain) {
        try {
            return (boolean) canAct.invokeExact((Object) drain);
        } catch (Throwable error) {
            return false;
        }
    }

    @Nullable IFluidTank tank(BlockEntity drain) {
        try {
            return (IFluidTank) getFluidTank.invokeExact((Object) drain);
        } catch (Throwable error) {
            return null;
        }
    }

    @Nullable IEnergyStorage energyStorage(BlockEntity drain) {
        try {
            return (IEnergyStorage) getEnergyStorage.invokeExact((Object) drain);
        } catch (Throwable error) {
            return null;
        }
    }

    int consumed(BlockEntity drain) {
        return (int) consumedField.get(drain);
    }

    void setConsumed(BlockEntity drain, int value) {
        consumedField.set(drain, value);
    }

    void setType(BlockEntity drain, Fluid fluid) {
        typeField.set(drain, fluid);
    }

    int consumeEnergy(IEnergyStorage storage, int amount) {
        try {
            return (int) consumeEnergy.invokeExact((Object) storage, amount, false);
        } catch (Throwable error) {
            return storage.extractEnergy(amount, false);
        }
    }
}
