package me.thanhtnt2.fluidcompat.compat.enderio;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.compat.common.CompatGate;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

public final class EnderIoNiardRefund {

    private static final int BUCKET = 1000;

    private EnderIoNiardRefund() {
    }

    public static int levelsHeldBeforeReplacing(Level level, BlockPos pos, Fluid placedFluid) {
        try {
            if (placedFluid == null || !CompatGate.masterEnabled()
                    || !FluidCompatModulesConfig.ENDERIO_ENABLED.get()
                    || !FluidCompatModulesConfig.ENDERIO_NIARD_REFUND.get()
                    || !FluidCompatApi.isReady()) {
                return 0;
            }
            BlockState blockState = level.getBlockState(pos);
            if (!ThinFluidPolicy.isLiquidBlockCell(blockState)) {
                return 0;
            }
            FluidState fluidState = blockState.getFluidState();
            if (fluidState.isEmpty() || fluidState.isSource()) {
                return 0;
            }
            Fluid normalizedPlaced = ThinFluidPolicy.normalize(placedFluid);
            if (normalizedPlaced == null || !ThinFluidPolicy.matchesFluid(fluidState, normalizedPlaced)
                    || !FluidCompatApi.service().isFinite(normalizedPlaced)) {
                return 0;
            }
            return Math.max(0, Math.min(7, fluidState.getAmount()));
        } catch (RuntimeException | LinkageError error) {
            FluidCompatLog.errorThrottled("enderio-niard-refund", "Ender IO Niard refund check failed", error);
            return 0;
        }
    }

    public static int chargeMillibuckets(int heldLevels) {
        int held = Math.max(0, Math.min(7, heldLevels));
        return Math.max(FluidCompatApi.MILLIBUCKETS_PER_LEVEL,
                BUCKET - held * FluidCompatApi.MILLIBUCKETS_PER_LEVEL);
    }
}
