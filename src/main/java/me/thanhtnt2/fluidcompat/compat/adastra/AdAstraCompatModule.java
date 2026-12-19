package me.thanhtnt2.fluidcompat.compat.adastra;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.api.compat.PumpProbeRegistry;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.adastra.mixin.AdAstraPumpMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.adastra.mixin.AdAstraPumpThinWaterMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.common.PipeBlockMatcher;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.world.level.material.Fluids;

public final class AdAstraCompatModule implements CompatModule {

    public static final String ID = "ad_astra";
    public static final String PIPE_CLASS = "earth.terrarium.adastra.common.blocks.pipes.PipeBlock";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "ad_astra";
    }

    @Override
    public String displayName() {
        return "Ad Astra (Water Pump)";
    }

    @Override
    public void contributePipes() {
        PipeBlockMatcher.addModuleClassName(PIPE_CLASS);
    }

    @Override
    public void initialize() {
        PumpProbeRegistry.registerClassName(ID, AdAstraPumpMixinPlugin.TARGET, Fluids.WATER);
        try {
            Class.forName(AdAstraPumpMixinPlugin.TARGET, false, AdAstraCompatModule.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError error) {
            FluidCompatLog.warn("[ad_astra] could not load WaterPumpBlockEntity: " + error);
        }
        report("Water Pump charge", AdAstraPumpMixinPlugin.MODULE_ID,
                "the pump keeps making water out of nothing");
        report("Water Pump thin water", AdAstraPumpThinWaterMixinPlugin.MODULE_ID,
                "the pump stops on non-source water");
    }

    private static void report(String hook, String verdictId, String consequence) {
        if (CompatMixinState.isApplied(verdictId)) {
            FluidCompatLog.info("[ad_astra] " + hook + " hook allowed");
        } else if (CompatMixinState.hasVerdict(verdictId)) {
            FluidCompatLog.warn("[ad_astra] " + hook + " hook NOT allowed; " + consequence);
        } else {
            FluidCompatLog.warn("[ad_astra] " + hook + " hook was never asked");
        }
    }
}
