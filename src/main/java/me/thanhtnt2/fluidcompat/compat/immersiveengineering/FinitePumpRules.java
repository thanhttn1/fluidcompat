package me.thanhtnt2.fluidcompat.compat.immersiveengineering;

import java.util.List;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.compat.common.CompatGate;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

public final class FinitePumpRules {

    private FinitePumpRules() {
    }

    public static boolean mayConvertToSource(FluidState fluidState, Level level, BlockPos pos) {
        boolean originalAnswer = fluidState.canConvertToSource(level, pos);
        if (!originalAnswer || PumpHookHealth.isTripped()) {
            return originalAnswer;
        }
        try {
            return !(CompatGate.masterEnabled() && FluidCompatModulesConfig.IE_PUMP_FINITE.get() && isFinite(fluidState));
        } catch (RuntimeException | LinkageError error) {
            PumpHookHealth.recordFailure(error);
            return originalAnswer;
        }
    }

    public static BlockPos finiteDrainTarget(Level level, List<BlockPos> workList) {
        if (PumpHookHealth.isTripped() || level == null || workList.isEmpty()) {
            return null;
        }
        try {
            if (!CompatGate.masterEnabled() || !FluidCompatModulesConfig.IE_PUMP_NO_COBBLE.get()) {
                return null;
            }
            BlockPos target = workList.get(workList.size() - 1);
            return isFinite(level.getFluidState(target)) ? target.immutable() : null;
        } catch (RuntimeException | LinkageError error) {
            PumpHookHealth.recordFailure(error);
            return null;
        }
    }

    public static boolean shouldSkipCobble(BlockPos finiteDrainTarget, BlockPos cobblePos, Fluid pumpedFluid) {
        if (PumpHookHealth.isTripped()) {
            return false;
        }
        try {
            boolean tookFiniteFluidHere = finiteDrainTarget != null && finiteDrainTarget.equals(cobblePos);
            boolean pumpingFiniteFluid = !tookFiniteFluidHere && pumpsFiniteFluid(pumpedFluid);
            if ((tookFiniteFluidHere || pumpingFiniteFluid) && FluidCompatLog.isDetailLoggingActive()) {
                FluidCompatLog.debugThrottled("immersiveengineering-no-cobble",
                        "[immersiveengineering] Fluid Pump: skipped cobble at {}", cobblePos.toShortString());
            }
            return tookFiniteFluidHere || pumpingFiniteFluid;
        } catch (RuntimeException | LinkageError error) {
            PumpHookHealth.recordFailure(error);
            return false;
        }
    }

    private static boolean pumpsFiniteFluid(Fluid pumpedFluid) {
        Fluid normalized = ThinFluidPolicy.normalize(pumpedFluid);
        return normalized != null
                && normalized != Fluids.EMPTY
                && CompatGate.masterEnabled()
                && FluidCompatModulesConfig.IE_PUMP_NO_COBBLE.get()
                && FluidCompatApi.isReady()
                && FluidCompatApi.service().isFinite(normalized);
    }

    private static boolean isFinite(FluidState fluidState) {
        if (fluidState.isEmpty() || !FluidCompatApi.isReady()) {
            return false;
        }
        Fluid normalized = ThinFluidPolicy.normalize(fluidState.getType());
        return normalized != null && FluidCompatApi.service().isFinite(normalized);
    }
}
