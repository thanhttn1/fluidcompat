package me.thanhtnt2.fluidcompat.compat.enderio;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.api.compat.PumpProbeRegistry;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.PipeBlockMatcher;
import me.thanhtnt2.fluidcompat.compat.enderio.mixin.EnderIoDrainMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.enderio.mixin.EnderIoNiardMixinPlugin;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;

public final class EnderIoCompatModule implements CompatModule {

    public static final String ID = "enderio";
    private static final String CONDUIT_BUNDLE_CLASS = "com.enderio.enderio.content.conduits.bundle.ConduitBundleBlock";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "enderio";
    }

    @Override
    public String displayName() {
        return "Ender IO (Drain, Niard, conduit bundle)";
    }

    @Override
    public void contributePipes() {
        if (FluidCompatModulesConfig.ENDERIO_CONDUITS_AS_PIPES.get()) {
            PipeBlockMatcher.addModuleClassName(CONDUIT_BUNDLE_CLASS);
            FluidCompatLog.info("[enderio] conduit bundle added to submerged pipe blocks");
        }
    }

    @Override
    public void initialize() {
        PumpProbeRegistry.registerClassName("enderio.drain", EnderIoDrainMixinPlugin.TARGET);
        if (!FluidCompatModulesConfig.ENDERIO_ENABLED.get()) {
            FluidCompatLog.info("[enderio] Drain and Niard hooks disabled in config");
            return;
        }
        loadClass(EnderIoDrainMixinPlugin.TARGET);
        loadClass(EnderIoNiardMixinPlugin.TARGET);
        report("Drain", EnderIoDrainMixinPlugin.MODULE_ID, "Drain keeps ignoring thin fluid layers");
        report("Niard", EnderIoNiardMixinPlugin.MODULE_ID, "Niard keeps voiding replaced thin layers");
    }

    private static void loadClass(String name) {
        try {
            Class.forName(name, false, EnderIoCompatModule.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError error) {
            FluidCompatLog.warn("[enderio] could not load " + name + ": " + error);
        }
    }

    private static void report(String machine, String verdictId, String consequence) {
        if (CompatMixinState.isApplied(verdictId)) {
            FluidCompatLog.info("[enderio] " + machine + " hook allowed");
        } else if (CompatMixinState.hasVerdict(verdictId)) {
            FluidCompatLog.warn("[enderio] " + machine + " hook NOT allowed; " + consequence);
        } else {
            FluidCompatLog.warn("[enderio] " + machine + " hook was never asked");
        }
    }
}
