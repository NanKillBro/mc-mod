package io.github.nankill.mcmod;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ModLog {
    public static final Logger LOGGER = LoggerFactory.getLogger("mc-mod");

    private ModLog() {
    }

    public static void warn(String message, Throwable throwable) {
        LOGGER.warn(message, throwable);
    }

    public static void info(String message) {
        LOGGER.info(message);
    }

    public static void debug(String message) {
        LOGGER.debug(message);
    }

    public static void error(String message, Throwable throwable) {
        LOGGER.error(message, throwable);
    }
}
