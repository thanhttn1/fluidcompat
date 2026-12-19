package me.thanhtnt2.fluidcompat.compat.mekanism.guard;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MekanismShapes {

    private static final Logger LOGGER = LoggerFactory.getLogger("FluidCompat/Mixin");

    private static final String SHOULD_PUMP_DESC =
            "(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/material/Fluid;)Z";
    private static final String SUCK_POS_DESC = "(Lnet/minecraft/core/BlockPos;ZZ)Z";
    private static final String SUCK_OUT_DESC = "(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/minecraft/core/BlockPos;Z)V";
    private static final String GET_OUTPUT_DESC =
            "(Lnet/minecraft/world/level/material/Fluid;Z)Lnet/neoforged/neoforge/fluids/FluidStack;";
    private static final String FLUID_TANK_DESC = "Lmekanism/common/capabilities/fluid/BasicFluidTank;";
    private static final String FLUID_STACK_DESC = "Lnet/neoforged/neoforge/fluids/FluidStack;";

    private static final String WORLD_UTILS = "mekanism/common/util/WorldUtils";
    private static final String TRY_PLACE_DESC =
            "(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;"
                    + "Lnet/minecraft/core/BlockPos;Lnet/neoforged/neoforge/fluids/FluidStack;"
                    + "Lnet/minecraft/core/Direction;)Z";
    private static final String BASIC_FLUID_TANK = "mekanism/common/capabilities/fluid/BasicFluidTank";
    private static final String TANK_EXTRACT_DESC =
            "(ILmekanism/api/Action;Lmekanism/api/AutomationType;)Lnet/neoforged/neoforge/fluids/FluidStack;";

    private MekanismShapes() {
    }

    public static boolean isElectricPumpHookable(ClassNode pump) {
        String problem = shouldPumpProblem(pump);
        if (problem != null) {
            LOGGER.warn("[mekanism] guard refused Electric Pump shouldPump hook: {}", problem);
        }
        return problem == null;
    }

    public static boolean isElectricPumpThinHookable(ClassNode pump) {
        String problem = electricPumpThinProblem(pump);
        if (problem != null) {
            LOGGER.warn("[mekanism] guard refused Electric Pump thin-water hook: {}", problem);
        }
        return problem == null;
    }

    public static boolean isPlenisherHookable(ClassNode plenisher) {
        String problem = plenisherProblem(plenisher);
        if (problem != null) {
            LOGGER.warn("[mekanism_plenisher] guard refused Fluidic Plenisher hook: {}", problem);
        }
        return problem == null;
    }

    public static String shouldPumpProblem(ClassNode pump) {
        if (findMethod(pump, "shouldPump", SHOULD_PUMP_DESC) == null) {
            return "no shouldPump(Level, Fluid)Z";
        }
        return null;
    }

    public static String electricPumpThinProblem(ClassNode pump) {
        String base = shouldPumpProblem(pump);
        if (base != null) {
            return base;
        }
        if (findMethod(pump, "suck", "()Z") == null) {
            return "no suck()Z";
        }
        if (findMethod(pump, "suck", SUCK_POS_DESC) == null) {
            return "no suck(BlockPos, boolean, boolean)Z";
        }
        if (findMethod(pump, "suck", SUCK_OUT_DESC) == null) {
            return "no suck(FluidStack, BlockPos, boolean)V";
        }
        if (findMethod(pump, "getOutput", GET_OUTPUT_DESC) == null) {
            return "no getOutput(Fluid, boolean)FluidStack";
        }
        if (!hasField(pump, "fluidTank", FLUID_TANK_DESC)) {
            return "no BasicFluidTank fluidTank field";
        }
        if (!hasField(pump, "activeType", FLUID_STACK_DESC)) {
            return "no FluidStack activeType field";
        }
        return null;
    }

    public static String plenisherProblem(ClassNode plenisher) {
        MethodNode update = findMethod(plenisher, "onUpdateServer", "()Z");
        if (update == null) {
            return "no onUpdateServer()Z";
        }
        MethodNode doPlenish = findMethod(plenisher, "doPlenish", "()V");
        if (doPlenish == null) {
            return "no doPlenish()V";
        }
        if (countCalls(update, WORLD_UTILS, "tryPlaceContainedLiquid", TRY_PLACE_DESC) != 1) {
            return "onUpdateServer() tryPlaceContainedLiquid call count != 1";
        }
        if (countCalls(update, BASIC_FLUID_TANK, "extract", TANK_EXTRACT_DESC) != 1) {
            return "onUpdateServer() BasicFluidTank.extract call count != 1";
        }
        if (countCalls(doPlenish, WORLD_UTILS, "tryPlaceContainedLiquid", TRY_PLACE_DESC) != 1) {
            return "doPlenish() tryPlaceContainedLiquid call count != 1";
        }
        if (countCalls(doPlenish, BASIC_FLUID_TANK, "extract", TANK_EXTRACT_DESC) != 1) {
            return "doPlenish() BasicFluidTank.extract call count != 1";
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

    private static boolean hasField(ClassNode node, String name, String desc) {
        for (FieldNode field : node.fields) {
            if (name.equals(field.name) && desc.equals(field.desc)) {
                return true;
            }
        }
        return false;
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
