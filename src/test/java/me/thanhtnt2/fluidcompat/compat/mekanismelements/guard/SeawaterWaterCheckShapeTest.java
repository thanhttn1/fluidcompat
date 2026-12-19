package me.thanhtnt2.fluidcompat.compat.mekanismelements.guard;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class SeawaterWaterCheckShapeTest {

    private static final String FLUID_STATE = "net/minecraft/world/level/material/FluidState";
    private static final String FLUIDS = "net/minecraft/world/level/material/Fluids";
    private static final String GET_TYPE_DESC = "()Lnet/minecraft/world/level/material/Fluid;";
    private static final String BASIC_FLUID_TANK = "mekanism/common/capabilities/fluid/BasicFluidTank";
    private static final String INSERT_DESC =
            "(Lnet/neoforged/neoforge/fluids/FluidStack;Lmekanism/api/Action;Lmekanism/api/AutomationType;)"
                    + "Lnet/neoforged/neoforge/fluids/FluidStack;";

    private static ClassNode pump(
            String updateName,
            String updateDesc,
            int isSourceCalls,
            int getTypeCalls,
            int waterReads,
            int insertCalls,
            String insertDesc) {
        InsnList code = new InsnList();
        for (int i = 0; i < isSourceCalls; i++) {
            code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLUID_STATE, "isSource", "()Z", false));
        }
        for (int i = 0; i < getTypeCalls; i++) {
            code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLUID_STATE, "getType", GET_TYPE_DESC, false));
        }
        for (int i = 0; i < waterReads; i++) {
            code.add(new FieldInsnNode(Opcodes.GETSTATIC, FLUIDS, "WATER", "Lnet/minecraft/world/level/material/FlowingFluid;"));
        }
        for (int i = 0; i < insertCalls; i++) {
            code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, BASIC_FLUID_TANK, "insert", insertDesc, false));
        }
        code.add(new InsnNode(Opcodes.RETURN));
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, updateName, updateDesc, null, null);
        method.instructions = code;
        ClassNode node = new ClassNode();
        node.methods.add(method);
        return node;
    }

    @Test
    void acceptsTheExpectedShape() {
        ClassNode node = pump("onUpdateServer", "()Z", 1, 1, 1, 1, INSERT_DESC);
        assertNull(SeawaterWaterCheckShape.problem(node));
        assertNull(SeawaterWaterCheckShape.chargeProblem(node));
    }

    @Test
    void refusesARenamedOrReshapedUpdateMethod() {
        assertNotNull(SeawaterWaterCheckShape.problem(pump("onUpdate", "()Z", 1, 1, 1, 1, INSERT_DESC)));
        assertNotNull(SeawaterWaterCheckShape.problem(pump("onUpdateServer", "()V", 1, 1, 1, 1, INSERT_DESC)));
    }

    @Test
    void refusesWhenAQuestionIsAskedZeroOrTwoTimes() {
        assertTrue(SeawaterWaterCheckShape.problem(pump("onUpdateServer", "()Z", 0, 1, 1, 1, INSERT_DESC)).contains("isSource"));
        assertTrue(SeawaterWaterCheckShape.problem(pump("onUpdateServer", "()Z", 2, 1, 1, 1, INSERT_DESC)).contains("isSource"));
        assertTrue(SeawaterWaterCheckShape.problem(pump("onUpdateServer", "()Z", 1, 2, 1, 1, INSERT_DESC)).contains("getType"));
        assertTrue(SeawaterWaterCheckShape.problem(pump("onUpdateServer", "()Z", 1, 1, 0, 1, INSERT_DESC)).contains("Fluids.WATER"));
    }

    @Test
    void rejectsWrongInsertDescriptorOrCount() {
        assertTrue(SeawaterWaterCheckShape.chargeProblem(pump("onUpdateServer", "()Z", 1, 1, 1, 1, "(I)V")).contains("insert"));
        assertTrue(SeawaterWaterCheckShape.chargeProblem(pump("onUpdateServer", "()Z", 1, 1, 1, 0, INSERT_DESC)).contains("insert"));
        assertTrue(SeawaterWaterCheckShape.chargeProblem(pump("onUpdateServer", "()Z", 1, 1, 1, 2, INSERT_DESC)).contains("insert"));
    }

    @Test
    void ignoresCallsOnOtherOwners() {
        ClassNode node = pump("onUpdateServer", "()Z", 1, 1, 1, 1, INSERT_DESC);
        node.methods.get(0).instructions.insert(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "other/Owner", "isSource", "()Z", false));
        assertNull(SeawaterWaterCheckShape.problem(node));
    }
}
