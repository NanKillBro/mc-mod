package io.github.nankill.mcmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public final class WebhookService {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final Duration INITIAL_BACKOFF = Duration.ofSeconds(5);
    private static final Duration MAX_BACKOFF = Duration.ofMinutes(5);
    private static final Duration MAX_SINGLE_BACKOFF = Duration.ofSeconds(5);

    private final ModConfig config;
    private final HttpClient httpClient;
    private final BlockingQueue<WebhookPayload> queue;
    private final ExecutorService worker;

    public WebhookService(ModConfig config) {
        this.config = config;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        this.queue = new LinkedBlockingQueue<>();
        this.worker = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "mc-mod-webhook");
            thread.setDaemon(true);
            return thread;
        });
        this.worker.submit(this::drainQueue);
    }

    public void enqueue(WebhookPayload payload) {
        if (payload == null || payload.isEmpty() || config.webhookUrl == null || config.webhookUrl.isBlank()) {
            return;
        }
        queue.offer(payload);
    }

    private void drainQueue() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                WebhookPayload payload = queue.take();
                sendWithRetry(payload);
            } catch (InterruptedException interruptedException) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private void sendWithRetry(WebhookPayload payload) {
        Duration delay = INITIAL_BACKOFF;
        while (true) {
            try {
                if (send(payload)) {
                    return;
                }
            } catch (Exception exception) {
                ModLog.warn("Webhook send failed", exception);
            }
            sleep(delay);
            if (delay.compareTo(MAX_BACKOFF) < 0) {
                long nextSeconds = Math.min(delay.toSeconds() * 2L, MAX_BACKOFF.toSeconds());
                delay = Duration.ofSeconds(nextSeconds);
            } else {
                delay = MAX_SINGLE_BACKOFF;
            }
        }
    }

    private boolean send(WebhookPayload payload) throws IOException, InterruptedException {
        String body = GSON.toJson(payload);
        ModLog.info("Sending webhook payload: " + body);
        HttpRequest request = HttpRequest.newBuilder(URI.create(config.webhookUrl))
            .timeout(Duration.ofSeconds(15))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        int status = response.statusCode();
        if (status >= 200 && status < 300) {
            ModLog.info("Webhook delivered, status=" + status);
            return true;
        }
        String respBody = response.body();
        String errMsg = "Webhook delivery failed, status=" + status + ", body=" + (respBody == null ? "" : respBody);
        ModLog.warn(errMsg, null);
        // Also print to stderr for immediate console visibility during debugging
        System.err.println(errMsg);
        if (respBody != null && !respBody.isBlank()) {
            System.err.println("Response body: ");
            System.err.println(respBody);
        }
        return false;
    }

    private static void sleep(Duration duration) {
        try {
            TimeUnit.MILLISECONDS.sleep(duration.toMillis());
        } catch (InterruptedException interruptedException) {
            Thread.currentThread().interrupt();
        }
    }
}
