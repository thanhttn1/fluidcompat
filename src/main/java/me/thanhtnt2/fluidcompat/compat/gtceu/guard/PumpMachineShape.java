package me.thanhtnt2.fluidcompat.compat.gtceu.guard;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PumpMachineShape {

    private static final Logger LOGGER = LoggerFactory.getLogger("FluidCompat/Mixin");
    private static final String ENERGY_CONTAINER = "com/gregtechceu/gtceu/api/machine/trait/NotifiableEnergyContainer";

    private PumpMachineShape() {
    }

    public static boolean isSweepable(ClassNode pump) {
        String problem = problem(pump);
        if (problem != null) {
            LOGGER.warn("[gtceu_pump] guard refused PumpMachine: {}", problem);
        }
        return problem == null;
    }

    public static String problem(ClassNode pump) {
        MethodNode cycle = find(pump, "pumpCycle", "()V");
        MethodNode update = find(pump, "update", "()V");
        if (cycle == null) {
            return "no pumpCycle()V";
        }
        if (update == null || !calls(update, pump.name, "pumpCycle", "()V")) {
            return "update() does not call pumpCycle()V";
        }
        if (find(pump, "getPumpHeadY", "()I") == null) {
            return "no getPumpHeadY()I";
        }
        for (String field : new String[] {"pumpQueue", "cache", "pumpHeadY"}) {
            if (pump.fields.stream().noneMatch(declared -> field.equals(declared.name))) {
                return "no field " + field;
            }
        }
        if (!calls(cycle, ENERGY_CONTAINER, "changeEnergy", "(J)J")) {
            return "pumpCycle() does not call NotifiableEnergyContainer.changeEnergy(J)J";
        }
        return null;
    }

    private static MethodNode find(ClassNode owner, String name, String descriptor) {
        for (MethodNode method : owner.methods) {
            if (name.equals(method.name) && descriptor.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }

    private static boolean calls(MethodNode caller, String owner, String name, String descriptor) {
        for (AbstractInsnNode instruction : caller.instructions) {
            if (instruction instanceof MethodInsnNode call
                    && owner.equals(call.owner)
                    && name.equals(call.name)
                    && descriptor.equals(call.desc)) {
                return true;
            }
        }
        return false;
    }
}
