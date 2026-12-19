package me.thanhtnt2.fluidcompat.compat.pneumaticcraft.mixin;

import me.thanhtnt2.fluidcompat.compat.GuardedCompatMixinPlugin;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

public final class PneumaticCraftMixinPlugin extends GuardedCompatMixinPlugin {

    public static final String TARGET = "me.desht.pneumaticcraft.common.util.FluidUtils";
    public static final String TRY_PICKUP_DESC =
            "(Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;Lnet/minecraft/world/level/Level;"
                    + "Lnet/minecraft/core/BlockPos;ZLnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)"
                    + "Lnet/neoforged/neoforge/fluids/FluidStack;";
    private static final String CONFIG_VALUE = "net/neoforged/neoforge/common/ModConfigSpec$BooleanValue";
    private static final String INFINITE_WATER_FLAG_FIELD = "dontUpdateInfiniteWaterSources";

    public PneumaticCraftMixinPlugin() {
        super("pneumaticcraft", TARGET, PneumaticCraftMixinPlugin::pickupMatchesShape);
    }

    public static boolean pickupMatchesShape(ClassNode target) {
        for (MethodNode method : target.methods) {
            if ("tryPickupFluid".equals(method.name)
                    && TRY_PICKUP_DESC.equals(method.desc)
                    && countConfigFlagReads(method) == 1
                    && readsInfiniteWaterFlag(method)) {
                return true;
            }
        }
        return false;
    }

    private static boolean readsInfiniteWaterFlag(MethodNode method) {
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof FieldInsnNode field && INFINITE_WATER_FLAG_FIELD.equals(field.name)) {
                return true;
            }
        }
        return false;
    }

    private static int countConfigFlagReads(MethodNode method) {
        int reads = 0;
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call
                    && "get".equals(call.name)
                    && "()Ljava/lang/Object;".equals(call.desc)
                    && CONFIG_VALUE.equals(call.owner)) {
                reads++;
            }
        }
        return reads;
    }
}
