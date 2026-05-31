package io.github.nankill.mcmod;

import java.time.Instant;

public final class DiscordTimestamps {
    private DiscordTimestamps() {
    }

    public static String full(Instant instant) {
        return "<t:" + instant.getEpochSecond() + ":F>";
    }

    public static String relative(Instant instant) {
        return "<t:" + instant.getEpochSecond() + ":R>";
    }
}
