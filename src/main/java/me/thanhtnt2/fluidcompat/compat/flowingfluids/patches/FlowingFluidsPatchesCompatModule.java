package me.thanhtnt2.fluidcompat.compat.flowingfluids.patches;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.flowingfluids.patches.mixin.FlowingFluidsPatchesMixinPlugin;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;

public final class FlowingFluidsPatchesCompatModule implements CompatModule {

    public static final String ID = FlowingFluidsPatchesMixinPlugin.MODULE_ID;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "flowing_fluids";
    }

    @Override
    public String displayName() {
        return "Flowing Fluids (bug-fix patches)";
    }

    @Override
    public void initialize() {
        if (FluidCompatModulesConfig.FF_PATCHES_DISABLED.get()) {
            FluidCompatLog.info("[flowing_fluid_patches] disabled in config (needs restart)");
            return;
        }
        report("water wheel flow listeners", FlowingFluidsPatchesMixinPlugin.LISTENER_PATCH_ID);
        report("negative removal amount", FlowingFluidsPatchesMixinPlugin.REMOVAL_PATCH_ID);
        report("keep blocks that hold no fluid", FlowingFluidsPatchesMixinPlugin.ERASE_PATCH_ID);
        if (FluidCompatModulesConfig.FF_FAST_INTERACTION_CHECKS.get()) {
            report("fast fluid interaction checks", FlowingFluidsPatchesMixinPlugin.FAST_CHECKS_PATCH_ID);
        } else {
            FluidCompatLog.info("[flowing_fluid_patches] fast fluid interaction checks disabled in config");
        }
    }

    private static void report(String name, String patchId) {
        if (CompatMixinState.isApplied(patchId)) {
            FluidCompatLog.info("[flowing_fluid_patches] patch active: {}", name);
            return;
        }
        FluidCompatLog.info("[flowing_fluid_patches] patch skipped: {} (fixed upstream or target shape changed)", name);
    }
}
