package me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators.guard;

import java.util.ArrayList;
import java.util.List;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

public final class DrawContract {

    static final String DRAW_NAME = "draw";
    static final String DRAW_DESCRIPTOR = "(I)I";

    private static final String LEVEL = "net/minecraft/world/level/Level";
    private static final String GET_FLUID_STATE_DESC =
            "(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;";
    private static final String FLUID_STATE = "net/minecraft/world/level/material/FluidState";
    private static final String GET_TYPE_DESC = "()Lnet/minecraft/world/level/material/Fluid;";
    private static final String FLUIDS = "net/minecraft/world/level/material/Fluids";
    private static final String FLUID_TANK = "net/neoforged/neoforge/fluids/capability/templates/FluidTank";
    private static final String FILL_DESC =
            "(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I";
    private static final String FLUID_ACTION = "net/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction";
    private static final String BUCKET_PICKUP = "net/minecraft/world/level/block/BucketPickup";
    private static final String LIQUID_BLOCK_CONTAINER = "net/minecraft/world/level/block/LiquidBlockContainer";

    private DrawContract() {
    }

    public static List<String> problemsOf(ClassNode pump) {
        MethodNode draw = findDraw(pump);
        if (draw == null) {
            return List.of("the pump no longer has draw(int)");
        }
        List<String> problems = new ArrayList<>();
        int stateRead = indexOfFirstCall(draw, LEVEL, "getFluidState", GET_FLUID_STATE_DESC);
        int sourceCheck = indexOfFirstCall(draw, FLUID_STATE, "isSource", "()Z");
        int typeCheck = indexOfFirstCall(draw, FLUID_STATE, "getType", GET_TYPE_DESC);
        int firstFill = indexOfFirstCall(draw, FLUID_TANK, "fill", FILL_DESC);
        int waterConstant = indexOfFirstStaticFieldAfter(draw, stateRead, FLUIDS, "WATER");
        int executeAction = indexOfFirstStaticFieldAfter(draw, sourceCheck, FLUID_ACTION, "EXECUTE");

        if (countCalls(draw, LEVEL, "getFluidState", GET_FLUID_STATE_DESC) != 1) {
            problems.add("draw(int) must call Level.getFluidState(BlockPos) exactly once");
        }
        if (firstFill < 0) {
            problems.add("draw(int) no longer calls FluidTank.fill(FluidStack, FluidAction)I");
        } else if (!(stateRead >= 0
                && stateRead < sourceCheck
                && sourceCheck < typeCheck
                && typeCheck < firstFill
                && waterConstant > 0
                && waterConstant < firstFill)) {
            problems.add("the first tank fill is no longer the water-source branch");
        } else if (!(executeAction > sourceCheck && executeAction < firstFill)) {
            problems.add("the first tank fill does not pass FluidAction.EXECUTE");
        }
        if (removesFromWorld(draw)) {
            problems.add("draw(int) now mutates the world by itself");
        }
        return problems;
    }

    private static MethodNode findDraw(ClassNode pump) {
        for (MethodNode method : pump.methods) {
            if (DRAW_NAME.equals(method.name) && DRAW_DESCRIPTOR.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }

    private static int indexOfFirstCall(MethodNode method, String owner, String name, String desc) {
        int index = 0;
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof MethodInsnNode call
                    && owner.equals(call.owner)
                    && name.equals(call.name)
                    && desc.equals(call.desc)) {
                return index;
            }
            index++;
        }
        return -1;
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

    private static int indexOfFirstStaticFieldAfter(MethodNode method, int fromIndex, String owner, String name) {
        if (fromIndex < 0) {
            return -1;
        }
        int index = 0;
        for (AbstractInsnNode insn : method.instructions) {
            if (index > fromIndex
                    && insn.getOpcode() == Opcodes.GETSTATIC
                    && insn instanceof FieldInsnNode field
                    && owner.equals(field.owner)
                    && name.equals(field.name)) {
                return index;
            }
            index++;
        }
        return -1;
    }

    private static boolean removesFromWorld(MethodNode method) {
        for (AbstractInsnNode insn : method.instructions) {
            if (!(insn instanceof MethodInsnNode call)) {
                continue;
            }
            boolean levelWrite = LEVEL.equals(call.owner)
                    && (call.name.startsWith("setBlock")
                    || call.name.startsWith("removeBlock")
                    || call.name.startsWith("destroyBlock"));
            boolean pickup = BUCKET_PICKUP.equals(call.owner) || LIQUID_BLOCK_CONTAINER.equals(call.owner);
            if (levelWrite || pickup) {
                return true;
            }
        }
        return false;
    }
}
