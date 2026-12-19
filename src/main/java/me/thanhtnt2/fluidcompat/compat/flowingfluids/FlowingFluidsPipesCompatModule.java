package me.thanhtnt2.fluidcompat.compat.flowingfluids;

import java.util.List;
import java.util.Set;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.compat.common.PipeBlockMatcher;
import me.thanhtnt2.fluidcompat.compat.flowingfluids.hydrovoxel.HydroVoxelEngine;
import me.thanhtnt2.fluidcompat.compat.fluidlogged.FluidloggedSyncBridge;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.NeoForge;

public final class FlowingFluidsPipesCompatModule implements CompatModule {

    public static final String ID = "flowing_fluids_pipes";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "flowing_fluids";
    }

    @Override
    public String displayName() {
        return "Flowing Fluids (submerged pipes & HydroVoxel)";
    }

    @Override
    public void initialize() {
        List<Block> pipes = PipeBlockMatcher.collectBlocks();
        List<TagKey<Block>> tags = PipeBlockMatcher.collectTags();
        Set<Block> pipeSet = Set.copyOf(pipes);

        FluidloggedSyncBridge.configurePipes(pipeSet, tags);
        HydroVoxelEngine.initialize(pipeSet, tags);

        if (!FluidCompatModulesConfig.FF_PIPES_ENABLED.get()) {
            FluidCompatLog.info("[flowing_fluids_pipes] pipe rules disabled in config");
            return;
        }
        FluidCompatLog.info("[flowing_fluids_pipes] {} pipe block(s) matched", pipes.size());
        logMatchedBlocks(pipes);

        if (FluidCompatModulesConfig.FF_PIPES_NON_DISPLACERS.get()) {
            FlowingFluidsPipeRules.registerNonDisplacers(pipes, tags);
        }
        NeoForge.EVENT_BUS.addListener(FlowingFluidsPipeRules::onServerStarted);
        if (FluidCompatModulesConfig.FF_PIPES_CLEAN_ORPHAN_WATER.get() && !pipeSet.isEmpty()) {
            OrphanPipeWaterJanitor.register(pipeSet);
        }
        if (FluidCompatLog.isDebugMode()) {
            PipeUpdateTracer.register(pipeSet);
            FluidCompatLog.info("[flowing_fluids_pipes] debug mode: tracing pipe block updates");
        }
    }

    private static void logMatchedBlocks(List<Block> pipes) {
        StringBuilder ids = new StringBuilder();
        for (Block block : pipes) {
            ids.append(BuiltInRegistries.BLOCK.getKey(block)).append(' ');
        }
        FluidCompatLog.debug("[flowing_fluids_pipes] matched blocks: {}", ids.toString().trim());
    }
}
