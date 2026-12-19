package me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.api.compat.PumpProbeRegistry;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.PipeBlockMatcher;
import me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators.mixin.MekanismDieselGeneratorsMixinPlugin;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;

public final class MekanismDieselGeneratorsCompatModule implements CompatModule {

    public static final String ID = MekanismDieselGeneratorsMixinPlugin.MODULE_ID;
    public static final String LIFT_ID = MekanismDieselGeneratorsMixinPlugin.LIFT_MODULE_ID;
    public static final String PUMP_CLASS = "com.jambonbeurre78.mdg.compat.create.AuxDriveBlockEntity";
    public static final String CONTROLLER_CLASS = "com.jambonbeurre78.mdg.process.ProcessControllerBlockEntity";
    public static final String PIPE_CLASS = "com.jambonbeurre78.mdg.pipe.FluidPipeBlock";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "mekanismdieselgenerators";
    }

    @Override
    public String displayName() {
        return "Mekanism Diesel Generators (AuxDrive Pumps, Offshore Lift Pump)";
    }

    @Override
    public void contributePipes() {
        PipeBlockMatcher.addModuleClassName(PIPE_CLASS);
    }

    @Override
    public void initialize() {
        PumpProbeRegistry.register(LIFT_ID, MdgLiftPumpBridge::isLiftPumpBlockEntity, be -> Fluids.WATER);
        loadClass(CONTROLLER_CLASS);
        if (CompatMixinState.isApplied(LIFT_ID)) {
            FluidCompatLog.info("[mekanism_diesel_generators] OFS_LIFT_PUMP finite hook active");
        } else {
            FluidCompatLog.warn("[mekanism_diesel_generators] OFS_LIFT_PUMP hook is NOT applied");
        }

        if (!ModList.get().isLoaded("create")) {
            FluidCompatLog.info("[mekanism_diesel_generators] Create not installed; AuxDrive pumps skipped");
            return;
        }
        PumpProbeRegistry.registerClassName(ID, PUMP_CLASS, Fluids.WATER);
        loadClass(PUMP_CLASS);
        if (CompatMixinState.isApplied(ID)) {
            FluidCompatLog.info("[mekanism_diesel_generators] Shaft / Inline / End-Suction Pump hook active");
        } else {
            FluidCompatLog.warn("[mekanism_diesel_generators] AuxDrive pump hook is NOT applied");
        }
    }

    private static void loadClass(String className) {
        try {
            Class.forName(className, false, MekanismDieselGeneratorsCompatModule.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError error) {
            FluidCompatLog.warn("[mekanism_diesel_generators] could not load " + className + ": " + error);
        }
    }
}
