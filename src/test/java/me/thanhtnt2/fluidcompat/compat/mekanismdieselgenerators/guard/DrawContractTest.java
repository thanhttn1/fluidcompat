package me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators.guard;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class DrawContractTest {

    private static final String LEVEL = "net/minecraft/world/level/Level";
    private static final String GET_FLUID_STATE_DESC =
            "(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;";
    private static final String FLUID_STATE = "net/minecraft/world/level/material/FluidState";
    private static final String FLUIDS = "net/minecraft/world/level/material/Fluids";
    private static final String FLUID_TANK = "net/neoforged/neoforge/fluids/capability/templates/FluidTank";
    private static final String FILL_DESC =
            "(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I";
    private static final String FLUID_ACTION = "net/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction";

    private static ClassNode buildPump(String fillDesc, String actionName, boolean mutatesWorld, int getFluidStateCount) {
        MethodNode draw = new MethodNode(Opcodes.ACC_PRIVATE, "draw", "(I)I", null, null);
        InsnList insns = new InsnList();
        for (int i = 0; i < getFluidStateCount; i++) {
            insns.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, LEVEL, "getFluidState", GET_FLUID_STATE_DESC, false));
        }
        insns.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLUID_STATE, "isSource", "()Z", false));
        insns.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLUID_STATE, "getType",
                "()Lnet/minecraft/world/level/material/Fluid;", false));
        insns.add(new FieldInsnNode(Opcodes.GETSTATIC, FLUIDS, "WATER", "Lnet/minecraft/world/level/material/FlowingFluid;"));
        if (actionName != null) {
            insns.add(new FieldInsnNode(Opcodes.GETSTATIC, FLUID_ACTION, actionName, "L" + FLUID_ACTION + ";"));
        }
        insns.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLUID_TANK, "fill", fillDesc, false));
        if (mutatesWorld) {
            insns.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, LEVEL, "setBlock",
                    "(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z", false));
        }
        insns.add(new InsnNode(Opcodes.IRETURN));
        draw.instructions = insns;

        ClassNode node = new ClassNode();
        node.methods.add(draw);
        return node;
    }

    @Test
    void acceptsVerifiedAuxDriveShape() {
        assertTrue(DrawContract.problemsOf(buildPump(FILL_DESC, "EXECUTE", false, 1)).isEmpty());
    }

    @Test
    void rejectsWrongFillDescriptorOrSimulateAction() {
        assertFalse(DrawContract.problemsOf(buildPump("(I)I", "EXECUTE", false, 1)).isEmpty());
        assertFalse(DrawContract.problemsOf(buildPump(FILL_DESC, "SIMULATE", false, 1)).isEmpty());
        assertFalse(DrawContract.problemsOf(buildPump(FILL_DESC, null, false, 1)).isEmpty());
    }

    @Test
    void rejectsWorldMutationOrDuplicateGetFluidState() {
        assertFalse(DrawContract.problemsOf(buildPump(FILL_DESC, "EXECUTE", true, 1)).isEmpty());
        assertFalse(DrawContract.problemsOf(buildPump(FILL_DESC, "EXECUTE", false, 2)).isEmpty());
        assertFalse(DrawContract.problemsOf(new ClassNode()).isEmpty());
    }
}
