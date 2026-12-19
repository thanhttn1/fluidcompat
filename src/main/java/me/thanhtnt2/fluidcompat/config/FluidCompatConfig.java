package me.thanhtnt2.fluidcompat.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class FluidCompatConfig {

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ENABLE_FINITE_FLUIDS;
    public static final ModConfigSpec.EnumValue<BackendPreference> BACKEND_PREFERENCE;
    public static final ModConfigSpec.BooleanValue FINITE_WATER;
    public static final ModConfigSpec.BooleanValue FINITE_LAVA;
    public static final ModConfigSpec.BooleanValue FINITE_TAGGED_FLUIDS;
    public static final ModConfigSpec.IntValue DRAIN_PERCENT;
    public static final ModConfigSpec.IntValue MIN_TICKS_BETWEEN_INTAKES;

    public static final ModConfigSpec SPEC;

    static {
        BUILDER.push("general");
        ENABLE_FINITE_FLUIDS = BUILDER
                .comment("Master switch. When false every machine behaves as without Fluid Compat.")
                .define("enableFiniteFluids", true);
        BACKEND_PREFERENCE = BUILDER
                .comment("Drain backend selection. AUTO prefers Flowing Fluids when installed.")
                .defineEnum("backendPreference", BackendPreference.AUTO);
        BUILDER.pop();

        BUILDER.push("fluids");
        FINITE_WATER = BUILDER
                .comment("Pumps drain water from the world instead of generating it.")
                .define("finiteWater", true);
        FINITE_LAVA = BUILDER
                .comment("Pumps drain lava from the world instead of generating it.")
                .define("finiteLava", true);
        FINITE_TAGGED_FLUIDS = BUILDER
                .comment("Treat fluids in tag fluidcompat:managed_fluids as finite.")
                .define("finiteTaggedFluids", true);
        BUILDER.pop();

        BUILDER.push("pumps");
        DRAIN_PERCENT = BUILDER
                .comment("World fluid consumed per unit pumped (100 = 1:1, 50 = half cost, 200 = double cost).")
                .defineInRange("drainPercent", 100, 1, 1000);
        MIN_TICKS_BETWEEN_INTAKES = BUILDER
                .comment("Minimum ticks between two drains of the same pump. 0 = no extra limit.")
                .defineInRange("minTicksBetweenIntakes", 0, 0, 72000);
        BUILDER.pop();

        SPEC = BUILDER.build();
    }

    private FluidCompatConfig() {
    }
}
