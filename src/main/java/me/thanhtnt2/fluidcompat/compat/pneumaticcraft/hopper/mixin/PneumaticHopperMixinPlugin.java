package me.thanhtnt2.fluidcompat.compat.pneumaticcraft.hopper.mixin;

import java.util.List;
import java.util.Set;

import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

public final class PneumaticHopperMixinPlugin implements IMixinConfigPlugin {

    private static final Logger LOGGER = LoggerFactory.getLogger("FluidCompat/Mixin");

    public static final String HOPPER_ID = "pneumaticcraft_hopper";
    public static final String GAS_LIFT_ID = "pneumaticcraft_gas_lift";
    public static final String HOPPER_TARGET = "me.desht.pneumaticcraft.common.block.entity.hopper.LiquidHopperBlockEntity";
    public static final String GAS_LIFT_TARGET = "me.desht.pneumaticcraft.common.block.entity.utility.GasLiftBlockEntity";

    public static boolean hopperMatchesShape(ClassNode target) {
        return hasMethod(target, "doImport", "(I)Z")
                && hasMethod(target, "getTank",
                        "()Lme/desht/pneumaticcraft/common/block/entity/hopper/LiquidHopperBlockEntity$HopperTank;");
    }

    public static boolean gasLiftMatchesShape(ClassNode target) {
        return hasMethod(target, "suckLiquid", "()Z")
                && hasMethod(target, "getTank", "()Lnet/neoforged/neoforge/fluids/IFluidTank;")
                && hasField(target, "currentDepth", "I")
                && hasField(target, "pumpMode", "Lme/desht/pneumaticcraft/common/block/entity/utility/GasLiftBlockEntity$PumpMode;")
                && hasField(target, "status", "Lme/desht/pneumaticcraft/common/block/entity/utility/GasLiftBlockEntity$Status;")
                && hasField(target, "pumpingLake", "Ljava/util/Deque;");
    }

    @Override
    public boolean shouldApplyMixin(String targetClass, String mixinClassName) {
        if (HOPPER_TARGET.equals(targetClass)) {
            return verify(HOPPER_ID, targetClass, PneumaticHopperMixinPlugin::hopperMatchesShape);
        }
        if (GAS_LIFT_TARGET.equals(targetClass)) {
            return verify(GAS_LIFT_ID, targetClass, PneumaticHopperMixinPlugin::gasLiftMatchesShape);
        }
        return false;
    }

    private static boolean verify(String id, String targetClass, java.util.function.Predicate<ClassNode> check) {
        boolean ok;
        try {
            ClassNode node = MixinService.getService().getBytecodeProvider().getClassNode(targetClass);
            ok = check.test(node);
            if (!ok) {
                LOGGER.warn("[{}] {} changed shape, hook disabled", id, targetClass);
            }
        } catch (Exception ignored) {
            LOGGER.info("[{}] target mod not found, hook disabled", id);
            ok = false;
        }
        CompatMixinState.record(id, ok);
        return ok;
    }

    private static boolean hasMethod(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasField(ClassNode node, String name, String desc) {
        for (FieldNode field : node.fields) {
            if (name.equals(field.name) && desc.equals(field.desc)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onLoad(String mixinPackage) {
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
