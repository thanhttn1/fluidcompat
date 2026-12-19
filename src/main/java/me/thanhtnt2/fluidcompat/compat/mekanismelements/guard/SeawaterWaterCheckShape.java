package me.thanhtnt2.fluidcompat.compat.mekanismelements.guard;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SeawaterWaterCheckShape {

    private static final Logger LOGGER = LoggerFactory.getLogger("FluidCompat/Mixin");

    private static final String UPDATE_NAME = "onUpdateServer";
    private static final String UPDATE_DESCRIPTOR = "()Z";
    private static final String FLUID_STATE = "net/minecraft/world/level/material/FluidState";
    private static final String FLUIDS = "net/minecraft/world/level/material/Fluids";
    private static final String BASIC_FLUID_TANK = "mekanism/common/capabilities/fluid/BasicFluidTank";
    private static final String INSERT_DESCRIPTOR =
            "(Lnet/neoforged/neoforge/fluids/FluidStack;Lmekanism/api/Action;Lmekanism/api/AutomationType;)"
                    + "Lnet/neoforged/neoforge/fluids/FluidStack;";

    private SeawaterWaterCheckShape() {
    }

    public static boolean isChargeHookable(ClassNode pump) {
        String problem = chargeProblem(pump);
        if (problem != null) {
            LOGGER.warn("[mekanism_elements] guard refused charge hook: {}", problem);
        }
        return problem == null;
    }

    public static boolean isThinWaterHookable(ClassNode pump) {
        String problem = problem(pump);
        if (problem != null) {
            LOGGER.warn("[mekanism_elements_thin_water] guard refused the pump: {}", problem);
        }
        return problem == null;
    }

    public static String chargeProblem(ClassNode pump) {
        MethodNode update = findUpdate(pump);
        if (update == null) {
            return "no onUpdateServer()Z";
        }
        int insertCalls = 0;
        for (AbstractInsnNode instruction : update.instructions) {
            if (instruction instanceof MethodInsnNode call
                    && BASIC_FLUID_TANK.equals(call.owner)
                    && "insert".equals(call.name)
                    && INSERT_DESCRIPTOR.equals(call.desc)) {
                insertCalls++;
            }
        }
        if (insertCalls != 1) {
            return "onUpdateServer calls BasicFluidTank.insert(FluidStack, Action, AutomationType) "
                    + insertCalls + " times, not 1";
        }
        return null;
    }

    public static String problem(ClassNode pump) {
        MethodNode update = findUpdate(pump);
        if (update == null) {
            return "no onUpdateServer()Z";
        }
        int isSourceCalls = 0;
        int getTypeCalls = 0;
        int waterReads = 0;
        for (AbstractInsnNode instruction : update.instructions) {
            if (instruction instanceof MethodInsnNode call && FLUID_STATE.equals(call.owner)) {
                if ("isSource".equals(call.name) && "()Z".equals(call.desc)) {
                    isSourceCalls++;
                } else if ("getType".equals(call.name) && "()Lnet/minecraft/world/level/material/Fluid;".equals(call.desc)) {
                    getTypeCalls++;
                }
            } else if (instruction instanceof FieldInsnNode field && field.getOpcode() == Opcodes.GETSTATIC
                    && FLUIDS.equals(field.owner) && "WATER".equals(field.name)) {
                waterReads++;
            }
        }
        if (isSourceCalls != 1) {
            return "onUpdateServer asks FluidState.isSource " + isSourceCalls + " times, not once";
        }
        if (getTypeCalls != 1) {
            return "onUpdateServer asks FluidState.getType " + getTypeCalls + " times, not once";
        }
        if (waterReads != 1) {
            return "onUpdateServer reads Fluids.WATER " + waterReads + " times, not once";
        }
        return null;
    }

    private static MethodNode findUpdate(ClassNode pump) {
        for (MethodNode method : pump.methods) {
            if (UPDATE_NAME.equals(method.name) && UPDATE_DESCRIPTOR.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }
}
