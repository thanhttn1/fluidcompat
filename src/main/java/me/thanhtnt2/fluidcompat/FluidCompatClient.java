package me.thanhtnt2.fluidcompat;

import me.thanhtnt2.fluidcompat.client.yacl.YaclConfigScreenFactory;
import me.thanhtnt2.fluidcompat.compat.CompatBootstrap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = FluidCompat.MODID, dist = Dist.CLIENT)
public final class FluidCompatClient {

    private static final String YACL_MOD_ID = "yet_another_config_lib_v3";

    public FluidCompatClient(IEventBus modEventBus, ModContainer container) {
        IConfigScreenFactory screenFactory = ModList.get().isLoaded(YACL_MOD_ID)
                ? (modContainer, parentScreen) -> YaclConfigScreenFactory.create(parentScreen)
                : ConfigurationScreen::new;
        container.registerExtensionPoint(IConfigScreenFactory.class, screenFactory);
        CompatBootstrap.registerBuiltInModules();
        CompatBootstrap.registerClientHooks(modEventBus);
    }
}
