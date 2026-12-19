package me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators.mixin;

import java.util.List;

import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.GuardedCompatMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators.guard.DrawContract;
import me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators.guard.LiftPumpContract;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.service.MixinService;

public final class MekanismDieselGeneratorsMixinPlugin extends GuardedCompatMixinPlugin {

    private static final Logger LOGGER = LoggerFactory.getLogger("FluidCompat/Mixin");

    public static final String MODULE_ID = "mekanism_diesel_generators";
    public static final String LIFT_MODULE_ID = "mekanism_diesel_generators_lift";

    private static final String PUMP_CLASS = "com.jambonbeurre78.mdg.compat.create.AuxDriveBlockEntity";
    private static final String CONTROLLER_CLASS = "com.jambonbeurre78.mdg.process.ProcessControllerBlockEntity";
    private static final String CREATE_BASE_CLASS = "com.simibubi.create.content.kinetics.base.KineticBlockEntity";
    private static final String LIFT_MIXIN = "ProcessControllerBlockEntityMixin";

    public MekanismDieselGeneratorsMixinPlugin() {
        super(MODULE_ID, PUMP_CLASS, MekanismDieselGeneratorsMixinPlugin::pumpStillMatches);
    }

    @Override
    public boolean shouldApplyMixin(String targetClass, String mixinClassName) {
        if (mixinClassName.endsWith(LIFT_MIXIN)) {
            boolean fits = liftControllerMatches();
            CompatMixinState.record(LIFT_MODULE_ID, fits);
            return fits;
        }
        return super.shouldApplyMixin(targetClass, mixinClassName);
    }

    private static boolean pumpStillMatches(ClassNode pump) {
        if (!createIsPresent()) {
            LOGGER.info("[{}] Create not found; AuxDrive pump hook not needed", MODULE_ID);
            return false;
        }
        List<String> problems = DrawContract.problemsOf(pump);
        if (problems.isEmpty()) {
            return true;
        }
        LOGGER.warn("[{}] AuxDrive pump shape mismatch; hook disabled. Reason: {}", MODULE_ID, String.join("; ", problems));
        return false;
    }

    private static boolean liftControllerMatches() {
        ClassNode controller;
        try {
            controller = MixinService.getService().getBytecodeProvider().getClassNode(CONTROLLER_CLASS);
        } catch (Exception exception) {
            return false;
        }
        List<String> problems = LiftPumpContract.problemsOf(controller);
        if (problems.isEmpty()) {
            return true;
        }
        LOGGER.warn("[{}] ProcessControllerBlockEntity shape mismatch; OFS_LIFT_PUMP hook disabled. Reason: {}",
                LIFT_MODULE_ID, String.join("; ", problems));
        return false;
    }

    private static boolean createIsPresent() {
        try {
            MixinService.getService().getBytecodeProvider().getClassNode(CREATE_BASE_CLASS);
            return true;
        } catch (Exception exception) {
            return false;
        }
    }
}
