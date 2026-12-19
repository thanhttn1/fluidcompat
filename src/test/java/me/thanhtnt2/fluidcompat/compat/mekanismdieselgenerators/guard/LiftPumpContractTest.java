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

class LiftPumpContractTest {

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

    private static ClassNode buildController(boolean hasLift, int fillCount, boolean executeOnThird) {
        ClassNode node = new ClassNode();

        MethodNode seaBelow = new MethodNode(Opcodes.ACC_PRIVATE, "seaBelow", "()Z", null, null);
        InsnList seaInsns = new InsnList();
        seaInsns.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, LEVEL, "getFluidState", GET_FLUID_STATE_DESC, false));
        seaInsns.add(new FieldInsnNode(Opcodes.GETSTATIC, FLUID_TAGS, "WATER", "Lnet/minecraft/tags/TagKey;"));
        seaInsns.add(new InsnNode(Opcodes.IRETURN));
        seaBelow.instructions = seaInsns;
        node.methods.add(seaBelow);

        MethodNode tick = new MethodNode(Opcodes.ACC_PRIVATE, "tickRefinery", "()V", null, null);
        InsnList tickInsns = new InsnList();
        if (hasLift) {
            tickInsns.add(new FieldInsnNode(Opcodes.GETSTATIC, SPECIAL, "LIFT", "L" + SPECIAL + ";"));
        }
        tickInsns.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, CONTROLLER, "seaBelow", "()Z", false));
        for (int i = 0; i < fillCount; i++) {
            String action = (i == 2 && !executeOnThird) ? "SIMULATE" : (i == 0 ? "SIMULATE" : "EXECUTE");
            tickInsns.add(new FieldInsnNode(Opcodes.GETSTATIC, FLUID_ACTION, action, "L" + FLUID_ACTION + ";"));
            tickInsns.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLUID_TANK, "fill", FILL_DESC, false));
        }
        tickInsns.add(new InsnNode(Opcodes.RETURN));
        tick.instructions = tickInsns;
        node.methods.add(tick);

        return node;
    }

    @Test
    void acceptsVerifiedProcessControllerShape() {
        assertTrue(LiftPumpContract.problemsOf(buildController(true, 3, true)).isEmpty());
    }

    @Test
    void rejectsMissingLiftOrWrongFillCountOrSimulateAction() {
        assertFalse(LiftPumpContract.problemsOf(buildController(false, 3, true)).isEmpty());
        assertFalse(LiftPumpContract.problemsOf(buildController(true, 2, true)).isEmpty());
        assertFalse(LiftPumpContract.problemsOf(buildController(true, 4, true)).isEmpty());
        assertFalse(LiftPumpContract.problemsOf(buildController(true, 3, false)).isEmpty());
        assertFalse(LiftPumpContract.problemsOf(new ClassNode()).isEmpty());
    }
}
