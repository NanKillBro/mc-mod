# mc-mod

A Fabric client mod for Minecraft 1.21.11 that sends operational status updates to a Discord webhook.

The mod is specifically designed for players who frequently AFK in Minecraft. When you are away from your keyboard or sleeping, it can be frustrating to be suddenly kicked from the server without knowing when or why, or to be unexpectedly killed without your knowledge. This mod gives you peace of mind by sending startup, join, disconnect, death, and periodic healthcheck notifications directly to your Discord, keeping you informed about your account's status at all times.

## Table of Contents

- [Features](#features)
- [What This Mod Is Not](#what-this-mod-is-not)
- [Requirements](#requirements)
- [Quick Start](#quick-start)
- [Configuration](#configuration)
- [Architecture](#architecture)
- [Webhook Behavior](#webhook-behavior)
- [Build and Test](#build-and-test)
- [Troubleshooting](#troubleshooting)
- [Project Structure](#project-structure)
- [Security and Privacy](#security-and-privacy)
- [Roadmap](#roadmap)
- [License](#license)

## Features

- Startup notification when the client finishes initialization.
- Join and disconnect notifications based on client connection lifecycle events.
- Death notification sourced from vanilla `DeathMessageS2CPacket`.
- Periodic healthcheck notifications with runtime metrics.
- AFK safety alerts for inventory full, low durability, chat mentions, unexpected teleports, and server restart/broadcast messages.
- Asynchronous webhook delivery with retry/backoff.

## What This Mod Is Not

This mod is not a cheat mod.

Technical evidence:
- It does not modify movement, combat, reach, knockback, inventory, or world simulation.
- It does not inject automated gameplay actions.
- It does not spoof gameplay packets to gain in-game advantages.
- Death reporting is receive-side observation (`ClientPlayNetworkHandler#onDeathMessage`) and only mirrors vanilla data to webhook.
- Code paths focus on lifecycle observation, packet observation, scheduling, and HTTP delivery.

Direct audit entry points:
- [src/main/java/io/github/nankill/mcmod/DeathMessageMixin.java](src/main/java/io/github/nankill/mcmod/DeathMessageMixin.java)
- [src/main/java/io/github/nankill/mcmod/McModClient.java](src/main/java/io/github/nankill/mcmod/McModClient.java)
- [src/main/java/io/github/nankill/mcmod/WebhookService.java](src/main/java/io/github/nankill/mcmod/WebhookService.java)

## Requirements

- Minecraft: `1.21.11`
- Fabric Loader: `0.19.2`
- Fabric API: `0.141.4+1.21.11`
- Yarn mappings: `1.21.11+build.6`
- Java: `21`
- Gradle: `9.5.0`

Pinned versions are defined in [gradle.properties](gradle.properties) and [build.gradle](build.gradle).

Repository note:
- Java and Gradle installation are expected to come from your system environment or Gradle Wrapper.

## Quick Start

1. Build the mod once.
2. Launch Minecraft with Fabric and include the built mod jar.
3. Edit `config/mc-mod.json` and set a valid Discord webhook URL.
4. Join a server and verify notifications.

## Configuration

The mod loads configuration from `config/mc-mod.json`.

If the file does not exist, default values are generated on first launch.

### Configuration Fields

- `webhookUrl`: Discord webhook endpoint.
- `enableStartupMessage`: Toggle startup notification.
- `enableJoinMessage`: Toggle join notification.
- `enableDisconnectMessage`: Toggle disconnect notification.
- `enableDeathMessage`: Toggle death notification.
- `enableHealthcheck`: Toggle periodic healthcheck notification.
- `enableInventoryFullAlert`: Toggle inventory-full alert.
- `enableLowDurabilityAlert`: Toggle low-durability alert.
- `enableChatMentionsAlert`: Toggle chat mention / PM alert.
- `enableUnexpectedTeleportAlert`: Toggle teleport / dimension-change alert.
- `enableServerBroadcastAlert`: Toggle server broadcast keyword alert.
- `healthcheckMinutes`: Healthcheck interval in minutes (`>= 1`).
- `healthcheckMessage`: Custom healthcheck message body.
- `inventoryFullCooldownSeconds`: Minimum delay between inventory-full alerts.
- `lowDurabilityThresholdPercent`: Optional percent-based durability threshold (`0` disables percent mode).
- `lowDurabilityThresholdRemaining`: Remaining durability threshold when percent mode is disabled.
- `lowDurabilityCooldownSeconds`: Minimum delay between low-durability alerts.
- `teleportDistanceThreshold`: Distance threshold for unexpected teleport alerts.
- `teleportCooldownSeconds`: Minimum delay between teleport alerts.
- `chatMentionCooldownSeconds`: Minimum delay between chat mention alerts.
- `serverBroadcastCooldownSeconds`: Minimum delay between server broadcast alerts.
- `chatMentionKeywords`: Extra aliases to match as mentions.
- `serverBroadcastKeywords`: Keywords used to detect restart / maintenance broadcasts.

### Example

```json
{
  "webhookUrl": "https://discord.com/api/webhooks/your-webhook-id/your-webhook-token",
  "enableStartupMessage": true,
  "enableJoinMessage": true,
  "enableDisconnectMessage": true,
  "enableDeathMessage": true,
  "enableHealthcheck": true,
  "enableInventoryFullAlert": false,
  "enableLowDurabilityAlert": false,
  "enableChatMentionsAlert": true,
  "enableUnexpectedTeleportAlert": true,
  "enableServerBroadcastAlert": true,
  "healthcheckMinutes": 5,
  "healthcheckMessage": "Healthcheck: still connected",
  "inventoryFullCooldownSeconds": 300,
  "lowDurabilityThresholdPercent": 0,
  "lowDurabilityThresholdRemaining": 20,
  "lowDurabilityCooldownSeconds": 60,
  "teleportDistanceThreshold": 32,
  "teleportCooldownSeconds": 30,
  "chatMentionCooldownSeconds": 10,
  "serverBroadcastCooldownSeconds": 30,
  "chatMentionKeywords": [],
  "serverBroadcastKeywords": ["restart in", "bảo trì", "bao tri", "maintenance", "reboot", "shutdown"]
}
```

## Architecture

High-level flow:
1. Event or packet hook triggers.
2. Payload factory builds a typed `WebhookPayload`.
3. Payload is pushed into `WebhookService` queue.
4. Background worker serializes payload and delivers via `HttpClient`.
5. Delivery errors retry with exponential backoff.

Core components:
- [src/main/java/io/github/nankill/mcmod/McModClient.java](src/main/java/io/github/nankill/mcmod/McModClient.java): entrypoint and lifecycle wiring.
- [src/main/java/io/github/nankill/mcmod/DeathMessageMixin.java](src/main/java/io/github/nankill/mcmod/DeathMessageMixin.java): death packet hook.
- [src/main/java/io/github/nankill/mcmod/ModConfig.java](src/main/java/io/github/nankill/mcmod/ModConfig.java): typed config loading/validation.
- [src/main/java/io/github/nankill/mcmod/WebhookPayload.java](src/main/java/io/github/nankill/mcmod/WebhookPayload.java): payload construction.
- [src/main/java/io/github/nankill/mcmod/WebhookService.java](src/main/java/io/github/nankill/mcmod/WebhookService.java): async queue + delivery.
- [src/main/java/io/github/nankill/mcmod/HealthcheckScheduler.java](src/main/java/io/github/nankill/mcmod/HealthcheckScheduler.java): periodic scheduler.
- [src/main/resources/mc-mod.mixins.json](src/main/resources/mc-mod.mixins.json): mixin registration.
- [src/main/resources/fabric.mod.json](src/main/resources/fabric.mod.json): Fabric metadata.

## Webhook Behavior

- Payload includes `username`, optional `content`, and `embeds`.
- Embed color is serialized as numeric integer (Discord requirement).
- Startup payload includes game/runtime/system snapshot fields.
- Death payload is emitted only when packet `playerId` matches the local player.
- Healthcheck payload includes window size, FPS, process CPU, heap, and RSS memory.

Typical logs:
- `mc-mod: Sending webhook payload: {...}`
- `mc-mod: Webhook delivered, status=204`
- `mc-mod: Webhook delivery failed, status=400, body=...`

## Build and Test

Build and test with Gradle Wrapper (recommended):

```bash
./gradlew test
```

If your repository does not include Gradle Wrapper files, use a compatible system Gradle installation:

```bash
gradle test
```

## Troubleshooting

- Unsupported class version errors: ensure Java 21 is active and your `JAVA_HOME` points to a Java 21 installation.
- Loom/plugin resolution issues: verify Fabric Maven in [settings.gradle](settings.gradle).
- Discord `400` response: inspect logged JSON and verify payload/field formats.
- No death notification: verify `enableDeathMessage=true` and ensure the death was for the local player.

## Project Structure

- [build.gradle](build.gradle)
- [settings.gradle](settings.gradle)
- [gradle.properties](gradle.properties)
- [src/main/java/io/github/nankill/mcmod](src/main/java/io/github/nankill/mcmod)
- [src/main/resources](src/main/resources)

## Security and Privacy

- Do not commit `config/mc-mod.json` with a real webhook URL.
- Use test webhook endpoints for development.
- Startup/system snapshots include machine/runtime details by design.

## Roadmap

- Add Gradle wrapper (`./gradlew`) for easier onboarding.
- Add CI build with Java 21 + Gradle 9.5.0.
- Add focused tests around payload serialization and notification gating.

## License

This project is licensed under the GNU General Public License v3.0 only.
See [LICENSE](LICENSE) for the full text.

