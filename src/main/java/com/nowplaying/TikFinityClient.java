package com.nowplaying;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Listens to the TikFinity desktop app's local WebSocket (ws://127.0.0.1:21213/ by default)
 * and queues the username of every new follower. Reconnects on its own if TikFinity is closed or restarted.
 */
public class TikFinityClient {
    private static final int MAX_QUEUE = 200;
    private static final long DUPLICATE_WINDOW_MS = 60_000;

    public final ConcurrentLinkedQueue<String> followers = new ConcurrentLinkedQueue<>();
    public volatile boolean connected = false;

    private final FollowSettings settings;
    private final HttpClient http = HttpClient.newHttpClient();
    private final ScheduledExecutorService sched = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "NowPlaying-TikFinity");
        t.setDaemon(true);
        return t;
    });
    private final AtomicBoolean reconnectPending = new AtomicBoolean(false);
    private final Map<String, Long> recent = new HashMap<>();
    private volatile int delaySec = 3;

    public TikFinityClient(FollowSettings settings) {
        this.settings = settings;
    }

    public void start() {
        sched.execute(this::connect);
    }

    private void connect() {
        try {
            URI uri = URI.create("ws://" + settings.host + ":" + settings.port + "/");
            http.newWebSocketBuilder()
                    .connectTimeout(Duration.ofSeconds(4))
                    .buildAsync(uri, new Listener())
                    .whenComplete((ws, err) -> {
                        if (err != null) {
                            connected = false;
                            scheduleReconnect();
                        }
                    });
        } catch (Exception e) {
            connected = false;
            scheduleReconnect();
        }
    }

    private void scheduleReconnect() {
        if (!reconnectPending.compareAndSet(false, true)) return;
        int d = delaySec;
        delaySec = Math.min(15, delaySec + 3);
        sched.schedule(() -> {
            reconnectPending.set(false);
            connect();
        }, d, TimeUnit.SECONDS);
    }

    private class Listener implements WebSocket.Listener {
        private final StringBuilder buf = new StringBuilder();

        @Override
        public void onOpen(WebSocket ws) {
            connected = true;
            delaySec = 3;
            ws.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            buf.append(data);
            if (last) {
                String msg = buf.toString();
                buf.setLength(0);
                try { handle(msg); } catch (Exception ignored) {}
            }
            ws.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket ws, int statusCode, String reason) {
            connected = false;
            scheduleReconnect();
            return null;
        }

        @Override
        public void onError(WebSocket ws, Throwable error) {
            connected = false;
            scheduleReconnect();
        }
    }

    private static String str(JsonObject o, String k) {
        if (o == null || !o.has(k)) return "";
        JsonElement e = o.get(k);
        return e.isJsonPrimitive() ? e.getAsString().trim() : "";
    }

    /** Messages look like {"event":"follow","data":{...}}. */
    void handle(String msg) {
        JsonElement root = JsonParser.parseString(msg);
        if (!root.isJsonObject()) return;
        JsonObject o = root.getAsJsonObject();
        String event = str(o, "event");
        JsonObject data = o.has("data") && o.get("data").isJsonObject() ? o.getAsJsonObject("data") : null;
        if (data == null) return;

        boolean follow = event.equalsIgnoreCase("follow")
                || (event.equalsIgnoreCase("social") && str(data, "displayType").toLowerCase().contains("follow"));
        if (!follow) return;

        JsonObject user = data.has("user") && data.get("user").isJsonObject() ? data.getAsJsonObject("user") : null;
        String name = str(data, "uniqueId");
        if (name.isEmpty()) name = str(user, "uniqueId");
        if (name.isEmpty()) name = str(data, "nickname");
        if (name.isEmpty()) name = str(user, "nickname");
        if (name.isEmpty()) return;

        // TikTok can report the same follow more than once (and "social" duplicates "follow")
        long now = System.currentTimeMillis();
        synchronized (recent) {
            recent.values().removeIf(t -> now - t > DUPLICATE_WINDOW_MS);
            if (recent.containsKey(name.toLowerCase())) return;
            recent.put(name.toLowerCase(), now);
        }
        if (followers.size() < MAX_QUEUE) followers.add(name);
    }
}
