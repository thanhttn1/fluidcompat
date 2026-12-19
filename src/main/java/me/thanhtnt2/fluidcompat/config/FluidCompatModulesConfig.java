package me.thanhtnt2.fluidcompat.config;

import java.util.List;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class FluidCompatModulesConfig {

    private static final List<String> DEFAULT_PASSABLE_BLOCK_CLASSES = List.of(
            "aztech.modern_industrialization.pipes.impl.PipeBlock",
            "dev.technici4n.moderndynamics.pipe.PipeBlock",
            "mcjty.xnet.modules.cables.blocks.GenericCableBlock",
            "com.refinedmods.refinedstorage.common.networking.CableBlock",
            "com.refinedmods.refinedstorage.common.support.AbstractDirectionalCableBlock",
            "mekanism.common.block.transmitter.BlockTransmitter",
            "com.jambonbeurre78.mdg.pipe.FluidPipeBlock",
            "earth.terrarium.adastra.common.blocks.pipes.PipeBlock");

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue COMPAT_ENABLED;

    public static final ModConfigSpec.BooleanValue FF_PATCHES_DISABLED;
    public static final ModConfigSpec.BooleanValue FF_FAST_INTERACTION_CHECKS;

    public static final ModConfigSpec.BooleanValue LOG_FILE_ENABLED;
    public static final ModConfigSpec.BooleanValue LOG_VERBOSE;
    public static final ModConfigSpec.BooleanValue LOG_DEBUG_MODE;
    public static final ModConfigSpec.IntValue LOG_VERBOSE_THROTTLE_MS;

    public static final ModConfigSpec.BooleanValue ELECTRIC_PUMP_ENABLED;
    public static final ModConfigSpec.BooleanValue ELECTRIC_PUMP_WATER;
    public static final ModConfigSpec.BooleanValue ELECTRIC_PUMP_LAVA;
    public static final ModConfigSpec.BooleanValue ELECTRIC_PUMP_TAGGED_FLUIDS;
    public static final ModConfigSpec.BooleanValue ELECTRIC_PUMP_DRAIN_THIN_WATER;
    public static final ModConfigSpec.BooleanValue ELECTRIC_PUMP_PLENISHER_REFUND_THIN;

    public static final ModConfigSpec.BooleanValue SEAWATER_PUMP_ENABLED;
    public static final ModConfigSpec.IntValue SEAWATER_DRAIN_PERCENT;
    public static final ModConfigSpec.IntValue SEAWATER_MIN_TICKS_BETWEEN_INTAKES;
    public static final ModConfigSpec.EnumValue<ShortfallBehavior> SEAWATER_SHORTFALL;
    public static final ModConfigSpec.BooleanValue SEAWATER_DRAIN_THIN_WATER;

    public static final ModConfigSpec.BooleanValue MI_PUMP_DRAIN_THIN_WATER;

    public static final ModConfigSpec.BooleanValue IE_PUMP_FINITE;
    public static final ModConfigSpec.BooleanValue IE_PUMP_NO_COBBLE;
    public static final ModConfigSpec.BooleanValue IE_PUMP_DRAIN_THIN;

    public static final ModConfigSpec.BooleanValue MDG_PUMPS_ENABLED;
    public static final ModConfigSpec.BooleanValue MDG_PUMPS_DRAIN_THIN_WATER;
    public static final ModConfigSpec.BooleanValue MDG_FINITE_LIFT_PUMP;

    public static final ModConfigSpec.BooleanValue GTCEU_PUMP_ENABLED;
    public static final ModConfigSpec.BooleanValue GTCEU_PUMP_DRAIN_LEFTOVERS;

    public static final ModConfigSpec.BooleanValue ADASTRA_PUMP_ENABLED;
    public static final ModConfigSpec.BooleanValue ADASTRA_PUMP_DRAIN_THIN_WATER;

    public static final ModConfigSpec.BooleanValue SWEEP_ENABLED;
    public static final ModConfigSpec.IntValue SWEEP_MAX_PER_TICK;
    public static final ModConfigSpec.IntValue SWEEP_MAX_MICROS_PER_TICK;
    public static final ModConfigSpec.IntValue SWEEP_EMERGENCY_MSPT;
    public static final ModConfigSpec.IntValue SWEEP_TRIP_COOLDOWN_SECONDS;
    public static final ModConfigSpec.IntValue SWEEP_MAX_TRIPS_PER_SESSION;
    public static final ModConfigSpec.IntValue SWEEP_IDLE_BACKOFF_MAX_CYCLES;
    public static final ModConfigSpec.IntValue SWEEP_REACH;
    public static final ModConfigSpec.IntValue SWEEP_SCAN_CELLS_PER_CALL;

    public static final ModConfigSpec.BooleanValue ENDERIO_ENABLED;
    public static final ModConfigSpec.BooleanValue ENDERIO_CONDUITS_AS_PIPES;
    public static final ModConfigSpec.BooleanValue ENDERIO_DRAIN_THIN_WATER;
    public static final ModConfigSpec.BooleanValue ENDERIO_NIARD_REFUND;

    public static final ModConfigSpec.BooleanValue ALEXS_DRAIN_ENABLED;
    public static final ModConfigSpec.IntValue ALEXS_DRAIN_MAX_LEVELS_PER_CYCLE;
    public static final ModConfigSpec.IntValue ALEXS_DRAIN_INTERVAL_TICKS;
    public static final ModConfigSpec.IntValue ALEXS_DRAIN_FILL_SPREAD;
    public static final ModConfigSpec.BooleanValue ALEXS_DRAIN_WORLD_EFFECTS;

    public static final ModConfigSpec.BooleanValue AUTO_BALANCED_ENABLED;
    public static final ModConfigSpec.BooleanValue AUTO_BALANCED_FOLLOW_FLOWING_FLUIDS;
    public static final ModConfigSpec.IntValue AUTO_BALANCED_TARGET_MSPT;
    public static final ModConfigSpec.IntValue AUTO_BALANCED_MAX_SLOWDOWN;

    public static final ModConfigSpec.BooleanValue CREATE_ENABLED;
    public static final ModConfigSpec.BooleanValue CREATE_EXCLUDE_BLOCKS;
    public static final ModConfigSpec.BooleanValue CREATE_ALLOW_OPEN_PIPE_THIN_WATER;

    public static final ModConfigSpec.BooleanValue PNC_PICKUP_ENABLED;
    public static final ModConfigSpec.BooleanValue PNC_LEFTOVER_WATER;
    public static final ModConfigSpec.BooleanValue PNC_LEFTOVER_WITHOUT_UPGRADE;
    public static final ModConfigSpec.BooleanValue PNC_LEFTOVER_NEEDS_OUTPUT;
    public static final ModConfigSpec.BooleanValue PNC_GAS_LIFT_THIN_WATER;
    public static final ModConfigSpec.IntValue PNC_EMPTY_RETRY_TICKS;
    public static final ModConfigSpec.BooleanValue PNC_GUI_BUTTON;

    public static final ModConfigSpec.BooleanValue FLUIDLOGGED_ENABLED;
    public static final ModConfigSpec.BooleanValue FLUIDLOGGED_SYNC_BRIDGE;
    public static final ModConfigSpec.BooleanValue FLUIDLOGGED_ACCEPT_DUPLICATION_RISK;
    public static final ModConfigSpec.BooleanValue FLUIDLOGGED_FLUIDLOGGABLE;
    public static final ModConfigSpec.BooleanValue FLUIDLOGGED_PERMEABLE;
    public static final ModConfigSpec.BooleanValue FLUIDLOGGED_SHAPE_INDEPENDENT;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> FLUIDLOGGED_BLOCK_CLASSES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> FLUIDLOGGED_EXTRA_BLOCKS;

    public static final ModConfigSpec.BooleanValue FF_PIPES_ENABLED;
    public static final ModConfigSpec.BooleanValue FF_PIPES_NON_DISPLACERS;
    public static final ModConfigSpec.EnumValue<WaterlogFlowOverride> FF_PIPES_WATERLOG_MODE;
    public static final ModConfigSpec.BooleanValue FF_PIPES_ALLOW_EXPERIMENTAL_MODES;
    public static final ModConfigSpec.BooleanValue FF_PIPES_CLEAN_ORPHAN_WATER;
    public static final ModConfigSpec.IntValue FF_PIPES_CLEANUP_INTERVAL_TICKS;
    public static final ModConfigSpec.IntValue FF_PIPES_CLEANUP_CHUNK_RADIUS;

    public static final ModConfigSpec.BooleanValue HYDRO_VOXEL_ENABLED;
    public static final ModConfigSpec.EnumValue<HydroVoxelMode> HYDRO_VOXEL_MODE;
    public static final ModConfigSpec.IntValue HYDRO_VOXEL_MAX_HOP_DISTANCE;
    public static final ModConfigSpec.DoubleValue HYDRO_VOXEL_MIN_FACE_APERTURE;
    public static final ModConfigSpec.DoubleValue HYDRO_VOXEL_MIN_VOID_FRACTION;
    public static final ModConfigSpec.BooleanValue HYDRO_VOXEL_POROUS_PUMP_SUCTION;
    public static final ModConfigSpec.BooleanValue HYDRO_VOXEL_WAKE_ON_APERTURE_CHANGE;
    public static final ModConfigSpec.IntValue HYDRO_VOXEL_MAX_CACHED_SHAPES;
    public static final ModConfigSpec.IntValue HYDRO_VOXEL_MAX_SHAPE_ANALYSES_PER_TICK;

    public static final ModConfigSpec SPEC;

    static {
        BUILDER.push("general");
        COMPAT_ENABLED = BUILDER
                .comment("Master switch for optional compat modules.")
                .define("compatEnabled", true);
        BUILDER.pop();

        BUILDER.push("logging");
        LOG_FILE_ENABLED = BUILDER
                .comment("Write logs/fluidcompat.log in the game folder.")
                .define("fileEnabled", true);
        LOG_VERBOSE = BUILDER
                .comment("Log fluid intakes (throttled).")
                .define("verbose", false);
        LOG_DEBUG_MODE = BUILDER
                .comment("Log startup snapshot, unthrottled intakes and pipe updates. Needs restart for pipe tracer.")
                .define("debugMode", false);
        LOG_VERBOSE_THROTTLE_MS = BUILDER
                .comment("Minimum milliseconds between verbose lines for the same key.")
                .defineInRange("verboseThrottleMillis", 1000, 0, 600000);
        BUILDER.pop();

        BUILDER.push("auto_balanced");
        AUTO_BALANCED_ENABLED = BUILDER
                .comment("Stretch periodic housekeeping intervals when server MSPT exceeds target.")
                .define("enabled", true);
        AUTO_BALANCED_FOLLOW_FLOWING_FLUIDS = BUILDER
                .comment("Follow Flowing Fluids' MSPT target when its autoPerformanceMode is active.")
                .define("followFlowingFluidsTarget", true);
        AUTO_BALANCED_TARGET_MSPT = BUILDER
                .comment("Target MSPT threshold when Flowing Fluids target is not used.")
                .defineInRange("targetMillisPerTick", 45, 10, 100);
        AUTO_BALANCED_MAX_SLOWDOWN = BUILDER
                .comment("Maximum interval slowdown multiplier.")
                .defineInRange("maxSlowdown", 8, 1, 32);
        BUILDER.pop();

        BUILDER.push("create");
        CREATE_ENABLED = BUILDER
                .comment("Check Create + Flowing Fluids integration at startup.")
                .define("enabled", true);
        CREATE_EXCLUDE_BLOCKS = BUILDER
                .comment("Keep Create blocks out of Fluid Compat pipe rules so Flowing Fluids handles them.")
                .define("excludeCreateBlocks", true);
        CREATE_ALLOW_OPEN_PIPE_THIN_WATER = BUILDER
                .comment("Opt-in: allow Create OpenEndedPipe to pull remaining thin fluid layers (1..7 levels).")
                .define("allowOpenPipeThinWater", false);
        BUILDER.pop();

        BUILDER.push("mekanism_electric_pump");
        ELECTRIC_PUMP_ENABLED = BUILDER
                .comment("Force Mekanism Electric Pump to drain finite fluid blocks instead of duplicating them.")
                .define("enabled", true);
        ELECTRIC_PUMP_WATER = BUILDER
                .comment("Apply to water (requires fluids.finiteWater).")
                .define("water", true);
        ELECTRIC_PUMP_LAVA = BUILDER
                .comment("Apply to lava (requires fluids.finiteLava).")
                .define("lava", true);
        ELECTRIC_PUMP_TAGGED_FLUIDS = BUILDER
                .comment("Apply to fluids in tag fluidcompat:managed_fluids.")
                .define("taggedFluids", true);
        ELECTRIC_PUMP_DRAIN_THIN_WATER = BUILDER
                .comment("Allow Mekanism Electric Pump to drain thin Flowing Fluids layers and sweep leftovers.")
                .define("drainThinWater", true);
        ELECTRIC_PUMP_PLENISHER_REFUND_THIN = BUILDER
                .comment("Refund thin layer levels already present when Mekanism Fluidic Plenisher places a source block.")
                .define("plenisherRefundThinLayers", true);
        BUILDER.pop();

        BUILDER.push("mekanism_elements_seawater_pump");
        SEAWATER_PUMP_ENABLED = BUILDER
                .comment("Charge the world for water consumed by the Mekanism Elements Seawater Pump.")
                .define("enabled", true);
        SEAWATER_DRAIN_PERCENT = BUILDER
                .comment("World water consumed per unit of seawater produced (100 = 1:1).")
                .defineInRange("drainPercent", 100, 1, 1000);
        SEAWATER_MIN_TICKS_BETWEEN_INTAKES = BUILDER
                .comment("Minimum ticks between drains for the same Seawater Pump.")
                .defineInRange("minTicksBetweenIntakes", 0, 0, 72000);
        SEAWATER_SHORTFALL = BUILDER
                .comment("Behavior when world cannot pay a full cycle: SCALE_DOWN or STOP.")
                .defineEnum("shortfallBehavior", ShortfallBehavior.SCALE_DOWN);
        SEAWATER_DRAIN_THIN_WATER = BUILDER
                .comment("Allow Seawater Pump to drain thin Flowing Fluids layers and sweep leftovers.")
                .define("drainThinWater", true);
        BUILDER.pop();

        BUILDER.push("gtceu_pump");
        GTCEU_PUMP_ENABLED = BUILDER
                .comment("Enable GregTech CEu Modern Pump thin-fluid sweep integration.")
                .define("enabled", true);
        GTCEU_PUMP_DRAIN_LEFTOVERS = BUILDER
                .comment("Sweep thin leftover layers around the pump head when no full source remains.")
                .define("drainLeftovers", true);
        BUILDER.pop();

        BUILDER.push("ad_astra_water_pump");
        ADASTRA_PUMP_ENABLED = BUILDER
                .comment("Charge the world for water produced by the Ad Astra Water Pump.")
                .define("enabled", true);
        ADASTRA_PUMP_DRAIN_THIN_WATER = BUILDER
                .comment("Allow Ad Astra Water Pump to drain thin Flowing Fluids layers and sweep leftovers.")
                .define("drainThinWater", true);
        BUILDER.pop();

        BUILDER.push("pneumaticcraft_pickup");
        PNC_PICKUP_ENABLED = BUILDER
                .comment("Prevent PneumaticCraft Liquid Hopper and Gas Lift from leaving infinite water sources.")
                .define("enabled", true);
        PNC_LEFTOVER_WATER = BUILDER
                .comment("Allow Liquid Hopper to drain thin leftover fluid layers.")
                .define("liquidHopperLeftoverWater", true);
        PNC_LEFTOVER_WITHOUT_UPGRADE = BUILDER
                .comment("Allow Liquid Hopper thin-fluid drain without a Dispenser Upgrade.")
                .define("liquidHopperLeftoverWithoutUpgrade", false);
        PNC_LEFTOVER_NEEDS_OUTPUT = BUILDER
                .comment("Only drain leftover fluid while the Liquid Hopper's output side has a valid receiver.")
                .define("liquidHopperLeftoverNeedsOutput", false);
        PNC_GAS_LIFT_THIN_WATER = BUILDER
                .comment("Allow PneumaticCraft Gas Lift to drain thin leftover fluid layers.")
                .define("gasLiftThinWater", true);
        PNC_EMPTY_RETRY_TICKS = BUILDER
                .comment("Idle retry interval in ticks when a hopper finds no fluid.")
                .defineInRange("emptyRetryTicks", 20, 1, 1200);
        PNC_GUI_BUTTON = BUILDER
                .comment("Show the Fluid Compat toggle button in the Liquid Hopper GUI.")
                .define("guiButton", true);
        BUILDER.pop();

        BUILDER.push("fluidlogged_pipes");
        FLUIDLOGGED_ENABLED = BUILDER
                .comment("Enable Fluidlogged pipe compatibility. Needs restart for addon registration.")
                .define("enabled", true);
        FLUIDLOGGED_SYNC_BRIDGE = BUILDER
                .comment("Synchronize Flowing Fluids removals with Fluidlogged side-channel storage to prevent pipe water duplication.")
                .define("syncBridge", true);
        FLUIDLOGGED_ACCEPT_DUPLICATION_RISK = BUILDER
                .comment("Register the Fluidlogged passable-pipes addon. Keep false unless you want extra non-container pipes fluidloggable.")
                .define("acceptDuplicationRisk", false);
        FLUIDLOGGED_FLUIDLOGGABLE = BUILDER
                .comment("Mark configured pipes as fluidloggable when the addon is registered.")
                .define("makeFluidloggable", true);
        FLUIDLOGGED_PERMEABLE = BUILDER
                .comment("Mark configured pipes as fluid permeable when the addon is registered.")
                .define("makePermeable", true);
        FLUIDLOGGED_SHAPE_INDEPENDENT = BUILDER
                .comment("Use shape-independent permeability when the addon is registered.")
                .define("shapeIndependent", true);
        FLUIDLOGGED_BLOCK_CLASSES = BUILDER
                .comment("Fully qualified Java class names matched as pipes.")
                .defineListAllowEmpty("blockClasses", DEFAULT_PASSABLE_BLOCK_CLASSES, () -> "",
                        FluidCompatModulesConfig::isNonBlankString);
        FLUIDLOGGED_EXTRA_BLOCKS = BUILDER
                .comment("Extra block ids (\"modid:block\") or block tags (\"#modid:tag\").")
                .defineListAllowEmpty("extraBlocks", List.of(), () -> "",
                        FluidCompatModulesConfig::isNonBlankString);
        BUILDER.pop();

        BUILDER.push("flowing_fluids_pipes");
        FF_PIPES_ENABLED = BUILDER
                .comment("Apply Flowing Fluids pipe rules using the shared pipe block list.")
                .define("enabled", true);
        FF_PIPES_NON_DISPLACERS = BUILDER
                .comment("Register pipes as non-displacers with Flowing Fluids.")
                .define("registerAsNonDisplacers", true);
        FF_PIPES_WATERLOG_MODE = BUILDER
                .comment("Override Flowing Fluids waterlog flow mode in memory at server start (IGNORE, KEEP_FLOWING_FLUIDS_SETTING, IN_AND_OUT, etc.).")
                .defineEnum("waterlogFlowMode", WaterlogFlowOverride.IGNORE);
        FF_PIPES_ALLOW_EXPERIMENTAL_MODES = BUILDER
                .comment("Allow waterlogFlowMode values other than IGNORE and KEEP_FLOWING_FLUIDS_SETTING.")
                .define("allowExperimentalWaterlogModes", false);
        FF_PIPES_CLEAN_ORPHAN_WATER = BUILDER
                .comment("Remove stuck water left inside pipes once surrounding non-pipe cells are dry.")
                .define("cleanOrphanPipeWater", true);
        FF_PIPES_CLEANUP_INTERVAL_TICKS = BUILDER
                .comment("Ticks between orphan pipe cleanup passes.")
                .defineInRange("cleanupIntervalTicks", 40, 5, 1200);
        FF_PIPES_CLEANUP_CHUNK_RADIUS = BUILDER
                .comment("Chunk radius around players scanned for orphan pipe water.")
                .defineInRange("cleanupChunkRadius", 4, 1, 16);
        BUILDER.pop();

        BUILDER.push("modern_industrialization_pumps");
        MI_PUMP_DRAIN_THIN_WATER = BUILDER
                .comment("Allow Modern Industrialization water pumps to drain thin water layers and sweep leftovers.")
                .define("drainThinWater", true);
        BUILDER.pop();

        BUILDER.push("immersive_engineering");
        IE_PUMP_FINITE = BUILDER
                .comment("Make Immersive Engineering Fluid Pump drain finite fluids instead of generating them.")
                .define("finitePump", true);
        IE_PUMP_NO_COBBLE = BUILDER
                .comment("Skip cobblestone replacement for finite fluids.")
                .define("noCobbleForFiniteFluids", true);
        IE_PUMP_DRAIN_THIN = BUILDER
                .comment("Allow Immersive Engineering Fluid Pump to drain thin fluid layers.")
                .define("drainThinFluids", true);
        BUILDER.pop();

        BUILDER.push("mekanism_diesel_generators");
        MDG_PUMPS_ENABLED = BUILDER
                .comment("Charge the world for water pumped by Mekanism Diesel Generators pumps.")
                .define("enabled", true);
        MDG_PUMPS_DRAIN_THIN_WATER = BUILDER
                .comment("Allow MDG Shaft, Inline, and End-Suction pumps to drain thin water layers and sweep leftovers.")
                .define("drainThinWater", true);
        MDG_FINITE_LIFT_PUMP = BUILDER
                .comment("Charge the world for seawater generated by the MDG Offshore Lift Pump.")
                .define("finiteLiftPump", true);
        BUILDER.pop();

        BUILDER.push("enderio");
        ENDERIO_ENABLED = BUILDER
                .comment("Enable Ender IO Drain and Niard integration.")
                .define("enabled", true);
        ENDERIO_CONDUITS_AS_PIPES = BUILDER
                .comment("Add Ender IO conduit bundles to the pipe block list (needs restart).")
                .define("conduitBundlesAsPipes", true);
        ENDERIO_DRAIN_THIN_WATER = BUILDER
                .comment("Allow Ender IO Drain to drain thin fluid layers and sweep leftovers.")
                .define("drainThinFluids", true);
        ENDERIO_NIARD_REFUND = BUILDER
                .comment("Refund thin layer levels replaced by the Ender IO Niard.")
                .define("niardRefundReplacedLevels", true);
        BUILDER.pop();

        BUILDER.push("alexscaves_drain");
        ALEXS_DRAIN_ENABLED = BUILDER
                .comment("Make Alex's Caves Drain move finite fluids level-by-level without duplication.")
                .define("enabled", true);
        ALEXS_DRAIN_MAX_LEVELS_PER_CYCLE = BUILDER
                .comment("Max fluid levels moved per Drain cycle (512 = 64 buckets).")
                .defineInRange("maxLevelsPerCycle", 512, 8, 8192);
        ALEXS_DRAIN_INTERVAL_TICKS = BUILDER
                .comment("Ticks between cycles of an active Drain.")
                .defineInRange("intervalTicks", 20, 5, 200);
        ALEXS_DRAIN_FILL_SPREAD = BUILDER
                .comment("Horizontal spread radius below the Drain.")
                .defineInRange("fillSpread", 10, 1, 16);
        ALEXS_DRAIN_WORLD_EFFECTS = BUILDER
                .comment("Play Alex's Caves drain sounds and particles.")
                .define("worldEffects", true);
        BUILDER.pop();

        BUILDER.push("flowing_fluid_patches");
        FF_PATCHES_DISABLED = BUILDER
                .comment("Disable Fluid Compat's Flowing Fluids bugfix patches (needs restart).")
                .define("disablePatches", false);
        FF_FAST_INTERACTION_CHECKS = BUILDER
                .comment("Skip redundant fluid interaction checks on same-LiquidBlock level updates (needs restart).")
                .define("fastInteractionChecks", true);
        BUILDER.pop();

        BUILDER.push("sweep");
        SWEEP_ENABLED = BUILDER
                .comment("Master switch for leftover thin-fluid sweeping.")
                .define("enabled", true);
        SWEEP_MAX_PER_TICK = BUILDER
                .comment("Maximum sweeps allowed per server tick across all machines.")
                .defineInRange("maxSweepsPerTick", 8, 1, 64);
        SWEEP_MAX_MICROS_PER_TICK = BUILDER
                .comment("Cost guard: average microseconds per tick above which sweeping pauses for cooldown.")
                .defineInRange("maxMicrosPerTick", 1500, 100, 20000);
        SWEEP_EMERGENCY_MSPT = BUILDER
                .comment("Server MSPT threshold above which sweeping pauses temporarily and auto-recovers after cooldown.")
                .defineInRange("emergencyMspt", 90, 51, 1000);
        SWEEP_TRIP_COOLDOWN_SECONDS = BUILDER
                .comment("Cooldown duration in seconds after a guard pause.")
                .defineInRange("tripCooldownSeconds", 30, 1, 3600);
        SWEEP_MAX_TRIPS_PER_SESSION = BUILDER
                .comment("Number of self-caused cost trips before sweeping latches off until restart.")
                .defineInRange("maxTripsPerSession", 3, 1, 100);
        SWEEP_IDLE_BACKOFF_MAX_CYCLES = BUILDER
                .comment("Max idle backoff cycles after a full sweep pass finds nothing. 0 = no backoff.")
                .defineInRange("idleBackoffMaxCycles", 4, 0, 40);
        SWEEP_REACH = BUILDER
                .comment("Horizontal reach in blocks for leftover fluid sweeps.")
                .defineInRange("reach", 8, 1, 32);
        SWEEP_SCAN_CELLS_PER_CALL = BUILDER
                .comment("Maximum ring entries scanned per sweep call.")
                .defineInRange("scanCellsPerCall", 24, 1, 256);
        BUILDER.pop();

        BUILDER.push("hydro_voxel");
        HYDRO_VOXEL_ENABLED = BUILDER
                .comment("Opt-in: enable zero-storage 3D voxel-aperture porous fluid tunneling through pipes and tagged grates.")
                .define("enabled", false);
        HYDRO_VOXEL_MODE = BUILDER
                .comment("Eligibility mode: PIPES_AND_TAGGED (safe default) or ALL_POROUS_SHAPES.")
                .defineEnum("mode", HydroVoxelMode.PIPES_AND_TAGGED);
        HYDRO_VOXEL_MAX_HOP_DISTANCE = BUILDER
                .comment("Maximum consecutive porous blocks fluid may tunnel across in one transfer.")
                .defineInRange("maxHopDistance", 4, 1, 8);
        HYDRO_VOXEL_MIN_FACE_APERTURE = BUILDER
                .comment("Minimum open face fraction [0.05..0.95] required for flow to enter/exit a face.")
                .defineInRange("minFaceAperture", 0.25D, 0.05D, 0.95D);
        HYDRO_VOXEL_MIN_VOID_FRACTION = BUILDER
                .comment("Minimum open interior volume fraction [0.05..0.95] required for a block to be porous.")
                .defineInRange("minVoidFraction", 0.25D, 0.05D, 0.95D);
        HYDRO_VOXEL_POROUS_PUMP_SUCTION = BUILDER
                .comment("Allow Flowing Fluids connected-fluid pump suction to reach across porous blocks.")
                .define("porousPumpSuction", true);
        HYDRO_VOXEL_WAKE_ON_APERTURE_CHANGE = BUILDER
                .comment("Wake adjacent fluid when neighbor updates change a porous block's aperture (e.g. facades, shutters).")
                .define("wakeOnApertureChange", true);
        HYDRO_VOXEL_MAX_CACHED_SHAPES = BUILDER
                .comment("Maximum cached VoxelShape aperture profiles (L1 + L2).")
                .defineInRange("maxCachedShapes", 4096, 64, 16384);
        HYDRO_VOXEL_MAX_SHAPE_ANALYSES_PER_TICK = BUILDER
                .comment("Maximum new VoxelShape aperture analyses permitted per server tick.")
                .defineInRange("maxShapeAnalysesPerTick", 32, 1, 512);
        BUILDER.pop();

        SPEC = BUILDER.build();
    }

    private FluidCompatModulesConfig() {
    }

    private static boolean isNonBlankString(Object value) {
        return value instanceof String text && !text.isBlank();
    }
}
