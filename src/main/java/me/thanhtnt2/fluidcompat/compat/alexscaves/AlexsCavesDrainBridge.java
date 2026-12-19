package me.thanhtnt2.fluidcompat.compat.alexscaves;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import me.thanhtnt2.fluidcompat.FluidCompat;
import me.thanhtnt2.fluidcompat.api.FiniteFluidService;
import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.api.FluidIntakeRequest;
import me.thanhtnt2.fluidcompat.api.FluidIntakeResult;
import me.thanhtnt2.fluidcompat.api.sweep.FluidSweepResult;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.CompatGate;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.core.compat.CompatCircuitBreaker;
import me.thanhtnt2.fluidcompat.core.compat.PumpSweepHelper;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

public final class AlexsCavesDrainBridge {

    private static final String HOOK_ID = "alexscaves.drain";
    private static final ResourceLocation FALLBACK_MACHINE_ID =
            ResourceLocation.fromNamespaceAndPath(FluidCompat.MODID, "unknown_drain");
    private static final String ALEXS_CAVES_NAMESPACE = "alexscaves";
    private static final String COPPER_VALVE_PATH = "copper_valve";
    private static final int MAX_HELPERS_PER_LEVEL = 512;

    private static final Direction[] VALVE_PROBE_DIRECTIONS =
            {Direction.UP, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final Direction[] SIDE_DIRECTIONS =
            {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private static final CompatCircuitBreaker BREAKER = CompatCircuitBreaker.create("alexscaves.drain", 5);
    private static final Map<ResourceKey<Level>, Long2ObjectOpenHashMap<PumpSweepHelper>> SWEEP_HELPERS =
            new ConcurrentHashMap<>();

    private record FluidSource(BlockPos origin, FlowingFluid fluid) {
    }

    private AlexsCavesDrainBridge() {
    }

    static void resetAll() {
        SWEEP_HELPERS.clear();
    }

    static void clearLevel(ResourceKey<Level> dimension) {
        SWEEP_HELPERS.remove(dimension);
    }

    public static boolean tryHandle(BlockState drainState, Level level, BlockPos drainPos) {
        if (BREAKER.isTripped()) {
            return false;
        }
        try {
            return handle(drainState, level, drainPos);
        } catch (RuntimeException | LinkageError error) {
            BREAKER.recordFailure("Drain hook failed at " + drainPos.toShortString(), error);
            return false;
        }
    }

    private static boolean handle(BlockState drainState, Level level, BlockPos drainPos) {
        if (!(level instanceof ServerLevel serverLevel) || !FluidCompatApi.isReady()) {
            return false;
        }
        if (!CompatGate.masterEnabled() || !FluidCompatModulesConfig.ALEXS_DRAIN_ENABLED.get()) {
            return false;
        }
        if (CompatMixinState.markHookReached(HOOK_ID)) {
            FluidCompatLog.info("[alexscaves] Drain hook reached at {}", drainPos.toShortString());
        }

        FiniteFluidService service = FluidCompatApi.service();
        PumpSweepHelper helper = helperFor(serverLevel, drainPos);
        Optional<FluidSource> located = locateFluidSource(serverLevel, drainPos);

        if (located.isEmpty()) {
            return handleSweepOnly(serverLevel, drainState, drainPos, service, helper);
        }

        FluidSource source = located.get();
        if (!service.isFinite(source.fluid())) {
            return false;
        }
        helper.setLastFluid(source.fluid());

        DrainFillPlan plan = DrainFillPlan.create(serverLevel, drainPos, source.fluid(),
                FluidCompatModulesConfig.ALEXS_DRAIN_MAX_LEVELS_PER_CYCLE.get(),
                FluidCompatModulesConfig.ALEXS_DRAIN_FILL_SPREAD.get());
        if (plan.isEmpty()) {
            logSkip(drainPos, () -> "no room below Drain (block below: " + describeBlockBelow(serverLevel, drainPos) + ")");
            scheduleNextCycle(serverLevel, drainPos, drainState);
            return true;
        }

        ResourceLocation machineId = machineIdOf(drainState);
        List<BlockPos> directSources = collectSourcePositions(serverLevel, source);
        int drainedLevels = 0;
        if (!directSources.isEmpty()) {
            FluidIntakeResult result = service.requestIntake(new FluidIntakeRequest(
                    serverLevel, drainPos, machineId, source.fluid(), plan.totalLevels(), directSources));
            if (!result.managed()) {
                return false;
            }
            drainedLevels = Math.max(0, result.drainedLevels());
        }

        if (drainedLevels < plan.totalLevels() && FluidCompatModulesConfig.SWEEP_ENABLED.get()) {
            FluidSweepResult swept = helper.sweep(
                    serverLevel, drainPos, machineId, source.fluid(), plan.totalLevels() - drainedLevels, drainPos.above());
            if (swept.drained()) {
                drainedLevels += swept.drainedLevels();
            }
        }

        try {
            moveFluid(serverLevel, drainPos, source.origin(), source.fluid(), plan, drainedLevels);
        } catch (RuntimeException | LinkageError error) {
            FluidCompatLog.errorThrottled("alexscaves-drain-move",
                    "Alex's Caves Drain failed placing taken fluid at " + drainPos.toShortString(), error);
        }
        scheduleNextCycle(serverLevel, drainPos, drainState);
        return true;
    }

    private static boolean handleSweepOnly(
            ServerLevel level,
            BlockState drainState,
            BlockPos drainPos,
            FiniteFluidService service,
            PumpSweepHelper helper) {
        if (!FluidCompatModulesConfig.SWEEP_ENABLED.get()) {
            return false;
        }
        FlowingFluid candidate = resolveSweepFluid(level, drainPos.above(), service, helper);
        if (candidate == null) {
            return false;
        }

        DrainFillPlan plan = DrainFillPlan.create(level, drainPos, candidate,
                FluidCompatModulesConfig.ALEXS_DRAIN_MAX_LEVELS_PER_CYCLE.get(),
                FluidCompatModulesConfig.ALEXS_DRAIN_FILL_SPREAD.get());
        if (plan.isEmpty()) {
            logSkip(drainPos, () -> "no room below Drain while sweeping");
            scheduleNextCycle(level, drainPos, drainState);
            return true;
        }

        FluidSweepResult swept = helper.sweep(
                level, drainPos, machineIdOf(drainState), candidate, plan.totalLevels(), drainPos.above());
        if (swept.drained()) {
            FlowingFluid drainedFluid = swept.matchedFluid() instanceof FlowingFluid f ? f : candidate;
            BlockPos restoreTarget = swept.drainedPos() != null ? swept.drainedPos() : drainPos.above();
            try {
                moveFluid(level, drainPos, restoreTarget, drainedFluid, plan, swept.drainedLevels());
            } catch (RuntimeException | LinkageError error) {
                FluidCompatLog.errorThrottled("alexscaves-drain-move",
                        "Alex's Caves Drain failed placing swept fluid at " + drainPos.toShortString(), error);
            }
            scheduleNextCycle(level, drainPos, drainState);
            return true;
        }
        if (swept.status() == FluidSweepResult.Status.SEARCHING || swept.status() == FluidSweepResult.Status.THROTTLED) {
            scheduleNextCycle(level, drainPos, drainState);
            return true;
        }
        if (swept.shouldBackOff()) {
            helper.setLastFluid(null);
        }
        // full sweep pass found nothing: stop ticking and never fall back to non-finite drainLogic
        return true;
    }

    private static @Nullable FlowingFluid resolveSweepFluid(
            ServerLevel level, BlockPos origin, FiniteFluidService service, PumpSweepHelper helper) {
        Fluid last = helper.lastFluid();
        if (last instanceof FlowingFluid flowing && service.isFinite(flowing)) {
            return flowing;
        }
        int reach = Math.min(4, Math.max(1, FluidCompatModulesConfig.SWEEP_REACH.get()));
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        for (int r = 1; r <= reach; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    probe.set(origin.getX() + dx, origin.getY(), origin.getZ() + dz);
                    Fluid found = ThinFluidPolicy.finiteLiquidAt(level, probe, true);
                    if (found instanceof FlowingFluid flowing) {
                        helper.setLastFluid(flowing);
                        return flowing;
                    }
                }
            }
        }
        return null;
    }

    private static PumpSweepHelper helperFor(ServerLevel level, BlockPos drainPos) {
        Long2ObjectOpenHashMap<PumpSweepHelper> byPos =
                SWEEP_HELPERS.computeIfAbsent(level.dimension(), key -> new Long2ObjectOpenHashMap<>());
        long packed = drainPos.asLong();
        PumpSweepHelper existing = byPos.get(packed);
        if (existing != null) {
            return existing;
        }
        if (byPos.size() >= MAX_HELPERS_PER_LEVEL) {
            byPos.clear();
        }
        PumpSweepHelper created = new PumpSweepHelper();
        byPos.put(packed, created);
        return created;
    }

    private static Optional<FluidSource> locateFluidSource(ServerLevel level, BlockPos drainPos) {
        BlockPos above = drainPos.above();
        Optional<FluidSource> direct = readFluidSource(level, above);
        if (direct.isPresent()) {
            return direct;
        }
        if (level.getBlockState(above).getBlock() instanceof SimpleWaterloggedBlock) {
            Optional<FluidSource> besideAbove = probeAround(level, above, drainPos);
            if (besideAbove.isPresent()) {
                return besideAbove;
            }
        }
        return locateBesideSideValves(level, drainPos);
    }

    private static Optional<FluidSource> locateBesideSideValves(ServerLevel level, BlockPos drainPos) {
        for (Direction side : SIDE_DIRECTIONS) {
            BlockPos valvePos = drainPos.relative(side);
            if (!isCopperValve(level.getBlockState(valvePos))) {
                continue;
            }
            Optional<FluidSource> aroundValve = probeAround(level, valvePos, drainPos);
            if (aroundValve.isPresent()) {
                return aroundValve;
            }
        }
        return Optional.empty();
    }

    private static Optional<FluidSource> probeAround(ServerLevel level, BlockPos center, BlockPos excluded) {
        BlockPos.MutableBlockPos probed = new BlockPos.MutableBlockPos();
        for (Direction direction : VALVE_PROBE_DIRECTIONS) {
            probed.setWithOffset(center, direction);
            if (probed.equals(excluded)) {
                continue;
            }
            Optional<FluidSource> found = readFluidSource(level, probed);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    private static boolean isCopperValve(BlockState state) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return ALEXS_CAVES_NAMESPACE.equals(key.getNamespace()) && COPPER_VALVE_PATH.equals(key.getPath());
    }

    private static Optional<FluidSource> readFluidSource(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) {
            return Optional.empty();
        }
        BlockState blockState = level.getBlockState(pos);
        if (!ThinFluidPolicy.isLiquidBlockCell(blockState)) {
            return Optional.empty();
        }
        FluidState fluidState = blockState.getFluidState();
        if (fluidState.isEmpty()) {
            return Optional.empty();
        }
        Fluid normalized = ThinFluidPolicy.normalize(fluidState.getType());
        if (!(normalized instanceof FlowingFluid flowing)) {
            return Optional.empty();
        }
        return Optional.of(new FluidSource(pos.immutable(), flowing));
    }

    private static List<BlockPos> collectSourcePositions(ServerLevel level, FluidSource source) {
        BlockPos.MutableBlockPos cursor = source.origin().mutable();
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        int maxY = level.getMaxBuildHeight() - 1;
        while (cursor.getY() < maxY) {
            probe.set(cursor.getX(), cursor.getY() + 1, cursor.getZ());
            if (!level.hasChunkAt(probe)) {
                break;
            }
            BlockState aboveState = level.getBlockState(probe);
            if (!ThinFluidPolicy.isLiquidBlockCell(aboveState)) {
                break;
            }
            FluidState aboveFluid = aboveState.getFluidState();
            if (aboveFluid.isEmpty() || !ThinFluidPolicy.matchesFluid(aboveFluid, source.fluid())) {
                break;
            }
            cursor.setY(probe.getY());
        }
        List<BlockPos> sources = new ArrayList<>(2);
        BlockPos top = cursor.immutable();
        if (ThinFluidPolicy.isLiquidBlockCell(level.getBlockState(top))) {
            sources.add(top);
        }
        if (!source.origin().equals(top) && ThinFluidPolicy.isLiquidBlockCell(level.getBlockState(source.origin()))) {
            sources.add(source.origin());
        }
        return sources;
    }

    private static void moveFluid(
            ServerLevel level,
            BlockPos drainPos,
            BlockPos sourceOrigin,
            FlowingFluid fluid,
            DrainFillPlan plan,
            int drainedLevels) {
        if (drainedLevels <= 0) {
            logSkip(drainPos, () -> "finite-fluid backend removed 0 level(s)");
            return;
        }
        boolean playEffects = FluidCompatModulesConfig.ALEXS_DRAIN_WORLD_EFFECTS.get();
        if (playEffects) {
            DrainWorldEffects.play(DrainWorldEffects.FLUID_TAKEN, drainPos);
        }
        int placedLevels = plan.apply(level, fluid, drainedLevels);
        int leftover = drainedLevels - placedLevels;
        if (leftover > 0) {
            // TOCTOU fallback: re-plan once below, then restore any unplaceable remainder to sourceOrigin
            DrainFillPlan retryPlan = DrainFillPlan.create(level, drainPos, fluid, leftover,
                    FluidCompatModulesConfig.ALEXS_DRAIN_FILL_SPREAD.get());
            if (!retryPlan.isEmpty()) {
                int retryPlaced = retryPlan.apply(level, fluid, leftover);
                placedLevels += retryPlaced;
                leftover -= retryPlaced;
            }
            if (leftover > 0) {
                int restored = DrainFillPlan.restoreLevels(level, sourceOrigin, fluid, leftover);
                int lost = leftover - restored;
                if (lost > 0) {
                    FluidCompatLog.warn("[alexscaves] Drain at {} could not restore {} unplaceable level(s) after TOCTOU change",
                            drainPos.toShortString(), lost);
                }
            }
        }
        if (playEffects && placedLevels > 0) {
            DrainWorldEffects.play(DrainWorldEffects.FLUID_RELEASED, drainPos);
        }
        if (FluidCompatLog.isDetailLoggingActive()) {
            FluidCompatLog.debugThrottled("alexscaves-drain-" + drainPos.asLong(),
                    "[alexscaves] Drain at {} moved: drained={} placed={}",
                    drainPos.toShortString(), drainedLevels, placedLevels);
        }
    }

    private static void scheduleNextCycle(ServerLevel level, BlockPos drainPos, BlockState drainState) {
        level.scheduleTick(drainPos, drainState.getBlock(), FluidCompatModulesConfig.ALEXS_DRAIN_INTERVAL_TICKS.get());
    }

    private static void logSkip(BlockPos drainPos, Supplier<String> reason) {
        if (!FluidCompatLog.isDetailLoggingActive()) {
            return;
        }
        FluidCompatLog.debugThrottled("alexscaves-drain-skip-" + drainPos.asLong(),
                "[alexscaves] Drain at {}: {}", drainPos.toShortString(), reason.get());
    }

    private static String describeBlockBelow(ServerLevel level, BlockPos drainPos) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(level.getBlockState(drainPos.below()).getBlock());
        return key != null ? key.toString() : "unknown";
    }

    private static ResourceLocation machineIdOf(BlockState drainState) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(drainState.getBlock());
        return key != null ? key : FALLBACK_MACHINE_ID;
    }
}
