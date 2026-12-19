package me.thanhtnt2.fluidcompat.core.sweep;

import java.util.List;

import me.thanhtnt2.fluidcompat.api.FiniteFluidService;
import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.api.FluidIntakeRequest;
import me.thanhtnt2.fluidcompat.api.FluidIntakeResult;
import me.thanhtnt2.fluidcompat.api.sweep.FluidSweepRequest;
import me.thanhtnt2.fluidcompat.api.sweep.FluidSweepResult;
import me.thanhtnt2.fluidcompat.api.sweep.FluidSweepResult.Status;
import me.thanhtnt2.fluidcompat.api.sweep.FluidSweepService;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.core.balance.AutoBalance;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;

public final class FluidSweepServiceImpl implements FluidSweepService {

    private static final int TICKS_PER_SECOND = 20;
    private static final long NANOS_PER_MICRO = 1_000L;

    private static final SweepGovernor GOVERNOR = new SweepGovernor();

    @Override
    public FluidSweepResult sweep(FluidSweepRequest request) {
        if (request.maxLevels() <= 0) {
            return FluidSweepResult.of(Status.NOTHING_FOUND);
        }
        FiniteFluidService fluids = FluidCompatApi.service();
        Fluid requestedFluid = ThinFluidPolicy.normalize(request.fluid());
        if (requestedFluid != null && !fluids.isFinite(requestedFluid)) {
            return FluidSweepResult.of(Status.UNMANAGED);
        }
        ServerLevel level = request.level();
        MinecraftServer server = level.getServer();
        long tick = server.getTickCount();
        SweepGovernor.Decision decision = decide(server, tick);
        if (decision != SweepGovernor.Decision.ALLOW) {
            return FluidSweepResult.of(decision == SweepGovernor.Decision.THROTTLED ? Status.THROTTLED : Status.DISABLED);
        }
        long startedAt = System.nanoTime();
        int drainedLevels = 0;
        try {
            FluidSweepResult result = drain(fluids, request, requestedFluid);
            drainedLevels = result.drainedLevels();
            return result;
        } finally {
            GOVERNOR.record(System.nanoTime() - startedAt, drainedLevels);
        }
    }

    public static void resetGuard() {
        GOVERNOR.reset();
    }

    private static SweepGovernor.Decision decide(MinecraftServer server, long tick) {
        SweepGovernor.Settings settings = readSettings();
        double serverMspt = GOVERNOR.windowDue(tick) ? AutoBalance.averageTickMillis(server) : 0.0D;
        SweepGovernor.Decision decision = GOVERNOR.acquire(tick, serverMspt, AutoBalance.slowdown(server), settings);
        reportWindowEvent(settings);
        return decision;
    }

    private static FluidSweepResult drain(FiniteFluidService fluids, FluidSweepRequest request, Fluid requestedFluid) {
        int reach = FluidCompatModulesConfig.SWEEP_REACH.get();
        int scanBudget = FluidCompatModulesConfig.SWEEP_SCAN_CELLS_PER_CALL.get();
        SweepPlanner.Search<Fluid> search = SweepPlanner.search(
                request.level(),
                request.origin(),
                requestedFluid,
                request.excludeNonLiquidBlocks(),
                fluids,
                request.cursor(),
                reach,
                scanBudget);
        if (!search.found()) {
            return FluidSweepResult.of(search.passComplete() ? Status.NOTHING_FOUND : Status.SEARCHING);
        }

        FluidSweepResult outcome = executeDrain(fluids, request, search);
        if (outcome.drained() || outcome.status() == Status.UNMANAGED) {
            return outcome;
        }

        // if an immediate seed cell turned out undrainable, fall through to ring scan instead of deadlocking
        if (!search.fromRing() && request.cursor() != null) {
            SweepPlanner.Search<Fluid> ringSearch = SweepPlanner.searchRingOnly(
                    request.level(),
                    request.origin(),
                    requestedFluid,
                    request.excludeNonLiquidBlocks(),
                    fluids,
                    request.cursor(),
                    reach,
                    scanBudget);
            if (!ringSearch.found()) {
                return FluidSweepResult.of(ringSearch.passComplete() ? Status.NOTHING_FOUND : Status.SEARCHING);
            }
            return executeDrain(fluids, request, ringSearch);
        }
        return outcome;
    }

    private static FluidSweepResult executeDrain(
            FiniteFluidService fluids,
            FluidSweepRequest request,
            SweepPlanner.Search<Fluid> search) {
        BlockPos start = search.toBlockPos();
        Fluid matchedFluid = search.fluid();
        FluidIntakeRequest intake = new FluidIntakeRequest(
                request.level(),
                request.machinePos(),
                request.machineId(),
                matchedFluid,
                request.maxLevels(),
                List.of(start));
        FluidIntakeResult result = fluids.requestIntake(intake);
        if (!result.managed()) {
            return FluidSweepResult.of(Status.UNMANAGED);
        }

        int drained = Math.max(0, result.drainedLevels());
        if (drained > 0) {
            // revisit this ring slot next call only when strict progress was made and fluid remains there
            if (search.fromRing()
                    && request.cursor() != null
                    && ThinFluidPolicy.liquidLevelsAt(request.level(), start, matchedFluid) > 0) {
                request.cursor().advanceTo(search.foundIndex());
            }
            return FluidSweepResult.drained(drained, matchedFluid, start);
        }

        // undrainable cell: cursor already advanced; keep scanning rather than triggering backoff mid-pass
        if (search.fromRing() && request.cursor() != null && request.cursor().nextOffset() > 0) {
            return FluidSweepResult.of(Status.SEARCHING);
        }
        return FluidSweepResult.of(Status.NOTHING_FOUND);
    }

    private static SweepGovernor.Settings readSettings() {
        return new SweepGovernor.Settings(
                FluidCompatModulesConfig.SWEEP_ENABLED.get(),
                FluidCompatModulesConfig.SWEEP_MAX_PER_TICK.get(),
                FluidCompatModulesConfig.SWEEP_MAX_MICROS_PER_TICK.get() * NANOS_PER_MICRO,
                FluidCompatModulesConfig.SWEEP_EMERGENCY_MSPT.get(),
                FluidCompatModulesConfig.SWEEP_TRIP_COOLDOWN_SECONDS.get() * TICKS_PER_SECOND,
                FluidCompatModulesConfig.SWEEP_MAX_TRIPS_PER_SESSION.get());
    }

    private static void reportWindowEvent(SweepGovernor.Settings settings) {
        SweepGovernor.WindowEvent event = GOVERNOR.consumeEvent();
        if (event == SweepGovernor.WindowEvent.NONE) {
            return;
        }
        int cooldownSeconds = settings.tripCooldownTicks() / TICKS_PER_SECOND;
        if (event == SweepGovernor.WindowEvent.TRIPPED_COST) {
            FluidCompatLog.warn("[sweep] guard stopped leftover-fluid sweeping for {} seconds (avg {} us/tick, stop {} of {}{})",
                    cooldownSeconds,
                    Math.round(GOVERNOR.lastTripAverageMicros()),
                    GOVERNOR.tripCount(),
                    settings.maxTripsPerSession(),
                    GOVERNOR.isPermanentlyOff() ? ", off until restart" : "");
        } else {
            FluidCompatLog.warn("[sweep] guard paused leftover-fluid sweeping for {} seconds (server MSPT > {} ms, auto-resumes after cooldown)",
                    cooldownSeconds,
                    settings.emergencyMspt());
        }
    }
}
