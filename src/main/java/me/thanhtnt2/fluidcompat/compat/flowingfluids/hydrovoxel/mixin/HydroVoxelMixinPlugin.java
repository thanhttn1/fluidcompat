package me.thanhtnt2.fluidcompat.compat.flowingfluids.hydrovoxel.mixin;

import java.util.List;
import java.util.Set;

import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.flowingfluids.patches.PatchSwitch;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

public final class HydroVoxelMixinPlugin implements IMixinConfigPlugin {

    private static final Logger LOGGER = LoggerFactory.getLogger("FluidCompat/Mixin");

    public static final String MODULE_ID = "hydro_voxel";
    public static final String TICK_HOOK_ID = MODULE_ID + ".tick_fluid";
    public static final String FF_HOOK_ID = MODULE_ID + ".ff_utils";
    public static final String WAKE_HOOK_ID = MODULE_ID + ".neighbor_wake";

    private static final String FF_UTILS_CLASS = "traben.flowing_fluids.FFFluidUtils";
    private static final String TICK_FLUID_DESC =
            "(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/Fluid;)V";
    private static final String COLLECT_6ARG_DESC =
            "(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;IILnet/minecraft/world/level/material/FlowingFluid;I)"
                    + "Lit/unimi/dsi/fastutil/Pair;";
    private static final String DISPLACE_DESC =
            "(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;"
                    + "ILnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/world/level/block/state/BlockState;)V";
    private static final String UPDATE_NEIGHBORS_DESC =
            "(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;)V";

    private boolean compatEnabled;

    @Override
    public void onLoad(String mixinPackage) {
        compatEnabled = PatchSwitch.isCompatEnabledInFile();
    }

    @Override
    public boolean shouldApplyMixin(String targetClass, String mixinClassName) {
        String hookId = hookIdOf(mixinClassName);
        if (hookId == null) {
            return false;
        }
        boolean apply = compatEnabled && hasRequiredTargets(targetClass, hookId);
        CompatMixinState.record(hookId, apply);
        return apply;
    }

    private static String hookIdOf(String mixinClassName) {
        if (mixinClassName.endsWith(".ServerLevelHydroVoxelMixin")) {
            return TICK_HOOK_ID;
        }
        if (mixinClassName.endsWith(".FFFluidUtilsHydroVoxelMixin")) {
            return FF_HOOK_ID;
        }
        if (mixinClassName.endsWith(".LevelHydroVoxelWakeMixin")) {
            return WAKE_HOOK_ID;
        }
        return null;
    }

    private static boolean hasRequiredTargets(String targetClass, String hookId) {
        ClassNode ffUtils = loadClass(FF_UTILS_CLASS);
        if (ffUtils == null) {
            return false;
        }
        ClassNode target = loadClass(targetClass);
        if (target == null) {
            return false;
        }
        boolean ok;
        if (TICK_HOOK_ID.equals(hookId)) {
            ok = declaresMethod(target, "tickFluid", TICK_FLUID_DESC);
        } else if (FF_HOOK_ID.equals(hookId)) {
            ok = declaresMethod(target, "collectConnectedFluidAmountAndRemoveAction", COLLECT_6ARG_DESC)
                    && declaresMethod(target, "displaceFluids", DISPLACE_DESC);
        } else {
            ok = declaresMethod(target, "updateNeighborsAt", UPDATE_NEIGHBORS_DESC);
        }
        if (!ok) {
            LOGGER.warn("[{}] {} descriptor mismatch, hook disabled", hookId, targetClass);
        }
        return ok;
    }

    private static ClassNode loadClass(String name) {
        try {
            return MixinService.getService().getBytecodeProvider().getClassNode(name);
        } catch (Exception absent) {
            return null;
        }
    }

    private static boolean declaresMethod(ClassNode node, String name, String desc) {
        for (MethodNode m : node.methods) {
            if (name.equals(m.name) && desc.equals(m.desc)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClass, ClassNode targetClassNode, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClass, ClassNode targetClassNode, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
