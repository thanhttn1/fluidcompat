package me.thanhtnt2.fluidcompat.core;

import java.util.Optional;

import me.thanhtnt2.fluidcompat.api.DrainBackend;
import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.core.backend.FlowingFluidsDrainBackend;
import net.neoforged.fml.ModList;
import traben.flowing_fluids.api.FlowingFluidsAPI;

public final class OptionalBackends {

    public static final String FLOWING_FLUIDS_MOD_ID = "flowing_fluids";

    private OptionalBackends() {
    }

    public static boolean isFlowingFluidsLoaded() {
        return ModList.get().isLoaded(FLOWING_FLUIDS_MOD_ID);
    }

    static Optional<DrainBackend> createFlowingFluidsBackend() {
        if (!isFlowingFluidsLoaded()) {
            return Optional.empty();
        }
        return Optional.of(new FlowingFluidsDrainBackend());
    }

    // nested holder keeps FF classes out of OptionalBackends when FF is absent
    public static final class FlowingFluids {

        private static volatile FlowingFluidsAPI cached;

        private FlowingFluids() {
        }

        public static FlowingFluidsAPI api() {
            FlowingFluidsAPI current = cached;
            if (current == null) {
                synchronized (FlowingFluids.class) {
                    current = cached;
                    if (current == null) {
                        current = FlowingFluidsAPI.getInstance(FluidCompatApi.MOD_ID);
                        cached = current;
                    }
                }
            }
            return current;
        }
    }
}
