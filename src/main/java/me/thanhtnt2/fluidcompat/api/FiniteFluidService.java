package me.thanhtnt2.fluidcompat.api;

import java.util.List;
import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;

public interface FiniteFluidService {

    boolean isFinite(Fluid fluid);

    FluidIntakeResult requestIntake(FluidIntakeRequest request);

    Optional<DrainBackend> activeBackendFor(ServerLevel level, Fluid fluid);

    default int probeAvailable(ServerLevel level, Fluid fluid, List<BlockPos> sourcePositions, int maxLevels) {
        return 0;
    }
}
