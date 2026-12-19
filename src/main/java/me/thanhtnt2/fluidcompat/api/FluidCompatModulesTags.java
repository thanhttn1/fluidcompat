package me.thanhtnt2.fluidcompat.api;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public final class FluidCompatModulesTags {

    public static final TagKey<Block> FLUID_PASSABLE_BLOCKS = blockTag("fluid_passable_blocks");
    public static final TagKey<Item> COMPAT_FINITE_PUMP_ITEMS = itemTag("compat_finite_pumps");
    public static final TagKey<Block> POROUS_BLOCKS = FluidCompatTags.POROUS_BLOCKS;
    public static final TagKey<Block> IMPERMEABLE_BLOCKS = FluidCompatTags.IMPERMEABLE_BLOCKS;
    public static final TagKey<Block> PERMEABLE_GRATES = FluidCompatTags.PERMEABLE_GRATES;

    private FluidCompatModulesTags() {
    }

    private static TagKey<Block> blockTag(String path) {
        return TagKey.create(Registries.BLOCK, id(path));
    }

    private static TagKey<Item> itemTag(String path) {
        return TagKey.create(Registries.ITEM, id(path));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(FluidCompatApi.MOD_ID, path);
    }
}
