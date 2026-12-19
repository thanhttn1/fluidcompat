package me.thanhtnt2.fluidcompat.compat.fluidlogged.mixin;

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

public final class FluidloggedSyncMixinPlugin implements IMixinConfigPlugin {

    private static final Logger LOGGER = LoggerFactory.getLogger("FluidCompat/Mixin");

    public static final String MODULE_ID = "fluidlogged_sync";
    public static final String FF_SYNC_ID = MODULE_ID + ".ff_write_sync";
    public static final String CAN_PLACE_GUARD_ID = MODULE_ID + ".can_place_guard";
    public static final String SET_FLUID_GUARD_ID = MODULE_ID + ".set_fluid_guard";

    private static final String FF_UTILS_CLASS = "traben.flowing_fluids.FFFluidUtils";
    private static final String FLUIDLOGGED_CLASS = "de.leximon.fluidlogged.Fluidlogged";
    private static final String LEVEL_EXT_CLASS = "de.leximon.fluidlogged.mixin.extensions.LevelExtension";
    private static final String LEVEL_MIXIN_CLASS = "de.leximon.fluidlogged.mixin.classes.storing_and_access.LevelMixin";

    private static final String SET_FLUID_STATE_DESC =
            "(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/Fluid;I)Z";
    private static final String REMOVE_ALL_FLUID_DESC =
            "(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/Fluid;)Z";
    private static final String CAN_PLACE_FLUID_DESC =
            "(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/Fluid;)Z";
    private static final String SET_FLUID_DESC =
            "(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/FluidState;II)Z";

    private boolean enabled;

    @Override
    public void onLoad(String mixinPackage) {
        enabled = PatchSwitch.isCompatEnabledInFile()
                && PatchSwitch.readBoolean("fluidlogged_pipes", "enabled", true)
                && PatchSwitch.readBoolean("fluidlogged_pipes", "syncBridge", true);
        if (!enabled) {
            LOGGER.info("[{}] disabled in config", MODULE_ID);
        }
    }

    @Override
    public boolean shouldApplyMixin(String targetClass, String mixinClassName) {
        String hookId = hookIdOf(mixinClassName);
        if (hookId == null) {
            return false;
        }
        boolean apply = enabled && hasRequiredTargets(hookId);
        CompatMixinState.record(hookId, apply);
        return apply;
    }

    private static String hookIdOf(String mixinClassName) {
        if (mixinClassName.endsWith(".FFFluidUtilsFluidloggedSyncMixin")) {
            return FF_SYNC_ID;
        }
        if (mixinClassName.endsWith(".FluidloggedCanPlaceFluidMixin")) {
            return CAN_PLACE_GUARD_ID;
        }
        if (mixinClassName.endsWith(".FluidloggedLevelSetFluidMixin")) {
            return SET_FLUID_GUARD_ID;
        }
        return null;
    }

    private static boolean hasRequiredTargets(String hookId) {
        ClassNode levelExt = loadClass(LEVEL_EXT_CLASS);
        ClassNode ffUtils = loadClass(FF_UTILS_CLASS);
        if (levelExt == null || ffUtils == null) {
            return false;
        }
        if (!declaresMethod(levelExt, "fluidlogged$setFluid", SET_FLUID_DESC)) {
            LOGGER.warn("[{}] LevelExtension.fluidlogged$setFluid descriptor mismatch, hook disabled", hookId);
            return false;
        }
        if (FF_SYNC_ID.equals(hookId)) {
            return declaresMethod(ffUtils, "setFluidStateAtPosToNewAmount", SET_FLUID_STATE_DESC)
                    && declaresMethod(ffUtils, "removeAllFluidAtPos", REMOVE_ALL_FLUID_DESC);
        }
        if (CAN_PLACE_GUARD_ID.equals(hookId)) {
            ClassNode fluidlogged = loadClass(FLUIDLOGGED_CLASS);
            return fluidlogged != null && declaresMethod(fluidlogged, "canPlaceFluid", CAN_PLACE_FLUID_DESC);
        }
        // Level.fluidlogged$setFluid is injected by Fluidlogged's storing_and_access.LevelMixin at default priority 1000
        ClassNode levelMixin = loadClass(LEVEL_MIXIN_CLASS);
        return levelMixin != null && declaresMethod(levelMixin, "fluidlogged$setFluid", SET_FLUID_DESC);
    }

    private static ClassNode loadClass(String className) {
        try {
            return MixinService.getService().getBytecodeProvider().getClassNode(className);
        } catch (Exception absent) {
            return null;
        }
    }

    private static boolean declaresMethod(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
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
