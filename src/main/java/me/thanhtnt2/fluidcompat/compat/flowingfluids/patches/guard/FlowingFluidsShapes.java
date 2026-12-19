package me.thanhtnt2.fluidcompat.compat.flowingfluids.patches.guard;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

public final class FlowingFluidsShapes {

    private static final String NOTIFY_LISTENERS = "notifyListeners";
    private static final String NOTIFY_LISTENERS_DESC =
            "(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/material/Fluid;Z)V";
    private static final String GET_BLOCK_ENTITY = "getBlockEntity";
    private static final String GET_BLOCK_ENTITY_DESC =
            "(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;";
    private static final String ACCEPT_RECENT_FLOW = "ff$acceptRecentFlow";
    private static final String ACCEPT_RECENT_FLOW_DESC =
            "(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/material/Fluid;Z)V";

    private static final String REMOVE_ALL_FLUID = "removeAllFluidAtPos";
    private static final String REMOVE_ALL_FLUID_DESC =
            "(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/level/material/Fluid;)Z";

    private static final String NEIGHBOR_CHANGED_DESC =
            "(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;"
                    + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/core/BlockPos;Z)V";
    private static final String ON_PLACE_DESC =
            "(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;"
                    + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)V";

    private static final String REMOVE_FLUID = "removeFluidAmountFromPos";
    private static final String REMOVE_FLUID_DESC =
            "(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/level/material/Fluid;II)I";
    private static final String COLLECT_AND_REMOVE = "collectConnectedFluidAmountAndRemove";
    private static final int MAX_AMOUNT_SLOT = 5;
    private static final int FLUID_POS_SLOT = 1;

    private FlowingFluidsShapes() {
    }

    public static boolean flowListenerLookupIsBroken(ClassNode fluidUtils) {
        MethodNode method = find(fluidUtils, NOTIFY_LISTENERS, NOTIFY_LISTENERS_DESC);
        if (method == null) {
            return false;
        }
        int blockEntityLookups = 0;
        boolean lookupUsesFluidPos = false;
        boolean callsListener = false;
        AbstractInsnNode previous = null;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction.getOpcode() < 0) {
                continue;
            }
            if (instruction instanceof MethodInsnNode call) {
                if (GET_BLOCK_ENTITY.equals(call.name) && GET_BLOCK_ENTITY_DESC.equals(call.desc)) {
                    blockEntityLookups++;
                    lookupUsesFluidPos = previous instanceof VarInsnNode load
                            && load.getOpcode() == Opcodes.ALOAD && load.var == FLUID_POS_SLOT;
                }
                if (ACCEPT_RECENT_FLOW.equals(call.name) && ACCEPT_RECENT_FLOW_DESC.equals(call.desc)) {
                    callsListener = true;
                }
            }
            previous = instruction;
        }
        return blockEntityLookups == 1 && lookupUsesFluidPos && callsListener;
    }

    public static boolean removalAcceptsNegativeAmounts(ClassNode apiImplementation) {
        MethodNode method = find(apiImplementation, REMOVE_FLUID, REMOVE_FLUID_DESC);
        if (method == null) {
            return false;
        }
        boolean reachesCollector = false;
        AbstractInsnNode[] instructions = method.instructions.toArray();
        for (int index = 0; index < instructions.length; index++) {
            AbstractInsnNode instruction = instructions[index];
            if (instruction instanceof MethodInsnNode call && COLLECT_AND_REMOVE.equals(call.name)) {
                reachesCollector = true;
            }
            if (instruction instanceof VarInsnNode load && load.getOpcode() == Opcodes.ILOAD
                    && load.var == MAX_AMOUNT_SLOT && isZeroComparison(nextRealInstruction(instructions, index))) {
                return false;
            }
        }
        return reachesCollector;
    }

    public static boolean removeAllFluidErasesAnyBlock(ClassNode fluidUtils) {
        MethodNode method = find(fluidUtils, REMOVE_ALL_FLUID, REMOVE_ALL_FLUID_DESC);
        if (method == null) {
            return false;
        }
        boolean placesAir = false;
        boolean setsBlock = false;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction instanceof FieldInsnNode field && "AIR".equals(field.name)) {
                placesAir = true;
            }
            if (instruction instanceof MethodInsnNode call) {
                if ("setBlock".equals(call.name)) {
                    setsBlock = true;
                }
                if ("getFluidState".equals(call.name) || "isEmpty".equals(call.name) && call.owner.endsWith("FluidState")) {
                    return false;
                }
            }
        }
        return placesAir && setsBlock;
    }

    public static boolean liquidBlockOnlyChecksThenSchedules(ClassNode liquidBlock) {
        return methodOnlyChecksThenSchedules(find(liquidBlock, "neighborChanged", NEIGHBOR_CHANGED_DESC))
                && methodOnlyChecksThenSchedules(find(liquidBlock, "onPlace", ON_PLACE_DESC));
    }

    private static boolean methodOnlyChecksThenSchedules(MethodNode method) {
        if (method == null) {
            return false;
        }
        int canInteractCalls = 0;
        int tickDelayCalls = 0;
        int scheduleTickCalls = 0;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction instanceof JumpInsnNode jump && jump.getOpcode() != Opcodes.IFNE) {
                return false;
            }
            if (!(instruction instanceof MethodInsnNode call)) {
                continue;
            }
            switch (call.name) {
                case "canInteract" -> canInteractCalls++;
                case "getTickDelay" -> tickDelayCalls++;
                case "scheduleTick" -> scheduleTickCalls++;
                case "getFluidState", "getType" -> { }
                default -> {
                    return false;
                }
            }
        }
        return canInteractCalls == 1 && tickDelayCalls == 1 && scheduleTickCalls == 1;
    }

    private static boolean isZeroComparison(AbstractInsnNode instruction) {
        if (!(instruction instanceof JumpInsnNode jump)) {
            return false;
        }
        int opcode = jump.getOpcode();
        return opcode == Opcodes.IFLT || opcode == Opcodes.IFLE || opcode == Opcodes.IFGT || opcode == Opcodes.IFGE;
    }

    private static AbstractInsnNode nextRealInstruction(AbstractInsnNode[] instructions, int index) {
        for (int next = index + 1; next < instructions.length; next++) {
            if (instructions[next].getOpcode() >= 0) {
                return instructions[next];
            }
        }
        return null;
    }

    private static MethodNode find(ClassNode classNode, String name, String descriptor) {
        for (MethodNode method : classNode.methods) {
            if (name.equals(method.name) && descriptor.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }
}
