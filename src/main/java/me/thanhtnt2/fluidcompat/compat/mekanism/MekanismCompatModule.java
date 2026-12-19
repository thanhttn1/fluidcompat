package me.thanhtnt2.fluidcompat.compat.mekanism;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.api.compat.PumpProbeRegistry;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;

public final class MekanismCompatModule implements CompatModule {

    public static final String ID = "mekanism";
    public static final String THIN_WATER_ID = "mekanism_thin_water";
    public static final String PLENISHER_ID = "mekanism_plenisher";
    public static final String ELECTRIC_PUMP_CLASS = "mekanism.common.tile.machine.TileEntityElectricPump";
    public static final String PLENISHER_CLASS = "mekanism.common.tile.machine.TileEntityFluidicPlenisher";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "mekanism";
    }

    @Override
    public String displayName() {
        return "Mekanism (Electric Pump, Fluidic Plenisher)";
    }

    @Override
    public void initialize() {
        PumpProbeRegistry.register(
                ID,
                be -> matchesHierarchy(be.getClass(), ELECTRIC_PUMP_CLASS),
                MekanismPumpBridge::displayFluidOf);
        loadClass(ELECTRIC_PUMP_CLASS);
        loadClass(PLENISHER_CLASS);
        if (CompatMixinState.isApplied(ID)) {
            FluidCompatLog.info("[mekanism] Electric Pump hook active");
        } else {
            FluidCompatLog.warn("[mekanism] Electric Pump hook is NOT applied; the pump keeps vanilla Mekanism behaviour");
        }
        if (CompatMixinState.isApplied(THIN_WATER_ID)) {
            FluidCompatLog.info("[mekanism] Electric Pump thin-water & sweep hook active");
        } else if (CompatMixinState.hasVerdict(THIN_WATER_ID)) {
            FluidCompatLog.warn("[mekanism] Electric Pump thin-water hook NOT applied");
        }
        if (CompatMixinState.isApplied(PLENISHER_ID)) {
            FluidCompatLog.info("[mekanism] Fluidic Plenisher thin-layer refund hook active");
        } else if (CompatMixinState.hasVerdict(PLENISHER_ID)) {
            FluidCompatLog.warn("[mekanism] Fluidic Plenisher refund hook NOT applied");
        }
    }

    private static void loadClass(String className) {
        try {
            Class.forName(className, false, MekanismCompatModule.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError error) {
            FluidCompatLog.warn("[mekanism] could not load " + className + ": " + error);
        }
    }

    private static boolean matchesHierarchy(Class<?> type, String className) {
        for (Class<?> cur = type; cur != null; cur = cur.getSuperclass()) {
            if (className.equals(cur.getName())) {
                return true;
            }
        }
        return false;
    }
}
