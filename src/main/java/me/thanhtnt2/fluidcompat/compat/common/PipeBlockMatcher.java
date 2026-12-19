package me.thanhtnt2.fluidcompat.compat.common;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import me.thanhtnt2.fluidcompat.api.FluidCompatModulesTags;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public final class PipeBlockMatcher {

    private static final Set<String> MODULE_CLASS_NAMES = ConcurrentHashMap.newKeySet();
    private static final Set<ResourceLocation> MODULE_BLOCK_IDS = ConcurrentHashMap.newKeySet();
    private static final Set<TagKey<Block>> MODULE_TAGS = ConcurrentHashMap.newKeySet();

    private PipeBlockMatcher() {
    }

    public static void addModuleClassName(String className) {
        if (className != null && !className.isBlank()) {
            MODULE_CLASS_NAMES.add(className.trim());
        }
    }

    public static void addModuleBlockId(ResourceLocation blockId) {
        if (blockId != null) {
            MODULE_BLOCK_IDS.add(blockId);
        }
    }

    public static void addModuleTag(TagKey<Block> tag) {
        if (tag != null) {
            MODULE_TAGS.add(tag);
        }
    }

    public static List<Block> collectBlocks() {
        return List.copyOf(collectBlockSet());
    }

    public static Set<Block> collectBlockSet() {
        Set<String> classNames = new HashSet<>(FluidCompatModulesConfig.FLUIDLOGGED_BLOCK_CLASSES.get());
        classNames.addAll(MODULE_CLASS_NAMES);
        Set<Block> matched = new LinkedHashSet<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (isInstanceOfAnyNamedClass(block.getClass(), classNames) && !ExternalHandledBlocks.isHandledElsewhere(block)) {
                matched.add(block);
            }
        }
        for (ResourceLocation id : MODULE_BLOCK_IDS) {
            BuiltInRegistries.BLOCK.getOptional(id)
                    .filter(block -> !ExternalHandledBlocks.isHandledElsewhere(block))
                    .ifPresent(matched::add);
        }
        for (String entry : FluidCompatModulesConfig.FLUIDLOGGED_EXTRA_BLOCKS.get()) {
            addBlockEntry(entry, matched);
        }
        return Set.copyOf(matched);
    }

    public static boolean matchesConfiguredClass(Block block) {
        if (ExternalHandledBlocks.isHandledElsewhere(block)) {
            return false;
        }
        List<? extends String> configured = FluidCompatModulesConfig.FLUIDLOGGED_BLOCK_CLASSES.get();
        for (Class<?> current = block.getClass(); current != null; current = current.getSuperclass()) {
            String name = current.getName();
            if (MODULE_CLASS_NAMES.contains(name) || configured.contains(name)) {
                return true;
            }
        }
        return false;
    }

    public static List<TagKey<Block>> collectTags() {
        Set<TagKey<Block>> tags = new LinkedHashSet<>();
        tags.add(FluidCompatModulesTags.FLUID_PASSABLE_BLOCKS);
        tags.addAll(MODULE_TAGS);
        for (String entry : FluidCompatModulesConfig.FLUIDLOGGED_EXTRA_BLOCKS.get()) {
            if (!entry.startsWith("#")) {
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(entry.substring(1).trim());
            if (id != null) {
                tags.add(TagKey.create(Registries.BLOCK, id));
            }
        }
        return new ArrayList<>(tags);
    }

    private static boolean isInstanceOfAnyNamedClass(Class<?> type, Set<String> classNames) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            if (classNames.contains(current.getName())) {
                return true;
            }
        }
        return false;
    }

    private static void addBlockEntry(String entry, Set<Block> target) {
        if (entry.startsWith("#")) {
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(entry.trim());
        if (id != null) {
            BuiltInRegistries.BLOCK.getOptional(id)
                    .filter(block -> !ExternalHandledBlocks.isHandledElsewhere(block))
                    .ifPresent(target::add);
        }
    }
}
