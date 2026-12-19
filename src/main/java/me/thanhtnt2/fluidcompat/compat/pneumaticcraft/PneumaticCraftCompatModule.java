package me.thanhtnt2.fluidcompat.compat.pneumaticcraft;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.api.compat.PumpProbeRegistry;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.PipeBlockMatcher;
import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.hopper.mixin.PneumaticHopperMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.mixin.PneumaticCraftMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.network.PneumaticNetwork;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.neoforged.bus.api.IEventBus;

public final class PneumaticCraftCompatModule implements CompatModule {

    public static final String ID = "pneumaticcraft";
    private static final String PRESSURE_TUBE_CLASS = "me.desht.pneumaticcraft.common.block.PressureTubeBlock";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "pneumaticcraft";
    }

    @Override
    public String displayName() {
        return "PneumaticCraft: Repressurized (Liquid Hopper, Gas Lift)";
    }

    @Override
    public void registerModBus(IEventBus modBus) {
        PneumaticAttachments.ATTACHMENT_TYPES.register(modBus);
        modBus.addListener(PneumaticNetwork::onRegisterPayloads);
    }

    @Override
    public void registerClient(IEventBus modBus) {
        ClientOnly.register();
    }

    @Override
    public void contributePipes() {
        PipeBlockMatcher.addModuleClassName(PRESSURE_TUBE_CLASS);
    }

    @Override
    public void initialize() {
        PumpProbeRegistry.registerClassName("pneumaticcraft.liquid_hopper", PneumaticHopperMixinPlugin.HOPPER_TARGET);
        PumpProbeRegistry.registerClassName("pneumaticcraft.gas_lift", PneumaticHopperMixinPlugin.GAS_LIFT_TARGET);
        forceLoad(PneumaticCraftMixinPlugin.TARGET);
        forceLoad(PneumaticHopperMixinPlugin.HOPPER_TARGET);
        forceLoad(PneumaticHopperMixinPlugin.GAS_LIFT_TARGET);
        logHook(ID, "pickup hook (no infinite water)");
        logHook(PneumaticHopperMixinPlugin.HOPPER_ID, "Liquid Hopper leftover-fluid pull");
        logHook(PneumaticHopperMixinPlugin.GAS_LIFT_ID, "Gas Lift thin-fluid sweep");
    }

    private static void forceLoad(String className) {
        try {
            Class.forName(className, false, PneumaticCraftCompatModule.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError ignored) {
        }
    }

    private static void logHook(String stateKey, String description) {
        if (CompatMixinState.isApplied(stateKey)) {
            FluidCompatLog.info("[pneumaticcraft] {} active", description);
            return;
        }
        FluidCompatLog.warn("[pneumaticcraft] {} is NOT applied", description);
    }

    // isolates client-only class reference so dedicated servers never resolve client packages
    private static final class ClientOnly {
        private static void register() {
            me.thanhtnt2.fluidcompat.client.pneumaticcraft.PneumaticHopperScreenHook.register();
        }
    }
}
