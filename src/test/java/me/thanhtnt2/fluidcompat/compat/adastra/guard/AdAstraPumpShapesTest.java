package me.thanhtnt2.fluidcompat.compat.adastra.guard;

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

/**
 * Runs the guards on small classes built in the test with the call shape of the Ad Astra Water Pump.
 */
class AdAstraPumpShapesTest {

    private static final String STORAGE = "earth/terrarium/common_storage_lib/fluid/impl/SimpleFluidStorage";
    private static final String INSERT = "(Learth/terrarium/common_storage_lib/resources/fluid/FluidResource;JZ)J";
    private static final String PUMP = "(Lnet/minecraft/server/level/ServerLevel;Learth/terrarium/common_storage_lib/storage/base/ValueStorage;)V";
    private static final String CAN_PUMP = "(Lnet/minecraft/core/BlockPos;Learth/terrarium/common_storage_lib/storage/base/ValueStorage;)Z";

    private static MethodNode method(String name, String desc, MethodInsnNode... calls) {
        InsnList list = new InsnList();
        for (MethodInsnNode call : calls) {
            list.add(call);
        }
        list.add(new InsnNode(Opcodes.RETURN));
        MethodNode node = new MethodNode(Opcodes.ACC_PRIVATE, name, desc, null, null);
        node.instructions = list;
        return node;
    }

    private static MethodInsnNode call(String owner, String name, String desc) {
        return new MethodInsnNode(Opcodes.INVOKEVIRTUAL, owner, name, desc, false);
    }

    private static ClassNode pump(int inserts, int isCalls, boolean touchesWorld) {
        MethodInsnNode[] insertCalls = new MethodInsnNode[inserts + (touchesWorld ? 1 : 0)];
        for (int i = 0; i < inserts; i++) {
            insertCalls[i] = call(STORAGE, "insert", INSERT);
        }
        if (touchesWorld) {
            insertCalls[inserts] = call("net/minecraft/world/level/Level", "setBlock", "(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z");
        }
        MethodInsnNode[] canPumpCalls = new MethodInsnNode[1 + isCalls];
        canPumpCalls[0] = call("net/minecraft/world/level/Level", "getFluidState", "(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;");
        for (int i = 0; i < isCalls; i++) {
            canPumpCalls[1 + i] = call("net/minecraft/world/level/material/FluidState", "is", "(Lnet/minecraft/world/level/material/Fluid;)Z");
        }
        ClassNode node = new ClassNode();
        node.methods.add(method("pump", PUMP, insertCalls));
        node.methods.add(method("canPump", CAN_PUMP, canPumpCalls));
        return node;
    }

    @Test
    void acceptsTheShapeOfTheRealPump() {
        assertNull(AdAstraPumpShapes.chargeProblem(pump(1, 1, false)));
        assertNull(AdAstraPumpShapes.thinWaterProblem(pump(1, 1, false)));
    }

    @Test
    void refusesAPumpWhoseInsertCountChanged() {
        assertTrue(AdAstraPumpShapes.chargeProblem(pump(2, 1, false)).contains("insert"));
        assertTrue(AdAstraPumpShapes.chargeProblem(pump(0, 1, false)).contains("insert"));
    }

    @Test
    void refusesAPumpThatAlreadyTakesWaterFromTheWorld() {
        assertTrue(AdAstraPumpShapes.chargeProblem(pump(1, 1, true)).contains("touches the world"));
    }

    @Test
    void refusesACanPumpThatAsksTheFluidDifferently() {
        assertTrue(AdAstraPumpShapes.thinWaterProblem(pump(1, 2, false)).contains("is"));
        assertTrue(AdAstraPumpShapes.thinWaterProblem(pump(1, 0, false)).contains("is"));
        assertNotNull(AdAstraPumpShapes.thinWaterProblem(new ClassNode()));
    }
}
