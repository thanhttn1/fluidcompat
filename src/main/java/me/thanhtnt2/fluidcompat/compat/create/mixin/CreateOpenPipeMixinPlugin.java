package me.thanhtnt2.fluidcompat.compat.create.mixin;

import java.util.List;
import java.util.Set;

import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.flowingfluids.patches.PatchSwitch;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

public final class CreateOpenPipeMixinPlugin implements IMixinConfigPlugin {

    private static final Logger LOGGER = LoggerFactory.getLogger("FluidCompat/Mixin");

    public static final String MODULE_ID = "create.open_pipe_thin_water";

    private static final String HANDLER_CLASS = "com.simibubi.create.content.fluids.OpenEndedPipe$OpenEndFluidHandler";
    private static final String PIPE_CLASS = "com.simibubi.create.content.fluids.OpenEndedPipe";
    private static final String FF_UTILS_CLASS = "traben.flowing_fluids.FFFluidUtils";

    private static final String DRAIN_INNER_DESC =
            "(ILnet/neoforged/neoforge/fluids/FluidStack;"
                    + "Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)"
                    + "Lnet/neoforged/neoforge/fluids/FluidStack;";
    private static final String OUTER_FIELD_DESC = "Lcom/simibubi/create/content/fluids/OpenEndedPipe;";
    private static final String COLLECT_DESC =
            "(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;IILnet/minecraft/world/level/material/FlowingFluid;)"
                    + "Lit/unimi/dsi/fastutil/Pair;";

    private boolean enabled;

    @Override
    public void onLoad(String mixinPackage) {
        enabled = PatchSwitch.isCompatEnabledInFile()
                && PatchSwitch.readBoolean("create", "enabled", true);
    }

    @Override
    public boolean shouldApplyMixin(String targetClass, String mixinClassName) {
        if (!HANDLER_CLASS.equals(targetClass)) {
            return false;
        }
        boolean apply = enabled && targetMatches();
        CompatMixinState.record(MODULE_ID, apply);
        return apply;
    }

    private static boolean targetMatches() {
        ClassNode handler = loadClass(HANDLER_CLASS);
        ClassNode pipe = loadClass(PIPE_CLASS);
        ClassNode ffUtils = loadClass(FF_UTILS_CLASS);
        if (handler == null || pipe == null || ffUtils == null) {
            return false;
        }
        boolean ok = declaresMethod(handler, "drainInner", DRAIN_INNER_DESC)
                && declaresField(handler, "this$0", OUTER_FIELD_DESC)
                && declaresMethod(pipe, "getWorld", "()Lnet/minecraft/world/level/Level;")
                && declaresMethod(pipe, "getOutputPos", "()Lnet/minecraft/core/BlockPos;")
                && declaresMethod(ffUtils, "collectConnectedFluidAmountAndRemoveAction", COLLECT_DESC);
        if (!ok) {
            LOGGER.warn("[{}] Create OpenEndedPipe or FF shape mismatch, opt-in thin-water hook disabled", MODULE_ID);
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

    private static boolean declaresField(ClassNode node, String name, String desc) {
        for (FieldNode f : node.fields) {
            if (name.equals(f.name) && desc.equals(f.desc)) {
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
