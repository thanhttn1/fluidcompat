package me.thanhtnt2.fluidcompat.compat.flowingfluids.patches;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.neoforged.fml.loading.FMLPaths;

public final class PatchSwitch {

    private static final String CONFIG_FILE_NAME = "fluidcompat-compat.toml";
    private static final String LEGACY_CONFIG_FILE_NAME = "fluidcompact-compat.toml";
    private static final String GENERAL_SECTION = "general";
    private static final String PATCHES_SECTION = "flowing_fluid_patches";
    private static final Pattern SECTION_HEADER = Pattern.compile("^\\s*\\[([^\\]]+)]\\s*(#.*)?$");
    private static final Pattern BOOLEAN_ENTRY = Pattern.compile("^\\s*([A-Za-z0-9_]+)\\s*=\\s*(true|false)\\b.*$");

    private PatchSwitch() {
    }

    public static String reasonToStayOff() {
        Map<String, Boolean> values = readBooleans();
        if (Boolean.TRUE.equals(values.get(PATCHES_SECTION + ".disablePatches"))) {
            return "flowing_fluid_patches.disablePatches is true";
        }
        if (Boolean.FALSE.equals(values.get(GENERAL_SECTION + ".compatEnabled"))) {
            return "general.compatEnabled is false";
        }
        return null;
    }

    public static boolean fastInteractionChecksSwitchedOff() {
        return Boolean.FALSE.equals(readBooleans().get(PATCHES_SECTION + ".fastInteractionChecks"));
    }

    // mixin plugins run before ModConfigSpec loads, so read TOML flags directly without touching MC classes
    public static boolean readBoolean(String section, String key, boolean defaultValue) {
        Boolean value = readBooleans().get(section + "." + key);
        return value == null ? defaultValue : value;
    }

    public static boolean isCompatEnabledInFile() {
        return readBoolean(GENERAL_SECTION, "compatEnabled", true);
    }

    private static Map<String, Boolean> readBooleans() {
        Map<String, Boolean> values = new HashMap<>();
        List<String> lines;
        try {
            lines = Files.readAllLines(configFile(), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException | LinkageError unreadable) {
            return values;
        }
        String section = "";
        for (String line : lines) {
            Matcher header = SECTION_HEADER.matcher(line);
            if (header.matches()) {
                section = header.group(1).trim();
                continue;
            }
            Matcher entry = BOOLEAN_ENTRY.matcher(line);
            if (entry.matches()) {
                values.put(section + "." + entry.group(1), Boolean.parseBoolean(entry.group(2)));
            }
        }
        return values;
    }

    private static Path configFile() {
        Path configFolder = FMLPaths.CONFIGDIR.get();
        Path current = configFolder.resolve(CONFIG_FILE_NAME);
        return Files.exists(current) ? current : configFolder.resolve(LEGACY_CONFIG_FILE_NAME);
    }
}
