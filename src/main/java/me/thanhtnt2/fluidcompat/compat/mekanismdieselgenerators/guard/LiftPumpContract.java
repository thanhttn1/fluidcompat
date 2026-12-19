package me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators.guard;

import java.util.ArrayList;
import java.util.List;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

public final class LiftPumpContract {

    private static final String CONTROLLER = "com/jambonbeurre78/mdg/process/ProcessControllerBlockEntity";
    private static final String SPECIAL = "com/jambonbeurre78/mdg/process/RefineryUnit$Special";
    private static final String LEVEL = "net/minecraft/world/level/Level";
    private static final String GET_FLUID_STATE_DESC =
            "(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;";
    private static final String FLUID_TAGS = "net/minecraft/tags/FluidTags";
    private static final String FLUID_TANK = "net/neoforged/neoforge/fluids/capability/templates/FluidTank";
    private static final String FILL_DESC =
            "(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I";
    private static final String FLUID_ACTION = "net/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction";

    private LiftPumpContract() {
    }

    public static List<String> problemsOf(ClassNode controller) {
        List<String> problems = new ArrayList<>();
        MethodNode seaBelow = findMethod(controller, "seaBelow", "()Z");
        if (seaBelow == null) {
            problems.add("missing seaBelow()Z");
        } else {
            if (countCalls(seaBelow, LEVEL, "getFluidState", GET_FLUID_STATE_DESC) != 1) {
                problems.add("seaBelow() must call Level.getFluidState(BlockPos) exactly once");
            }
            if (!readsStaticField(seaBelow, FLUID_TAGS, "WATER")) {
                problems.add("seaBelow() no longer reads FluidTags.WATER");
            }
        }

        MethodNode tickRefinery = findMethod(controller, "tickRefinery", "()V");
        if (tickRefinery == null) {
            problems.add("missing tickRefinery()V");
        } else {
            if (!readsStaticField(tickRefinery, SPECIAL, "LIFT")) {
                problems.add("tickRefinery() no longer checks RefineryUnit$Special.LIFT");
            }
            if (countCalls(tickRefinery, CONTROLLER, "seaBelow", "()Z") != 1) {
                problems.add("tickRefinery() must call seaBelow()Z exactly once");
            }
            List<Integer> fillIndices = callIndices(tickRefinery, FLUID_TANK, "fill", FILL_DESC);
            if (fillIndices.size() != 3) {
                problems.add("tickRefinery() FluidTank.fill(FluidStack, FluidAction)I count is "
                        + fillIndices.size() + ", expected 3");
            } else {
                int secondFill = fillIndices.get(1);
                int thirdFill = fillIndices.get(2);
                if (!hasStaticFieldBetween(tickRefinery, secondFill, thirdFill, FLUID_ACTION, "EXECUTE")) {
                    problems.add("tickRefinery() ordinal-2 FluidTank.fill does not pass FluidAction.EXECUTE");
                }
            }
        }
        return problems;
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
        return callIndices(method, owner, name, desc).size();
    }

    private static List<Integer> callIndices(MethodNode method, String owner, String name, String desc) {
        List<Integer> indices = new ArrayList<>();
        int index = 0;
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof MethodInsnNode call
                    && owner.equals(call.owner)
                    && name.equals(call.name)
                    && desc.equals(call.desc)) {
                indices.add(index);
            }
            index++;
        }
        return indices;
    }

    private static boolean readsStaticField(MethodNode method, String owner, String name) {
        for (AbstractInsnNode insn : method.instructions) {
            if (insn.getOpcode() == Opcodes.GETSTATIC
                    && insn instanceof FieldInsnNode field
                    && owner.equals(field.owner)
                    && name.equals(field.name)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasStaticFieldBetween(
            MethodNode method, int afterExclusive, int beforeExclusive, String owner, String name) {
        int index = 0;
        for (AbstractInsnNode insn : method.instructions) {
            if (index > afterExclusive
                    && index < beforeExclusive
                    && insn.getOpcode() == Opcodes.GETSTATIC
                    && insn instanceof FieldInsnNode field
                    && owner.equals(field.owner)
                    && name.equals(field.name)) {
                return true;
            }
            index++;
        }
        return false;
    }
}
