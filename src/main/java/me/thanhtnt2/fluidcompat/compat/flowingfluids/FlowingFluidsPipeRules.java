package me.thanhtnt2.fluidcompat.compat.flowingfluids;

import java.util.List;

import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.config.WaterlogFlowOverride;
import me.thanhtnt2.fluidcompat.core.OptionalBackends;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import traben.flowing_fluids.api.FlowingFluidsAPI;
import traben.flowing_fluids.config.FFConfig;

public final class FlowingFluidsPipeRules {

    // source fluids only: FF 2.0.3 normalizes via sourceOf() and would duplicate FLOWING_* entries
    private static final List<Fluid> DISPLACEMENT_FLUIDS = List.of(Fluids.WATER, Fluids.LAVA);

    private FlowingFluidsPipeRules() {
    }

    static boolean shouldSkipNonDisplacerRegistration() {
        return ModList.get().isLoaded("fluidlogged")
                && !FluidCompatModulesConfig.FLUIDLOGGED_SYNC_BRIDGE.get()
                && safeRequestedMode() == WaterlogFlowOverride.IGNORE;
    }

    static void registerNonDisplacers(List<Block> blocks, List<TagKey<Block>> tags) {
        if (shouldSkipNonDisplacerRegistration()) {
            FluidCompatLog.warn("[flowing_fluids_pipes] skipping non-displacer registration: Fluidlogged is loaded with "
                    + "fluidlogged_pipes.syncBridge=false and waterlogFlowMode=IGNORE; keeping displacement avoids trapping thin water");
            return;
        }
        FlowingFluidsAPI api = OptionalBackends.FlowingFluids.api();
        for (Fluid fluid : DISPLACEMENT_FLUIDS) {
            for (Block block : blocks) {
                api.registerBlockThatWontDisplaceFluid(fluid, block);
            }
            for (TagKey<Block> tag : tags) {
                api.registerBlockTagThatWontDisplaceFluid(fluid, tag);
            }
        }
        FluidCompatLog.info("[flowing_fluids_pipes] registered {} block(s) and {} tag(s) as non-displacers for {} base fluid(s)",
                blocks.size(), tags.size(), DISPLACEMENT_FLUIDS.size());
    }

    static void onServerStarted(ServerStartedEvent event) {
        try {
            applyWaterlogFlowMode();
        } catch (RuntimeException | LinkageError | ReflectiveOperationException error) {
            FluidCompatLog.error("[flowing_fluids_pipes] failed to apply Flowing Fluids waterlogFlowMode ("
                    + FlowingFluidsCompatBridge.waterlogModeFieldName() + ")", error);
        }
    }

    public static boolean isWaterlogModeIgnoreActive() {
        return FlowingFluidsCompatBridge.isWaterlogModeIgnore();
    }

    static WaterlogFlowOverride safeRequestedMode() {
        WaterlogFlowOverride configured = FluidCompatModulesConfig.FF_PIPES_WATERLOG_MODE.get();
        boolean safe = configured == WaterlogFlowOverride.IGNORE
                || configured == WaterlogFlowOverride.KEEP_FLOWING_FLUIDS_SETTING;
        if (safe || FluidCompatModulesConfig.FF_PIPES_ALLOW_EXPERIMENTAL_MODES.get()) {
            return configured;
        }
        FluidCompatLog.warn("[flowing_fluids_pipes] waterlogFlowMode={} is experimental; using IGNORE instead "
                + "(set allowExperimentalWaterlogModes=true to override)", configured);
        return WaterlogFlowOverride.IGNORE;
    }

    private static void applyWaterlogFlowMode() throws ReflectiveOperationException {
        WaterlogFlowOverride requested = safeRequestedMode();
        FFConfig ffConfig = OptionalBackends.FlowingFluids.api().getConfig();
        String fieldName = FlowingFluidsCompatBridge.waterlogModeFieldName();
        if (!FlowingFluidsCompatBridge.hasWaterlogModeField()) {
            FluidCompatLog.warn("[flowing_fluids_pipes] FFConfig has no waterLogFlowModeV2/waterLogFlowMode field; cannot apply {}", requested);
            return;
        }
        Enum<?> current = FlowingFluidsCompatBridge.readWaterlogFlowMode(ffConfig);
        if (requested == WaterlogFlowOverride.KEEP_FLOWING_FLUIDS_SETTING) {
            FluidCompatLog.info("[flowing_fluids_pipes] keeping FFConfig.{} = {}", fieldName, current);
            return;
        }
        if (current != null && current.name().equals(requested.name())) {
            FluidCompatLog.info("[flowing_fluids_pipes] FFConfig.{} is already {}", fieldName, current);
            return;
        }
        // in-memory override only; never overwrite user's flowing_fluids.json
        Enum<?> applied = FlowingFluidsCompatBridge.writeWaterlogFlowMode(ffConfig, requested);
        FluidCompatLog.info("[flowing_fluids_pipes] FFConfig.{} changed {} -> {} (in memory)", fieldName, current, applied);
    }
}
