package me.thanhtnt2.fluidcompat.compat.flowingfluids.hydrovoxel;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import it.unimi.dsi.fastutil.Pair;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.flowingfluids.hydrovoxel.mixin.HydroVoxelMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.fluidlogged.FluidloggedSyncBridge;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.core.balance.AutoBalance;
import me.thanhtnt2.fluidcompat.core.geometry.VoxelApertureProfile;
import me.thanhtnt2.fluidcompat.core.geometry.VoxelProfileCache;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import traben.flowing_fluids.FFFluidUtils;
import traben.flowing_fluids.FlowingFluids;

public final class HydroVoxelEngine {

    public static final int MAX_LEVEL = 8;

    private static final Direction[] DIRECTIONS = Direction.values();
    private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final int MAX_WAKE_NODES = 32;
    private static final int MAX_DISPLACE_NODES = 128;

    private static final VoxelProfileCache PROFILE_CACHE = new VoxelProfileCache(4096);
    private static final AtomicBoolean EVENTS_REGISTERED = new AtomicBoolean();

    private HydroVoxelEngine() {
    }

    public static void initialize(Set<Block> managedPipes, List<TagKey<Block>> managedPipeTags) {
        HydroVoxelEligibility.configure(managedPipes, managedPipeTags);
        if (EVENTS_REGISTERED.compareAndSet(false, true)) {
            NeoForge.EVENT_BUS.addListener(HydroVoxelEngine::onServerStarting);
            NeoForge.EVENT_BUS.addListener(HydroVoxelEngine::onServerStopped);
        }
        boolean enabled = FluidCompatModulesConfig.HYDRO_VOXEL_ENABLED.get();
        forceLoad("traben.flowing_fluids.FFFluidUtils");
        FluidCompatLog.info("[hydro_voxel] initialized: enabled={} mode={} maxHop={} hooks=(tick={} collect={} wake={})",
                enabled,
                FluidCompatModulesConfig.HYDRO_VOXEL_MODE.get(),
                FluidCompatModulesConfig.HYDRO_VOXEL_MAX_HOP_DISTANCE.get(),
                CompatMixinState.isApplied(HydroVoxelMixinPlugin.TICK_HOOK_ID),
                CompatMixinState.isApplied(HydroVoxelMixinPlugin.FF_HOOK_ID),
                CompatMixinState.isApplied(HydroVoxelMixinPlugin.WAKE_HOOK_ID));
    }

    private static void onServerStarting(ServerStartingEvent event) {
        PROFILE_CACHE.clear();
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        PROFILE_CACHE.clear();
    }

    // guarantees Lyapunov strict descent (DeltaPhi < 0)
    public static int computeTransferLevels(
            int srcLevel,
            int dstLevel,
            boolean vertical,
            boolean dropBelowTarget,
            int hopLength,
            float bottleneckAperture) {
        if (srcLevel <= 0 || dstLevel < 0 || dstLevel >= MAX_LEVEL || bottleneckAperture <= 0.0f) {
            return 0;
        }
        int hops = Math.max(1, hopLength);
        int move;
        if (vertical) {
            int room = MAX_LEVEL - dstLevel;
            int cap = Math.max(1, (int) Math.floor((8.0 * bottleneckAperture) / Math.sqrt(hops)));
            move = Math.min(Math.min(srcLevel, room), cap);
        } else {
            int diff = srcLevel - dstLevel;
            if (diff < 2 && !(diff == 1 && dropBelowTarget)) {
                return 0;
            }
            int eqMove = diff >= 2 ? diff / 2 : 1;
            int cap = Math.max(1, (int) Math.floor((4.0 * bottleneckAperture) / hops));
            move = Math.min(eqMove, cap);
        }
        if (move <= 0) {
            return 0;
        }
        long dy = vertical ? -1L : 0L;
        long deltaPhi2 = 32L * move * dy + 2L * move * (dstLevel - srcLevel + move);
        boolean valid = deltaPhi2 < 0L || (deltaPhi2 == 0L && !vertical && (srcLevel - dstLevel == 1) && dropBelowTarget);
        return valid ? move : 0;
    }

    public static void onFluidTickTail(ServerLevel level, BlockPos pos, Fluid tickedFluid) {
        if (!FluidCompatModulesConfig.HYDRO_VOXEL_ENABLED.get() || level == null || pos == null || tickedFluid == null) {
            return;
        }
        try {
            if (FlowingFluids.config == null || !FlowingFluids.config.enableMod || !FlowingFluids.config.isFluidAllowed(tickedFluid)) {
                return;
            }
            if (!level.hasChunkAt(pos)) {
                return;
            }
            // require LiquidBlock so we never tunnel out of a Fluidlogged side-channel cell
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof LiquidBlock)) {
                return;
            }
            FluidState fs = level.getFluidState(pos);
            if (fs.isEmpty() || fs.getAmount() <= 0 || !(fs.getType() instanceof FlowingFluid flowing)) {
                return;
            }
            Fluid sourceFluid = ThinFluidPolicy.normalize(flowing);
            if (sourceFluid == null || !ThinFluidPolicy.matchesFluid(fs, tickedFluid) || !FlowingFluids.config.isFluidAllowed(fs)) {
                return;
            }

            int remaining = fs.getAmount();
            int maxHops = FluidCompatModulesConfig.HYDRO_VOXEL_MAX_HOP_DISTANCE.get();
            float minFace = FluidCompatModulesConfig.HYDRO_VOXEL_MIN_FACE_APERTURE.get().floatValue();
            float minVoid = FluidCompatModulesConfig.HYDRO_VOXEL_MIN_VOID_FRACTION.get().floatValue();
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

            cursor.set(pos.getX(), pos.getY() - 1, pos.getZ());
            if (level.hasChunkAt(cursor)) {
                BlockState belowState = level.getBlockState(cursor);
                if (!belowState.isAir() && !(belowState.getBlock() instanceof LiquidBlock)) {
                    remaining = attemptTunnelAlongDirection(
                            level, pos, sourceFluid, flowing, remaining, Direction.DOWN, maxHops, minFace, minVoid, cursor);
                    if (remaining <= 0) {
                        return;
                    }
                }
            }

            int startIdx = level.random.nextInt(4);
            for (int i = 0; i < 4 && remaining > 0; i++) {
                Direction dir = HORIZONTAL[(startIdx + i) & 3];
                cursor.set(pos.getX() + dir.getStepX(), pos.getY(), pos.getZ() + dir.getStepZ());
                if (!level.hasChunkAt(cursor)) {
                    continue;
                }
                BlockState sideState = level.getBlockState(cursor);
                if (sideState.isAir() || sideState.getBlock() instanceof LiquidBlock) {
                    continue;
                }
                remaining = attemptTunnelAlongDirection(
                        level, pos, sourceFluid, flowing, remaining, dir, maxHops, minFace, minVoid, cursor);
            }
        } catch (RuntimeException | LinkageError error) {
            FluidCompatLog.errorThrottled("hydro-voxel-tick", "HydroVoxel fluid tick failed", error);
        }
    }

    private static int attemptTunnelAlongDirection(
            ServerLevel level,
            BlockPos srcPos,
            Fluid sourceFluid,
            FlowingFluid flowing,
            int srcLevel,
            Direction dir,
            int maxHops,
            float minFace,
            float minVoid,
            BlockPos.MutableBlockPos cursor) {
        int px = srcPos.getX() + dir.getStepX();
        int py = srcPos.getY() + dir.getStepY();
        int pz = srcPos.getZ() + dir.getStepZ();
        Direction entryFace = dir.getOpposite();
        float minAperture = 1.0f;

        for (int hop = 1; hop <= maxHops; hop++) {
            cursor.set(px, py, pz);
            if (!level.hasChunkAt(cursor) || level.isOutsideBuildHeight(cursor)) {
                return srcLevel;
            }
            BlockState hopState = level.getBlockState(cursor);
            if (isOpenReceiver(level, cursor, hopState, sourceFluid)) {
                if (hop == 1) {
                    return srcLevel;
                }
                return executeAtomicTransfer(level, srcPos, cursor.immutable(), sourceFluid, flowing, srcLevel, hop - 1, minAperture);
            }
            VoxelApertureProfile profile = resolveProfile(level, cursor, hopState);
            if (profile.isOpaqueSolid()) {
                return srcLevel;
            }

            if (dir != Direction.DOWN) {
                float downAp = profile.effectiveAperture(entryFace, Direction.DOWN, minFace, minVoid);
                if (downAp > 0.0f) {
                    BlockPos belowPos = new BlockPos(px, py - 1, pz);
                    if (level.hasChunkAt(belowPos) && !level.isOutsideBuildHeight(belowPos)) {
                        BlockState belowState = level.getBlockState(belowPos);
                        if (isOpenReceiver(level, belowPos, belowState, sourceFluid)) {
                            int afterDrop = executeAtomicTransfer(
                                    level, srcPos, belowPos, sourceFluid, flowing, srcLevel, hop, Math.min(minAperture, downAp));
                            if (afterDrop < srcLevel) {
                                return afterDrop;
                            }
                        }
                    }
                }
            }

            float straightAp = profile.effectiveAperture(entryFace, dir, minFace, minVoid);
            if (straightAp <= 0.0f) {
                return srcLevel;
            }
            minAperture = Math.min(minAperture, straightAp);
            px += dir.getStepX();
            py += dir.getStepY();
            pz += dir.getStepZ();
        }

        cursor.set(px, py, pz);
        if (level.hasChunkAt(cursor) && !level.isOutsideBuildHeight(cursor)
                && isOpenReceiver(level, cursor, level.getBlockState(cursor), sourceFluid)) {
            return executeAtomicTransfer(level, srcPos, cursor.immutable(), sourceFluid, flowing, srcLevel, maxHops, minAperture);
        }
        return srcLevel;
    }

    private static int executeAtomicTransfer(
            ServerLevel level,
            BlockPos srcPos,
            BlockPos dstPos,
            Fluid sourceFluid,
            FlowingFluid flowing,
            int srcLevel,
            int hopLength,
            float bottleneckAperture) {
        if (!level.hasChunkAt(srcPos) || !level.hasChunkAt(dstPos)) {
            return srcLevel;
        }
        // re-read live source state to guard against neighbor updates mid-tick
        BlockState liveSrcState = level.getBlockState(srcPos);
        if (!(liveSrcState.getBlock() instanceof LiquidBlock)) {
            return 0;
        }
        FluidState liveSrcFluid = liveSrcState.getFluidState();
        if (liveSrcFluid.isEmpty() || !ThinFluidPolicy.matchesFluid(liveSrcFluid, sourceFluid)) {
            return 0;
        }
        int liveSrcLevel = liveSrcFluid.getAmount();

        BlockState dstState = level.getBlockState(dstPos);
        if (!isOpenReceiver(level, dstPos, dstState, sourceFluid)) {
            return liveSrcLevel;
        }
        FluidState dstFluid = level.getFluidState(dstPos);
        int dstLevel = dstFluid.isEmpty() ? 0 : dstFluid.getAmount();
        boolean vertical = dstPos.getY() < srcPos.getY();

        boolean dropBelowTarget = false;
        if (!vertical) {
            BlockPos belowDst = dstPos.below();
            if (level.hasChunkAt(belowDst) && !level.isOutsideBuildHeight(belowDst)) {
                BlockState belowState = level.getBlockState(belowDst);
                if (isOpenReceiver(level, belowDst, belowState, sourceFluid)) {
                    FluidState belowFs = level.getFluidState(belowDst);
                    dropBelowTarget = belowFs.isEmpty() || belowFs.getAmount() < MAX_LEVEL;
                }
            }
        }

        int move = computeTransferLevels(liveSrcLevel, dstLevel, vertical, dropBelowTarget, hopLength, bottleneckAperture);
        if (move <= 0) {
            return liveSrcLevel;
        }

        boolean prevManeuvering = FlowingFluids.isManeuveringFluids;
        FlowingFluids.isManeuveringFluids = true;
        try {
            // two-phase commit: write target, then source; rollback target if source write fails
            boolean dstOk = FFFluidUtils.setFluidStateAtPosToNewAmount(level, dstPos, sourceFluid, dstLevel + move);
            if (!dstOk) {
                return liveSrcLevel;
            }
            int newSrc = liveSrcLevel - move;
            boolean srcOk = FFFluidUtils.setFluidStateAtPosToNewAmount(level, srcPos, sourceFluid, newSrc);
            if (!srcOk) {
                FFFluidUtils.setFluidStateAtPosToNewAmount(level, dstPos, sourceFluid, dstLevel);
                return liveSrcLevel;
            }
            int delay = flowing.getTickDelay(level);
            level.scheduleTick(dstPos, level.getFluidState(dstPos).getType(), delay);
            if (newSrc > 0) {
                level.scheduleTick(srcPos, level.getFluidState(srcPos).getType(), delay);
            }
            CompatMixinState.markHookReached(HydroVoxelMixinPlugin.TICK_HOOK_ID);
            return newSrc;
        } finally {
            FlowingFluids.isManeuveringFluids = prevManeuvering;
        }
    }

    public static Pair<Integer, Runnable> augmentConnectedCollection(
            LevelAccessor levelAccessor,
            BlockPos startPos,
            int minAmount,
            int maxAmount,
            FlowingFluid fluid,
            int maxCells,
            Pair<Integer, Runnable> original) {
        if (!FluidCompatModulesConfig.HYDRO_VOXEL_ENABLED.get()
                || !FluidCompatModulesConfig.HYDRO_VOXEL_POROUS_PUMP_SUCTION.get()
                || maxAmount <= 0
                || fluid == null
                || startPos == null
                || !(levelAccessor instanceof Level level)
                || level.isClientSide()
                || !level.hasChunkAt(startPos)) {
            return original;
        }
        int originalCollected = (original != null && original.left() != null) ? original.left() : 0;
        if (originalCollected >= maxAmount) {
            return original;
        }
        try {
            Fluid sourceFluid = ThinFluidPolicy.normalize(fluid);
            if (sourceFluid == null) {
                return original;
            }
            int maxHops = FluidCompatModulesConfig.HYDRO_VOXEL_MAX_HOP_DISTANCE.get();
            float minFace = FluidCompatModulesConfig.HYDRO_VOXEL_MIN_FACE_APERTURE.get().floatValue();
            float minVoid = FluidCompatModulesConfig.HYDRO_VOXEL_MIN_VOID_FRACTION.get().floatValue();
            int cellBudget = Math.max(40, Math.min(256, maxCells));

            BlockState startState = level.getBlockState(startPos);
            boolean startIsLiquid = startState.getBlock() instanceof LiquidBlock
                    && ThinFluidPolicy.matchesFluid(startState.getFluidState(), sourceFluid)
                    && startState.getFluidState().getAmount() > 0;
            boolean startIsPorous = !startIsLiquid && HydroVoxelEligibility.isEligiblePorous(level, startPos, startState);
            if (!startIsLiquid && !startIsPorous) {
                return original;
            }

            LongOpenHashSet visited = new LongOpenHashSet(64);
            LongArrayFIFOQueue posQueue = new LongArrayFIFOQueue(64);
            // pack (hops << 4) | (inFaceIdx + 1) into a single int queue
            int[] metaQueue = new int[512];
            int metaHead = 0;
            int metaTail = 0;

            long startPacked = startPos.asLong();
            visited.add(startPacked);
            posQueue.enqueue(startPacked);
            metaQueue[metaTail++] = (startIsPorous ? 1 : 0) << 4;

            List<PlannedDrain> plan = new ArrayList<>();
            int collected = 0;
            int wetVisited = 0;
            boolean bridgedPorous = false;
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

            while (!posQueue.isEmpty() && wetVisited < cellBudget && collected < maxAmount) {
                long packed = posQueue.dequeueLong();
                int meta = metaQueue[metaHead++];
                int porousHops = meta >>> 4;
                int inFaceIdx = (meta & 0xF) - 1;

                int cx = BlockPos.getX(packed);
                int cy = BlockPos.getY(packed);
                int cz = BlockPos.getZ(packed);
                cursor.set(cx, cy, cz);
                if (!level.hasChunkAt(cursor)) {
                    continue;
                }
                BlockState curState = level.getBlockState(cursor);
                VoxelApertureProfile curProfile = null;

                if (curState.getBlock() instanceof LiquidBlock) {
                    FluidState fs = curState.getFluidState();
                    if (!ThinFluidPolicy.matchesFluid(fs, sourceFluid) || fs.getAmount() <= 0) {
                        continue;
                    }
                    wetVisited++;
                    int take = Math.min(fs.getAmount(), maxAmount - collected);
                    plan.add(new PlannedDrain(cursor.immutable(), take));
                    collected += take;
                    if (collected >= maxAmount) {
                        break;
                    }
                } else {
                    curProfile = resolveProfile(level, cursor, curState);
                    if (curProfile.isOpaqueSolid()) {
                        continue;
                    }
                }

                for (Direction dir : DIRECTIONS) {
                    if (curProfile != null) {
                        if (inFaceIdx >= 0) {
                            if (curProfile.effectiveAperture(inFaceIdx, dir.get3DDataValue(), minFace, minVoid) <= 0.0f) {
                                continue;
                            }
                        } else if (curProfile.faceAperture(dir) < minFace || curProfile.voidFraction() < minVoid) {
                            continue;
                        }
                    }
                    int nx = cx + dir.getStepX();
                    int ny = cy + dir.getStepY();
                    int nz = cz + dir.getStepZ();
                    long nextPacked = BlockPos.asLong(nx, ny, nz);
                    if (visited.contains(nextPacked) || metaTail >= metaQueue.length) {
                        continue;
                    }
                    cursor.set(nx, ny, nz);
                    if (!level.hasChunkAt(cursor) || level.isOutsideBuildHeight(cursor)) {
                        visited.add(nextPacked);
                        continue;
                    }
                    BlockState nextState = level.getBlockState(cursor);
                    if (nextState.getBlock() instanceof LiquidBlock) {
                        visited.add(nextPacked);
                        FluidState nfs = nextState.getFluidState();
                        if (ThinFluidPolicy.matchesFluid(nfs, sourceFluid) && nfs.getAmount() > 0) {
                            posQueue.enqueue(nextPacked);
                            metaQueue[metaTail++] = 0;
                            if (porousHops > 0) {
                                bridgedPorous = true;
                            }
                        }
                    } else if (porousHops < maxHops && HydroVoxelEligibility.isEligiblePorous(level, cursor, nextState)) {
                        VoxelApertureProfile np = resolveProfile(level, cursor, nextState);
                        Direction nInFace = dir.getOpposite();
                        // do not mark visited when blocked on this face so another open face may still enter
                        if (!np.isOpaqueSolid()
                                && np.faceAperture(nInFace) >= minFace
                                && np.voidFraction() >= minVoid) {
                            visited.add(nextPacked);
                            posQueue.enqueue(nextPacked);
                            metaQueue[metaTail++] = ((porousHops + 1) << 4) | (nInFace.get3DDataValue() + 1);
                        }
                    } else {
                        visited.add(nextPacked);
                    }
                }
            }

            if (!bridgedPorous || collected < minAmount || collected <= originalCollected || plan.isEmpty()) {
                return original;
            }
            // deferred commit: NEVER mutate world at RETURN so Create SIMULATE stays side-effect free
            int totalCollected = collected;
            List<PlannedDrain> immutablePlan = List.copyOf(plan);
            Runnable deferredAction = () -> executeDeferredRemoval(level, sourceFluid, immutablePlan);
            CompatMixinState.markHookReached(HydroVoxelMixinPlugin.FF_HOOK_ID);
            return Pair.of(totalCollected, deferredAction);
        } catch (RuntimeException | LinkageError error) {
            FluidCompatLog.errorThrottled("hydro-voxel-collect", "HydroVoxel porous suction failed", error);
            return original;
        }
    }

    private static void executeDeferredRemoval(Level level, Fluid sourceFluid, List<PlannedDrain> plan) {
        boolean prevManeuvering = FlowingFluids.isManeuveringFluids;
        FlowingFluids.isManeuveringFluids = true;
        try {
            // drain farthest-first; strictly touches LiquidBlock cells only, never porous bridges
            for (int i = plan.size() - 1; i >= 0; i--) {
                PlannedDrain step = plan.get(i);
                if (!level.hasChunkAt(step.pos)) {
                    continue;
                }
                BlockState liveState = level.getBlockState(step.pos);
                if (!(liveState.getBlock() instanceof LiquidBlock)) {
                    continue;
                }
                FluidState liveFluid = liveState.getFluidState();
                if (!ThinFluidPolicy.matchesFluid(liveFluid, sourceFluid) || liveFluid.getAmount() <= 0) {
                    continue;
                }
                int take = Math.min(liveFluid.getAmount(), step.take);
                FFFluidUtils.setFluidStateAtPosToNewAmount(level, step.pos, sourceFluid, liveFluid.getAmount() - take);
            }
        } finally {
            FlowingFluids.isManeuveringFluids = prevManeuvering;
        }
    }

    public static boolean tryPorousDisplacement(
            Level level,
            BlockPos pos,
            BlockState newState,
            int flags,
            LevelChunk chunk,
            BlockState originalState) {
        if (!FluidCompatModulesConfig.HYDRO_VOXEL_ENABLED.get()
                || level == null
                || level.isClientSide()
                || pos == null
                || newState == null
                || originalState == null
                || FlowingFluids.isManeuveringFluids
                || (flags & 64) != 0) {
            return false;
        }
        try {
            if (FlowingFluids.config == null || !FlowingFluids.config.enableMod || !FlowingFluids.config.enableDisplacement) {
                return false;
            }
            FluidState origFluid = originalState.getFluidState();
            if (origFluid.isEmpty() || origFluid.getAmount() <= 0 || !(origFluid.getType() instanceof FlowingFluid flowing)) {
                return false;
            }
            if (!FlowingFluids.config.isFluidAllowed(flowing)) {
                return false;
            }
            if (newState.isAir() || !newState.getFluidState().isEmpty() || !level.getFluidState(pos).isEmpty()) {
                return false;
            }
            if (!HydroVoxelEligibility.isEligiblePorous(level, pos, newState)) {
                return false;
            }
            // skip if Fluidlogged BlockItemMixin is going to keep origFluid inside fluidlogged$fluidStates after placeBlock
            if (FluidloggedSyncBridge.isAvailable()
                    && !(FluidloggedSyncBridge.isBridgeEnabled()
                    && FluidloggedSyncBridge.shouldRejectCanPlaceFluid(level, pos, newState, origFluid.getType()))) {
                return false;
            }

            Fluid sourceFluid = ThinFluidPolicy.normalize(flowing);
            if (sourceFluid == null) {
                return false;
            }
            int remaining = origFluid.getAmount();
            int maxHops = FluidCompatModulesConfig.HYDRO_VOXEL_MAX_HOP_DISTANCE.get();
            float minFace = FluidCompatModulesConfig.HYDRO_VOXEL_MIN_FACE_APERTURE.get().floatValue();
            float minVoid = FluidCompatModulesConfig.HYDRO_VOXEL_MIN_VOID_FRACTION.get().floatValue();

            boolean prevManeuvering = FlowingFluids.isManeuveringFluids;
            FlowingFluids.isManeuveringFluids = true;
            try {
                int maxBuildY = level.getMaxBuildHeight();
                BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(pos.getX(), pos.getY() + 1, pos.getZ());
                for (int y = pos.getY() + 1; y < maxBuildY && remaining > 0 && y <= pos.getY() + maxHops + 4; y++) {
                    cursor.set(pos.getX(), y, pos.getZ());
                    if (!level.hasChunkAt(cursor)) {
                        break;
                    }
                    BlockState bs = level.getBlockState(cursor);
                    if (isOpenReceiver(level, cursor, bs, sourceFluid)) {
                        remaining = depositDisplaced(level, cursor.immutable(), sourceFluid, flowing, remaining);
                    } else if (HydroVoxelEligibility.isEligiblePorous(level, cursor, bs)) {
                        VoxelApertureProfile upProfile = resolveProfile(level, cursor, bs);
                        if (upProfile.effectiveAperture(Direction.DOWN, Direction.UP, minFace, minVoid) <= 0.0f) {
                            break;
                        }
                    } else {
                        break;
                    }
                }
                if (remaining > 0) {
                    remaining = displaceViaPorousBfs(level, pos, sourceFluid, flowing, remaining, maxHops, minFace, minVoid);
                }
                return true;
            } finally {
                FlowingFluids.isManeuveringFluids = prevManeuvering;
            }
        } catch (RuntimeException | LinkageError error) {
            FluidCompatLog.errorThrottled("hydro-voxel-displace", "HydroVoxel porous displacement failed", error);
            return false;
        }
    }

    private static int displaceViaPorousBfs(
            Level level,
            BlockPos origin,
            Fluid sourceFluid,
            FlowingFluid flowing,
            int remaining,
            int maxHops,
            float minFace,
            float minVoid) {
        LongOpenHashSet visited = new LongOpenHashSet(32);
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue(32);
        int[] metaArr = new int[MAX_DISPLACE_NODES];
        int head = 0;
        int tail = 0;

        long start = origin.asLong();
        visited.add(start);
        queue.enqueue(start);
        metaArr[tail++] = 0; // hops=0, inFace=-1
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        while (!queue.isEmpty() && remaining > 0) {
            long packed = queue.dequeueLong();
            int meta = metaArr[head++];
            int hops = meta >>> 4;
            int inFaceIdx = (meta & 0xF) - 1;
            int cx = BlockPos.getX(packed);
            int cy = BlockPos.getY(packed);
            int cz = BlockPos.getZ(packed);

            VoxelApertureProfile curProfile = null;
            if (inFaceIdx >= 0) {
                cursor.set(cx, cy, cz);
                if (!level.hasChunkAt(cursor)) {
                    continue;
                }
                curProfile = resolveProfile(level, cursor, level.getBlockState(cursor));
                if (curProfile.isOpaqueSolid()) {
                    continue;
                }
            }

            for (Direction dir : DIRECTIONS) {
                if (curProfile != null && curProfile.effectiveAperture(inFaceIdx, dir.get3DDataValue(), minFace, minVoid) <= 0.0f) {
                    continue;
                }
                int nx = cx + dir.getStepX();
                int ny = cy + dir.getStepY();
                int nz = cz + dir.getStepZ();
                long nextPacked = BlockPos.asLong(nx, ny, nz);
                if (visited.contains(nextPacked)) {
                    continue;
                }
                cursor.set(nx, ny, nz);
                if (!level.hasChunkAt(cursor) || level.isOutsideBuildHeight(cursor)) {
                    visited.add(nextPacked);
                    continue;
                }
                BlockState bs = level.getBlockState(cursor);
                if (isOpenReceiver(level, cursor, bs, sourceFluid)) {
                    visited.add(nextPacked);
                    remaining = depositDisplaced(level, cursor.immutable(), sourceFluid, flowing, remaining);
                    if (remaining <= 0) {
                        return 0;
                    }
                    if (tail < MAX_DISPLACE_NODES) {
                        queue.enqueue(nextPacked);
                        metaArr[tail++] = 0;
                    }
                } else if (hops < maxHops && tail < MAX_DISPLACE_NODES && HydroVoxelEligibility.isEligiblePorous(level, cursor, bs)) {
                    VoxelApertureProfile p = resolveProfile(level, cursor, bs);
                    Direction nInFace = dir.getOpposite();
                    // mark visited after aperture checks so directional facades allow other open faces
                    if (!p.isOpaqueSolid()
                            && p.voidFraction() >= minVoid
                            && p.faceAperture(nInFace) >= minFace) {
                        visited.add(nextPacked);
                        queue.enqueue(nextPacked);
                        metaArr[tail++] = ((hops + 1) << 4) | (nInFace.get3DDataValue() + 1);
                    }
                } else {
                    visited.add(nextPacked);
                }
            }
        }
        return remaining;
    }

    private static int depositDisplaced(Level level, BlockPos targetPos, Fluid sourceFluid, FlowingFluid flowing, int remaining) {
        FluidState cur = level.getFluidState(targetPos);
        int curAmt = cur.isEmpty() ? 0 : cur.getAmount();
        int add = Math.min(remaining, MAX_LEVEL - curAmt);
        if (add <= 0) {
            return remaining;
        }
        if (FFFluidUtils.setFluidStateAtPosToNewAmount(level, targetPos, sourceFluid, curAmt + add)) {
            level.scheduleTick(targetPos, level.getFluidState(targetPos).getType(), flowing.getTickDelay(level));
            return remaining - add;
        }
        return remaining;
    }

    // wakes fluid on cable_facades setBlock(sameState) and BE shape changes
    public static void onNeighborsUpdated(Level level, BlockPos pos) {
        if (level == null
                || level.isClientSide()
                || pos == null
                || !FluidCompatModulesConfig.HYDRO_VOXEL_ENABLED.get()
                || !FluidCompatModulesConfig.HYDRO_VOXEL_WAKE_ON_APERTURE_CHANGE.get()
                || FlowingFluids.isManeuveringFluids
                || !level.hasChunkAt(pos)) {
            return;
        }
        try {
            BlockState changed = level.getBlockState(pos);
            if (changed.getBlock() instanceof LiquidBlock) {
                return;
            }
            boolean canPropagateThroughChanged = changed.isAir() || HydroVoxelEligibility.isEligiblePorous(level, pos, changed);
            if (!canPropagateThroughChanged) {
                return;
            }

            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            boolean hasAdjacentPorous = false;
            int px = pos.getX();
            int py = pos.getY();
            int pz = pos.getZ();

            for (Direction dir : DIRECTIONS) {
                cursor.set(px + dir.getStepX(), py + dir.getStepY(), pz + dir.getStepZ());
                if (!level.hasChunkAt(cursor) || level.isOutsideBuildHeight(cursor)) {
                    continue;
                }
                FluidState fs = level.getFluidState(cursor);
                if (!fs.isEmpty() && fs.getType() instanceof FlowingFluid ff) {
                    level.scheduleTick(cursor.immutable(), ff, ff.getTickDelay(level));
                    CompatMixinState.markHookReached(HydroVoxelMixinPlugin.WAKE_HOOK_ID);
                } else if (!hasAdjacentPorous) {
                    BlockState nbs = level.getBlockState(cursor);
                    if (!nbs.isAir() && HydroVoxelEligibility.isEligiblePorous(level, cursor, nbs)) {
                        hasAdjacentPorous = true;
                    }
                }
            }

            if (!hasAdjacentPorous) {
                return;
            }

            int maxHops = FluidCompatModulesConfig.HYDRO_VOXEL_MAX_HOP_DISTANCE.get();
            LongOpenHashSet visited = new LongOpenHashSet(16);
            LongArrayFIFOQueue queue = new LongArrayFIFOQueue(16);
            int[] depthArr = new int[MAX_WAKE_NODES];
            int head = 0;
            int tail = 0;

            long start = pos.asLong();
            visited.add(start);
            queue.enqueue(start);
            depthArr[tail++] = 0;

            while (!queue.isEmpty()) {
                long packed = queue.dequeueLong();
                int depth = depthArr[head++];
                if (depth >= maxHops) {
                    continue;
                }
                int cx = BlockPos.getX(packed);
                int cy = BlockPos.getY(packed);
                int cz = BlockPos.getZ(packed);
                for (Direction dir : DIRECTIONS) {
                    int nx = cx + dir.getStepX();
                    int ny = cy + dir.getStepY();
                    int nz = cz + dir.getStepZ();
                    long nextPacked = BlockPos.asLong(nx, ny, nz);
                    if (!visited.add(nextPacked)) {
                        continue;
                    }
                    cursor.set(nx, ny, nz);
                    if (!level.hasChunkAt(cursor) || level.isOutsideBuildHeight(cursor)) {
                        continue;
                    }
                    FluidState nfs = level.getFluidState(cursor);
                    if (!nfs.isEmpty() && nfs.getType() instanceof FlowingFluid ff) {
                        level.scheduleTick(cursor.immutable(), ff, ff.getTickDelay(level));
                        CompatMixinState.markHookReached(HydroVoxelMixinPlugin.WAKE_HOOK_ID);
                        continue;
                    }
                    if (tail < MAX_WAKE_NODES) {
                        BlockState nbs = level.getBlockState(cursor);
                        if (!nbs.isAir() && HydroVoxelEligibility.isEligiblePorous(level, cursor, nbs)) {
                            queue.enqueue(nextPacked);
                            depthArr[tail++] = depth + 1;
                        }
                    }
                }
            }
        } catch (RuntimeException | LinkageError error) {
            FluidCompatLog.errorThrottled("hydro-voxel-wake", "HydroVoxel neighbor wake failed", error);
        }
    }

    private static VoxelApertureProfile resolveProfile(Level level, BlockPos pos, BlockState state) {
        HydroVoxelEligibility.Classification cls = HydroVoxelEligibility.classify(level, pos, state);
        if (cls == HydroVoxelEligibility.Classification.INELIGIBLE) {
            return VoxelApertureProfile.OPAQUE_SOLID;
        }
        if (cls == HydroVoxelEligibility.Classification.GRATE_OVERRIDE) {
            return VoxelApertureProfile.GRATE_OPEN;
        }
        VoxelShape shape;
        try {
            shape = state.getCollisionShape(level, pos);
        } catch (RuntimeException error) {
            return VoxelApertureProfile.OPAQUE_SOLID;
        }
        // in ALL_POROUS_SHAPES mode, empty-collision non-tagged blocks must not turn into open tunnels
        if (cls == HydroVoxelEligibility.Classification.GENERAL_GEOMETRIC && shape.isEmpty()) {
            return VoxelApertureProfile.OPAQUE_SOLID;
        }
        MinecraftServer server = level.getServer();
        int slowdown = server == null ? 1 : AutoBalance.slowdown(server);
        return PROFILE_CACHE.getOrCompute(
                shape,
                level.getGameTime(),
                FluidCompatModulesConfig.HYDRO_VOXEL_MAX_CACHED_SHAPES.get(),
                FluidCompatModulesConfig.HYDRO_VOXEL_MAX_SHAPE_ANALYSES_PER_TICK.get(),
                slowdown);
    }

    private static boolean isOpenReceiver(Level level, BlockPos pos, BlockState state, Fluid sourceFluid) {
        if (state.isAir()) {
            FluidState worldFluid = level.getFluidState(pos);
            return worldFluid.isEmpty() || (ThinFluidPolicy.matchesFluid(worldFluid, sourceFluid) && worldFluid.getAmount() < MAX_LEVEL);
        }
        if (state.getBlock() instanceof LiquidBlock) {
            FluidState fs = state.getFluidState();
            return fs.isEmpty() || (ThinFluidPolicy.matchesFluid(fs, sourceFluid) && fs.getAmount() < MAX_LEVEL);
        }
        return false;
    }

    private static void forceLoad(String className) {
        try {
            Class.forName(className, false, HydroVoxelEngine.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError ignored) {
        }
    }

    private record PlannedDrain(BlockPos pos, int take) {
    }
}
