package me.thanhtnt2.fluidcompat.logging;

import me.thanhtnt2.fluidcompat.api.FluidIntakeRequest;
import me.thanhtnt2.fluidcompat.api.FluidIntakeResult;
import me.thanhtnt2.fluidcompat.api.event.FluidIntakeEvent;
import net.minecraft.core.registries.BuiltInRegistries;

public final class IntakeAuditLogger {

    private IntakeAuditLogger() {
    }

    public static void onIntake(FluidIntakeEvent.Post event) {
        if (!FluidCompatLog.isDetailLoggingActive()) {
            return;
        }
        FluidIntakeRequest request = event.getRequest();
        FluidIntakeResult result = event.getResult();
        String machine = request.machineId() + "@" + request.machinePos().toShortString();
        FluidCompatLog.debugThrottled(machine,
                "Intake machine={} fluid={} requestedLevels={} drainedLevels={} sources={} fullyServed={}",
                machine, BuiltInRegistries.FLUID.getKey(request.fluid()), result.requestedLevels(),
                result.drainedLevels(), request.sourcePositions().size(), result.isFullyServed());
    }
}
