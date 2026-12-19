package me.thanhtnt2.fluidcompat.compat.flowingfluids;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import me.thanhtnt2.fluidcompat.compat.fluidlogged.FluidloggedSyncBridge;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.core.balance.AutoBalance;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

final class OrphanPipeWaterJanitor {

    private static final int CHUNKS_PER_TICK = 8;
    private static final int BLOCK_ENTITIES_PER_TICK = 2048;
    private static final Direction[] DIRECTIONS = Direction.values();

    private final Set<Block> pipes;
    private final Map<ResourceKey<Level>, LongArrayFIFOQueue> pendingChunks = new HashMap<>();
    private final BlockPos.MutableBlockPos neighborCursor = new BlockPos.MutableBlockPos();

    private OrphanPipeWaterJanitor(Set<Block> pipes) {
        this.pipes = pipes;
    }

    static void register(Set<Block> pipes) {
        OrphanPipeWaterJanitor janitor = new OrphanPipeWaterJanitor(pipes);
        NeoForge.EVENT_BUS.addListener(janitor::onLevelTick);
        NeoForge.EVENT_BUS.addListener(janitor::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(janitor::onServerStopped);
    }

    private void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            pendingChunks.remove(level.dimension());
        }
    }

    private void onServerStopped(ServerStoppedEvent event) {
        pendingChunks.clear();
    }

    private void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        try {
            LongArrayFIFOQueue pending = pendingChunks.get(level.dimension());
            if (pending != null && !pending.isEmpty()) {
                cleanPendingChunks(level, pending);
            } else if (isScanDue(level)) {
                LongArrayFIFOQueue started = startScan(level);
                if (started != null && !started.isEmpty()) {
                    cleanPendingChunks(level, started);
                }
            }
        } catch (RuntimeException exception) {
            pendingChunks.remove(level.dimension());
            FluidCompatLog.errorThrottled("orphan-pipe-janitor", "Orphan pipe water cleanup failed", exception);
        }
    }

    private boolean isScanDue(ServerLevel level) {
        int baseInterval = FluidCompatModulesConfig.FF_PIPES_CLEANUP_INTERVAL_TICKS.get();
        if (level.getGameTime() % baseInterval != 0L) {
            return false;
        }
        int interval = AutoBalance.scaleTicks(level.getServer(), baseInterval);
        return level.getGameTime() % interval == 0L;
    }

    private LongArrayFIFOQueue startScan(ServerLevel level) {
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) {
            pendingChunks.remove(level.dimension());
            return null;
        }
        LongArrayFIFOQueue pending = pendingChunks.computeIfAbsent(level.dimension(), dimension -> new LongArrayFIFOQueue());
        int radius = FluidCompatModulesConfig.FF_PIPES_CLEANUP_CHUNK_RADIUS.get();
        LongSet queued = new LongOpenHashSet();
        for (ServerPlayer player : players) {
            ChunkPos center = player.chunkPosition();
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    long chunk = ChunkPos.asLong(center.x + dx, center.z + dz);
                    if (queued.add(chunk)) {
                        pending.enqueue(chunk);
                    }
                }
            }
        }
        return pending;
    }

    private void cleanPendingChunks(ServerLevel level, LongArrayFIFOQueue pending) {
        int cleaned = 0;
        long startNanos = System.nanoTime();
        CleanupBudget budget = new CleanupBudget(CHUNKS_PER_TICK, BLOCK_ENTITIES_PER_TICK, AutoBalance.slowdown(level.getServer()));
        while (!pending.isEmpty() && budget.mayTakeChunk()) {
            long chunk = pending.dequeueLong();
            cleaned += cleanChunk(level, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), budget);
        }
        if (pending.isEmpty()) {
            pendingChunks.remove(level.dimension());
        }
        if (cleaned > 0) {
            FluidCompatLog.debug("[flowing_fluids_pipes] cleaned {} orphan pipe(s) in {}", cleaned, level.dimension().location());
        }
        if (FluidCompatLog.isDetailLoggingActive() && budget.chunksTaken() > 0) {
            FluidCompatLog.debugThrottled("janitor-tick", "[flowing_fluids_pipes] cleanup tick: chunks={} blockEntities={} pendingChunks={} micros={}",
                    budget.chunksTaken(), budget.blockEntitiesVisited(), pending.size(), (System.nanoTime() - startNanos) / 1000L);
        }
    }

    private int cleanChunk(ServerLevel level, int chunkX, int chunkZ, CleanupBudget budget) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
        if (chunk == null || chunk.getBlockEntities().isEmpty()) {
            budget.tookChunk(0);
            return 0;
        }
        budget.tookChunk(chunk.getBlockEntities().size());
        List<BlockPos> orphans = findOrphans(level, chunk);
        if (orphans.isEmpty()) {
            return 0;
        }
        int cleaned = 0;
        for (BlockPos pos : orphans) {
            cleaned += drainPipe(level, pos);
        }
        return cleaned;
    }

    private List<BlockPos> findOrphans(ServerLevel level, LevelChunk chunk) {
        List<BlockPos> orphans = null;
        for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
            BlockState state = blockEntity.getBlockState();
            BlockPos pos = blockEntity.getBlockPos();
            if (holdsWaterInPipe(level, pos, state) && !hasLiveWaterOutsidePipes(level, pos)) {
                if (orphans == null) {
                    orphans = new ArrayList<>();
                }
                orphans.add(pos.immutable());
            }
        }
        return orphans == null ? List.of() : orphans;
    }

    private boolean holdsWaterInPipe(ServerLevel level, BlockPos pos, BlockState state) {
        if (!pipes.contains(state.getBlock())) {
            return false;
        }
        if (state.hasProperty(BlockStateProperties.WATERLOGGED) && state.getValue(BlockStateProperties.WATERLOGGED)) {
            return true;
        }
        FluidState stateFluid = state.getFluidState();
        if (!stateFluid.isEmpty() && stateFluid.is(FluidTags.WATER) && state.getBlock() instanceof BucketPickup) {
            return true;
        }
        // catch Fluidlogged side-channel water even when blockstate reports dry
        FluidState worldFluid = level.getFluidState(pos);
        return !worldFluid.isEmpty() && worldFluid.is(FluidTags.WATER);
    }

    private boolean hasLiveWaterOutsidePipes(ServerLevel level, BlockPos pipePos) {
        int px = pipePos.getX();
        int py = pipePos.getY();
        int pz = pipePos.getZ();
        for (Direction dir : DIRECTIONS) {
            neighborCursor.set(px + dir.getStepX(), py + dir.getStepY(), pz + dir.getStepZ());
            if (!level.hasChunkAt(neighborCursor)) {
                return true;
            }
            if (pipes.contains(level.getBlockState(neighborCursor).getBlock())) {
                continue;
            }
            FluidState neighborFluid = level.getFluidState(neighborCursor);
            if (!neighborFluid.is(FluidTags.WATER)) {
                continue;
            }
            // stagnant level-1 thin puddle must not keep an orphan pipe wet forever
            if (neighborFluid.isSource() || neighborFluid.getAmount() > 1) {
                return true;
            }
        }
        return false;
    }

    private int drainPipe(ServerLevel level, BlockPos pos) {
        BlockState current = level.getBlockState(pos);
        if (!pipes.contains(current.getBlock())) {
            return 0;
        }
        boolean cleared = false;

        if (current.hasProperty(BlockStateProperties.WATERLOGGED) && current.getValue(BlockStateProperties.WATERLOGGED)) {
            if (!FlowingFluidsCompatBridge.clearLeveledWaterlog(level, pos, current)) {
                level.setBlock(pos, current.setValue(BlockStateProperties.WATERLOGGED, false), Block.UPDATE_ALL);
            }
            cleared = true;
            current = level.getBlockState(pos);
        }

        FluidState stateFluid = current.getFluidState();
        if (!stateFluid.isEmpty() && stateFluid.is(FluidTags.WATER) && current.getBlock() instanceof BucketPickup pickup) {
            if (!pickup.pickupBlock(null, level, pos, current).isEmpty()) {
                cleared = true;
            }
        }

        if (FluidloggedSyncBridge.clearHiddenFluid(level, pos)) {
            cleared = true;
        }

        if (cleared) {
            FluidCompatLog.trace("Cleaned orphan pipe water block={} pos={}",
                    BuiltInRegistries.BLOCK.getKey(current.getBlock()), pos.toShortString());
            return 1;
        }
        return 0;
    }
}
