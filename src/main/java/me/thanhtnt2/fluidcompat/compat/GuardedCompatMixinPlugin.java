package me.thanhtnt2.fluidcompat.compat;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

public abstract class GuardedCompatMixinPlugin implements IMixinConfigPlugin {

    private static final Logger LOGGER = LoggerFactory.getLogger("FluidCompat/Mixin");

    private final String moduleId;
    private final String targetClassName;
    private final Predicate<ClassNode> shapeCheck;

    protected GuardedCompatMixinPlugin(String moduleId, String targetClassName, Predicate<ClassNode> shapeCheck) {
        this.moduleId = moduleId;
        this.targetClassName = targetClassName;
        this.shapeCheck = shapeCheck;
    }

    protected static boolean declaresMethod(ClassNode classNode, String name, String descriptor) {
        for (MethodNode method : classNode.methods) {
            if (name.equals(method.name) && descriptor.equals(method.desc)) {
                return true;
            }
        }
        return false;
    }

    protected static boolean declaresField(ClassNode classNode, String name, String descriptor) {
        for (FieldNode field : classNode.fields) {
            if (name.equals(field.name) && descriptor.equals(field.desc)) {
                return true;
            }
        }
        return false;
    }

    protected static boolean hasMethodCall(MethodNode method, String owner, String name, String descriptor) {
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof MethodInsnNode call
                    && owner.equals(call.owner)
                    && name.equals(call.name)
                    && descriptor.equals(call.desc)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean shouldApplyMixin(String targetClass, String mixinClassName) {
        if (!targetClassName.equals(targetClass)) {
            return true;
        }
        boolean compatible = isTargetCompatible();
        CompatMixinState.record(moduleId, compatible);
        return compatible;
    }

    private boolean isTargetCompatible() {
        ClassNode target;
        try {
            target = MixinService.getService().getBytecodeProvider().getClassNode(targetClassName);
        } catch (Exception exception) {
            LOGGER.info("[{}] target mod not found, hook disabled", moduleId);
            return false;
        }
        if (shapeCheck.test(target)) {
            return true;
        }
        LOGGER.warn("[{}] {} changed shape, hook disabled. Update Fluid Compat.", moduleId, targetClassName);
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
