package me.thanhtnt2.fluidcompat.compat.mekanismelements;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.CompatGate;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

public final class SeawaterThinWater {

    private static final String HOOK_ID = "mekanism_elements.thin_water";
    private static final int[] PROBE_LAYERS = {0, -1, 1};
    private static final long SEAWATER_CYCLE_MB = 200L;

    private SeawaterThinWater() {
    }

    public static boolean shouldTreatBelowAsWaterSource(
            BlockEntity pump, FluidState state, boolean probeDue, boolean cachedSweepFound) {
        if (!isFiniteChargeActive()) {
            return state.isSource();
        }
        if (!(pump.getLevel() instanceof ServerLevel level)) {
            return state.isSource();
        }
        try {
            BlockPos below = pump.getBlockPos().below();
            if (!level.hasChunkAt(below)) {
                return false;
            }
            BlockState belowState = level.getBlockState(below);
            if (ThinFluidPolicy.isLiquidBlockCell(belowState)) {
                if (state.isSource() && state.getType() == Fluids.WATER) {
                    return true;
                }
                if (FluidCompatModulesConfig.SEAWATER_DRAIN_THIN_WATER.get()
                        && ThinFluidPolicy.isThinState(state, Fluids.WATER)) {
                    markUsed();
                    return true;
                }
                return false;
            }
            // below is empty or a non-LiquidBlock (e.g. waterlogged pipe): never count the pipe itself
            int drainPercent = FluidCompatModulesConfig.SEAWATER_DRAIN_PERCENT.get();
            if (pump instanceof SeawaterPumpStateAccess access
                    && access.fluidcompat$hasCreditFor(SEAWATER_CYCLE_MB, drainPercent)) {
                return true;
            }
            if (FluidCompatModulesConfig.SEAWATER_DRAIN_THIN_WATER.get()
                    && FluidCompatModulesConfig.SWEEP_ENABLED.get()) {
                if (!probeDue) {
                    return cachedSweepFound;
                }
                int reach = Math.min(FluidCompatModulesConfig.SWEEP_REACH.get(), 12);
                if (countWaterLevelsInReach(level, below, reach, 1) >= 1) {
                    markUsed();
                    return true;
                }
            }
            return false;
        } catch (RuntimeException | LinkageError error) {
            FluidCompatLog.errorThrottled("seawater-thin-water", "Seawater pump thin water check failed", error);
            return state.isSource();
        }
    }

    public static boolean isLiquidBelow(BlockEntity pump) {
        if (!(pump.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        BlockPos below = pump.getBlockPos().below();
        return level.hasChunkAt(below) && ThinFluidPolicy.isLiquidBlockCell(level.getBlockState(below));
    }

    public static boolean isFiniteChargeActive() {
        try {
            return FluidCompatApi.isReady()
                    && CompatGate.masterEnabled()
                    && FluidCompatModulesConfig.SEAWATER_PUMP_ENABLED.get()
                    && FluidCompatApi.service().isFinite(Fluids.WATER);
        } catch (RuntimeException | LinkageError error) {
            return false;
        }
    }

    public static boolean isThinWater(BlockState blockState, FluidState fluidState) {
        if (!isFiniteChargeActive() || !FluidCompatModulesConfig.SEAWATER_DRAIN_THIN_WATER.get()) {
            return false;
        }
        return ThinFluidPolicy.isLiquidBlockCell(blockState)
                && ThinFluidPolicy.isThinState(fluidState, Fluids.WATER);
    }

    static int countWaterLevelsInReach(ServerLevel level, BlockPos origin, int reach, int targetLevels) {
        if (reach <= 0 || targetLevels <= 0) {
            return 0;
        }
        int found = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int r2 = reach * reach;
        for (int r = 0; r <= reach; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r || dx * dx + dz * dz > r2) {
                        continue;
                    }
                    for (int dy : PROBE_LAYERS) {
                        cursor.set(ox + dx, oy + dy, oz + dz);
                        int levels = ThinFluidPolicy.liquidLevelsAt(level, cursor, Fluids.WATER);
                        if (levels > 0) {
                            found += levels;
                            if (found >= targetLevels) {
                                return targetLevels;
                            }
                        }
                    }
                }
            }
        }
        return found;
    }

    public static Fluid fluidForPump(FluidState state, boolean overrideToWater) {
        return overrideToWater ? Fluids.WATER : state.getType();
    }

    private static void markUsed() {
        if (CompatMixinState.markHookReached(HOOK_ID)) {
            FluidCompatLog.info("[mekanism_elements] Seawater Pump kept running on thin/swept water for the first time");
        }
    }
}
