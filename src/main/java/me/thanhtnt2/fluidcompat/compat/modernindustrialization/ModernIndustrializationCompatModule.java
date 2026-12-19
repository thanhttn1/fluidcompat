package me.thanhtnt2.fluidcompat.compat.modernindustrialization;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.api.compat.PumpProbeRegistry;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.world.level.material.Fluids;

public final class ModernIndustrializationCompatModule implements CompatModule {

    public static final String ID = "modern_industrialization";
    public static final String THIN_WATER_ID = "modern_industrialization_thin_water";
    public static final String PUMP_CLASS =
            "aztech.modern_industrialization.machines.blockentities.AbstractWaterPumpBlockEntity";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "modern_industrialization";
    }

    @Override
    public String displayName() {
        return "Modern Industrialization (Water Pumps)";
    }

    @Override
    public void initialize() {
        PumpProbeRegistry.registerClassName(ID, PUMP_CLASS, Fluids.WATER);
        loadPumpClass();
        if (CompatMixinState.isApplied(ID)) {
            FluidCompatLog.info("[modern_industrialization] Water Pump hook active");
        } else {
            FluidCompatLog.warn("[modern_industrialization] Water Pump hook is NOT applied; pumps keep vanilla MI behaviour");
        }
        if (CompatMixinState.isApplied(THIN_WATER_ID)) {
            FluidCompatLog.info("[modern_industrialization] Water Pump thin-water hook active");
        } else if (CompatMixinState.hasVerdict(THIN_WATER_ID)) {
            FluidCompatLog.warn("[modern_industrialization] Water Pump thin-water hook NOT applied");
        }
    }

    private static void loadPumpClass() {
        try {
            Class.forName(PUMP_CLASS, false, ModernIndustrializationCompatModule.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError error) {
            FluidCompatLog.warn("[modern_industrialization] could not load AbstractWaterPumpBlockEntity: " + error);
        }
    }
}
