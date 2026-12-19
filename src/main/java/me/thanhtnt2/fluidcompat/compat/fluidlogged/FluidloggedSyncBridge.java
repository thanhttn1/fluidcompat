package me.thanhtnt2.fluidcompat.compat.fluidlogged;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import java.util.Set;

import me.thanhtnt2.fluidcompat.compat.flowingfluids.FlowingFluidsPipeRules;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import traben.flowing_fluids.FFFluidUtils;

public final class FluidloggedSyncBridge {

    private static final Class<?> LEVEL_EXTENSION_CLASS;
    private static final MethodHandle SET_FLUID_HANDLE;
    private static final Class<?> SECTION_EXTENSION_CLASS;
    private static final MethodHandle GET_EXACT_FLUID_HANDLE;
    private static final ThreadLocal<Boolean> INTERNAL_SYNC = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static volatile Set<Block> managedPipes = Set.of();
    private static volatile List<TagKey<Block>> managedPipeTags = List.of();

    static {
        Class<?> levelExt = null;
        MethodHandle setFluid = null;
        Class<?> sectionExt = null;
        MethodHandle getExact = null;
        try {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            levelExt = Class.forName("de.leximon.fluidlogged.mixin.extensions.LevelExtension");
            setFluid = lookup.findVirtual(levelExt, "setFluid",
                    MethodType.methodType(boolean.class, BlockPos.class, FluidState.class, int.class));
            sectionExt = Class.forName("de.leximon.fluidlogged.mixin.extensions.LevelChunkSectionExtension");
            getExact = lookup.findVirtual(sectionExt, "fluidlogged$getFluidStateExact",
                    MethodType.methodType(FluidState.class, int.class, int.class, int.class));
        } catch (Throwable ignored) {
        }
        LEVEL_EXTENSION_CLASS = levelExt;
        SET_FLUID_HANDLE = setFluid;
        SECTION_EXTENSION_CLASS = sectionExt;
        GET_EXACT_FLUID_HANDLE = getExact;
    }

    private FluidloggedSyncBridge() {
    }

    public static boolean isAvailable() {
        return SET_FLUID_HANDLE != null && LEVEL_EXTENSION_CLASS != null;
    }

    public static boolean isBridgeEnabled() {
        return isAvailable() && FluidCompatModulesConfig.FLUIDLOGGED_SYNC_BRIDGE.get();
    }

    public static void configurePipes(Set<Block> blocks, List<TagKey<Block>> tags) {
        managedPipes = blocks == null ? Set.of() : Set.copyOf(blocks);
        managedPipeTags = tags == null ? List.of() : List.copyOf(tags);
    }

    public static boolean isManagedPipe(BlockState state) {
        if (state == null) {
            return false;
        }
        if (managedPipes.contains(state.getBlock())) {
            return true;
        }
        for (TagKey<Block> tag : managedPipeTags) {
            if (state.is(tag)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasHiddenFluid(LevelAccessor level, BlockPos pos) {
        if (!(level instanceof Level world) || pos == null || !world.hasChunkAt(pos) || world.isOutsideBuildHeight(pos)) {
            return false;
        }
        if (SECTION_EXTENSION_CLASS != null && GET_EXACT_FLUID_HANDLE != null) {
            LevelChunk chunk = world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) {
                return false;
            }
            int sectionIdx = chunk.getSectionIndex(pos.getY());
            if (sectionIdx < 0 || sectionIdx >= chunk.getSectionsCount()) {
                return false;
            }
            LevelChunkSection section = chunk.getSection(sectionIdx);
            if (SECTION_EXTENSION_CLASS.isInstance(section)) {
                try {
                    FluidState exact = (FluidState) GET_EXACT_FLUID_HANDLE.invoke(
                            section, pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
                    return exact != null && !exact.isEmpty();
                } catch (Throwable ignored) {
                    return false;
                }
            }
        }
        return world.getBlockState(pos).getFluidState().isEmpty() && !world.getFluidState(pos).isEmpty();
    }

    public static boolean clearHiddenFluid(LevelAccessor level, BlockPos pos) {
        if (!isAvailable() || !(level instanceof Level world) || pos == null) {
            return false;
        }
        if (!world.hasChunkAt(pos) || !LEVEL_EXTENSION_CLASS.isInstance(world)) {
            return false;
        }
        if (!hasHiddenFluid(world, pos)) {
            return false;
        }
        return invokeSetFluidInternal(world, pos, Fluids.EMPTY.defaultFluidState(), "fluidlogged-clear-hidden");
    }

    // HEAD intercept for FFFluidUtils writes: update fluidlogged$fluidStates directly so FF never destroys non-container pipes
    public static Boolean tryInterceptHiddenFluidWrite(LevelAccessor level, BlockPos pos, Fluid fluid, int newAmount) {
        if (!isBridgeEnabled() || !(level instanceof Level world) || world.isClientSide() || pos == null || !world.hasChunkAt(pos)) {
            return null;
        }
        BlockState state = world.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty() || !hasHiddenFluid(world, pos)) {
            return null;
        }
        if (newAmount <= 0) {
            return clearHiddenFluid(world, pos);
        }
        if (fluid == null || !LEVEL_EXTENSION_CLASS.isInstance(world)) {
            return Boolean.FALSE;
        }
        FluidState updated = FFFluidUtils.getStateForFluidByAmount(fluid, newAmount);
        return invokeSetFluidInternal(world, pos, updated, "fluidlogged-sync-level");
    }

    public static void syncAfterFlowingFluidsWrite(LevelAccessor level, BlockPos pos, Fluid fluid, int newAmount) {
        if (!isBridgeEnabled() || !(level instanceof Level world) || world.isClientSide() || pos == null || !world.hasChunkAt(pos)) {
            return;
        }
        if (newAmount <= 0 || !world.getBlockState(pos).getFluidState().isEmpty()) {
            clearHiddenFluid(world, pos);
        }
    }

    private static boolean invokeSetFluidInternal(Level world, BlockPos pos, FluidState state, String errorKey) {
        Boolean previous = INTERNAL_SYNC.get();
        INTERNAL_SYNC.set(Boolean.TRUE);
        try {
            return (boolean) SET_FLUID_HANDLE.invoke(world, pos, state, Block.UPDATE_ALL);
        } catch (Throwable error) {
            FluidCompatLog.errorThrottled(errorKey, "Failed updating Fluidlogged side-channel fluid", error);
            return false;
        } finally {
            INTERNAL_SYNC.set(previous);
        }
    }

    public static boolean shouldRejectSideChannelWrite(Level level, BlockPos pos, FluidState fluidState) {
        if (Boolean.TRUE.equals(INTERNAL_SYNC.get())) {
            return false;
        }
        if (fluidState == null || fluidState.isEmpty() || !isBridgeEnabled() || level == null || level.isClientSide() || pos == null) {
            return false;
        }
        if (!level.hasChunkAt(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        // prevent double-storage resurrection (e.g. Mekanism FLUID_LOGGED or FF 2.0.3 WATERLOG_LEVEL + fluidlogged$fluidStates)
        if (!state.getFluidState().isEmpty()) {
            return true;
        }
        return !fluidState.isSource()
                && !FluidCompatModulesConfig.FLUIDLOGGED_ACCEPT_DUPLICATION_RISK.get()
                && FlowingFluidsPipeRules.isWaterlogModeIgnoreActive()
                && isManagedPipe(state);
    }

    public static boolean shouldRejectCanPlaceFluid(BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
        if (!isBridgeEnabled() || state == null || fluid == null) {
            return false;
        }
        if (!state.getFluidState().isEmpty()) {
            return true;
        }
        boolean nonSourceFlowing = fluid instanceof FlowingFluid && !fluid.defaultFluidState().isSource();
        return nonSourceFlowing
                && !FluidCompatModulesConfig.FLUIDLOGGED_ACCEPT_DUPLICATION_RISK.get()
                && FlowingFluidsPipeRules.isWaterlogModeIgnoreActive()
                && isManagedPipe(state);
    }
}
