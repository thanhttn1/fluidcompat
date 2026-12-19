package me.thanhtnt2.fluidcompat.compat.modernindustrialization.guard;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MiPumpShapes {

    private static final Logger LOGGER = LoggerFactory.getLogger("FluidCompat/Mixin");

    private static final String TANK = "aztech/modern_industrialization/inventory/ConfigurableFluidStack";
    private static final String INCREMENT_DESC = "(J)V";
    private static final String LEVEL = "net/minecraft/world/level/Level";
    private static final String GET_FLUID_STATE_DESC = "(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;";
    private static final String FLUID_STATE = "net/minecraft/world/level/material/FluidState";
    private static final String GET_TYPE_DESC = "()Lnet/minecraft/world/level/material/Fluid;";

    private MiPumpShapes() {
    }

    public static boolean isChargeHookable(ClassNode pump) {
        String problem = chargeProblem(pump);
        if (problem != null) {
            LOGGER.warn("[modern_industrialization] guard refused charge hook: {}", problem);
        }
        return problem == null;
    }

    public static boolean isThinWaterHookable(ClassNode pump) {
        String problem = thinWaterProblem(pump);
        if (problem != null) {
            LOGGER.warn("[modern_industrialization] guard refused thin-water hook: {}", problem);
        }
        return problem == null;
    }

    public static String chargeProblem(ClassNode pump) {
        MethodNode tick = findMethod(pump, "tick", "()V");
        if (tick == null) {
            return "no tick()V";
        }
        int increments = countCalls(tick, TANK, "increment", INCREMENT_DESC);
        if (increments != 1) {
            return "tick() calls ConfigurableFluidStack.increment(J)V " + increments + " times, not 1";
        }
        return null;
    }

    public static String thinWaterProblem(ClassNode pump) {
        MethodNode count = findMethod(pump, "getWaterSourceCount", "()I");
        if (count == null) {
            return "no getWaterSourceCount()I";
        }
        int getFluidState = countCalls(count, LEVEL, "getFluidState", GET_FLUID_STATE_DESC);
        if (getFluidState != 1) {
            return "getWaterSourceCount() calls Level.getFluidState " + getFluidState + " times, not 1";
        }
        int isSource = countCalls(count, FLUID_STATE, "isSource", "()Z");
        if (isSource != 1) {
            return "getWaterSourceCount() calls FluidState.isSource " + isSource + " times, not 1";
        }
        int getType = countCalls(count, FLUID_STATE, "getType", GET_TYPE_DESC);
        if (getType != 1) {
            return "getWaterSourceCount() calls FluidState.getType " + getType + " times, not 1";
        }
        return null;
    }

    private static MethodNode findMethod(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }

    private static int countCalls(MethodNode method, String owner, String name, String desc) {
        int calls = 0;
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof MethodInsnNode call
                    && owner.equals(call.owner)
                    && name.equals(call.name)
                    && desc.equals(call.desc)) {
                calls++;
            }
        }
        return calls;
    }
}
