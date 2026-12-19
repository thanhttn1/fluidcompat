package me.thanhtnt2.fluidcompat.compat;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class CompatMixinState {

    private static final Map<String, Boolean> APPLIED = new ConcurrentHashMap<>();
    private static final Set<String> REACHED = ConcurrentHashMap.newKeySet();

    private CompatMixinState() {
    }

    public static void record(String moduleId, boolean applied) {
        APPLIED.put(moduleId, applied);
    }

    public static boolean isApplied(String moduleId) {
        return APPLIED.getOrDefault(moduleId, false);
    }

    public static boolean hasVerdict(String moduleId) {
        return APPLIED.containsKey(moduleId);
    }

    public static boolean markHookReached(String hookId) {
        return REACHED.add(hookId);
    }

    public static void resetReached() {
        REACHED.clear();
    }
}
