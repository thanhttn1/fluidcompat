package me.thanhtnt2.fluidcompat.compat.immersiveengineering.guard;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

class PumpContractTest {

    private static final String PUMP = "blusunrize/immersiveengineering/common/blocks/metal/FluidPumpBlockEntity";
    private static final String UTILS = "blusunrize/immersiveengineering/common/util/Utils";
    private static final String LEVEL = "net/minecraft/world/level/Level";
    private static final String FLUID_STATE = "net/minecraft/world/level/material/FluidState";
    private static final String BLOCKS = "net/minecraft/world/level/block/Blocks";
    private static final String FLUID_ACTION = "net/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction";
    private static final String BUCKET_PICKUP = "net/minecraft/world/level/block/BucketPickup";

    private static final String DRAIN_DESC = "(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;"
            + "Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/neoforged/neoforge/fluids/FluidStack;";
    private static final String RELATED_DESC = "(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)"
            + "Lnet/minecraft/world/level/material/Fluid;";
    private static final String CONVERT_DESC = "(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z";
    private static final String SET_BLOCK_DESC = "(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z";
    private static final String GET_TYPE_DESC = "()Lnet/minecraft/world/level/material/Fluid;";

    private static ClassNode validPump() {
        ClassNode pump = new ClassNode();
        pump.name = PUMP;
        pump.fields.add(new FieldNode(Opcodes.ACC_PRIVATE, "closedList", "Ljava/util/List;", null, null));
        pump.fields.add(new FieldNode(Opcodes.ACC_PUBLIC, "placeCobble", "Z", null, null));
        pump.fields.add(new FieldNode(Opcodes.ACC_PRIVATE, "searchFluid", "Lnet/minecraft/world/level/material/Fluid;", null, null));

        MethodNode gather = new MethodNode(Opcodes.ACC_PRIVATE, "gatherInfiniteFluidFromWorld", "(Lnet/minecraft/core/Direction;)V", null, null);
        gather.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLUID_STATE, "canConvertToSource", CONVERT_DESC, false));
        gather.instructions.add(new InsnNode(Opcodes.RETURN));
        pump.methods.add(gather);

        MethodNode area = new MethodNode(Opcodes.ACC_PRIVATE, "checkAreaTick", "()V", null, null);
        area.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLUID_STATE, "canConvertToSource", CONVERT_DESC, false));
        area.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLUID_STATE, "canConvertToSource", CONVERT_DESC, false));
        area.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLUID_STATE, "getType", GET_TYPE_DESC, false));
        area.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, UTILS, "getRelatedFluid", RELATED_DESC, false));
        area.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, UTILS, "drainFluidBlock", DRAIN_DESC, false));
        area.instructions.add(new FieldInsnNode(Opcodes.PUTFIELD, PUMP, "searchFluid", "Lnet/minecraft/world/level/material/Fluid;"));
        area.instructions.add(new InsnNode(Opcodes.RETURN));
        pump.methods.add(area);

        MethodNode tick = new MethodNode(Opcodes.ACC_PUBLIC, "tickServer", "()V", null, null);
        tick.instructions.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, "java/util/List", "size", "()I", true));
        tick.instructions.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, "java/util/List", "get", "(I)Ljava/lang/Object;", true));
        tick.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, UTILS, "drainFluidBlock", DRAIN_DESC, false));
        tick.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, UTILS, "drainFluidBlock", DRAIN_DESC, false));
        tick.instructions.add(new FieldInsnNode(Opcodes.GETFIELD, PUMP, "placeCobble", "Z"));
        tick.instructions.add(new FieldInsnNode(Opcodes.GETSTATIC, BLOCKS, "COBBLESTONE", "Lnet/minecraft/world/level/block/Block;"));
        tick.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, LEVEL, "setBlockAndUpdate", SET_BLOCK_DESC, false));
        tick.instructions.add(new InsnNode(Opcodes.RETURN));
        pump.methods.add(tick);
        return pump;
    }

    private static ClassNode validUtils() {
        ClassNode utils = new ClassNode();
        utils.name = UTILS;

        MethodNode related = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "getRelatedFluid", RELATED_DESC, null, null);
        related.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, LEVEL, "getFluidState",
                "(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;", false));
        related.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLUID_STATE, "getType", GET_TYPE_DESC, false));
        related.instructions.add(new InsnNode(Opcodes.ARETURN));
        utils.methods.add(related);

        MethodNode drain = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "drainFluidBlock", DRAIN_DESC, null, null);
        drain.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLUID_STATE, "isSource", "()Z", false));
        drain.instructions.add(new TypeInsnNode(Opcodes.INSTANCEOF, BUCKET_PICKUP));
        drain.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLUID_ACTION, "execute", "()Z", false));
        drain.instructions.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, BUCKET_PICKUP, "pickupBlock", "()V", true));
        drain.instructions.add(new IntInsnNode(Opcodes.SIPUSH, 1000));
        drain.instructions.add(new InsnNode(Opcodes.ARETURN));
        utils.methods.add(drain);
        return utils;
    }

    @Test
    void acceptsValidPumpAndUtilsContract() {
        PumpContract.Verdict verdict = PumpContract.verify(validPump(), validUtils());
        assertTrue(verdict.ok(), verdict.describe());
    }

    @Test
    void rejectsExtraCanConvertToSourceCall() {
        ClassNode pump = validPump();
        MethodNode extra = new MethodNode(Opcodes.ACC_PRIVATE, "helper", "()V", null, null);
        extra.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLUID_STATE, "canConvertToSource", CONVERT_DESC, false));
        pump.methods.add(extra);

        PumpContract.Verdict verdict = PumpContract.verify(pump, validUtils());
        assertFalse(verdict.ok());
        assertTrue(verdict.describe().contains("canConvertToSource"));
    }

    @Test
    void rejectsNonStaticDrainFluidBlock() {
        ClassNode utils = validUtils();
        MethodNode drain = utils.methods.stream().filter(m -> "drainFluidBlock".equals(m.name)).findFirst().orElseThrow();
        drain.access = Opcodes.ACC_PUBLIC;

        PumpContract.Verdict verdict = PumpContract.verify(validPump(), utils);
        assertFalse(verdict.ok());
        assertTrue(verdict.describe().contains("static"));
    }
}
