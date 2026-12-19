package me.thanhtnt2.fluidcompat.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LegacyConfigMigration {

    private static final Logger LOGGER = LoggerFactory.getLogger("FluidCompat/Config");

    private static final String[][] RENAMED_FILES = {
            {"fluidcompact-common.toml", "fluidcompat-common.toml"},
            {"fluidcompact-compat.toml", "fluidcompat-compat.toml"},
    };

    private LegacyConfigMigration() {
    }

    public static void copyOldSettingsIfNeeded() {
        try {
            Path configFolder = FMLPaths.CONFIGDIR.get();
            for (String[] names : RENAMED_FILES) {
                copyIfOnlyTheOldOneExists(configFolder.resolve(names[0]), configFolder.resolve(names[1]));
            }
        } catch (RuntimeException | LinkageError unexpected) {
            LOGGER.warn("Could not look for old Fluid Compat settings", unexpected);
        }
    }

    private static void copyIfOnlyTheOldOneExists(Path oldFile, Path newFile) {
        if (Files.exists(newFile) || !Files.isRegularFile(oldFile)) {
            return;
        }
        try {
            Files.copy(oldFile, newFile);
            LOGGER.info("Copied your old settings {} to {}", oldFile.getFileName(), newFile.getFileName());
        } catch (IOException | RuntimeException failure) {
            LOGGER.warn("Could not copy {} to {}, default settings will be used", oldFile.getFileName(), newFile.getFileName(), failure);
        }
    }
}
