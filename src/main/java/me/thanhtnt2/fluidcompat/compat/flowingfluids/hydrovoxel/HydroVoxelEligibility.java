package me.thanhtnt2.fluidcompat.compat.flowingfluids.hydrovoxel;

import java.util.List;
import java.util.Set;

import me.thanhtnt2.fluidcompat.api.FluidCompatModulesTags;
import me.thanhtnt2.fluidcompat.compat.common.ExternalHandledBlocks;
import me.thanhtnt2.fluidcompat.compat.flowingfluids.FlowingFluidsCompatBridge;
import me.thanhtnt2.fluidcompat.compat.flowingfluids.FlowingFluidsPipeRules;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.config.HydroVoxelMode;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.AbstractChestBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class HydroVoxelEligibility {

    public enum Classification {
        INELIGIBLE,
        GRATE_OVERRIDE,
        EXPLICIT_GEOMETRIC,
        GENERAL_GEOMETRIC
    }

    private static volatile Set<Block> managedPipes = Set.of();
    private static volatile List<TagKey<Block>> managedPipeTags = List.of();

    private HydroVoxelEligibility() {
    }

    public static void configure(Set<Block> pipes, List<TagKey<Block>> pipeTags) {
        managedPipes = pipes == null ? Set.of() : Set.copyOf(pipes);
        managedPipeTags = pipeTags == null ? List.of() : List.copyOf(pipeTags);
    }

    public static Classification classify(Level level, BlockPos pos, BlockState state) {
        if (state == null || state.isAir() || state.getBlock() instanceof LiquidBlock) {
            return Classification.INELIGIBLE;
        }
        if (state.is(FluidCompatModulesTags.IMPERMEABLE_BLOCKS)) {
            return Classification.INELIGIBLE;
        }
        // never treat fluid-occupied cells (Fluidlogged side-channel, Mekanism FLUID_LOGGED, waterlogged) as zero-storage bridges
        if (!level.getFluidState(pos).isEmpty()) {
            return Classification.INELIGIBLE;
        }
        // defer to FF 2.0.3 native leveled waterlogging when active and not set to IGNORE
        if (FlowingFluidsCompatBridge.isLeveledWaterloggable(state) && !FlowingFluidsPipeRules.isWaterlogModeIgnoreActive()) {
            return Classification.INELIGIBLE;
        }
        if (ExternalHandledBlocks.isHandledElsewhere(state.getBlock())) {
            return Classification.INELIGIBLE;
        }
        if (state.is(FluidCompatModulesTags.PERMEABLE_GRATES)) {
            return Classification.GRATE_OVERRIDE;
        }
        if (isExplicitPipeOrPorous(state)) {
            return Classification.EXPLICIT_GEOMETRIC;
        }
        if (FluidCompatModulesConfig.HYDRO_VOXEL_MODE.get() == HydroVoxelMode.PIPES_AND_TAGGED) {
            return Classification.INELIGIBLE;
        }
        if (state.canBeReplaced()) {
            return Classification.INELIGIBLE;
        }
        if (state.canOcclude() && state.isCollisionShapeFullBlock(level, pos)) {
            return Classification.INELIGIBLE;
        }
        if (isExcludedVanillaBlock(state)) {
            return Classification.INELIGIBLE;
        }
        return Classification.GENERAL_GEOMETRIC;
    }

    public static boolean isEligiblePorous(Level level, BlockPos pos, BlockState state) {
        return classify(level, pos, state) != Classification.INELIGIBLE;
    }

    private static boolean isExplicitPipeOrPorous(BlockState state) {
        if (managedPipes.contains(state.getBlock()) || state.is(FluidCompatModulesTags.POROUS_BLOCKS)) {
            return true;
        }
        for (TagKey<Block> tag : managedPipeTags) {
            if (state.is(tag)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isExcludedVanillaBlock(BlockState state) {
        if (state.is(BlockTags.FENCES)
                || state.is(BlockTags.WALLS)
                || state.is(BlockTags.FENCE_GATES)
                || state.is(BlockTags.ANVIL)
                || state.is(BlockTags.BEDS)
                || state.is(BlockTags.SIGNS)
                || state.is(BlockTags.RAILS)
                || state.is(BlockTags.BUTTONS)
                || state.is(BlockTags.PRESSURE_PLATES)
                || state.is(BlockTags.CAULDRONS)
                || state.is(BlockTags.BANNERS)) {
            return true;
        }
        Block block = state.getBlock();
        return block instanceof FenceBlock
                || block instanceof WallBlock
                || block instanceof FenceGateBlock
                || block instanceof AnvilBlock
                || block instanceof EnchantingTableBlock
                || block instanceof BedBlock
                || block instanceof AbstractChestBlock<?>
                || block instanceof EnderChestBlock
                || block instanceof HopperBlock
                || block instanceof AbstractCauldronBlock
                || block instanceof SignBlock
                || block instanceof BannerBlock
                || block instanceof WallBannerBlock
                || block instanceof BaseRailBlock
                || block instanceof RedStoneWireBlock
                || block instanceof DiodeBlock
                || block instanceof TorchBlock
                || block instanceof WallTorchBlock
                || block instanceof RedstoneTorchBlock
                || block instanceof RedstoneWallTorchBlock
                || block instanceof ButtonBlock
                || block instanceof BasePressurePlateBlock
                || block instanceof LeverBlock
                || block instanceof TripWireBlock
                || block instanceof TripWireHookBlock
                || block instanceof BrewingStandBlock
                || block instanceof BellBlock
                || block instanceof CampfireBlock
                || block instanceof FlowerPotBlock;
    }
}
