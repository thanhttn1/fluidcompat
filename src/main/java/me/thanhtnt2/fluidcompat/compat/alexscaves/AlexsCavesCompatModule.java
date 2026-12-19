package me.thanhtnt2.fluidcompat.compat.alexscaves;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

public final class AlexsCavesCompatModule implements CompatModule {

    public static final String ID = "alexscaves";
    private static final String DRAIN_BLOCK = "com.github.alexmodguy.alexscaves.server.block.DrainBlock";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "alexscaves";
    }

    @Override
    public String displayName() {
        return "Alex's Caves (Drain, Copper Valve)";
    }

    @Override
    public void initialize() {
        NeoForge.EVENT_BUS.addListener((ServerStartingEvent event) -> AlexsCavesDrainBridge.resetAll());
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> AlexsCavesDrainBridge.resetAll());
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                AlexsCavesDrainBridge.clearLevel(serverLevel.dimension());
            }
        });
        forceLoadTarget();
        if (CompatMixinState.isApplied(ID)) {
            FluidCompatLog.info("[alexscaves] Drain hook active (target 2.0.4+)");
            return;
        }
        FluidCompatLog.warn("[alexscaves] Drain hook is NOT applied; the Drain keeps its original behaviour");
    }

    private static void forceLoadTarget() {
        try {
            Class.forName(DRAIN_BLOCK, false, AlexsCavesCompatModule.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError ignored) {
        }
    }
}
