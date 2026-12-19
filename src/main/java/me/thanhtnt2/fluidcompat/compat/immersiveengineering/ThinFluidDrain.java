package me.thanhtnt2.fluidcompat.compat.immersiveengineering;

import java.util.List;

import me.thanhtnt2.fluidcompat.api.FiniteFluidService;
import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.api.FluidIntakeRequest;
import me.thanhtnt2.fluidcompat.api.FluidIntakeResult;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.CompatGate;
import me.thanhtnt2.fluidcompat.config.FluidCompatConfig;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.core.FluidCompatAttachments;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

public final class ThinFluidDrain {

    private static final String HOOK_ID = "immersiveengineering.pump.thin";
    private static final ResourceLocation FALLBACK_MACHINE_ID =
            ResourceLocation.fromNamespaceAndPath("immersiveengineering", "fluid_pump");

    private record PumpContext(
            BlockEntity pump,
            @Nullable IePumpState state,
            long gameTime,
            @Nullable PumpContext previous) {
    }

    private static final ThreadLocal<PumpContext> ACTIVE_PUMP = new ThreadLocal<>();

    private ThinFluidDrain() {
    }

    public static void enterPumpContext(BlockEntity pump, @Nullable IePumpState state) {
        Level level = pump.getLevel();
        long now = level != null ? level.getGameTime() : Long.MIN_VALUE;
        PumpContext prev = ACTIVE_PUMP.get();
        // discard any leaked frame from an earlier tick if IE threw before RETURN
        if (prev != null && prev.gameTime() != now) {
            prev = null;
        }
        ACTIVE_PUMP.set(new PumpContext(pump, state, now, prev));
    }

    public static void exitPumpContext() {
        PumpContext current = ACTIVE_PUMP.get();
        if (current == null || current.previous() == null) {
            ACTIVE_PUMP.remove();
        } else {
            ACTIVE_PUMP.set(current.previous());
        }
    }

    public static void clearPumpContext() {
        ACTIVE_PUMP.remove();
    }

    public static Fluid normalizedType(FluidState fluidState) {
        Fluid type = fluidState.getType();
        if (fluidState.isEmpty() || fluidState.isSource() || PumpHookHealth.isTripped()) {
            return type;
        }
        Fluid normalized = ThinFluidPolicy.normalize(type);
        if (normalized == null || normalized == type) {
            return type;
        }
        try {
            if (FluidCompatApi.isReady()
                    && CompatGate.masterEnabled()
                    && FluidCompatModulesConfig.IE_PUMP_DRAIN_THIN.get()
                    && FluidCompatApi.service().isFinite(normalized)) {
                return normalized;
            }
        } catch (RuntimeException | LinkageError error) {
            PumpHookHealth.recordFailure(error);
        }
        return type;
    }

    public static @Nullable FluidStack tryDrain(Level level, BlockPos pos, IFluidHandler.FluidAction action) {
        if (PumpHookHealth.isTripped() || !(level instanceof ServerLevel serverLevel) || !FluidCompatApi.isReady()) {
            return null;
        }
        PumpContext ctx = ACTIVE_PUMP.get();
        if (ctx == null) {
            return null;
        }
        if (ctx.gameTime() != serverLevel.getGameTime()) {
            ACTIVE_PUMP.remove();
            return null;
        }
        try {
            return drainThinLayer(serverLevel, pos, action, ctx);
        } catch (RuntimeException | LinkageError error) {
            PumpHookHealth.recordFailure(error);
            return null;
        }
    }

    private static @Nullable FluidStack drainThinLayer(
            ServerLevel level, BlockPos pos, IFluidHandler.FluidAction action, PumpContext ctx) {
        if (!CompatGate.masterEnabled() || !FluidCompatModulesConfig.IE_PUMP_DRAIN_THIN.get()) {
            return null;
        }
        BlockState blockState = level.getBlockState(pos);
        if (!ThinFluidPolicy.isLiquidBlockCell(blockState)) {
            return null;
        }
        FluidState fluidState = blockState.getFluidState();
        if (fluidState.isEmpty() || fluidState.isSource()) {
            return null;
        }
        Fluid tankFluid = ThinFluidPolicy.normalize(fluidState.getType());
        FiniteFluidService service = FluidCompatApi.service();
        if (tankFluid == null || !service.isFinite(tankFluid)) {
            return null;
        }
        int levels = fluidState.getAmount();
        if (levels <= 0) {
            return null;
        }
        int cellMb = levels * FluidCompatApi.MILLIBUCKETS_PER_LEVEL;
        if (action.simulate()) {
            return new FluidStack(tankFluid, cellMb);
        }
        return takeLevels(level, pos, tankFluid, levels, cellMb, service, ctx);
    }

    private static @Nullable FluidStack takeLevels(
            ServerLevel level,
            BlockPos pos,
            Fluid tankFluid,
            int levels,
            int cellMb,
            FiniteFluidService service,
            PumpContext ctx) {
        BlockEntity pump = ctx.pump();
        BlockPos machinePos = pump.getBlockPos();
        ResourceLocation machineId = machineIdOf(pump);
        int drainPercent = FluidCompatConfig.DRAIN_PERCENT.get();
        IePumpState state = ctx.state();

        int[] drainedOut = {0};
        boolean[] unmanaged = {false};
        long grantedMb;

        if (state != null) {
            state.syncLedgerFluid(tankFluid);
            grantedMb = state.ledger().settle(cellMb, cellMb, drainPercent, askLevels -> {
                FluidIntakeResult res = service.requestIntake(new FluidIntakeRequest(
                        level, machinePos, machineId, tankFluid, askLevels, List.of(pos.immutable())));
                if (!res.managed()) {
                    unmanaged[0] = true;
                    return 0;
                }
                int taken = Math.max(0, res.drainedLevels());
                drainedOut[0] += taken;
                return taken;
            });
        } else {
            FluidIntakeResult res = service.requestIntake(new FluidIntakeRequest(
                    level, machinePos, machineId, tankFluid, levels, List.of(pos.immutable())));
            if (!res.managed()) {
                return null;
            }
            drainedOut[0] = Math.max(0, res.drainedLevels());
            grantedMb = (long) drainedOut[0] * FluidCompatApi.MILLIBUCKETS_PER_LEVEL;
        }

        if (unmanaged[0]) {
            return null;
        }
        if (drainedOut[0] > 0) {
            FluidCompatAttachments.recordIntake(pump, drainedOut[0], grantedMb >= cellMb, level.getGameTime());
            if (CompatMixinState.markHookReached(HOOK_ID)) {
                FluidCompatLog.info("[immersiveengineering] Fluid Pump drained thin layer at {}", pos.toShortString());
            }
        }
        return grantedMb > 0 ? new FluidStack(tankFluid, (int) grantedMb) : FluidStack.EMPTY;
    }

    private static ResourceLocation machineIdOf(BlockEntity pump) {
        ResourceLocation key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(pump.getType());
        return key != null ? key : FALLBACK_MACHINE_ID;
    }
}
