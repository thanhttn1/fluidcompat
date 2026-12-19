package me.thanhtnt2.fluidcompat.compat.flowingfluids.patches.mixin;

import java.util.List;
import java.util.Set;

import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.flowingfluids.patches.PatchSwitch;
import me.thanhtnt2.fluidcompat.compat.flowingfluids.patches.guard.FlowingFluidsShapes;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

public final class FlowingFluidsPatchesMixinPlugin implements IMixinConfigPlugin {

    private static final Logger LOGGER = LoggerFactory.getLogger("FluidCompat/Mixin");

    public static final String MODULE_ID = "flowing_fluid_patches";
    public static final String LISTENER_PATCH_ID = MODULE_ID + ".flow_listeners";
    public static final String REMOVAL_PATCH_ID = MODULE_ID + ".negative_removal";
    public static final String ERASE_PATCH_ID = MODULE_ID + ".erase_only_fluid_blocks";
    public static final String FAST_CHECKS_PATCH_ID = MODULE_ID + ".fast_interaction_checks";

    private static final String FLUID_UTILS_CLASS = "traben.flowing_fluids.FFFluidUtils";

    private String reasonToStayOff;
    private boolean fastChecksSwitchedOff;

    @Override
    public void onLoad(String mixinPackage) {
        reasonToStayOff = PatchSwitch.reasonToStayOff();
        fastChecksSwitchedOff = PatchSwitch.fastInteractionChecksSwitchedOff();
        if (fastChecksSwitchedOff) {
            LOGGER.info("[{}] fast interaction checks disabled via config", MODULE_ID);
        }
        if (reasonToStayOff != null) {
            LOGGER.info("[{}] patches disabled: {}", MODULE_ID, reasonToStayOff);
        }
    }

    @Override
    public boolean shouldApplyMixin(String targetClass, String mixinClassName) {
        String patchId = patchIdOf(mixinClassName);
        if (patchId == null) {
            return false;
        }
        boolean allowed = reasonToStayOff == null && !(FAST_CHECKS_PATCH_ID.equals(patchId) && fastChecksSwitchedOff);
        boolean apply = allowed && targetStillHasTheBug(targetClass, patchId);
        CompatMixinState.record(patchId, apply);
        return apply;
    }

    private static String patchIdOf(String mixinClassName) {
        if (mixinClassName.endsWith(".FluidUtilsFlowListenerMixin")) {
            return LISTENER_PATCH_ID;
        }
        if (mixinClassName.endsWith(".FlowingFluidsApiNegativeRemovalMixin")) {
            return REMOVAL_PATCH_ID;
        }
        if (mixinClassName.endsWith(".FluidUtilsEraseOnlyFluidBlocksMixin")) {
            return ERASE_PATCH_ID;
        }
        if (mixinClassName.endsWith(".LiquidBlockInteractionShortcutMixin")) {
            return FAST_CHECKS_PATCH_ID;
        }
        return null;
    }

    private static boolean targetStillHasTheBug(String targetClass, String patchId) {
        ClassNode target;
        try {
            target = MixinService.getService().getBytecodeProvider().getClassNode(targetClass);
        } catch (Exception exception) {
            LOGGER.info("[{}] {} not found, patch skipped", patchId, targetClass);
            return false;
        }
        boolean stillBroken;
        if (LISTENER_PATCH_ID.equals(patchId)) {
            stillBroken = FlowingFluidsShapes.flowListenerLookupIsBroken(target);
        } else if (REMOVAL_PATCH_ID.equals(patchId)) {
            stillBroken = FlowingFluidsShapes.removalAcceptsNegativeAmounts(target);
        } else if (FAST_CHECKS_PATCH_ID.equals(patchId)) {
            stillBroken = flowingFluidsIsPresent() && FlowingFluidsShapes.liquidBlockOnlyChecksThenSchedules(target);
        } else {
            stillBroken = FlowingFluidsShapes.removeAllFluidErasesAnyBlock(target);
        }
        if (!stillBroken) {
            LOGGER.info("[{}] {} shape changed or fixed upstream, patch skipped", patchId, targetClass);
        }
        return stillBroken;
    }

    private static boolean flowingFluidsIsPresent() {
        try {
            return MixinService.getService().getBytecodeProvider().getClassNode(FLUID_UTILS_CLASS) != null;
        } catch (Exception absent) {
            return false;
        }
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
