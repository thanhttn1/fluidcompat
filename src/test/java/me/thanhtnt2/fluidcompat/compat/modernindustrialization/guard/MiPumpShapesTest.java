package me.thanhtnt2.fluidcompat.compat.modernindustrialization.guard;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class MiPumpShapesTest {

    private static final String TANK = "aztech/modern_industrialization/inventory/ConfigurableFluidStack";
    private static final String LEVEL = "net/minecraft/world/level/Level";
    private static final String FLUID_STATE = "net/minecraft/world/level/material/FluidState";

    private static ClassNode pump(String incrementDesc, int incrementCount, int getFluidStateCount) {
        ClassNode node = new ClassNode();

        MethodNode tick = new MethodNode(Opcodes.ACC_PUBLIC, "tick", "()V", null, null);
        InsnList tickInsns = new InsnList();
        for (int i = 0; i < incrementCount; i++) {
            tickInsns.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, TANK, "increment", incrementDesc, false));
        }
        tickInsns.add(new InsnNode(Opcodes.RETURN));
        tick.instructions = tickInsns;
        node.methods.add(tick);

        MethodNode count = new MethodNode(Opcodes.ACC_PRIVATE, "getWaterSourceCount", "()I", null, null);
        InsnList countInsns = new InsnList();
        for (int i = 0; i < getFluidStateCount; i++) {
            countInsns.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, LEVEL, "getFluidState",
                    "(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;", false));
        }
        countInsns.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLUID_STATE, "isSource", "()Z", false));
        countInsns.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLUID_STATE, "getType",
                "()Lnet/minecraft/world/level/material/Fluid;", false));
        countInsns.add(new InsnNode(Opcodes.IRETURN));
        count.instructions = countInsns;
        node.methods.add(count);

        return node;
    }

    @Test
    void acceptsVerifiedMiPumpShape() {
        ClassNode node = pump("(J)V", 1, 1);
        assertNull(MiPumpShapes.chargeProblem(node));
        assertNull(MiPumpShapes.thinWaterProblem(node));
    }

    @Test
    void rejectsWrongIncrementDescriptorOrCount() {
        assertTrue(MiPumpShapes.chargeProblem(pump("(I)V", 1, 1)).contains("increment(J)V"));
        assertTrue(MiPumpShapes.chargeProblem(pump("(J)V", 0, 1)).contains("increment(J)V"));
        assertTrue(MiPumpShapes.chargeProblem(pump("(J)V", 2, 1)).contains("increment(J)V"));
        assertNotNull(MiPumpShapes.chargeProblem(new ClassNode()));
    }

    @Test
    void rejectsChangedGetWaterSourceCountShape() {
        assertTrue(MiPumpShapes.thinWaterProblem(pump("(J)V", 1, 0)).contains("getFluidState"));
        assertTrue(MiPumpShapes.thinWaterProblem(pump("(J)V", 1, 2)).contains("getFluidState"));
        assertNotNull(MiPumpShapes.thinWaterProblem(new ClassNode()));
    }
}
