package me.thanhtnt2.fluidcompat.compat.mekanism;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.CompatGate;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

public final class MekanismPlenisherBridge {

    private static final String WORLD_UTILS_CLASS = "mekanism.common.util.WorldUtils";
    private static final String HOOK_ID = "mekanism.plenisher_refund";

    private static volatile MethodHandle tryPlaceHandle;
    private static volatile boolean lookupFailed;

    private MekanismPlenisherBridge() {
    }

    public static int heldLevelsBeforePlacement(Level level, BlockPos pos, @Nullable FluidStack placing) {
        if (!(level instanceof ServerLevel)
                || placing == null
                || placing.isEmpty()
                || !FluidCompatApi.isReady()
                || !CompatGate.masterEnabled()
                || !FluidCompatModulesConfig.ELECTRIC_PUMP_PLENISHER_REFUND_THIN.get()
                || !level.hasChunkAt(pos)) {
            return 0;
        }
        try {
            Fluid target = ThinFluidPolicy.normalize(placing.getFluid());
            if (target == null || !FluidCompatApi.service().isFinite(target)) {
                return 0;
            }
            BlockState state = level.getBlockState(pos);
            if (!ThinFluidPolicy.isLiquidBlockCell(state)) {
                return 0;
            }
            FluidState fluidState = state.getFluidState();
            if (!ThinFluidPolicy.isThinState(fluidState, target)) {
                return 0;
            }
            return Math.min(FluidCompatApi.LEVELS_PER_BUCKET - 1, fluidState.getAmount());
        } catch (RuntimeException | LinkageError error) {
            FluidCompatLog.errorThrottled("mekanism-plenisher", "Fluidic Plenisher thin-layer check failed", error);
            return 0;
        }
    }

    public static boolean invokeTryPlace(
            @Nullable Player player,
            Level level,
            BlockPos pos,
            FluidStack stack,
            @Nullable Direction side) {
        MethodHandle handle = resolveTryPlace(level.getClass().getClassLoader());
        if (handle == null) {
            return false;
        }
        try {
            return (boolean) handle.invokeExact(player, level, pos, stack, side);
        } catch (Throwable error) {
            FluidCompatLog.errorThrottled("mekanism-plenisher-place", "WorldUtils.tryPlaceContainedLiquid call failed", error);
            return false;
        }
    }

    public static int chargeAmountForPlacement(int originalAmount, int heldLevels) {
        if (heldLevels <= 0 || originalAmount <= 0) {
            return originalAmount;
        }
        int clamped = Math.min(heldLevels, FluidCompatApi.LEVELS_PER_BUCKET - 1);
        int refund = clamped * FluidCompatApi.MILLIBUCKETS_PER_LEVEL;
        if (CompatMixinState.markHookReached(HOOK_ID)) {
            FluidCompatLog.info("[mekanism] Fluidic Plenisher thin-layer refund reached for the first time");
        }
        return Math.max(0, originalAmount - refund);
    }

    private static MethodHandle resolveTryPlace(ClassLoader fallbackLoader) {
        if (lookupFailed) {
            return null;
        }
        MethodHandle ready = tryPlaceHandle;
        if (ready != null) {
            return ready;
        }
        try {
            ClassLoader loader = MekanismPlenisherBridge.class.getClassLoader();
            Class<?> utils = Class.forName(WORLD_UTILS_CLASS, false, loader != null ? loader : fallbackLoader);
            MethodType type = MethodType.methodType(
                    boolean.class, Player.class, Level.class, BlockPos.class, FluidStack.class, Direction.class);
            ready = MethodHandles.publicLookup().findStatic(utils, "tryPlaceContainedLiquid", type);
            tryPlaceHandle = ready;
            return ready;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            lookupFailed = true;
            FluidCompatLog.warn("[mekanism] failed to resolve WorldUtils.tryPlaceContainedLiquid: " + error);
            return null;
        }
    }
}
