package me.thanhtnt2.fluidcompat.compat.create;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.ExternalHandledBlocks;
import me.thanhtnt2.fluidcompat.compat.create.mixin.CreateOpenPipeMixinPlugin;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;

public final class CreateCompatModule implements CompatModule {

    public static final String ID = "create";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "create";
    }

    @Override
    public String displayName() {
        return "Create (probe & opt-in thin pipe pull)";
    }

    @Override
    public void initialize() {
        if (!FluidCompatModulesConfig.CREATE_ENABLED.get()) {
            FluidCompatLog.info("[create] disabled in config");
            return;
        }
        forceLoad("com.simibubi.create.content.fluids.OpenEndedPipe$OpenEndFluidHandler");
        boolean allowThin = FluidCompatModulesConfig.CREATE_ALLOW_OPEN_PIPE_THIN_WATER.get();
        boolean hookApplied = CompatMixinState.isApplied(CreateOpenPipeMixinPlugin.MODULE_ID);
        FluidCompatLog.info("[create] Create {} + Flowing Fluids {}: excludeBlocks={} openPipeThinWater={} (mixin={})",
                versionOf("create"), versionOf("flowing_fluids"),
                ExternalHandledBlocks.createExclusionActive(), allowThin, hookApplied);
        boolean waterIsFinite = FluidCompatApi.isReady() && FluidCompatApi.service().isFinite(Fluids.WATER);
        CreateFlowingFluidsProbe.report(waterIsFinite);
    }

    private static String versionOf(String modId) {
        return ModList.get().getModContainerById(modId)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("?");
    }

    private static void forceLoad(String className) {
        try {
            Class.forName(className, false, CreateCompatModule.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError ignored) {
        }
    }
}
