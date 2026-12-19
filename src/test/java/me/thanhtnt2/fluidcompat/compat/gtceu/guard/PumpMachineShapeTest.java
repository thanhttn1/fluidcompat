package me.thanhtnt2.fluidcompat.compat.gtceu.guard;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class PumpMachineShapeTest {

    private static final String PUMP_INTERNAL = "com/gregtechceu/gtceu/common/machine/electric/PumpMachine";
    private static final String ENERGY = "com/gregtechceu/gtceu/api/machine/trait/NotifiableEnergyContainer";

    private static ClassNode validPump() {
        ClassNode node = new ClassNode();
        node.name = PUMP_INTERNAL;
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE, "pumpQueue", "Ljava/lang/Object;", null, null));
        node.fields.add(new FieldNode(Opcodes.ACC_PROTECTED, "cache", "Ljava/lang/Object;", null, null));
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE, "pumpHeadY", "I", null, null));

        MethodNode cycle = new MethodNode(Opcodes.ACC_PRIVATE, "pumpCycle", "()V", null, null);
        cycle.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, ENERGY, "changeEnergy", "(J)J", false));
        cycle.instructions.add(new InsnNode(Opcodes.RETURN));
        node.methods.add(cycle);

        MethodNode update = new MethodNode(Opcodes.ACC_PUBLIC, "update", "()V", null, null);
        update.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, PUMP_INTERNAL, "pumpCycle", "()V", false));
        update.instructions.add(new InsnNode(Opcodes.RETURN));
        node.methods.add(update);

        MethodNode headY = new MethodNode(Opcodes.ACC_PUBLIC, "getPumpHeadY", "()I", null, null);
        headY.instructions.add(new InsnNode(Opcodes.ICONST_0));
        headY.instructions.add(new InsnNode(Opcodes.IRETURN));
        node.methods.add(headY);
        return node;
    }

    @Test
    void acceptsValidPumpMachineShape() {
        assertNull(PumpMachineShape.problem(validPump()));
    }

    @Test
    void rejectsMissingGetPumpHeadY() {
        ClassNode node = validPump();
        node.methods.removeIf(m -> "getPumpHeadY".equals(m.name));
        assertTrue(PumpMachineShape.problem(node).contains("getPumpHeadY"));
    }

    @Test
    void rejectsMissingField() {
        ClassNode node = validPump();
        node.fields.removeIf(f -> "cache".equals(f.name));
        assertTrue(PumpMachineShape.problem(node).contains("cache"));
    }

    @Test
    void rejectsWrongChangeEnergyDescriptor() {
        ClassNode node = validPump();
        MethodNode cycle = node.methods.stream().filter(m -> "pumpCycle".equals(m.name)).findFirst().orElseThrow();
        cycle.instructions.clear();
        cycle.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, ENERGY, "changeEnergy", "(I)I", false));
        cycle.instructions.add(new InsnNode(Opcodes.RETURN));
        assertTrue(PumpMachineShape.problem(node).contains("changeEnergy"));
    }

    @Test
    void rejectsEmptyClass() {
        assertNotNull(PumpMachineShape.problem(new ClassNode()));
    }
}
