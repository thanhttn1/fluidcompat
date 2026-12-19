package me.thanhtnt2.fluidcompat.compat;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.api.compat.CompatModuleRegistry;
import me.thanhtnt2.fluidcompat.api.compat.CompatStatus;
import me.thanhtnt2.fluidcompat.compat.adastra.AdAstraCompatModule;
import me.thanhtnt2.fluidcompat.compat.alexscaves.AlexsCavesCompatModule;
import me.thanhtnt2.fluidcompat.compat.create.CreateCompatModule;
import me.thanhtnt2.fluidcompat.compat.enderio.EnderIoCompatModule;
import me.thanhtnt2.fluidcompat.compat.fluidlogged.FluidloggedCompatModule;
import me.thanhtnt2.fluidcompat.compat.flowingfluids.FlowingFluidsPipesCompatModule;
import me.thanhtnt2.fluidcompat.compat.flowingfluids.patches.FlowingFluidsPatchesCompatModule;
import me.thanhtnt2.fluidcompat.compat.gtceu.GtceuCompatModule;
import me.thanhtnt2.fluidcompat.compat.immersiveengineering.ImmersiveEngineeringCompatModule;
import me.thanhtnt2.fluidcompat.compat.info.InfoCompatModule;
import me.thanhtnt2.fluidcompat.compat.mekanism.MekanismCompatModule;
import me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators.MekanismDieselGeneratorsCompatModule;
import me.thanhtnt2.fluidcompat.compat.mekanismelements.MekanismElementsCompatModule;
import me.thanhtnt2.fluidcompat.compat.modernindustrialization.ModernIndustrializationCompatModule;
import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.PneumaticCraftCompatModule;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.core.balance.AutoBalance;
import me.thanhtnt2.fluidcompat.core.compat.CompatCircuitBreaker;
import me.thanhtnt2.fluidcompat.core.sweep.FluidSweepServiceImpl;
import me.thanhtnt2.fluidcompat.logging.DebugSnapshot;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import me.thanhtnt2.fluidcompat.logging.IntakeAuditLogger;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

public final class CompatBootstrap {

    private static final List<String> MODS_TO_REPORT = List.of(
            "neoforge", "flowing_fluids", "modern_industrialization", "mekanism", "mekanismgenerators",
            "mekanismelements", "mekanismdieselgenerators", "mekmm", "alexscaves", "citadel",
            "immersiveengineering", "immersivepetroleum", "create", "pneumaticcraft", "pnc_ocean_addons",
            "pnc_electrostatic_fix", "enderio", "gtceu", "ad_astra", "cable_facades",
            "fluidlogged", "jade", "jei", "yet_another_config_lib_v3");

    private static final AtomicBoolean BUILT_INS_REGISTERED = new AtomicBoolean();
    private static final AtomicBoolean MOD_BUS_REGISTERED = new AtomicBoolean();
    private static final AtomicBoolean CLIENT_REGISTERED = new AtomicBoolean();

    private CompatBootstrap() {
    }

    public static void registerBuiltInModules() {
        if (!BUILT_INS_REGISTERED.compareAndSet(false, true)) {
            return;
        }
        CompatModuleRegistry.register(new InfoCompatModule("flowing_fluids", "flowing_fluids", "Flowing Fluids (drain backend)"));
        CompatModuleRegistry.register(new InfoCompatModule("jade", "jade", "Jade (pump tooltip)"));
        CompatModuleRegistry.register(new InfoCompatModule("jei", "jei", "Just Enough Items (pump info page)"));
        CompatModuleRegistry.register(new ModernIndustrializationCompatModule());
        CompatModuleRegistry.register(new MekanismCompatModule());
        CompatModuleRegistry.register(new MekanismElementsCompatModule());
        CompatModuleRegistry.register(new PneumaticCraftCompatModule());
        CompatModuleRegistry.register(new AlexsCavesCompatModule());
        CompatModuleRegistry.register(new ImmersiveEngineeringCompatModule());
        CompatModuleRegistry.register(new InfoCompatModule("immersivepetroleum", "immersivepetroleum", "Immersive Petroleum (no hook needed)"));
        CompatModuleRegistry.register(new MekanismDieselGeneratorsCompatModule());
        CompatModuleRegistry.register(new CreateCompatModule());
        CompatModuleRegistry.register(new EnderIoCompatModule());
        CompatModuleRegistry.register(new GtceuCompatModule());
        CompatModuleRegistry.register(new AdAstraCompatModule());
        CompatModuleRegistry.register(new FluidloggedCompatModule());
        CompatModuleRegistry.register(new FlowingFluidsPipesCompatModule());
        CompatModuleRegistry.register(new FlowingFluidsPatchesCompatModule());
    }

    public static void registerModBusHooks(IEventBus modBus) {
        if (!MOD_BUS_REGISTERED.compareAndSet(false, true)) {
            return;
        }
        for (CompatModule module : CompatModuleRegistry.snapshot()) {
            try {
                module.registerModBus(modBus);
            } catch (RuntimeException | LinkageError error) {
                FluidCompatLog.error("Compat module '" + module.id() + "' failed during mod-bus registration", error);
            }
        }
    }

    public static void registerClientHooks(IEventBus modBus) {
        if (!CLIENT_REGISTERED.compareAndSet(false, true)) {
            return;
        }
        for (CompatModule module : CompatModuleRegistry.snapshot()) {
            if (!ModList.get().isLoaded(module.modId())) {
                continue;
            }
            try {
                module.registerClient(modBus);
            } catch (RuntimeException | LinkageError error) {
                FluidCompatLog.error("Compat module '" + module.id() + "' failed during client registration", error);
            }
        }
    }

    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(CompatBootstrap::initialize);
    }

    private static void initialize() {
        reportEnvironment();
        if (FluidCompatLog.isDebugMode()) {
            DebugSnapshot.logAll();
        }
        List<CompatModule> modules = CompatModuleRegistry.snapshot();
        boolean masterEnabled = FluidCompatModulesConfig.COMPAT_ENABLED.get();

        // collect pipe blocks before any module initializes
        for (CompatModule module : modules) {
            if (!ModList.get().isLoaded(module.modId())) {
                CompatModuleRegistry.updateStatus(module.id(), CompatStatus.MISSING_MOD);
                continue;
            }
            if (!masterEnabled) {
                CompatModuleRegistry.updateStatus(module.id(), CompatStatus.DISABLED);
                continue;
            }
            try {
                module.contributePipes();
            } catch (RuntimeException | LinkageError error) {
                CompatModuleRegistry.updateStatus(module.id(), CompatStatus.FAILED);
                FluidCompatLog.error("Compat module '" + module.id() + "' failed during contributePipes", error);
            }
        }

        for (CompatModule module : modules) {
            if (CompatModuleRegistry.statusOf(module.id()) != CompatStatus.PENDING) {
                continue;
            }
            try {
                module.initialize();
                CompatModuleRegistry.updateStatus(module.id(), CompatStatus.ACTIVE);
            } catch (RuntimeException | LinkageError error) {
                CompatModuleRegistry.updateStatus(module.id(), CompatStatus.FAILED);
                FluidCompatLog.error("Compat module '" + module.id() + "' failed to initialise", error);
            }
        }

        NeoForge.EVENT_BUS.addListener(IntakeAuditLogger::onIntake);
        NeoForge.EVENT_BUS.addListener(CompatBootstrap::onServerStarting);
        NeoForge.EVENT_BUS.addListener(CompatBootstrap::onServerStopped);
        FluidCompatLog.info("Compat setup finished: {}", summary());
        FluidCompatLog.flush();
    }

    private static void onServerStarting(ServerStartingEvent event) {
        FluidSweepServiceImpl.resetGuard();
        AutoBalance.reset();
        CompatMixinState.resetReached();
        CompatCircuitBreaker.resetAll();
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        AutoBalance.reset();
        CompatCircuitBreaker.resetAll();
        FluidCompatLog.onServerStopped();
    }

    private static void reportEnvironment() {
        StringBuilder mods = new StringBuilder();
        for (String modId : MODS_TO_REPORT) {
            ModList.get().getModContainerById(modId).ifPresent(container ->
                    mods.append(modId).append('=').append(container.getModInfo().getVersion()).append(' '));
        }
        FluidCompatLog.info("Relevant mods: {}", mods.toString().trim());
    }

    private static String summary() {
        StringBuilder text = new StringBuilder();
        for (CompatModule module : CompatModuleRegistry.snapshot()) {
            text.append(module.id()).append('=').append(CompatModuleRegistry.statusOf(module.id())).append(' ');
        }
        return text.toString().trim();
    }
}
