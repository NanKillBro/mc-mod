package io.github.nankill.mcmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.fabricmc.loader.api.FabricLoader;

public final class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("mc-mod.json");

    public final String webhookUrl;
    public final boolean enableStartupMessage;
    public final boolean enableJoinMessage;
    public final boolean enableDisconnectMessage;
    public final boolean enableDeathMessage;
    public final boolean enableHealthcheck;
    public final boolean enableInventoryFullAlert;
    public final boolean enableLowDurabilityAlert;
    public final boolean enableChatMentionsAlert;
    public final boolean enableUnexpectedTeleportAlert;
    public final boolean enableServerBroadcastAlert;
    public final long healthcheckMinutes;
    public final String healthcheckMessage;
    public final int inventoryFullCooldownSeconds;
    public final int lowDurabilityThresholdPercent;
    public final int lowDurabilityThresholdRemaining;
    public final int lowDurabilityCooldownSeconds;
    public final int teleportDistanceThreshold;
    public final int teleportCooldownSeconds;
    public final int chatMentionCooldownSeconds;
    public final int serverBroadcastCooldownSeconds;
    public final List<String> chatMentionKeywords;
    public final List<String> serverBroadcastKeywords;

    private ModConfig(String webhookUrl, boolean enableStartupMessage, boolean enableJoinMessage, boolean enableDisconnectMessage, boolean enableDeathMessage, boolean enableHealthcheck, boolean enableInventoryFullAlert, boolean enableLowDurabilityAlert, boolean enableChatMentionsAlert, boolean enableUnexpectedTeleportAlert, boolean enableServerBroadcastAlert, long healthcheckMinutes, String healthcheckMessage, int inventoryFullCooldownSeconds, int lowDurabilityThresholdPercent, int lowDurabilityThresholdRemaining, int lowDurabilityCooldownSeconds, int teleportDistanceThreshold, int teleportCooldownSeconds, int chatMentionCooldownSeconds, int serverBroadcastCooldownSeconds, List<String> chatMentionKeywords, List<String> serverBroadcastKeywords) {
        this.webhookUrl = webhookUrl;
        this.enableStartupMessage = enableStartupMessage;
        this.enableJoinMessage = enableJoinMessage;
        this.enableDisconnectMessage = enableDisconnectMessage;
        this.enableDeathMessage = enableDeathMessage;
        this.enableHealthcheck = enableHealthcheck;
        this.enableInventoryFullAlert = enableInventoryFullAlert;
        this.enableLowDurabilityAlert = enableLowDurabilityAlert;
        this.enableChatMentionsAlert = enableChatMentionsAlert;
        this.enableUnexpectedTeleportAlert = enableUnexpectedTeleportAlert;
        this.enableServerBroadcastAlert = enableServerBroadcastAlert;
        this.healthcheckMinutes = healthcheckMinutes;
        this.healthcheckMessage = healthcheckMessage;
        this.inventoryFullCooldownSeconds = inventoryFullCooldownSeconds;
        this.lowDurabilityThresholdPercent = lowDurabilityThresholdPercent;
        this.lowDurabilityThresholdRemaining = lowDurabilityThresholdRemaining;
        this.lowDurabilityCooldownSeconds = lowDurabilityCooldownSeconds;
        this.teleportDistanceThreshold = teleportDistanceThreshold;
        this.teleportCooldownSeconds = teleportCooldownSeconds;
        this.chatMentionCooldownSeconds = chatMentionCooldownSeconds;
        this.serverBroadcastCooldownSeconds = serverBroadcastCooldownSeconds;
        this.chatMentionKeywords = chatMentionKeywords;
        this.serverBroadcastKeywords = serverBroadcastKeywords;
    }

    public static ModConfig load() {
        try {
            if (!Files.exists(CONFIG_PATH)) {
                ModConfig defaults = defaults();
                defaults.save();
                return defaults;
            }
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
                ModConfig config = GSON.fromJson(reader, ModConfigFile.class).toConfig();
                config.validate();
                return config;
            }
        } catch (Exception exception) {
            ModLog.warn("Failed to load config, using defaults", exception);
            return defaults();
        }
    }

    private static ModConfig defaults() {
        return new ModConfig(
            "",
            true,
            true,
            true,
            true,
            true,
            false,
            false,
            true,
            true,
            true,
            15L,
            "Healthcheck: still connected",
            300,
            0,
            20,
            60,
            32,
            30,
            10,
            30,
            List.of(),
            List.of("restart in", "bảo trì", "bao tri", "maintenance", "reboot", "shutdown")
        );
    }

    private void save() throws IOException {
        Files.createDirectories(Objects.requireNonNull(CONFIG_PATH.getParent()));
        try (Writer writer = Files.newBufferedWriter(CONFIG_PATH, StandardCharsets.UTF_8)) {
            GSON.toJson(toFile(), writer);
        }
    }

    private void validate() {
        if (healthcheckMinutes < 1L) {
            throw new IllegalArgumentException("healthcheckMinutes must be >= 1");
        }
        if (inventoryFullCooldownSeconds < 0 || lowDurabilityCooldownSeconds < 0 || teleportCooldownSeconds < 0 || chatMentionCooldownSeconds < 0 || serverBroadcastCooldownSeconds < 0) {
            throw new IllegalArgumentException("cooldown values must be >= 0");
        }
        if (teleportDistanceThreshold < 1) {
            throw new IllegalArgumentException("teleportDistanceThreshold must be >= 1");
        }
        if (lowDurabilityThresholdPercent < 0 || lowDurabilityThresholdPercent > 100) {
            throw new IllegalArgumentException("lowDurabilityThresholdPercent must be between 0 and 100");
        }
        if (lowDurabilityThresholdRemaining < 0) {
            throw new IllegalArgumentException("lowDurabilityThresholdRemaining must be >= 0");
        }
    }

    private ModConfigFile toFile() {
        return new ModConfigFile(
            webhookUrl,
            enableStartupMessage,
            enableJoinMessage,
            enableDisconnectMessage,
            enableDeathMessage,
            enableHealthcheck,
            enableInventoryFullAlert,
            enableLowDurabilityAlert,
            enableChatMentionsAlert,
            enableUnexpectedTeleportAlert,
            enableServerBroadcastAlert,
            healthcheckMinutes,
            healthcheckMessage,
            inventoryFullCooldownSeconds,
            lowDurabilityThresholdPercent,
            lowDurabilityThresholdRemaining,
            lowDurabilityCooldownSeconds,
            teleportDistanceThreshold,
            teleportCooldownSeconds,
            chatMentionCooldownSeconds,
            serverBroadcastCooldownSeconds,
            chatMentionKeywords,
            serverBroadcastKeywords
        );
    }

    private static final class ModConfigFile {
        private String webhookUrl = "";
        private boolean enableStartupMessage = true;
        private boolean enableJoinMessage = true;
        private boolean enableDisconnectMessage = true;
        private boolean enableDeathMessage = true;
        private boolean enableHealthcheck = true;
        private boolean enableInventoryFullAlert = false;
        private boolean enableLowDurabilityAlert = false;
        private boolean enableChatMentionsAlert = true;
        private boolean enableUnexpectedTeleportAlert = true;
        private boolean enableServerBroadcastAlert = true;
        private long healthcheckMinutes = 15L;
        private String healthcheckMessage = "Healthcheck: still connected";
        private int inventoryFullCooldownSeconds = 300;
        private int lowDurabilityThresholdPercent = 0;
        private int lowDurabilityThresholdRemaining = 20;
        private int lowDurabilityCooldownSeconds = 60;
        private int teleportDistanceThreshold = 32;
        private int teleportCooldownSeconds = 30;
        private int chatMentionCooldownSeconds = 10;
        private int serverBroadcastCooldownSeconds = 30;
        private List<String> chatMentionKeywords = new ArrayList<>();
        private List<String> serverBroadcastKeywords = new ArrayList<>(List.of("restart in", "bảo trì", "bao tri", "maintenance", "reboot", "shutdown"));

        private ModConfigFile() {
        }

        private ModConfigFile(String webhookUrl, boolean enableStartupMessage, boolean enableJoinMessage, boolean enableDisconnectMessage, boolean enableDeathMessage, boolean enableHealthcheck, boolean enableInventoryFullAlert, boolean enableLowDurabilityAlert, boolean enableChatMentionsAlert, boolean enableUnexpectedTeleportAlert, boolean enableServerBroadcastAlert, long healthcheckMinutes, String healthcheckMessage, int inventoryFullCooldownSeconds, int lowDurabilityThresholdPercent, int lowDurabilityThresholdRemaining, int lowDurabilityCooldownSeconds, int teleportDistanceThreshold, int teleportCooldownSeconds, int chatMentionCooldownSeconds, int serverBroadcastCooldownSeconds, List<String> chatMentionKeywords, List<String> serverBroadcastKeywords) {
            this.webhookUrl = webhookUrl;
            this.enableStartupMessage = enableStartupMessage;
            this.enableJoinMessage = enableJoinMessage;
            this.enableDisconnectMessage = enableDisconnectMessage;
            this.enableDeathMessage = enableDeathMessage;
            this.enableHealthcheck = enableHealthcheck;
            this.enableInventoryFullAlert = enableInventoryFullAlert;
            this.enableLowDurabilityAlert = enableLowDurabilityAlert;
            this.enableChatMentionsAlert = enableChatMentionsAlert;
            this.enableUnexpectedTeleportAlert = enableUnexpectedTeleportAlert;
            this.enableServerBroadcastAlert = enableServerBroadcastAlert;
            this.healthcheckMinutes = healthcheckMinutes;
            this.healthcheckMessage = healthcheckMessage;
            this.inventoryFullCooldownSeconds = inventoryFullCooldownSeconds;
            this.lowDurabilityThresholdPercent = lowDurabilityThresholdPercent;
            this.lowDurabilityThresholdRemaining = lowDurabilityThresholdRemaining;
            this.lowDurabilityCooldownSeconds = lowDurabilityCooldownSeconds;
            this.teleportDistanceThreshold = teleportDistanceThreshold;
            this.teleportCooldownSeconds = teleportCooldownSeconds;
            this.chatMentionCooldownSeconds = chatMentionCooldownSeconds;
            this.serverBroadcastCooldownSeconds = serverBroadcastCooldownSeconds;
            this.chatMentionKeywords = chatMentionKeywords;
            this.serverBroadcastKeywords = serverBroadcastKeywords;
        }

        private ModConfig toConfig() {
            List<String> cleanedChatKeywords = cleanKeywords(chatMentionKeywords);
            List<String> cleanedBroadcastKeywords = cleanKeywords(serverBroadcastKeywords);
            return new ModConfig(
                webhookUrl == null ? "" : webhookUrl,
                enableStartupMessage,
                enableJoinMessage,
                enableDisconnectMessage,
                enableDeathMessage,
                enableHealthcheck,
                enableInventoryFullAlert,
                enableLowDurabilityAlert,
                enableChatMentionsAlert,
                enableUnexpectedTeleportAlert,
                enableServerBroadcastAlert,
                healthcheckMinutes,
                healthcheckMessage == null ? "" : healthcheckMessage,
                inventoryFullCooldownSeconds,
                lowDurabilityThresholdPercent,
                lowDurabilityThresholdRemaining,
                lowDurabilityCooldownSeconds,
                teleportDistanceThreshold,
                teleportCooldownSeconds,
                chatMentionCooldownSeconds,
                serverBroadcastCooldownSeconds,
                cleanedChatKeywords,
                cleanedBroadcastKeywords
            );
        }

        private static List<String> cleanKeywords(List<String> keywords) {
            if (keywords == null || keywords.isEmpty()) {
                return List.of();
            }
            List<String> cleaned = new ArrayList<>();
            for (String keyword : keywords) {
                if (keyword == null || keyword.isBlank()) {
                    continue;
                }
                cleaned.add(keyword.trim());
            }
            return List.copyOf(cleaned);
        }
    }
}
