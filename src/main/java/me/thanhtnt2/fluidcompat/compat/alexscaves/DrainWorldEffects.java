package me.thanhtnt2.fluidcompat.compat.alexscaves;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

final class DrainWorldEffects {

    static final int FLUID_TAKEN = 3;
    static final int FLUID_RELEASED = 4;

    private static final String MESSAGE_CLASS = "com.github.alexmodguy.alexscaves.server.message.WorldEventMessage";
    private static final String MOD_CLASS = "com.github.alexmodguy.alexscaves.AlexsCaves";

    private static volatile boolean resolved;
    private static volatile MethodHandle messageFactory;
    private static volatile MethodHandle broadcaster;

    private DrainWorldEffects() {
    }

    static void play(int eventId, BlockPos drainPos) {
        if (!resolveHandles()) {
            return;
        }
        try {
            CustomPacketPayload message = (CustomPacketPayload) messageFactory.invokeExact(
                    eventId, drainPos.getX(), drainPos.getY(), drainPos.getZ());
            broadcaster.invokeExact(message);
        } catch (Throwable error) {
            FluidCompatLog.warn("[alexscaves] Drain effect disabled after an error: {}", error.toString());
            messageFactory = null;
        }
    }

    private static boolean resolveHandles() {
        if (!resolved) {
            resolveOnce();
        }
        return messageFactory != null && broadcaster != null;
    }

    private static synchronized void resolveOnce() {
        if (resolved) {
            return;
        }
        try {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Class<?> messageClass = Class.forName(MESSAGE_CLASS);
            Class<?> modClass = Class.forName(MOD_CLASS);
            // WorldEventMessage(IIII)V + AlexsCaves.sendMSGToAll(CustomPacketPayload)V match both 2.0.4 and 2.0.10
            broadcaster = lookup.findStatic(modClass, "sendMSGToAll",
                    MethodType.methodType(void.class, CustomPacketPayload.class));
            messageFactory = lookup.findConstructor(messageClass,
                    MethodType.methodType(void.class, int.class, int.class, int.class, int.class))
                    .asType(MethodType.methodType(CustomPacketPayload.class, int.class, int.class, int.class, int.class));
        } catch (ReflectiveOperationException | LinkageError error) {
            FluidCompatLog.warn("[alexscaves] Drain effects unavailable ({}); only the fluid logic is hooked", error.toString());
        } finally {
            resolved = true;
        }
    }
}
