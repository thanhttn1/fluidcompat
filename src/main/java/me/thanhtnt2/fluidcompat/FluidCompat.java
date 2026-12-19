package me.thanhtnt2.fluidcompat;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import me.thanhtnt2.fluidcompat.compat.CompatBootstrap;
import me.thanhtnt2.fluidcompat.config.FluidCompatConfig;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.config.LegacyConfigMigration;
import me.thanhtnt2.fluidcompat.core.FluidCompatAttachments;
import me.thanhtnt2.fluidcompat.core.FluidCompatBootstrap;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod(FluidCompat.MODID)
public final class FluidCompat {

    public static final String MODID = "fluidcompat";
    public static final Logger LOGGER = LogUtils.getLogger();

    public FluidCompat(IEventBus modEventBus, ModContainer modContainer) {
        // must run before NeoForge reads configs from disk
        LegacyConfigMigration.copyOldSettingsIfNeeded();
        FluidCompatAttachments.ATTACHMENT_TYPES.register(modEventBus);
        modContainer.registerConfig(ModConfig.Type.COMMON, FluidCompatConfig.SPEC);
        modEventBus.addListener(this::onCommonSetup);
        registerCompatLayer(modEventBus, modContainer);
    }

    private static void registerCompatLayer(IEventBus modEventBus, ModContainer modContainer) {
        FluidCompatLog.initialize();
        modContainer.registerConfig(ModConfig.Type.COMMON, FluidCompatModulesConfig.SPEC, "fluidcompat-compat.toml");
        CompatBootstrap.registerBuiltInModules();
        CompatBootstrap.registerModBusHooks(modEventBus);
        // registered after core listener so API is bound before compat setup runs
        modEventBus.addListener(CompatBootstrap::onCommonSetup);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(FluidCompatBootstrap::initialize);
    }
}
