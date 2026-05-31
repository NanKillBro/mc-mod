package io.github.nankill.mcmod;

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.RuntimeMXBean;
import java.net.InetAddress;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.DisconnectionInfo;
import net.minecraft.text.Text;
import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import oshi.hardware.GraphicsCard;
import oshi.software.os.OSProcess;

public record WebhookPayload(String username, String content, List<Embed> embeds) {
    private static final int MAX_FIELD_VALUE_LEN = 900;

    public static WebhookPayload alert(String title, String description, String color, List<Field> fields) {
        Embed embed = new Embed(safe(title), safe(description), parseColor(color), fields == null ? List.of() : fields);
        return new WebhookPayload("mc-mod", null, List.of(embed));
    }

    public static Field field(String name, String value, boolean inline) {
        return new Field(safe(name), safeLimit(value), inline);
    }

    public static WebhookPayload startup(ModConfig config, MinecraftClient client) {
        if (!config.enableStartupMessage) {
            return empty();
        }

        Instant now = Instant.now();
        List<Field> gameFields = new ArrayList<>();
        gameFields.add(new Field("Player", safe(startupPlayer(client)), true));
        gameFields.add(new Field("Minecraft", safe(gameVersion()), true));
        gameFields.add(new Field("Mod Version", safe(modVersion("mc-mod")), true));
        gameFields.add(new Field("Fabric Loader", safe(modVersion("fabricloader")), true));
        gameFields.add(new Field("Mods Loaded", String.valueOf(FabricLoader.getInstance().getAllMods().size()), true));
        gameFields.add(new Field("Window", safe(windowSize(client)), true));
        gameFields.add(new Field("FPS", safe(String.valueOf(readFps(client))), true));
        gameFields.add(new Field("Game Dir", safeLimit(FabricLoader.getInstance().getGameDir().toString()), false));
        gameFields.add(new Field("Time", DiscordTimestamps.full(now), false));
        gameFields.add(new Field("Relative", DiscordTimestamps.relative(now), false));

        List<Field> systemFields = new ArrayList<>();
        systemFields.add(new Field("OS", safe(osName()), true));
        systemFields.add(new Field("Java", safe(javaName()), true));
        systemFields.add(new Field("Hostname", safe(hostname()), true));
        systemFields.add(new Field("CPU", safe(cpuName()), false));
        systemFields.add(new Field("CPU Cores", safe(cpuCores()), true));
        systemFields.add(new Field("System RAM", safe(systemRam()), true));
        systemFields.add(new Field("Process", safe(processInfo()), true));
        systemFields.add(new Field("Process RSS", safe(processRss()), true));
        systemFields.add(new Field("Heap", safe(heapUsage()), true));
        systemFields.add(new Field("GPU", safeLimit(gpuInfo()), false));

        Embed gameEmbed = new Embed("Client Opened", "Minecraft client has started", parseColor("#f1c40f"), gameFields);
        Embed systemEmbed = new Embed("System Snapshot", "Best-effort machine/runtime details", parseColor("#95a5a6"), systemFields);
        return new WebhookPayload("mc-mod", null, List.of(gameEmbed, systemEmbed));
    }

    public static WebhookPayload join(ModConfig config, SessionState sessionState, MinecraftClient client) {
        if (!config.enableJoinMessage) {
            return empty();
        }
        return build("Join", "Player joined the server", sessionState, null, client, "#2ecc71");
    }

    public static WebhookPayload disconnect(ModConfig config, SessionState sessionState, MinecraftClient client, ClientPlayNetworkHandler handler) {
        if (!config.enableDisconnectMessage) {
            return empty();
        }
        String reason = "No reason provided";
        if (handler != null && handler.getConnection() != null) {
            DisconnectionInfo info = handler.getConnection().getDisconnectionInfo();
            if (info != null && info.reason() != null) {
                reason = info.reason().getString();
            }
        }
        return build("Disconnect", "Player left the server", sessionState, reason, client, "#e74c3c");
    }

    public static WebhookPayload death(ModConfig config, SessionState sessionState, MinecraftClient client, Text message) {
        if (!config.enableDeathMessage) {
            return empty();
        }
        String deathMessage = message == null ? "unknown" : message.getString();
        return build("Death", safe(deathMessage), sessionState, null, client, "#c0392b");
    }

    public static WebhookPayload healthcheck(ModConfig config, SessionState sessionState, MinecraftClient client) {
        if (!config.enableHealthcheck) {
            return empty();
        }

        Embed embed = new Embed(
            "Healthcheck",
            config.healthcheckMessage,
            parseColor("#3498db"),
            List.of(
                new Field("Player", sessionState.playerName(), true),
                new Field("Server", sessionState.serverAddress(), true),
                new Field("Window", safe(windowSize(client)), true),
                new Field("FPS", safe(String.valueOf(readFps(client))), true),
                new Field("CPU (Process)", safe(processCpu()), true),
                new Field("RAM (Heap)", safe(heapUsage()), true),
                new Field("RAM (RSS)", safe(processRss()), true),
                new Field("Checked", DiscordTimestamps.full(Instant.now()), false)
            )
        );
        return new WebhookPayload("mc-mod", null, List.of(embed));
    }

    private static WebhookPayload build(String title, String description, SessionState sessionState, String reason, MinecraftClient client, String color) {
        Instant now = Instant.now();
        List<Field> fields = new ArrayList<>();
        fields.add(new Field("Player", sessionState.playerName(), true));
        fields.add(new Field("Server", sessionState.serverAddress(), true));
        fields.add(new Field("Time", DiscordTimestamps.full(now), false));
        fields.add(new Field("Relative", DiscordTimestamps.relative(now), false));
        if (reason != null && !reason.isBlank()) {
            fields.add(new Field("Reason", reason, false));
        }
        if (client.getCurrentServerEntry() != null) {
            String address = client.getCurrentServerEntry().address;
            if (address != null && !address.isBlank()) {
                fields.add(new Field("Server IP", address, false));
            }
        }
        Embed embed = new Embed(title, description, parseColor(color), fields);
        return new WebhookPayload("mc-mod", null, List.of(embed));
    }

    private static Integer parseColor(String color) {
        if (color == null) return null;
        String s = color.trim();
        if (s.isEmpty()) return null;
        if (s.startsWith("#")) {
            s = s.substring(1);
        } else if (s.startsWith("0x") || s.startsWith("0X")) {
            s = s.substring(2);
        }
        try {
            return Integer.parseInt(s, 16);
        } catch (NumberFormatException e) {
            try {
                return Integer.parseInt(color);
            } catch (NumberFormatException ex) {
                return null;
            }
        }
    }

    private static String gameVersion() {
        try {
            Object version = SharedConstants.getGameVersion();
            Object byName = invokeNoArg(version, "getName");
            if (byName != null) {
                return byName.toString();
            }
            Object byId = invokeNoArg(version, "getId");
            if (byId != null) {
                return byId.toString();
            }
            return version == null ? "unknown" : version.toString();
        } catch (Exception ignored) {
            return "unknown";
        }
    }

    private static String startupPlayer(MinecraftClient client) {
        if (client.player != null) {
            return client.player.getName().getString();
        }
        Object session = invokeNoArg(client, "getSession");
        if (session == null) {
            return "unknown";
        }
        Object username = invokeNoArg(session, "getUsername");
        return username == null ? "unknown" : username.toString();
    }

    private static String modVersion(String modId) {
        return FabricLoader.getInstance()
            .getModContainer(modId)
            .map(container -> container.getMetadata().getVersion().getFriendlyString())
            .orElse("unknown");
    }

    private static String windowSize(MinecraftClient client) {
        if (client == null || client.getWindow() == null) {
            return "unknown";
        }
        return client.getWindow().getWidth() + "x" + client.getWindow().getHeight();
    }

    private static int readFps(MinecraftClient client) {
        if (client == null) return -1;
        // Try common accessor method names
        String[] methods = {"getCurrentFps", "getFps", "getFrameRate", "getFramerate", "getAverageFps", "getFrames"};
        for (String m : methods) {
            Object value = invokeNoArg(client, m);
            if (value instanceof Number number) {
                return number.intValue();
            }
        }
        // Try scanning fields for a field name containing "fps"
        try {
            java.lang.reflect.Field[] fields = MinecraftClient.class.getDeclaredFields();
            for (java.lang.reflect.Field f : fields) {
                String name = f.getName().toLowerCase();
                if (!name.contains("fps") && !name.contains("frame")) continue;
                f.setAccessible(true);
                Object raw = f.get(client);
                if (raw instanceof Number number) {
                    return number.intValue();
                }
            }
        } catch (Exception ignored) {
        }
        return -1;
    }

    private static String javaName() {
        return System.getProperty("java.runtime.name", "java") + " " + System.getProperty("java.runtime.version", "unknown");
    }

    private static String osName() {
        return System.getProperty("os.name", "unknown") + " "
            + System.getProperty("os.version", "unknown") + " ("
            + System.getProperty("os.arch", "unknown") + ")";
    }

    private static String hostname() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception ignored) {
            return "unknown";
        }
    }

    private static String processInfo() {
        RuntimeMXBean runtime = ManagementFactory.getRuntimeMXBean();
        long pid = ProcessHandle.current().pid();
        long uptimeSec = runtime.getUptime() / 1000L;
        return "pid=" + pid + ", up=" + uptimeSec + "s";
    }

    private static String heapUsage() {
        Runtime runtime = Runtime.getRuntime();
        long used = runtime.totalMemory() - runtime.freeMemory();
        long max = runtime.maxMemory();
        return toMiB(used) + " MiB / " + toMiB(max) + " MiB";
    }

    private static String processCpu() {
        try {
            OperatingSystemMXBean bean = ManagementFactory.getPlatformMXBean(OperatingSystemMXBean.class);
            if (bean == null) {
                return "unknown";
            }
            double load = bean.getProcessCpuLoad();
            if (load < 0.0d) {
                return "unknown";
            }
            return String.format("%.1f%%", load * 100.0d);
        } catch (Exception ignored) {
            return "unknown";
        }
    }

    private static String processRss() {
        try {
            SystemInfo systemInfo = new SystemInfo();
            OSProcess process = systemInfo.getOperatingSystem().getProcess((int) ProcessHandle.current().pid());
            if (process == null) {
                return "unknown";
            }
            return toMiB(process.getResidentSetSize()) + " MiB";
        } catch (Exception ignored) {
            return "unknown";
        }
    }

    private static String cpuName() {
        try {
            SystemInfo systemInfo = new SystemInfo();
            CentralProcessor cpu = systemInfo.getHardware().getProcessor();
            if (cpu == null) {
                return "unknown";
            }
            return cpu.getProcessorIdentifier().getName();
        } catch (Exception ignored) {
            return "unknown";
        }
    }

    private static String cpuCores() {
        try {
            SystemInfo systemInfo = new SystemInfo();
            CentralProcessor cpu = systemInfo.getHardware().getProcessor();
            if (cpu == null) {
                return "unknown";
            }
            return cpu.getPhysicalProcessorCount() + " physical / " + cpu.getLogicalProcessorCount() + " logical";
        } catch (Exception ignored) {
            return "unknown";
        }
    }

    private static String systemRam() {
        try {
            SystemInfo systemInfo = new SystemInfo();
            GlobalMemory memory = systemInfo.getHardware().getMemory();
            if (memory == null) {
                return "unknown";
            }
            long used = memory.getTotal() - memory.getAvailable();
            return toMiB(used) + " MiB / " + toMiB(memory.getTotal()) + " MiB";
        } catch (Exception ignored) {
            return "unknown";
        }
    }

    private static String gpuInfo() {
        try {
            SystemInfo systemInfo = new SystemInfo();
            List<GraphicsCard> gpus = systemInfo.getHardware().getGraphicsCards();
            if (gpus == null || gpus.isEmpty()) {
                return "unknown";
            }
            return gpus.stream()
                .map(card -> safe(card.getName()) + " (" + safe(card.getVendor()) + ")")
                .collect(Collectors.joining(" | "));
        } catch (Exception ignored) {
            return "unknown";
        }
    }

    private static long toMiB(long bytes) {
        return bytes / (1024L * 1024L);
    }

    private static Object invokeNoArg(Object target, String methodName) {
        if (target == null) {
            return null;
        }
        try {
            java.lang.reflect.Method method = target.getClass().getMethod(methodName);
            return method.invoke(target);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String safe(String value) {
        if (value == null || value.isBlank()) {
            return "unknown";
        }
        return value;
    }

    private static String safeLimit(String value) {
        String safe = safe(value);
        if (safe.length() <= MAX_FIELD_VALUE_LEN) {
            return safe;
        }
        return safe.substring(0, MAX_FIELD_VALUE_LEN - 3) + "...";
    }

    private static WebhookPayload empty() {
        return new WebhookPayload("", null, List.of());
    }

    public boolean isEmpty() {
        return embeds == null || embeds.isEmpty();
    }

    public record Embed(String title, String description, Integer color, List<Field> fields) {
    }

    public record Field(String name, String value, boolean inline) {
    }
}
