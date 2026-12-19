package me.thanhtnt2.fluidcompat.compat.immersiveengineering;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.api.compat.PumpProbeRegistry;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.immersiveengineering.guard.PumpGuardStatus;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class ImmersiveEngineeringCompatModule implements CompatModule {

    public static final String ID = "immersiveengineering";
    private static final String PUMP_CLASS = "blusunrize.immersiveengineering.common.blocks.metal.FluidPumpBlockEntity";
    private static final String UTILS_CLASS = "blusunrize.immersiveengineering.common.util.Utils";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "immersiveengineering";
    }

    @Override
    public String displayName() {
        return "Immersive Engineering (Fluid Pump)";
    }

    @Override
    public void initialize() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> ThinFluidDrain.clearPumpContext());
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> ThinFluidDrain.clearPumpContext());
        PumpProbeRegistry.registerClassName("immersiveengineering.fluid_pump", PUMP_CLASS);
        forceLoad(PUMP_CLASS);
        forceLoad(UTILS_CLASS);
        if (CompatMixinState.isApplied(ID)) {
            FluidCompatLog.info("[immersiveengineering] Fluid Pump hooks active (pump contract verified)");
            return;
        }
        String reason = PumpGuardStatus.disabledReason();
        FluidCompatLog.warn("[immersiveengineering] Fluid Pump hooks are NOT applied{}",
                reason == null ? "" : ". Reason: " + reason);
    }

    private static void forceLoad(String className) {
        try {
            Class.forName(className, false, ImmersiveEngineeringCompatModule.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError ignored) {
        }
    }
}
