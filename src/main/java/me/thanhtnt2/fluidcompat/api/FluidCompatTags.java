package me.thanhtnt2.fluidcompat.api;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;

public final class FluidCompatTags {

    public static final TagKey<Fluid> MANAGED_FLUIDS = fluidTag("managed_fluids");
    public static final TagKey<Item> FINITE_PUMP_ITEMS = itemTag("finite_pumps");
    public static final TagKey<Block> POROUS_BLOCKS = blockTag("porous_blocks");
    public static final TagKey<Block> IMPERMEABLE_BLOCKS = blockTag("impermeable_blocks");
    public static final TagKey<Block> PERMEABLE_GRATES = blockTag("permeable_grates");

    private FluidCompatTags() {
    }

    private static TagKey<Block> blockTag(String path) {
        return TagKey.create(Registries.BLOCK, id(path));
    }

    private static TagKey<Fluid> fluidTag(String path) {
        return TagKey.create(Registries.FLUID, id(path));
    }

    private static TagKey<Item> itemTag(String path) {
        return TagKey.create(Registries.ITEM, id(path));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(FluidCompatApi.MOD_ID, path);
    }
}
