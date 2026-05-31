package io.github.nankill.mcmod;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.MinecraftClient;

public final class HealthcheckScheduler {
    private static final AtomicBoolean STARTED = new AtomicBoolean(false);
    private static ScheduledExecutorService executor;

    private HealthcheckScheduler() {
    }

    public static void startIfNeeded(ModConfig config, SessionState sessionState, MinecraftClient client, WebhookService webhookService) {
        if (!config.enableHealthcheck || config.healthcheckMinutes < 1L || !STARTED.compareAndSet(false, true)) {
            return;
        }
        ThreadFactory threadFactory = runnable -> {
            Thread thread = new Thread(runnable, "mc-mod-healthcheck");
            thread.setDaemon(true);
            return thread;
        };
        executor = Executors.newSingleThreadScheduledExecutor(threadFactory);
        long periodMinutes = config.healthcheckMinutes;
        executor.scheduleAtFixedRate(() -> {
            if (client.player == null || client.getCurrentServerEntry() == null) {
                return;
            }
            webhookService.enqueue(WebhookPayload.healthcheck(config, sessionState, client));
        }, periodMinutes, periodMinutes, TimeUnit.MINUTES);
    }

    public static void stop() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        STARTED.set(false);
    }
}
