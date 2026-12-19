package me.thanhtnt2.fluidcompat.compat.create;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;

import it.unimi.dsi.fastutil.Pair;
import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.flowingfluids.FlowingFluidsCompatBridge;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.core.OptionalBackends;
import me.thanhtnt2.fluidcompat.core.compat.CompatCircuitBreaker;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import traben.flowing_fluids.FFFluidUtils;
import traben.flowing_fluids.config.FFConfig;

public final class CreateOpenPipeThinWaterBridge {

    private static final int MAX_BUCKET_MB = FluidCompatApi.LEVELS_PER_BUCKET * FluidCompatApi.MILLIBUCKETS_PER_LEVEL;
    private static final int MAX_THIN_LEVELS = FluidCompatApi.LEVELS_PER_BUCKET - 1;
    private static final CompatCircuitBreaker BREAKER = CompatCircuitBreaker.create("create-open-pipe-thin-water");

    private static volatile boolean handlesResolved;
    private static volatile MethodHandle outerPipeGetter;
    private static volatile MethodHandle getWorldHandle;
    private static volatile MethodHandle getOutputPosHandle;

    private CreateOpenPipeThinWaterBridge() {
    }

    public static FluidStack tryDrainThinWater(
            Object handlerObj, int maxDrain, FluidStack filter, IFluidHandler.FluidAction action) {
        if (!FluidCompatModulesConfig.CREATE_ENABLED.get()
                || !FluidCompatModulesConfig.CREATE_ALLOW_OPEN_PIPE_THIN_WATER.get()
                || BREAKER.isTripped()
                || maxDrain <= 0
                || !(handlerObj instanceof FluidTank tank)
                || !tank.getFluid().isEmpty()) {
            return FluidStack.EMPTY;
        }
        try {
            if (!ensureHandles(handlerObj.getClass())) {
                return FluidStack.EMPTY;
            }
            Object openPipe = outerPipeGetter.invoke(handlerObj);
            if (openPipe == null) {
                return FluidStack.EMPTY;
            }
            Level world = (Level) getWorldHandle.invoke(openPipe);
            BlockPos outputPos = (BlockPos) getOutputPosHandle.invoke(openPipe);
            if (world == null || world.isClientSide() || outputPos == null || !world.isLoaded(outputPos)) {
                return FluidStack.EMPTY;
            }
            FFConfig ffConfig = OptionalBackends.FlowingFluids.api().getConfig();
            if (ffConfig == null || !ffConfig.enableMod || ffConfig.create_infinitePipes) {
                return FluidStack.EMPTY;
            }

            BlockState state = world.getBlockState(outputPos);
            FluidState fluidState = state.getFluidState();
            if (fluidState.isEmpty() || !(fluidState.getType() instanceof FlowingFluid flowingFluid)) {
                return FluidStack.EMPTY;
            }
            if (!ffConfig.isFluidAllowed(fluidState)) {
                return FluidStack.EMPTY;
            }
            // only pull thin 1..7 from blocks that support sub-bucket levels (avoid voiding binary WATERLOGGED sources)
            if (!(state.getBlock() instanceof LiquidBlock)
                    && !FlowingFluidsCompatBridge.isLeveledWaterloggable(state)) {
                return FluidStack.EMPTY;
            }

            Fluid sourceFluid = ThinFluidPolicy.normalize(flowingFluid);
            if (sourceFluid == null) {
                return FluidStack.EMPTY;
            }
            if (filter != null && !filter.isEmpty()
                    && !FluidStack.isSameFluidSameComponents(new FluidStack(sourceFluid, 1), filter)) {
                return FluidStack.EMPTY;
            }

            Pair<Integer, Runnable> pulled = FFFluidUtils.collectConnectedFluidAmountAndRemoveAction(
                    world, outputPos, 1, MAX_THIN_LEVELS, flowingFluid);
            if (pulled == null || pulled.left() == null || pulled.left() <= 0 || pulled.right() == null) {
                return FluidStack.EMPTY;
            }

            int levels = Math.min(pulled.left(), MAX_THIN_LEVELS);
            int totalMb = levels * FluidCompatApi.MILLIBUCKETS_PER_LEVEL;
            int clampedMax = Math.min(maxDrain, MAX_BUCKET_MB);
            int deliverMb = Math.min(totalMb, clampedMax);
            int remainderMb = totalMb - deliverMb;

            // conserve mass: deliver min(total, maxDrain), buffer remainder inside empty FluidTank
            if (!action.simulate()) {
                pulled.right().run();
                if (remainderMb > 0) {
                    tank.setFluid(new FluidStack(sourceFluid, remainderMb));
                }
                CompatMixinState.markHookReached("create.open_pipe_thin_water");
            }
            return new FluidStack(sourceFluid, deliverMb);
        } catch (Throwable error) {
            BREAKER.trip("OpenEndedPipe thin-water pull failed", error);
            return FluidStack.EMPTY;
        }
    }

    private static boolean ensureHandles(Class<?> handlerClass) throws Throwable {
        if (handlesResolved) {
            return outerPipeGetter != null && getWorldHandle != null && getOutputPosHandle != null;
        }
        synchronized (CreateOpenPipeThinWaterBridge.class) {
            if (!handlesResolved) {
                Field outerField = handlerClass.getDeclaredField("this$0");
                outerField.setAccessible(true);
                Class<?> pipeClass = outerField.getType();
                MethodHandles.Lookup lookup = MethodHandles.lookup();
                outerPipeGetter = lookup.unreflectGetter(outerField);
                MethodHandles.Lookup pub = MethodHandles.publicLookup();
                getWorldHandle = pub.findVirtual(pipeClass, "getWorld", MethodType.methodType(Level.class));
                getOutputPosHandle = pub.findVirtual(pipeClass, "getOutputPos", MethodType.methodType(BlockPos.class));
                handlesResolved = true;
            }
        }
        return outerPipeGetter != null && getWorldHandle != null && getOutputPosHandle != null;
    }
}
