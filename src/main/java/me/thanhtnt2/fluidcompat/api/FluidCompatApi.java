package me.thanhtnt2.fluidcompat.api;

import me.thanhtnt2.fluidcompat.api.sweep.FluidSweepService;

public final class FluidCompatApi {

    public static final String MOD_ID = "fluidcompat";
    public static final int API_VERSION = 2;
    public static final int LEVELS_PER_BUCKET = 8;
    public static final int MILLIBUCKETS_PER_LEVEL = 1000 / LEVELS_PER_BUCKET;

    private static volatile FiniteFluidService service;
    private static volatile FluidSweepService sweepService;

    private FluidCompatApi() {
    }

    public static FiniteFluidService service() {
        FiniteFluidService current = service;
        if (current == null) {
            throw new IllegalStateException("Fluid Compat API was used before common setup finished");
        }
        return current;
    }

    public static FluidSweepService sweeps() {
        FluidSweepService current = sweepService;
        if (current == null) {
            throw new IllegalStateException("Fluid Compat API was used before common setup finished");
        }
        return current;
    }

    public static boolean isReady() {
        return service != null && sweepService != null;
    }

    public static void bind(FiniteFluidService newService) {
        if (service != null) {
            throw new IllegalStateException("Fluid Compat API is already bound");
        }
        service = newService;
    }

    public static void bindSweeps(FluidSweepService newService) {
        if (sweepService != null) {
            throw new IllegalStateException("Fluid Compat sweep API is already bound");
        }
        sweepService = newService;
    }
}
