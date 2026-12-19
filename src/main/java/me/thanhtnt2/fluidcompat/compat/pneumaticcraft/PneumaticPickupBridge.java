package me.thanhtnt2.fluidcompat.compat.pneumaticcraft;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.CompatGate;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class PneumaticPickupBridge {

    private static final String HOOK_ID = "pneumaticcraft.pickup";

    private PneumaticPickupBridge() {
    }

    public static Object dontUpdateInfiniteWaterSources(ModConfigSpec.BooleanValue pneumaticCraftOption) {
        if (shouldRemoveEverySource()) {
            return Boolean.FALSE;
        }
        return pneumaticCraftOption.get();
    }

    private static boolean shouldRemoveEverySource() {
        if (!FluidCompatApi.isReady()) {
            return false;
        }
        try {
            boolean forced = CompatGate.masterEnabled()
                    && FluidCompatModulesConfig.PNC_PICKUP_ENABLED.get()
                    && FluidCompatApi.service().isFinite(Fluids.WATER);
            if (forced && CompatMixinState.markHookReached(HOOK_ID)) {
                FluidCompatLog.info("[pneumaticcraft] infinite-water exemption disabled for finite water");
            }
            return forced;
        } catch (RuntimeException | LinkageError error) {
            FluidCompatLog.errorThrottled("pneumaticcraft-pickup", "PneumaticCraft pickup hook failed", error);
            return false;
        }
    }
}
