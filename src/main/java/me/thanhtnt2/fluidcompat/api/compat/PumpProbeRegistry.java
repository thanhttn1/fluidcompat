package me.thanhtnt2.fluidcompat.api.compat;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Predicate;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

public final class PumpProbeRegistry {

    @FunctionalInterface
    public interface PumpProbe {
        boolean matches(BlockEntity blockEntity);

        default Fluid displayFluid(BlockEntity blockEntity) {
            return Fluids.WATER;
        }
    }

    private record Entry(String id, PumpProbe probe) {
    }

    private static final List<Entry> ENTRIES = new CopyOnWriteArrayList<>();
    private static volatile List<PumpProbe> snapshot = List.of();

    private PumpProbeRegistry() {
    }

    public static synchronized void register(String id, PumpProbe probe) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(probe, "probe");
        ENTRIES.removeIf(entry -> entry.id().equals(id));
        ENTRIES.add(new Entry(id, probe));
        rebuildSnapshot();
    }

    public static void register(String id, Predicate<BlockEntity> matcher, Function<BlockEntity, Fluid> fluidResolver) {
        Objects.requireNonNull(matcher, "matcher");
        Objects.requireNonNull(fluidResolver, "fluidResolver");
        register(id, new PumpProbe() {
            @Override
            public boolean matches(BlockEntity blockEntity) {
                return matcher.test(blockEntity);
            }

            @Override
            public Fluid displayFluid(BlockEntity blockEntity) {
                Fluid resolved = fluidResolver.apply(blockEntity);
                return resolved != null ? resolved : Fluids.WATER;
            }
        });
    }

    public static void registerClassName(String id, String className) {
        registerClassName(id, className, Fluids.WATER);
    }

    public static void registerClassName(String id, String className, Fluid displayFluid) {
        Objects.requireNonNull(className, "className");
        Fluid fluid = displayFluid != null ? displayFluid : Fluids.WATER;
        ClassValue<Boolean> cache = new ClassValue<>() {
            @Override
            protected Boolean computeValue(Class<?> type) {
                return matchesHierarchy(type, className);
            }
        };
        register(id, new PumpProbe() {
            @Override
            public boolean matches(BlockEntity blockEntity) {
                return cache.get(blockEntity.getClass());
            }

            @Override
            public Fluid displayFluid(BlockEntity blockEntity) {
                return fluid;
            }
        });
    }

    public static boolean isPump(@Nullable BlockEntity blockEntity) {
        return find(blockEntity) != null;
    }

    public static @Nullable PumpProbe find(@Nullable BlockEntity blockEntity) {
        if (blockEntity == null) {
            return null;
        }
        for (PumpProbe probe : snapshot) {
            if (probe.matches(blockEntity)) {
                return probe;
            }
        }
        return null;
    }

    public static List<PumpProbe> snapshot() {
        return snapshot;
    }

    private static void rebuildSnapshot() {
        List<PumpProbe> probes = new java.util.ArrayList<>(ENTRIES.size());
        for (Entry entry : ENTRIES) {
            probes.add(entry.probe());
        }
        snapshot = List.copyOf(probes);
    }

    private static boolean matchesHierarchy(Class<?> type, String targetName) {
        for (Class<?> cur = type; cur != null; cur = cur.getSuperclass()) {
            if (targetName.equals(cur.getName())) {
                return true;
            }
            for (Class<?> iface : cur.getInterfaces()) {
                if (targetName.equals(iface.getName())) {
                    return true;
                }
            }
        }
        return false;
    }
}
