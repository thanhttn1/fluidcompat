package me.thanhtnt2.fluidcompat.core;

import java.util.List;
import java.util.Optional;

import me.thanhtnt2.fluidcompat.api.DrainBackend;
import me.thanhtnt2.fluidcompat.api.DrainBackendRegistry;
import me.thanhtnt2.fluidcompat.api.FiniteFluidService;
import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.api.FluidCompatTags;
import me.thanhtnt2.fluidcompat.api.FluidIntakeRequest;
import me.thanhtnt2.fluidcompat.api.FluidIntakeResult;
import me.thanhtnt2.fluidcompat.api.event.FluidIntakeEvent;
import me.thanhtnt2.fluidcompat.config.BackendPreference;
import me.thanhtnt2.fluidcompat.config.FluidCompatConfig;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.NeoForge;

public final class FiniteFluidServiceImpl implements FiniteFluidService {

    @Override
    public boolean isFinite(Fluid fluid) {
        if (fluid == null || !FluidCompatConfig.ENABLE_FINITE_FLUIDS.get()) {
            return false;
        }
        Fluid source = ThinFluidPolicy.normalize(fluid);
        if (source == null) {
            return false;
        }
        if (source.is(FluidTags.WATER)) {
            return FluidCompatConfig.FINITE_WATER.get();
        }
        if (source.is(FluidTags.LAVA)) {
            return FluidCompatConfig.FINITE_LAVA.get();
        }
        return (source.is(FluidCompatTags.MANAGED_FLUIDS) || fluid.is(FluidCompatTags.MANAGED_FLUIDS))
                && FluidCompatConfig.FINITE_TAGGED_FLUIDS.get();
    }

    @Override
    public FluidIntakeResult requestIntake(FluidIntakeRequest request) {
        Fluid fluid = ThinFluidPolicy.normalize(request.fluid());
        if (!isFinite(fluid)) {
            return FluidIntakeResult.unmanaged(request.requestedLevels());
        }

        FluidIntakeEvent.Pre preEvent = new FluidIntakeEvent.Pre(request);
        NeoForge.EVENT_BUS.post(preEvent);
        if (preEvent.isCanceled()) {
            return FluidIntakeResult.unmanaged(request.requestedLevels());
        }

        Optional<DrainBackend> backend = activeBackendFor(request.level(), fluid);
        if (backend.isEmpty()) {
            return FluidIntakeResult.unmanaged(request.requestedLevels());
        }

        int levelsToDrain = preEvent.getRequestedLevels();
        int drainedLevels = drainAcrossSources(backend.get(), request, fluid, levelsToDrain);
        FluidIntakeResult result = new FluidIntakeResult(levelsToDrain, drainedLevels, true);
        NeoForge.EVENT_BUS.post(new FluidIntakeEvent.Post(request, result));
        return result;
    }

    @Override
    public Optional<DrainBackend> activeBackendFor(ServerLevel level, Fluid fluid) {
        Fluid target = ThinFluidPolicy.normalize(fluid);
        if (target == null) {
            return Optional.empty();
        }
        BackendPreference preference = FluidCompatConfig.BACKEND_PREFERENCE.get();
        for (DrainBackend backend : DrainBackendRegistry.snapshot()) {
            if (preference.accepts(backend.id()) && backend.supports(level, target)) {
                return Optional.of(backend);
            }
        }
        return Optional.empty();
    }

    @Override
    public int probeAvailable(ServerLevel level, Fluid fluid, List<BlockPos> sourcePositions, int maxLevels) {
        if (maxLevels <= 0 || sourcePositions.isEmpty()) {
            return 0;
        }
        Fluid target = ThinFluidPolicy.normalize(fluid);
        if (target == null || !isFinite(target)) {
            return 0;
        }
        Optional<DrainBackend> backend = activeBackendFor(level, target);
        if (backend.isEmpty()) {
            return 0;
        }
        int probed = backend.get().probeAvailable(level, sourcePositions, target, maxLevels);
        return Math.max(0, Math.min(probed, maxLevels));
    }

    private int drainAcrossSources(DrainBackend backend, FluidIntakeRequest request, Fluid fluid, int levelsToDrain) {
        int drainedTotal = 0;
        for (BlockPos sourcePos : request.sourcePositions()) {
            int remaining = levelsToDrain - drainedTotal;
            if (remaining <= 0) {
                break;
            }
            int removed = Math.max(0, backend.drain(request.level(), sourcePos, fluid, remaining));
            // allow up to 1 full atomic bucket (8 levels) on sub-bucket requests so vanilla/lava drains aren't voided
            int cap = Math.max(remaining, FluidCompatApi.LEVELS_PER_BUCKET);
            drainedTotal += Math.min(removed, cap);
        }
        return drainedTotal;
    }
}
