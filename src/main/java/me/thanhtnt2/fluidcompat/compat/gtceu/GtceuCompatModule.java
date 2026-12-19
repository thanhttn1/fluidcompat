package me.thanhtnt2.fluidcompat.compat.gtceu;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.api.compat.PumpProbeRegistry;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.PipeBlockMatcher;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

public final class GtceuCompatModule implements CompatModule {

    public static final String ID = "gtceu";
    private static final String VERDICT_ID = "gtceu_pump";
    private static final String PUMP_CLASS = "com.gregtechceu.gtceu.common.machine.electric.PumpMachine";
    private static final String PIPE_BLOCK_CLASS = "com.gregtechceu.gtceu.api.block.PipeBlock";
    private static final String MACHINE_BE_INTERFACE = "com.gregtechceu.gtceu.api.machine.IMachineBlockEntity";

    private static final ClassValue<MethodHandle> META_MACHINE_GETTER = new ClassValue<>() {
        @Override
        protected @Nullable MethodHandle computeValue(Class<?> type) {
            if (!implementsInterface(type, MACHINE_BE_INTERFACE)) {
                return null;
            }
            try {
                Class<?> metaType = type.getMethod("getMetaMachine").getReturnType();
                return MethodHandles.publicLookup()
                        .findVirtual(type, "getMetaMachine", MethodType.methodType(metaType))
                        .asType(MethodType.methodType(Object.class, Object.class));
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return null;
            }
        }
    };

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "gtceu";
    }

    @Override
    public String displayName() {
        return "GregTech CEu Modern (Pump, Pipe)";
    }

    @Override
    public void contributePipes() {
        PipeBlockMatcher.addModuleClassName(PIPE_BLOCK_CLASS);
    }

    @Override
    public void initialize() {
        PumpProbeRegistry.register("gtceu.pump", GtceuCompatModule::isPumpBlockEntity);
        loadPumpClass();
        if (!CompatMixinState.hasVerdict(VERDICT_ID)) {
            FluidCompatLog.warn("[gtceu] Pump hook never got a verdict");
            return;
        }
        if (!CompatMixinState.isApplied(VERDICT_ID)) {
            FluidCompatLog.warn("[gtceu] Pump hook is NOT allowed; pump keeps GregTech behaviour");
            return;
        }
        FluidCompatLog.info("[gtceu] Pump hook allowed (verified target 7.0.2)");
    }

    private static boolean isPumpBlockEntity(BlockEntity be) {
        MethodHandle getter = META_MACHINE_GETTER.get(be.getClass());
        if (getter == null) {
            return false;
        }
        try {
            Object meta = getter.invokeExact((Object) be);
            return meta != null && isPumpClass(meta.getClass());
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isPumpClass(Class<?> type) {
        for (Class<?> cur = type; cur != null; cur = cur.getSuperclass()) {
            if (PUMP_CLASS.equals(cur.getName())) {
                return true;
            }
        }
        return false;
    }

    private static boolean implementsInterface(Class<?> type, String ifaceName) {
        for (Class<?> cur = type; cur != null; cur = cur.getSuperclass()) {
            for (Class<?> iface : cur.getInterfaces()) {
                if (ifaceName.equals(iface.getName()) || implementsInterface(iface, ifaceName)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void loadPumpClass() {
        try {
            Class.forName(PUMP_CLASS, false, GtceuCompatModule.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError ignored) {
        }
    }
}
