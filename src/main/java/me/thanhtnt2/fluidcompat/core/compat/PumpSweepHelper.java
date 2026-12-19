package me.thanhtnt2.fluidcompat.core.compat;

import java.util.List;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.api.FluidIntakeRequest;
import me.thanhtnt2.fluidcompat.api.FluidIntakeResult;
import me.thanhtnt2.fluidcompat.api.sweep.FluidSweepRequest;
import me.thanhtnt2.fluidcompat.api.sweep.FluidSweepResult;
import me.thanhtnt2.fluidcompat.api.sweep.FluidSweepResult.Status;
import me.thanhtnt2.fluidcompat.api.sweep.SweepCursor;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

public final class PumpSweepHelper {

    private final SweepCursor cursor = new SweepCursor();
    private @Nullable Fluid lastFluid;
    private int idleSkipCycles;
    private int nextBackoffCycles = 1;

    public SweepCursor cursor() {
        return cursor;
    }

    public @Nullable Fluid lastFluid() {
        return lastFluid;
    }

    public void setLastFluid(@Nullable Fluid fluid) {
        this.lastFluid = ThinFluidPolicy.normalize(fluid);
    }

    public boolean isBackingOff() {
        return idleSkipCycles > 0;
    }

    public void resetBackoff() {
        idleSkipCycles = 0;
        nextBackoffCycles = 1;
    }

    public void reset() {
        cursor.restart();
        lastFluid = null;
        resetBackoff();
    }

    public FluidSweepResult sweep(
            ServerLevel level,
            BlockPos machinePos,
            ResourceLocation machineId,
            @Nullable Fluid preferredFluid,
            int maxLevels,
            BlockPos origin) {
        if (maxLevels <= 0 || !FluidCompatApi.isReady()) {
            return FluidSweepResult.of(Status.NOTHING_FOUND);
        }
        if (consumeBackoffSkip()) {
            return FluidSweepResult.of(Status.NOTHING_FOUND);
        }

        Fluid target = preferredFluid != null ? ThinFluidPolicy.normalize(preferredFluid) : lastFluid;
        FluidSweepResult result = FluidCompatApi.sweeps().sweep(
                new FluidSweepRequest(level, machinePos, machineId, target, maxLevels, origin, cursor, true));

        int maxBackoff = FluidCompatModulesConfig.SWEEP_IDLE_BACKOFF_MAX_CYCLES.get();
        recordOutcome(result.status(), maxBackoff);
        if (result.drained() && result.matchedFluid() != null) {
            lastFluid = ThinFluidPolicy.normalize(result.matchedFluid());
        } else if (preferredFluid == null && result.shouldBackOff()) {
            // clear stale fluid after a full empty pass so the next discovery pass can pick up a different fluid
            lastFluid = null;
        }
        return result;
    }

    public FluidSweepResult drainDirectThenSweep(
            ServerLevel level,
            BlockPos machinePos,
            ResourceLocation machineId,
            Fluid fluid,
            int maxLevels,
            List<BlockPos> directSources,
            BlockPos sweepOrigin) {
        if (maxLevels <= 0 || !FluidCompatApi.isReady()) {
            return FluidSweepResult.of(Status.NOTHING_FOUND);
        }
        Fluid target = ThinFluidPolicy.normalize(fluid);
        if (target == null) {
            return FluidSweepResult.of(Status.NOTHING_FOUND);
        }

        int taken = 0;
        BlockPos firstDirect = null;
        if (!directSources.isEmpty()) {
            FluidIntakeResult direct = FluidCompatApi.service().requestIntake(
                    new FluidIntakeRequest(level, machinePos, machineId, target, maxLevels, directSources));
            if (!direct.managed()) {
                return FluidSweepResult.of(Status.UNMANAGED);
            }
            // preserve full drainedLevels (e.g. 8 levels from atomic vanilla source) so ledger credits it all
            taken = Math.max(0, direct.drainedLevels());
            if (taken > 0) {
                resetBackoff();
                lastFluid = target;
                firstDirect = directSources.get(0);
            }
            if (taken >= maxLevels) {
                return FluidSweepResult.drained(taken, target, firstDirect);
            }
        }

        FluidSweepResult swept = sweep(level, machinePos, machineId, target, maxLevels - taken, sweepOrigin);
        if (swept.drained()) {
            return FluidSweepResult.drained(taken + swept.drainedLevels(), target, swept.drainedPos());
        }
        if (taken > 0) {
            return FluidSweepResult.drained(taken, target, firstDirect);
        }
        return swept;
    }

    boolean consumeBackoffSkip() {
        if (idleSkipCycles > 0) {
            idleSkipCycles--;
            return true;
        }
        return false;
    }

    // only back off on NOTHING_FOUND; never penalize SEARCHING or THROTTLED
    void recordOutcome(Status status, int maxBackoff) {
        if (status == Status.DRAINED) {
            resetBackoff();
            return;
        }
        if (status == Status.NOTHING_FOUND && maxBackoff > 0) {
            idleSkipCycles = Math.min(nextBackoffCycles, maxBackoff);
            nextBackoffCycles = Math.min(nextBackoffCycles * 2, maxBackoff);
        }
    }
}
