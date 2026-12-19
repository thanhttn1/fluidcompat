package me.thanhtnt2.fluidcompat.client.yacl;

import java.util.ArrayList;
import java.util.List;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.LabelOption;
import dev.isxander.yacl3.api.ListOption;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionFlag;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.DoubleSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.EnumControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerFieldControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.StringControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.api.compat.CompatModuleRegistry;
import me.thanhtnt2.fluidcompat.api.compat.CompatStatus;
import me.thanhtnt2.fluidcompat.config.BackendPreference;
import me.thanhtnt2.fluidcompat.config.FluidCompatConfig;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.config.HydroVoxelMode;
import me.thanhtnt2.fluidcompat.config.ShortfallBehavior;
import me.thanhtnt2.fluidcompat.config.WaterlogFlowOverride;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class YaclConfigScreenFactory {

    private static final String KEY_PREFIX = "fluidcompat.option.";

    private YaclConfigScreenFactory() {
    }

    public static Screen create(Screen parent) {
        return YetAnotherConfigLib.createBuilder()
                .title(Component.translatable("fluidcompat.configuration.title"))
                .category(buildCoreCategory())
                .category(buildModCompatListCategory())
                .category(buildLoggingCategory())
                .save(YaclConfigScreenFactory::saveAll)
                .build()
                .generateScreen(parent);
    }

    private static ConfigCategory buildCoreCategory() {
        OptionGroup general = OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.core"))
                .option(LabelOption.create(Component.translatable("fluidcompat.notice.unofficial").withStyle(ChatFormatting.GRAY)))
                .option(toggle("enableFiniteFluids", FluidCompatConfig.ENABLE_FINITE_FLUIDS, true, false))
                .option(choice("backendPreference", FluidCompatConfig.BACKEND_PREFERENCE, BackendPreference.class, true))
                .option(toggle("finiteWater", FluidCompatConfig.FINITE_WATER, true, false))
                .option(toggle("finiteLava", FluidCompatConfig.FINITE_LAVA, true, false))
                .option(toggle("finiteTaggedFluids", FluidCompatConfig.FINITE_TAGGED_FLUIDS, true, false))
                .build();
        OptionGroup pumps = OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.core_pumps"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.core_pumps.desc")))
                .option(slider("miDrainPercent", FluidCompatConfig.DRAIN_PERCENT, 1, 1000, 5, true))
                .option(intField("miMinTicks", FluidCompatConfig.MIN_TICKS_BETWEEN_INTAKES, 0, 72000, true))
                .build();
        return ConfigCategory.createBuilder()
                .name(Component.translatable("fluidcompat.tab.core"))
                .group(general)
                .group(pumps)
                .build();
    }

    private static ConfigCategory buildModCompatListCategory() {
        boolean pipeListAvailable = isLoaded("fluidlogged") || isLoaded("flowing_fluids");
        ConfigCategory.Builder category = ConfigCategory.createBuilder()
                .name(Component.translatable("fluidcompat.tab.mod_compat_list"))
                .tooltip(Component.translatable("fluidcompat.tab.mod_compat_list.tooltip"))
                .group(buildOverviewGroup())
                .group(buildMasterGroup())
                .group(buildModernIndustrializationGroup())
                .group(buildMekanismGroup())
                .group(buildMekanismElementsGroup())
                .group(buildMekanismDieselGeneratorsGroup())
                .group(buildEnderIoGroup())
                .group(buildGtceuGroup())
                .group(buildAdAstraGroup())
                .group(buildAlexsCavesGroup())
                .group(buildImmersiveEngineeringGroup())
                .group(buildPneumaticCraftGroup())
                .group(buildCreateGroup())
                .group(buildAutoBalancedGroup())
                .group(buildSweepGroup())
                .group(buildFluidloggedGroup())
                .group(buildFlowingFluidsPipesGroup())
                .group(buildHydroVoxelGroup())
                .group(buildFlowingFluidPatchesGroup());
        category.group(textList("fluidloggedBlockClasses", FluidCompatModulesConfig.FLUIDLOGGED_BLOCK_CLASSES, pipeListAvailable));
        category.group(textList("fluidloggedExtraBlocks", FluidCompatModulesConfig.FLUIDLOGGED_EXTRA_BLOCKS, pipeListAvailable));
        return category.build();
    }

    private static ConfigCategory buildLoggingCategory() {
        OptionGroup.Builder group = OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.logging"))
                .option(toggle("logFileEnabled", FluidCompatModulesConfig.LOG_FILE_ENABLED, true, false))
                .option(toggle("logDebug", FluidCompatModulesConfig.LOG_DEBUG_MODE, true, true))
                .option(toggle("logVerbose", FluidCompatModulesConfig.LOG_VERBOSE, true, false))
                .option(intField("logThrottle", FluidCompatModulesConfig.LOG_VERBOSE_THROTTLE_MS, 0, 600000, true));
        if (FluidCompatLog.logFilePath() != null) {
            group.option(LabelOption.create(Component.literal(FluidCompatLog.logFilePath().toString()).withStyle(ChatFormatting.GRAY)));
        }
        return ConfigCategory.createBuilder()
                .name(Component.translatable("fluidcompat.tab.logging"))
                .group(group.build())
                .build();
    }

    private static OptionGroup buildOverviewGroup() {
        OptionGroup.Builder group = OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.overview"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.overview.desc")));
        for (CompatModule module : CompatModuleRegistry.snapshot()) {
            group.option(LabelOption.create(statusLine(module)));
        }
        return group.build();
    }

    private static OptionGroup buildMasterGroup() {
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.general"))
                .option(toggle("compatEnabled", FluidCompatModulesConfig.COMPAT_ENABLED, true, true))
                .build();
    }

    private static OptionGroup buildModernIndustrializationGroup() {
        boolean installed = isLoaded("modern_industrialization");
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.mi"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.mi.desc")))
                .option(toggle("miDrainThinWater", FluidCompatModulesConfig.MI_PUMP_DRAIN_THIN_WATER, installed, false))
                .build();
    }

    private static OptionGroup buildMekanismGroup() {
        boolean installed = isLoaded("mekanism");
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.mekanism"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.mekanism.desc")))
                .option(toggle("electricPumpEnabled", FluidCompatModulesConfig.ELECTRIC_PUMP_ENABLED, installed, false))
                .option(toggle("electricPumpWater", FluidCompatModulesConfig.ELECTRIC_PUMP_WATER, installed, false))
                .option(toggle("electricPumpLava", FluidCompatModulesConfig.ELECTRIC_PUMP_LAVA, installed, false))
                .option(toggle("electricPumpTagged", FluidCompatModulesConfig.ELECTRIC_PUMP_TAGGED_FLUIDS, installed, false))
                .option(toggle("electricPumpDrainThinWater", FluidCompatModulesConfig.ELECTRIC_PUMP_DRAIN_THIN_WATER, installed, false))
                .option(toggle("electricPumpPlenisherRefund", FluidCompatModulesConfig.ELECTRIC_PUMP_PLENISHER_REFUND_THIN, installed, false))
                .build();
    }

    private static OptionGroup buildMekanismElementsGroup() {
        boolean installed = isLoaded("mekanismelements");
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.mekanism_elements"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.mekanism_elements.desc")))
                .option(toggle("seawaterEnabled", FluidCompatModulesConfig.SEAWATER_PUMP_ENABLED, installed, false))
                .option(slider("seawaterDrainPercent", FluidCompatModulesConfig.SEAWATER_DRAIN_PERCENT, 1, 1000, 5, installed))
                .option(intField("seawaterMinTicks", FluidCompatModulesConfig.SEAWATER_MIN_TICKS_BETWEEN_INTAKES, 0, 72000, installed))
                .option(choice("seawaterShortfall", FluidCompatModulesConfig.SEAWATER_SHORTFALL, ShortfallBehavior.class, installed))
                .option(toggle("seawaterDrainThinWater", FluidCompatModulesConfig.SEAWATER_DRAIN_THIN_WATER, installed, false))
                .build();
    }

    private static OptionGroup buildGtceuGroup() {
        boolean installed = isLoaded("gtceu");
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.gtceu"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.gtceu.desc")))
                .option(toggle("gtceuPumpEnabled", FluidCompatModulesConfig.GTCEU_PUMP_ENABLED, installed, false))
                .option(toggle("gtceuPumpLeftovers", FluidCompatModulesConfig.GTCEU_PUMP_DRAIN_LEFTOVERS, installed, false))
                .build();
    }

    private static OptionGroup buildAdAstraGroup() {
        boolean installed = isLoaded("ad_astra");
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.adastra"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.adastra.desc")))
                .option(toggle("adastraPumpEnabled", FluidCompatModulesConfig.ADASTRA_PUMP_ENABLED, installed, false))
                .option(toggle("adastraPumpThin", FluidCompatModulesConfig.ADASTRA_PUMP_DRAIN_THIN_WATER, installed, false))
                .build();
    }

    private static OptionGroup buildSweepGroup() {
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.sweep"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.sweep.desc")))
                .option(toggle("sweepEnabled", FluidCompatModulesConfig.SWEEP_ENABLED, true, false))
                .option(slider("sweepMaxPerTick", FluidCompatModulesConfig.SWEEP_MAX_PER_TICK, 1, 64, 1, true))
                .option(intField("sweepMaxMicros", FluidCompatModulesConfig.SWEEP_MAX_MICROS_PER_TICK, 100, 20000, true))
                .option(slider("sweepEmergencyMspt", FluidCompatModulesConfig.SWEEP_EMERGENCY_MSPT, 51, 1000, 1, true))
                .option(intField("sweepTripCooldown", FluidCompatModulesConfig.SWEEP_TRIP_COOLDOWN_SECONDS, 1, 3600, true))
                .option(slider("sweepMaxTrips", FluidCompatModulesConfig.SWEEP_MAX_TRIPS_PER_SESSION, 1, 100, 1, true))
                .option(slider("sweepIdleBackoff", FluidCompatModulesConfig.SWEEP_IDLE_BACKOFF_MAX_CYCLES, 0, 40, 1, true))
                .option(slider("sweepReach", FluidCompatModulesConfig.SWEEP_REACH, 1, 32, 1, true))
                .option(slider("sweepScanCells", FluidCompatModulesConfig.SWEEP_SCAN_CELLS_PER_CALL, 1, 256, 1, true))
                .build();
    }

    private static OptionGroup buildEnderIoGroup() {
        boolean installed = isLoaded("enderio");
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.enderio"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.enderio.desc")))
                .option(toggle("enderioEnabled", FluidCompatModulesConfig.ENDERIO_ENABLED, installed, false))
                .option(toggle("enderioConduitsAsPipes", FluidCompatModulesConfig.ENDERIO_CONDUITS_AS_PIPES, installed, true))
                .option(toggle("enderioDrainThin", FluidCompatModulesConfig.ENDERIO_DRAIN_THIN_WATER, installed, false))
                .option(toggle("enderioNiardRefund", FluidCompatModulesConfig.ENDERIO_NIARD_REFUND, installed, false))
                .build();
    }

    private static OptionGroup buildMekanismDieselGeneratorsGroup() {
        boolean installed = isLoaded("mekanismdieselgenerators");
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.mekanism_diesel_generators"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.mekanism_diesel_generators.desc")))
                .option(toggle("mdgPumpsEnabled", FluidCompatModulesConfig.MDG_PUMPS_ENABLED, installed, false))
                .option(toggle("mdgPumpsDrainThinWater", FluidCompatModulesConfig.MDG_PUMPS_DRAIN_THIN_WATER, installed, false))
                .option(toggle("mdgFiniteLiftPump", FluidCompatModulesConfig.MDG_FINITE_LIFT_PUMP, installed, false))
                .build();
    }

    private static OptionGroup buildImmersiveEngineeringGroup() {
        boolean installed = isLoaded("immersiveengineering");
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.immersiveengineering"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.immersiveengineering.desc")))
                .option(toggle("iePumpFinite", FluidCompatModulesConfig.IE_PUMP_FINITE, installed, false))
                .option(toggle("iePumpNoCobble", FluidCompatModulesConfig.IE_PUMP_NO_COBBLE, installed, false))
                .option(toggle("iePumpDrainThin", FluidCompatModulesConfig.IE_PUMP_DRAIN_THIN, installed, false))
                .build();
    }

    private static OptionGroup buildAlexsCavesGroup() {
        boolean installed = isLoaded("alexscaves");
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.alexscaves"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.alexscaves.desc")))
                .option(toggle("alexsDrainEnabled", FluidCompatModulesConfig.ALEXS_DRAIN_ENABLED, installed, false))
                .option(intField("alexsDrainMaxLevels", FluidCompatModulesConfig.ALEXS_DRAIN_MAX_LEVELS_PER_CYCLE, 8, 8192, installed))
                .option(slider("alexsDrainInterval", FluidCompatModulesConfig.ALEXS_DRAIN_INTERVAL_TICKS, 5, 200, 5, installed))
                .option(slider("alexsDrainSpread", FluidCompatModulesConfig.ALEXS_DRAIN_FILL_SPREAD, 1, 16, 1, installed))
                .option(toggle("alexsDrainEffects", FluidCompatModulesConfig.ALEXS_DRAIN_WORLD_EFFECTS, installed, false))
                .build();
    }

    private static OptionGroup buildPneumaticCraftGroup() {
        boolean installed = isLoaded("pneumaticcraft");
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.pneumaticcraft"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.pneumaticcraft.desc")))
                .option(toggle("pncPickupEnabled", FluidCompatModulesConfig.PNC_PICKUP_ENABLED, installed, false))
                .option(toggle("pncLeftoverWater", FluidCompatModulesConfig.PNC_LEFTOVER_WATER, installed, false))
                .option(toggle("pncLeftoverWithoutUpgrade", FluidCompatModulesConfig.PNC_LEFTOVER_WITHOUT_UPGRADE, installed, false))
                .option(toggle("pncNeedsOutput", FluidCompatModulesConfig.PNC_LEFTOVER_NEEDS_OUTPUT, installed, false))
                .option(toggle("pncGasLiftThinWater", FluidCompatModulesConfig.PNC_GAS_LIFT_THIN_WATER, installed, false))
                .option(slider("pncEmptyRetry", FluidCompatModulesConfig.PNC_EMPTY_RETRY_TICKS, 1, 1200, 1, installed))
                .option(toggle("pncGuiButton", FluidCompatModulesConfig.PNC_GUI_BUTTON, installed, false))
                .build();
    }

    private static OptionGroup buildCreateGroup() {
        boolean installed = isLoaded("create");
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.create"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.create.desc")))
                .option(toggle("createEnabled", FluidCompatModulesConfig.CREATE_ENABLED, installed, true))
                .option(toggle("createExclude", FluidCompatModulesConfig.CREATE_EXCLUDE_BLOCKS, installed, false))
                .option(toggle("createAllowOpenPipeThinWater", FluidCompatModulesConfig.CREATE_ALLOW_OPEN_PIPE_THIN_WATER, installed, false))
                .build();
    }

    private static OptionGroup buildAutoBalancedGroup() {
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.auto_balanced"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.auto_balanced.desc")))
                .option(toggle("autoBalancedEnabled", FluidCompatModulesConfig.AUTO_BALANCED_ENABLED, true, false))
                .option(toggle("autoBalancedFollowFf", FluidCompatModulesConfig.AUTO_BALANCED_FOLLOW_FLOWING_FLUIDS, true, false))
                .option(slider("autoBalancedTarget", FluidCompatModulesConfig.AUTO_BALANCED_TARGET_MSPT, 10, 100, 1, true))
                .option(slider("autoBalancedMaxSlowdown", FluidCompatModulesConfig.AUTO_BALANCED_MAX_SLOWDOWN, 1, 32, 1, true))
                .build();
    }

    private static OptionGroup buildFluidloggedGroup() {
        boolean installed = isLoaded("fluidlogged");
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.fluidlogged"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.fluidlogged.desc")))
                .option(toggle("fluidloggedEnabled", FluidCompatModulesConfig.FLUIDLOGGED_ENABLED, installed, true))
                .option(toggle("fluidloggedSyncBridge", FluidCompatModulesConfig.FLUIDLOGGED_SYNC_BRIDGE, installed, true))
                .option(toggle("fluidloggedRisk", FluidCompatModulesConfig.FLUIDLOGGED_ACCEPT_DUPLICATION_RISK, installed, true))
                .option(toggle("fluidloggedFluidloggable", FluidCompatModulesConfig.FLUIDLOGGED_FLUIDLOGGABLE, installed, true))
                .option(toggle("fluidloggedPermeable", FluidCompatModulesConfig.FLUIDLOGGED_PERMEABLE, installed, true))
                .option(toggle("fluidloggedShapeIndependent", FluidCompatModulesConfig.FLUIDLOGGED_SHAPE_INDEPENDENT, installed, true))
                .build();
    }

    private static OptionGroup buildFlowingFluidsPipesGroup() {
        boolean installed = isLoaded("flowing_fluids");
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.flowing_fluids_pipes"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.flowing_fluids_pipes.desc")))
                .option(toggle("ffPipesEnabled", FluidCompatModulesConfig.FF_PIPES_ENABLED, installed, false))
                .option(toggle("ffPipesNonDisplacers", FluidCompatModulesConfig.FF_PIPES_NON_DISPLACERS, installed, true))
                .option(choice("ffPipesWaterlogMode", FluidCompatModulesConfig.FF_PIPES_WATERLOG_MODE, WaterlogFlowOverride.class, installed))
                .option(toggle("ffPipesAllowExperimental", FluidCompatModulesConfig.FF_PIPES_ALLOW_EXPERIMENTAL_MODES, installed, false))
                .option(toggle("ffPipesCleanOrphan", FluidCompatModulesConfig.FF_PIPES_CLEAN_ORPHAN_WATER, installed, false))
                .option(slider("ffPipesCleanupInterval", FluidCompatModulesConfig.FF_PIPES_CLEANUP_INTERVAL_TICKS, 5, 1200, 5, installed))
                .option(slider("ffPipesCleanupRadius", FluidCompatModulesConfig.FF_PIPES_CLEANUP_CHUNK_RADIUS, 1, 16, 1, installed))
                .build();
    }

    private static OptionGroup buildHydroVoxelGroup() {
        boolean installed = isLoaded("flowing_fluids");
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.hydro_voxel"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.hydro_voxel.desc")))
                .option(toggle("hydroVoxelEnabled", FluidCompatModulesConfig.HYDRO_VOXEL_ENABLED, installed, false))
                .option(choice("hydroVoxelMode", FluidCompatModulesConfig.HYDRO_VOXEL_MODE, HydroVoxelMode.class, installed))
                .option(slider("hydroVoxelMaxHop", FluidCompatModulesConfig.HYDRO_VOXEL_MAX_HOP_DISTANCE, 1, 8, 1, installed))
                .option(doubleSlider("hydroVoxelMinFaceAperture", FluidCompatModulesConfig.HYDRO_VOXEL_MIN_FACE_APERTURE, 0.05D, 0.95D, 0.05D, installed))
                .option(doubleSlider("hydroVoxelMinVoidFraction", FluidCompatModulesConfig.HYDRO_VOXEL_MIN_VOID_FRACTION, 0.05D, 0.95D, 0.05D, installed))
                .option(toggle("hydroVoxelPorousSuction", FluidCompatModulesConfig.HYDRO_VOXEL_POROUS_PUMP_SUCTION, installed, false))
                .option(toggle("hydroVoxelWakeOnAperture", FluidCompatModulesConfig.HYDRO_VOXEL_WAKE_ON_APERTURE_CHANGE, installed, false))
                .option(intField("hydroVoxelMaxCachedShapes", FluidCompatModulesConfig.HYDRO_VOXEL_MAX_CACHED_SHAPES, 64, 16384, installed))
                .option(slider("hydroVoxelMaxAnalysesPerTick", FluidCompatModulesConfig.HYDRO_VOXEL_MAX_SHAPE_ANALYSES_PER_TICK, 1, 512, 1, installed))
                .build();
    }

    private static OptionGroup buildFlowingFluidPatchesGroup() {
        boolean installed = isLoaded("flowing_fluids");
        return OptionGroup.createBuilder()
                .name(Component.translatable("fluidcompat.group.flowing_fluid_patches"))
                .description(OptionDescription.of(Component.translatable("fluidcompat.group.flowing_fluid_patches.desc")))
                .option(toggle("ffPatchesDisabled", FluidCompatModulesConfig.FF_PATCHES_DISABLED, installed, true))
                .option(toggle("ffFastInteractionChecks", FluidCompatModulesConfig.FF_FAST_INTERACTION_CHECKS, installed, true))
                .build();
    }

    private static Option<Boolean> toggle(String key, ModConfigSpec.BooleanValue value, boolean available, boolean restart) {
        Option.Builder<Boolean> builder = Option.<Boolean>createBuilder()
                .name(Component.translatable(KEY_PREFIX + key))
                .description(OptionDescription.of(Component.translatable(KEY_PREFIX + key + ".desc")))
                .binding(value.getDefault(), value::get, value::set)
                .controller(TickBoxControllerBuilder::create)
                .available(available);
        if (restart) {
            builder.flag(OptionFlag.GAME_RESTART);
        }
        return builder.build();
    }

    private static Option<Integer> slider(String key, ModConfigSpec.IntValue value, int min, int max, int step, boolean available) {
        return Option.<Integer>createBuilder()
                .name(Component.translatable(KEY_PREFIX + key))
                .description(OptionDescription.of(Component.translatable(KEY_PREFIX + key + ".desc")))
                .binding(value.getDefault(), value::get, value::set)
                .controller(option -> IntegerSliderControllerBuilder.create(option).range(min, max).step(step))
                .available(available)
                .build();
    }

    private static Option<Integer> intField(String key, ModConfigSpec.IntValue value, int min, int max, boolean available) {
        return Option.<Integer>createBuilder()
                .name(Component.translatable(KEY_PREFIX + key))
                .description(OptionDescription.of(Component.translatable(KEY_PREFIX + key + ".desc")))
                .binding(value.getDefault(), value::get, value::set)
                .controller(option -> IntegerFieldControllerBuilder.create(option).range(min, max))
                .available(available)
                .build();
    }

    private static Option<Double> doubleSlider(
            String key, ModConfigSpec.DoubleValue value, double min, double max, double step, boolean available) {
        return Option.<Double>createBuilder()
                .name(Component.translatable(KEY_PREFIX + key))
                .description(OptionDescription.of(Component.translatable(KEY_PREFIX + key + ".desc")))
                .binding(value.getDefault(), value::get, value::set)
                .controller(option -> DoubleSliderControllerBuilder.create(option).range(min, max).step(step))
                .available(available)
                .build();
    }

    private static <E extends Enum<E>> Option<E> choice(
            String key, ModConfigSpec.EnumValue<E> value, Class<E> type, boolean available) {
        return Option.<E>createBuilder()
                .name(Component.translatable(KEY_PREFIX + key))
                .description(OptionDescription.of(Component.translatable(KEY_PREFIX + key + ".desc")))
                .binding(value.getDefault(), value::get, value::set)
                .controller(option -> EnumControllerBuilder.create(option).enumClass(type))
                .available(available)
                .build();
    }

    private static ListOption<String> textList(
            String key, ModConfigSpec.ConfigValue<List<? extends String>> value, boolean available) {
        return ListOption.<String>createBuilder()
                .name(Component.translatable(KEY_PREFIX + key))
                .description(OptionDescription.of(Component.translatable(KEY_PREFIX + key + ".desc")))
                .binding(new ArrayList<>(value.getDefault()),
                        () -> new ArrayList<>(value.get()),
                        edited -> value.set(new ArrayList<>(edited)))
                .controller(StringControllerBuilder::create)
                .initial("")
                .flag(OptionFlag.GAME_RESTART)
                .available(available)
                .build();
    }

    private static Component statusLine(CompatModule module) {
        CompatStatus status = CompatModuleRegistry.statusOf(module.id());
        ChatFormatting color = switch (status) {
            case ACTIVE -> ChatFormatting.GREEN;
            case FAILED -> ChatFormatting.RED;
            case DISABLED, PENDING -> ChatFormatting.YELLOW;
            case MISSING_MOD -> ChatFormatting.GRAY;
        };
        Component label = Component.translatable("fluidcompat.status." + status.name().toLowerCase(java.util.Locale.ROOT));
        return Component.literal(module.displayName() + ": ").append(label.copy().withStyle(color));
    }

    private static boolean isLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    private static void saveAll() {
        try {
            FluidCompatConfig.SPEC.save();
            FluidCompatModulesConfig.SPEC.save();
            FluidCompatLog.info("Config saved from YACL screen");
        } catch (RuntimeException exception) {
            FluidCompatLog.error("Could not save Fluid Compat config", exception);
        }
    }
}
