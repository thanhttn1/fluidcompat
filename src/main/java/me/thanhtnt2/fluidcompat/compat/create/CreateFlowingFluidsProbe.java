package me.thanhtnt2.fluidcompat.compat.create;

import me.thanhtnt2.fluidcompat.compat.flowingfluids.FlowingFluidsCompatBridge;
import me.thanhtnt2.fluidcompat.core.OptionalBackends;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import traben.flowing_fluids.config.FFConfig;

final class CreateFlowingFluidsProbe {

    private CreateFlowingFluidsProbe() {
    }

    static void report(boolean waterIsFinite) {
        try {
            FFConfig config = OptionalBackends.FlowingFluids.api().getConfig();
            FluidCompatLog.info("[create] Flowing Fluids settings: waterWheelMode={} infinitePipes={} waterWheelFlowMaxTickInterval={} {}={}",
                    config.create_waterWheelMode,
                    config.create_infinitePipes,
                    config.create_waterWheelFlowMaxTickInterval,
                    FlowingFluidsCompatBridge.waterlogModeFieldName(),
                    FlowingFluidsCompatBridge.readWaterlogFlowModeName(config));
            if (waterIsFinite && config.create_infinitePipes) {
                FluidCompatLog.warn("[create] water is finite in Fluid Compat but FF create_infinitePipes=true; "
                        + "set create_infinitePipes=false in flowing_fluids.json for consistent finite water");
            }
        } catch (RuntimeException | LinkageError unavailable) {
            FluidCompatLog.warn("[create] could not read Flowing Fluids Create settings: {}", unavailable.toString());
        }
    }
}
