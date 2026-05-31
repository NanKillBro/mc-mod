package io.github.nankill.mcmod;

import java.time.Instant;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;

public final class SessionState {
    private volatile Instant joinedAt;
    private volatile Instant disconnectedAt;
    private volatile String serverAddress;
    private volatile String playerName;

    public void onJoin(MinecraftClient client) {
        this.joinedAt = Instant.now();
        this.disconnectedAt = null;
        this.serverAddress = serverAddress(client);
        this.playerName = playerName(client);
    }

    public void onDisconnect() {
        this.disconnectedAt = Instant.now();
    }

    public Instant joinedAt() {
        return joinedAt == null ? Instant.now() : joinedAt;
    }

    public Instant disconnectedAt() {
        return disconnectedAt == null ? Instant.now() : disconnectedAt;
    }

    public String serverAddress() {
        return serverAddress == null ? "singleplayer" : serverAddress;
    }

    public String playerName() {
        return playerName == null ? "unknown" : playerName;
    }

    private static String serverAddress(MinecraftClient client) {
        ServerInfo server = client.getCurrentServerEntry();
        if (server == null || server.address == null || server.address.isBlank()) {
            return "singleplayer";
        }
        return server.address;
    }

    private static String playerName(MinecraftClient client) {
        if (client.player == null) {
            return "unknown";
        }
        return client.player.getName().getString();
    }
}
