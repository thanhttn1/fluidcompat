package me.thanhtnt2.fluidcompat.compat.adastra.guard;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bytecode checks for the Ad Astra Water Pump hooks (Ad Astra 1.16.x). Pure ASM and pure strings: nothing here loads
 * Minecraft.
 *
 * <p>Charge hook: {@code pump(ServerLevel, ValueStorage)} adds fluid with exactly one {@code SimpleFluidStorage.insert}
 * and never takes anything from the world itself. Thin water hook: {@code canPump} asks the fluid below with exactly
 * one {@code FluidState.is(Fluid)}.
 */
public final class AdAstraPumpShapes {

    private static final Logger LOGGER = LoggerFactory.getLogger("FluidCompat/Mixin");

    private static final String LEVEL = "net/minecraft/world/level/Level";
    private static final String FLUID_STATE = "net/minecraft/world/level/material/FluidState";
    private static final String STORAGE = "earth/terrarium/common_storage_lib/fluid/impl/SimpleFluidStorage";
    private static final String INSERT = "(Learth/terrarium/common_storage_lib/resources/fluid/FluidResource;JZ)J";
    private static final String PUMP_DESC = "(Lnet/minecraft/server/level/ServerLevel;Learth/terrarium/common_storage_lib/storage/base/ValueStorage;)V";
    private static final String CAN_PUMP_DESC = "(Lnet/minecraft/core/BlockPos;Learth/terrarium/common_storage_lib/storage/base/ValueStorage;)Z";

    private AdAstraPumpShapes() {
    }

    public static boolean isChargeHookable(ClassNode pump) {
        return report("ad_astra_pump", chargeProblem(pump));
    }

    public static boolean isThinWaterHookable(ClassNode pump) {
        return report("ad_astra_pump_thin", thinWaterProblem(pump));
    }

    /** @return what is missing, or null when {@code pump} still adds its water with exactly one insert */
    public static String chargeProblem(ClassNode pump) {
        MethodNode method = find(pump, "pump", PUMP_DESC);
        if (method == null) {
            return "no pump(ServerLevel, ValueStorage)";
        }
        String inserts = expect(method, "pump", STORAGE, "insert", INSERT, 1);
        if (inserts != null) {
            return inserts;
        }
        // The pump must not already take water from the world itself, or the world would be charged twice
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call && (LEVEL.equals(call.owner)
                    || "net/minecraft/world/level/block/BucketPickup".equals(call.owner))) {
                return "pump() already touches the world (" + call.owner + "." + call.name + ")";
            }
        }
        return null;
    }

    /** @return what is missing, or null when canPump still asks the fluid below with exactly one FluidState.is */
    public static String thinWaterProblem(ClassNode pump) {
        MethodNode method = find(pump, "canPump", CAN_PUMP_DESC);
        if (method == null) {
            return "no canPump(BlockPos, ValueStorage)";
        }
        String getState = expect(method, "canPump", LEVEL, "getFluidState",
                "(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;", 1);
        if (getState != null) {
            return getState;
        }
        return expect(method, "canPump", FLUID_STATE, "is", "(Lnet/minecraft/world/level/material/Fluid;)Z", 1);
    }

    private static boolean report(String id, String problem) {
        if (problem != null) {
            LOGGER.warn("[{}] guard refused the Water Pump: {}", id, problem);
        }
        return problem == null;
    }

    private static MethodNode find(ClassNode node, String name, String descriptor) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && descriptor.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }

    private static String expect(MethodNode method, String label, String owner, String name, String descriptor, int expected) {
        int found = 0;
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call && owner.equals(call.owner)
                    && name.equals(call.name) && descriptor.equals(call.desc)) {
                found++;
            }
        }
        return found == expected ? null : label + " calls " + owner.substring(owner.lastIndexOf('/') + 1) + "." + name
                + " " + found + " times, not " + expected;
    }
}
