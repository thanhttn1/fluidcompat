package me.thanhtnt2.fluidcompat.logging;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import me.thanhtnt2.fluidcompat.FluidCompat;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import net.neoforged.fml.loading.FMLPaths;

public final class FluidCompatLog {

    private static final String LOG_FILE_NAME = "fluidcompat.log";
    private static final String PREVIOUS_LOG_FILE_NAME = "fluidcompat-previous.log";
    private static final String ROLLED_LOG_FILE_NAME = "fluidcompat-rolled.log";
    private static final long MAX_LOG_FILE_BYTES = 16L * 1024L * 1024L;
    private static final long PERIODIC_FLUSH_MILLIS = 1000L;
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT);

    private static final Object LOCK = new Object();
    private static final Map<String, Long> LAST_VERBOSE_MILLIS = new ConcurrentHashMap<>();
    private static final Map<String, long[]> ERROR_THROTTLE_STATE = new ConcurrentHashMap<>();
    private static final long ERROR_THROTTLE_MILLIS = 60_000L;
    private static final int THROTTLE_KEYS_PRUNE_THRESHOLD = 512;

    private static BufferedWriter writer;
    private static Path logFile;
    private static long bytesWritten;
    private static long lastFlushMillis;
    private static boolean initialized;

    private FluidCompatLog() {
    }

    public static void initialize() {
        synchronized (LOCK) {
            if (initialized) {
                return;
            }
            initialized = true;
            try {
                Path logsFolder = FMLPaths.GAMEDIR.get().resolve("logs");
                Files.createDirectories(logsFolder);
                Path current = logsFolder.resolve(LOG_FILE_NAME);
                keepPreviousRun(current, logsFolder.resolve(PREVIOUS_LOG_FILE_NAME));
                Files.deleteIfExists(logsFolder.resolve(ROLLED_LOG_FILE_NAME));
                writer = Files.newBufferedWriter(current, StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
                logFile = current;
                lastFlushMillis = System.currentTimeMillis();
                Runtime.getRuntime().addShutdownHook(new Thread(FluidCompatLog::closeQuietly, "FluidCompat-LogShutdown"));
            } catch (IOException | RuntimeException exception) {
                FluidCompat.LOGGER.warn("Fluid Compat could not open its own log file, using latest.log only", exception);
            }
        }
        info("Fluid Compat log started. Java {} on {}", System.getProperty("java.version"), System.getProperty("os.name"));
        flush();
    }

    public static Path logFilePath() {
        synchronized (LOCK) {
            return logFile;
        }
    }

    public static void info(String pattern, Object... arguments) {
        if (!isFileEnabled()) {
            return;
        }
        write("INFO", format(pattern, arguments), null, false);
    }

    public static void warn(String pattern, Object... arguments) {
        String message = format(pattern, arguments);
        FluidCompat.LOGGER.warn("[Fluid Compat] {}", message);
        write("WARN", message, null, true);
    }

    public static void error(String message, Throwable error) {
        FluidCompat.LOGGER.error("[Fluid Compat] {}", message, error);
        write("ERROR", message, error, true);
    }

    public static void errorThrottled(String key, String message, Throwable error) {
        long now = System.currentTimeMillis();
        long[] state = ERROR_THROTTLE_STATE.computeIfAbsent(key, ignored -> new long[2]);
        String suffix;
        synchronized (state) {
            if (state[0] != 0L && now - state[0] < ERROR_THROTTLE_MILLIS) {
                state[1]++;
                return;
            }
            suffix = state[1] > 0 ? " (" + state[1] + " identical error(s) hidden during the last minute)" : "";
            state[0] = now;
            state[1] = 0L;
        }
        error(message + suffix, error);
    }

    public static void debug(String pattern, Object... arguments) {
        if (isFileEnabled() && (isVerbose() || isDebugMode())) {
            write("DEBUG", format(pattern, arguments), null, false);
        }
    }

    public static void trace(String pattern, Object... arguments) {
        if (isFileEnabled() && isDebugMode()) {
            write("TRACE", format(pattern, arguments), null, false);
        }
    }

    public static boolean isDetailLoggingActive() {
        return isFileEnabled() && (isDebugMode() || isVerbose());
    }

    public static void debugThrottled(String key, String pattern, Object... arguments) {
        if (!isFileEnabled()) {
            return;
        }
        if (isDebugMode()) {
            write("DEBUG", format(pattern, arguments), null, false);
            return;
        }
        if (!isVerbose()) {
            return;
        }
        long now = System.currentTimeMillis();
        long last = LAST_VERBOSE_MILLIS.getOrDefault(key, 0L);
        if (now - last < throttleMillis()) {
            return;
        }
        LAST_VERBOSE_MILLIS.put(key, now);
        pruneThrottleKeys(now);
        write("DEBUG", format(pattern, arguments), null, false);
    }

    public static void flush() {
        synchronized (LOCK) {
            if (writer == null) {
                return;
            }
            try {
                writer.flush();
                lastFlushMillis = System.currentTimeMillis();
            } catch (IOException ignored) {
                writer = null;
            }
        }
    }

    public static void onServerStopped() {
        LAST_VERBOSE_MILLIS.clear();
        ERROR_THROTTLE_STATE.clear();
        flush();
    }

    private static void closeQuietly() {
        synchronized (LOCK) {
            if (writer == null) {
                return;
            }
            try {
                writer.flush();
                writer.close();
            } catch (IOException ignored) {
            } finally {
                writer = null;
            }
        }
    }

    private static void pruneThrottleKeys(long now) {
        if (LAST_VERBOSE_MILLIS.size() <= THROTTLE_KEYS_PRUNE_THRESHOLD) {
            return;
        }
        long window = throttleMillis();
        LAST_VERBOSE_MILLIS.values().removeIf(lastMillis -> now - lastMillis >= window);
    }

    private static void keepPreviousRun(Path current, Path previous) {
        if (!Files.exists(current)) {
            return;
        }
        try {
            Files.move(current, previous, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            FluidCompat.LOGGER.debug("Could not keep previous Fluid Compat log", exception);
        }
    }

    private static void rollOver() throws IOException {
        writer.close();
        Files.move(logFile, logFile.resolveSibling(ROLLED_LOG_FILE_NAME), StandardCopyOption.REPLACE_EXISTING);
        writer = Files.newBufferedWriter(logFile, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        bytesWritten = 0L;
        writer.write("[" + LocalDateTime.now().format(TIMESTAMP) + "] [log/INFO] Log rolled over, earlier part is in "
                + ROLLED_LOG_FILE_NAME);
        writer.newLine();
        writer.flush();
        lastFlushMillis = System.currentTimeMillis();
    }

    private static void write(String level, String message, Throwable error, boolean immediateFlush) {
        if (!isFileEnabled()) {
            return;
        }
        synchronized (LOCK) {
            if (writer == null) {
                return;
            }
            try {
                String line = "[" + LocalDateTime.now().format(TIMESTAMP) + "] [" + Thread.currentThread().getName()
                        + "/" + level + "] " + message;
                writer.write(line);
                writer.newLine();
                bytesWritten += line.length() + 1L;
                if (error != null) {
                    String stackTrace = stackTraceOf(error);
                    writer.write(stackTrace);
                    bytesWritten += stackTrace.length();
                }
                long now = System.currentTimeMillis();
                if (immediateFlush || now - lastFlushMillis >= PERIODIC_FLUSH_MILLIS) {
                    writer.flush();
                    lastFlushMillis = now;
                }
                if (bytesWritten >= MAX_LOG_FILE_BYTES) {
                    rollOver();
                }
            } catch (IOException exception) {
                writer = null;
                FluidCompat.LOGGER.warn("Fluid Compat log file became unwritable, file logging stopped", exception);
            }
        }
    }

    private static String stackTraceOf(Throwable error) {
        StringWriter buffer = new StringWriter();
        error.printStackTrace(new PrintWriter(buffer));
        return buffer.toString();
    }

    private static String format(String pattern, Object... arguments) {
        StringBuilder result = new StringBuilder(pattern.length() + 16 * arguments.length);
        int argumentIndex = 0;
        int cursor = 0;
        while (cursor < pattern.length()) {
            int placeholder = pattern.indexOf("{}", cursor);
            if (placeholder < 0 || argumentIndex >= arguments.length) {
                break;
            }
            result.append(pattern, cursor, placeholder).append(arguments[argumentIndex++]);
            cursor = placeholder + 2;
        }
        return result.append(pattern, cursor, pattern.length()).toString();
    }

    private static boolean isFileEnabled() {
        try {
            return FluidCompatModulesConfig.LOG_FILE_ENABLED.get();
        } catch (IllegalStateException notLoadedYet) {
            return true;
        }
    }

    public static boolean isDebugMode() {
        try {
            return FluidCompatModulesConfig.LOG_DEBUG_MODE.get();
        } catch (IllegalStateException notLoadedYet) {
            return false;
        }
    }

    private static boolean isVerbose() {
        try {
            return FluidCompatModulesConfig.LOG_VERBOSE.get();
        } catch (IllegalStateException notLoadedYet) {
            return false;
        }
    }

    private static long throttleMillis() {
        try {
            return FluidCompatModulesConfig.LOG_VERBOSE_THROTTLE_MS.get();
        } catch (IllegalStateException notLoadedYet) {
            return 1000L;
        }
    }
}
