package me.thanhtnt2.fluidcompat.compat.pneumaticcraft;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.hopper.mixin.PneumaticHopperMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.mixin.PneumaticCraftMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.network.PneumaticClientState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class PneumaticCraftGuardsTest {

    private static final String CONFIG_VALUE = "net/neoforged/neoforge/common/ModConfigSpec$BooleanValue";

    private static ClassNode validFluidUtils() {
        ClassNode node = new ClassNode();
        MethodNode m = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
                "tryPickupFluid", PneumaticCraftMixinPlugin.TRY_PICKUP_DESC, null, null);
        m.instructions.add(new FieldInsnNode(Opcodes.GETFIELD, "Config", "dontUpdateInfiniteWaterSources", "L" + CONFIG_VALUE + ";"));
        m.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, CONFIG_VALUE, "get", "()Ljava/lang/Object;", false));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        node.methods.add(m);
        return node;
    }

    private static ClassNode validGasLift() {
        ClassNode node = new ClassNode();
        node.methods.add(new MethodNode(Opcodes.ACC_PRIVATE, "suckLiquid", "()Z", null, null));
        node.methods.add(new MethodNode(Opcodes.ACC_PUBLIC, "getTank", "()Lnet/neoforged/neoforge/fluids/IFluidTank;", null, null));
        node.fields.add(new FieldNode(Opcodes.ACC_PUBLIC, "currentDepth", "I", null, null));
        node.fields.add(new FieldNode(Opcodes.ACC_PUBLIC, "pumpMode",
                "Lme/desht/pneumaticcraft/common/block/entity/utility/GasLiftBlockEntity$PumpMode;", null, null));
        node.fields.add(new FieldNode(Opcodes.ACC_PUBLIC, "status",
                "Lme/desht/pneumaticcraft/common/block/entity/utility/GasLiftBlockEntity$Status;", null, null));
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE, "pumpingLake", "Ljava/util/Deque;", null, null));
        return node;
    }

    @Test
    void fluidUtilsGuardChecksExactDescriptorAndSingleFlagRead() {
        assertTrue(PneumaticCraftMixinPlugin.pickupMatchesShape(validFluidUtils()));

        ClassNode wrongDesc = new ClassNode();
        MethodNode m = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "tryPickupFluid", "()V", null, null);
        m.instructions.add(new FieldInsnNode(Opcodes.GETFIELD, "Config", "dontUpdateInfiniteWaterSources", "L" + CONFIG_VALUE + ";"));
        m.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, CONFIG_VALUE, "get", "()Ljava/lang/Object;", false));
        wrongDesc.methods.add(m);
        assertFalse(PneumaticCraftMixinPlugin.pickupMatchesShape(wrongDesc));

        ClassNode twoReads = validFluidUtils();
        twoReads.methods.get(0).instructions.insert(
                new MethodInsnNode(Opcodes.INVOKEVIRTUAL, CONFIG_VALUE, "get", "()Ljava/lang/Object;", false));
        assertFalse(PneumaticCraftMixinPlugin.pickupMatchesShape(twoReads));
    }

    @Test
    void gasLiftGuardChecksRequiredFieldsAndMethods() {
        assertTrue(PneumaticHopperMixinPlugin.gasLiftMatchesShape(validGasLift()));

        ClassNode missingDepth = validGasLift();
        missingDepth.fields.removeIf(f -> "currentDepth".equals(f.name));
        assertFalse(PneumaticHopperMixinPlugin.gasLiftMatchesShape(missingDepth));
    }

    @Test
    void hopperGuardChecksDoImportAndGetTank() {
        ClassNode hopper = new ClassNode();
        hopper.methods.add(new MethodNode(Opcodes.ACC_PROTECTED, "doImport", "(I)Z", null, null));
        hopper.methods.add(new MethodNode(Opcodes.ACC_PUBLIC, "getTank",
                "()Lme/desht/pneumaticcraft/common/block/entity/hopper/LiquidHopperBlockEntity$HopperTank;", null, null));
        assertTrue(PneumaticHopperMixinPlugin.hopperMatchesShape(hopper));

        hopper.methods.removeIf(m -> "doImport".equals(m.name));
        assertFalse(PneumaticHopperMixinPlugin.hopperMatchesShape(hopper));
    }

    @Test
    void clientStateIsolatesDimensionsAndClearsCleanly() {
        BlockPos pos = new BlockPos(10, 64, -20);
        PneumaticClientState.clear();
        assertTrue(PneumaticClientState.isEnabled(Level.OVERWORLD, pos));

        PneumaticClientState.update(Level.OVERWORLD, pos, false);
        assertFalse(PneumaticClientState.isEnabled(Level.OVERWORLD, pos));
        assertTrue(PneumaticClientState.isEnabled(Level.NETHER, pos));

        PneumaticClientState.clear();
        assertTrue(PneumaticClientState.isEnabled(Level.OVERWORLD, pos));
    }
}
