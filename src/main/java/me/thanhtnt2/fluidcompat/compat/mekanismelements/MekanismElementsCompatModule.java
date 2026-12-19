package me.thanhtnt2.fluidcompat.compat.mekanismelements;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.api.compat.PumpProbeRegistry;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.world.level.material.Fluids;

public final class MekanismElementsCompatModule implements CompatModule {

    public static final String ID = "mekanism_elements";
    public static final String THIN_WATER_ID = "mekanism_elements_thin_water";
    public static final String PUMP_CLASS = "fixdol.mekanismelements.common.tile.machine.TileEntitySeawaterPump";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "mekanismelements";
    }

    @Override
    public String displayName() {
        return "Mekanism Elements (Seawater Pump)";
    }

    @Override
    public void initialize() {
        PumpProbeRegistry.registerClassName(ID, PUMP_CLASS, Fluids.WATER);
        loadPumpClass();
        reportChargeHook();
        reportThinWaterHook();
    }

    private static void loadPumpClass() {
        try {
            Class.forName(PUMP_CLASS, false, MekanismElementsCompatModule.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError error) {
            FluidCompatLog.warn("[mekanism_elements] could not load TileEntitySeawaterPump: " + error);
        }
    }

    private static void reportChargeHook() {
        if (CompatMixinState.isApplied(ID)) {
            FluidCompatLog.info("[mekanism_elements] Seawater Pump hook allowed");
            return;
        }
        FluidCompatLog.warn("[mekanism_elements] Seawater Pump hook is NOT applied; the pump keeps vanilla behaviour");
    }

    private static void reportThinWaterHook() {
        if (CompatMixinState.isApplied(THIN_WATER_ID)) {
            FluidCompatLog.info("[mekanism_elements] Seawater Pump thin water hook allowed");
        } else if (CompatMixinState.hasVerdict(THIN_WATER_ID)) {
            FluidCompatLog.warn("[mekanism_elements] Seawater Pump thin water hook NOT allowed");
        } else {
            FluidCompatLog.warn("[mekanism_elements] Seawater Pump thin water hook was never asked");
        }
    }
}
