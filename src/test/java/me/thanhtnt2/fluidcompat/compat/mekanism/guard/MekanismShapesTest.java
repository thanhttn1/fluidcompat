package me.thanhtnt2.fluidcompat.compat.mekanism.guard;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class MekanismShapesTest {

    private static final String WORLD_UTILS = "mekanism/common/util/WorldUtils";
    private static final String TRY_PLACE_DESC =
            "(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;"
                    + "Lnet/minecraft/core/BlockPos;Lnet/neoforged/neoforge/fluids/FluidStack;"
                    + "Lnet/minecraft/core/Direction;)Z";
    private static final String BASIC_FLUID_TANK = "mekanism/common/capabilities/fluid/BasicFluidTank";
    private static final String TANK_EXTRACT_DESC =
            "(ILmekanism/api/Action;Lmekanism/api/AutomationType;)Lnet/neoforged/neoforge/fluids/FluidStack;";

    private static ClassNode electricPump(boolean includeThinMembers) {
        ClassNode node = new ClassNode();
        node.methods.add(new MethodNode(Opcodes.ACC_PRIVATE, "shouldPump",
                "(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/material/Fluid;)Z", null, null));
        if (includeThinMembers) {
            node.methods.add(new MethodNode(Opcodes.ACC_PRIVATE, "suck", "()Z", null, null));
            node.methods.add(new MethodNode(Opcodes.ACC_PRIVATE, "suck", "(Lnet/minecraft/core/BlockPos;ZZ)Z", null, null));
            node.methods.add(new MethodNode(Opcodes.ACC_PRIVATE, "suck",
                    "(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/minecraft/core/BlockPos;Z)V", null, null));
            node.methods.add(new MethodNode(Opcodes.ACC_PRIVATE, "getOutput",
                    "(Lnet/minecraft/world/level/material/Fluid;Z)Lnet/neoforged/neoforge/fluids/FluidStack;", null, null));
            node.fields.add(new FieldNode(Opcodes.ACC_PUBLIC, "fluidTank",
                    "Lmekanism/common/capabilities/fluid/BasicFluidTank;", null, null));
            node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE, "activeType",
                    "Lnet/neoforged/neoforge/fluids/FluidStack;", null, null));
        }
        return node;
    }

    private static ClassNode plenisher(int updatePlaces, int updateExtracts, int doPlenishPlaces, int doPlenishExtracts) {
        ClassNode node = new ClassNode();
        node.methods.add(plenisherMethod("onUpdateServer", "()Z", updatePlaces, updateExtracts));
        node.methods.add(plenisherMethod("doPlenish", "()V", doPlenishPlaces, doPlenishExtracts));
        return node;
    }

    private static MethodNode plenisherMethod(String name, String desc, int places, int extracts) {
        MethodNode m = new MethodNode(Opcodes.ACC_PRIVATE, name, desc, null, null);
        InsnList insns = new InsnList();
        for (int i = 0; i < places; i++) {
            insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, WORLD_UTILS, "tryPlaceContainedLiquid", TRY_PLACE_DESC, false));
        }
        for (int i = 0; i < extracts; i++) {
            insns.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, BASIC_FLUID_TANK, "extract", TANK_EXTRACT_DESC, false));
        }
        insns.add(new InsnNode(Opcodes.RETURN));
        m.instructions = insns;
        return m;
    }

    @Test
    void acceptsVerifiedElectricPumpShapes() {
        ClassNode full = electricPump(true);
        assertNull(MekanismShapes.shouldPumpProblem(full));
        assertNull(MekanismShapes.electricPumpThinProblem(full));
    }

    @Test
    void isolatesThinHookFailureFromShouldPumpHook() {
        ClassNode baseOnly = electricPump(false);
        assertNull(MekanismShapes.shouldPumpProblem(baseOnly));
        assertNotNull(MekanismShapes.electricPumpThinProblem(baseOnly));
    }

    @Test
    void acceptsAndRejectsPlenisherShapes() {
        assertNull(MekanismShapes.plenisherProblem(plenisher(1, 1, 1, 1)));
        assertTrue(MekanismShapes.plenisherProblem(plenisher(0, 1, 1, 1)).contains("tryPlaceContainedLiquid"));
        assertTrue(MekanismShapes.plenisherProblem(plenisher(1, 2, 1, 1)).contains("extract"));
        assertTrue(MekanismShapes.plenisherProblem(plenisher(1, 1, 1, 0)).contains("doPlenish"));
        assertNotNull(MekanismShapes.plenisherProblem(new ClassNode()));
    }
}
