package io.github.nankill.mcmod;

import com.mojang.authlib.GameProfile;
import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public final class AlertController {
    private final ModConfig config;
    private final SessionState sessionState;
    private final WebhookService webhookService;
    private final AlertState state = new AlertState();

    public AlertController(ModConfig config, SessionState sessionState, WebhookService webhookService) {
        this.config = config;
        this.sessionState = sessionState;
        this.webhookService = webhookService;
    }

    public void onJoin(MinecraftClient client) {
        state.reset(client);
    }

    public void onDisconnect() {
        state.reset(null);
    }

    public void onClientTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) {
            return;
        }

        checkInventoryFull(client);
        checkLowDurability(client);
        checkUnexpectedTeleport(client);
    }

    public void onChatMessage(Text message, GameProfile sender) {
        if (!config.enableChatMentionsAlert || message == null) {
            return;
        }

        String rawMessage = message.getString();
        if (rawMessage == null || rawMessage.isBlank()) {
            return;
        }

        String senderName = sender == null ? "" : sender.toString();
        if (!senderName.isBlank() && normalize(senderName).equals(normalize(sessionState.playerName()))) {
            return;
        }

        if (!isMentionMessage(rawMessage)) {
            return;
        }

        if (!state.canSend(AlertType.CHAT_MENTION, config.chatMentionCooldownSeconds)) {
            return;
        }

        webhookService.enqueue(buildAlert(
            "💬 Chat Mention",
            "You were mentioned or whispered to",
            "#8e44ad",
            List.of(
                WebhookPayload.field("Player", sessionState.playerName(), true),
                WebhookPayload.field("Server", sessionState.serverAddress(), true),
                WebhookPayload.field("Sender", senderName.isBlank() ? "unknown" : senderName, true),
                WebhookPayload.field("Message", rawMessage, false)
            )
        ));
    }

    public void onGameMessage(Text message, boolean overlay) {
        if (!config.enableServerBroadcastAlert || message == null) {
            return;
        }

        String rawMessage = message.getString();
        if (rawMessage == null || rawMessage.isBlank()) {
            return;
        }

        if (!containsAnyKeyword(rawMessage, config.serverBroadcastKeywords)) {
            return;
        }

        if (!state.canSend(AlertType.SERVER_BROADCAST, config.serverBroadcastCooldownSeconds)) {
            return;
        }

        webhookService.enqueue(buildAlert(
            "🚨 Server Broadcast",
            overlay ? "Server sent an action-bar alert" : "Server sent an important message",
            "#d35400",
            List.of(
                WebhookPayload.field("Player", sessionState.playerName(), true),
                WebhookPayload.field("Server", sessionState.serverAddress(), true),
                WebhookPayload.field("Overlay", String.valueOf(overlay), true),
                WebhookPayload.field("Message", rawMessage, false)
            )
        ));
    }

    private void checkInventoryFull(MinecraftClient client) {
        if (!config.enableInventoryFullAlert) {
            return;
        }

        if (!isInventoryFull(client.player.getInventory())) {
            state.setInventoryFull(false);
            return;
        }

        if (state.isInventoryFull()) {
            return;
        }

        if (!state.canSend(AlertType.INVENTORY_FULL, config.inventoryFullCooldownSeconds)) {
            return;
        }

        state.setInventoryFull(true);
        webhookService.enqueue(buildAlert(
            "🔔 Inventory Full",
            "Your inventory has no free slots left",
            "#f39c12",
            List.of(
                WebhookPayload.field("Player", sessionState.playerName(), true),
                WebhookPayload.field("Server", sessionState.serverAddress(), true),
                WebhookPayload.field("Status", "All slots are occupied", false)
            )
        ));
    }

    private void checkLowDurability(MinecraftClient client) {
        if (!config.enableLowDurabilityAlert) {
            return;
        }

        ItemStack stack = client.player.getMainHandStack();
        if (stack.isEmpty() || !stack.isDamageable()) {
            state.setLowDurabilityArmed(false);
            return;
        }

        int maxDamage = stack.getMaxDamage();
        if (maxDamage <= 0) {
            state.setLowDurabilityArmed(false);
            return;
        }

        int remaining = maxDamage - stack.getDamage();
        int threshold = lowDurabilityThreshold(stack);
        if (remaining > threshold) {
            state.setLowDurabilityArmed(true);
            return;
        }

        if (!state.isLowDurabilityArmed()) {
            return;
        }

        if (!state.canSend(AlertType.LOW_DURABILITY, config.lowDurabilityCooldownSeconds)) {
            return;
        }

        state.setLowDurabilityArmed(false);
        webhookService.enqueue(buildAlert(
            "⚠️ Low Durability",
            "Your main-hand tool is close to breaking",
            "#c0392b",
            List.of(
                WebhookPayload.field("Player", sessionState.playerName(), true),
                WebhookPayload.field("Server", sessionState.serverAddress(), true),
                WebhookPayload.field("Item", stack.getName().getString(), true),
                WebhookPayload.field("Durability", remaining + " / " + maxDamage, true),
                WebhookPayload.field("Threshold", threshold + " remaining", true)
            )
        ));
    }

    private void checkUnexpectedTeleport(MinecraftClient client) {
        if (!config.enableUnexpectedTeleportAlert) {
            return;
        }

        RegistryKey<World> currentWorld = client.world.getRegistryKey();
        Vec3d currentPos = playerPosition(client);
        if (!state.hasSnapshot()) {
            state.updateSnapshot(currentWorld, currentPos);
            return;
        }

        if (!state.canSend(AlertType.TELEPORT, config.teleportCooldownSeconds)) {
            state.updateSnapshot(currentWorld, currentPos);
            return;
        }

        if (state.hasWorldChanged(currentWorld)) {
            state.updateSnapshot(currentWorld, currentPos);
            webhookService.enqueue(buildAlert(
                "🚨 Dimension Change",
                "You were moved to another dimension",
                "#16a085",
                List.of(
                    WebhookPayload.field("Player", sessionState.playerName(), true),
                    WebhookPayload.field("Server", sessionState.serverAddress(), true),
                    WebhookPayload.field("Dimension", currentWorld.getValue().toString(), false),
                    WebhookPayload.field("Position", formatPosition(currentPos), false)
                )
            ));
            return;
        }

        double distance = state.distanceFromSnapshot(currentPos);
        if (distance < config.teleportDistanceThreshold) {
            state.updateSnapshot(currentWorld, currentPos);
            return;
        }

        state.updateSnapshot(currentWorld, currentPos);
        webhookService.enqueue(buildAlert(
            "🚨 Unexpected Teleport",
            "You moved far away from your last AFK position",
            "#2980b9",
            List.of(
                WebhookPayload.field("Player", sessionState.playerName(), true),
                WebhookPayload.field("Server", sessionState.serverAddress(), true),
                WebhookPayload.field("Distance", String.format(Locale.ROOT, "%.1f blocks", distance), true),
                WebhookPayload.field("Position", formatPosition(currentPos), false)
            )
        ));
    }

    private boolean isInventoryFull(PlayerInventory inventory) {
        int size = inventory.size();
        for (int index = 0; index < size; index++) {
            if (inventory.getStack(index).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private int lowDurabilityThreshold(ItemStack stack) {
        if (config.lowDurabilityThresholdPercent > 0) {
            int maxDamage = stack.getMaxDamage();
            return Math.max(1, (int) Math.ceil(maxDamage * (config.lowDurabilityThresholdPercent / 100.0d)));
        }
        return config.lowDurabilityThresholdRemaining;
    }

    private boolean isMentionMessage(String message) {
        String normalizedMessage = normalize(message);
        String playerName = normalize(sessionState.playerName());
        if (!playerName.isBlank() && containsWord(normalizedMessage, playerName)) {
            return true;
        }

        for (String keyword : config.chatMentionKeywords) {
            if (keyword != null && !keyword.isBlank() && containsWord(normalizedMessage, normalize(keyword))) {
                return true;
            }
        }

        return containsAnyKeyword(normalizedMessage, List.of("/msg", "/tell", "/w", "whisper", "pm"));
    }

    private boolean containsAnyKeyword(String message, List<String> keywords) {
        String normalizedMessage = normalize(message);
        for (String keyword : keywords) {
            if (keyword == null || keyword.isBlank()) {
                continue;
            }
            if (normalizedMessage.contains(normalize(keyword))) {
                return true;
            }
        }
        return false;
    }

    private boolean containsWord(String message, String keyword) {
        if (message.isBlank() || keyword.isBlank()) {
            return false;
        }
        return message.contains(keyword);
    }

    private WebhookPayload buildAlert(String title, String description, String color, List<WebhookPayload.Field> fields) {
        return WebhookPayload.alert(title, description, color, fields);
    }

    private String formatPosition(Vec3d position) {
        return String.format(Locale.ROOT, "%.1f, %.1f, %.1f", position.x, position.y, position.z);
    }

    private static Vec3d playerPosition(MinecraftClient client) {
        return new Vec3d(client.player.getX(), client.player.getY(), client.player.getZ());
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String normalized = Normalizer.normalize(value, Form.NFKD);
        normalized = normalized.replaceAll("\\p{M}+", "");
        normalized = normalized.toLowerCase(Locale.ROOT);
        return normalized.trim();
    }

    private enum AlertType {
        INVENTORY_FULL,
        LOW_DURABILITY,
        CHAT_MENTION,
        TELEPORT,
        SERVER_BROADCAST
    }

    private static final class AlertState {
        private boolean inventoryFull;
        private boolean lowDurabilityArmed;
        private RegistryKey<World> lastWorld;
        private Vec3d lastPosition;
        private long inventoryFullAt;
        private long lowDurabilityAt;
        private long chatMentionAt;
        private long teleportAt;
        private long serverBroadcastAt;

        void reset(MinecraftClient client) {
            inventoryFull = false;
            lowDurabilityArmed = false;
            if (client != null && client.world != null && client.player != null) {
                lastWorld = client.world.getRegistryKey();
                lastPosition = playerPosition(client);
            } else {
                lastWorld = null;
                lastPosition = null;
            }
        }

        boolean canSend(AlertType type, int cooldownSeconds) {
            long now = System.currentTimeMillis();
            long cooldownMillis = Math.max(0, cooldownSeconds) * 1000L;
            return switch (type) {
                case INVENTORY_FULL -> allow(now, cooldownMillis, inventoryFullAt, value -> inventoryFullAt = value);
                case LOW_DURABILITY -> allow(now, cooldownMillis, lowDurabilityAt, value -> lowDurabilityAt = value);
                case CHAT_MENTION -> allow(now, cooldownMillis, chatMentionAt, value -> chatMentionAt = value);
                case TELEPORT -> allow(now, cooldownMillis, teleportAt, value -> teleportAt = value);
                case SERVER_BROADCAST -> allow(now, cooldownMillis, serverBroadcastAt, value -> serverBroadcastAt = value);
            };
        }

        boolean isInventoryFull() {
            return inventoryFull;
        }

        void setInventoryFull(boolean inventoryFull) {
            this.inventoryFull = inventoryFull;
        }

        boolean isLowDurabilityArmed() {
            return lowDurabilityArmed;
        }

        void setLowDurabilityArmed(boolean lowDurabilityArmed) {
            this.lowDurabilityArmed = lowDurabilityArmed;
        }

        boolean hasSnapshot() {
            return lastWorld != null && lastPosition != null;
        }

        void updateSnapshot(RegistryKey<World> world, Vec3d position) {
            lastWorld = world;
            lastPosition = position;
        }

        boolean hasWorldChanged(RegistryKey<World> currentWorld) {
            return lastWorld != null && currentWorld != null && !lastWorld.equals(currentWorld);
        }

        double distanceFromSnapshot(Vec3d position) {
            if (lastPosition == null || position == null) {
                return 0.0d;
            }
            return lastPosition.distanceTo(position);
        }

        private interface StampSetter {
            void set(long stamp);
        }

        private boolean allow(long now, long cooldownMillis, long lastStamp, StampSetter setter) {
            if (now - lastStamp < cooldownMillis) {
                return false;
            }
            setter.set(now);
            return true;
        }
    }
}