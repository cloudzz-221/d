package com.nowplaying;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Follow-alert position, size and TikFinity connection. Saved to config/nowplaying_follow.json. */
public class FollowSettings {
    public static final float MIN_SCALE = 0.5f, MAX_SCALE = 3.0f;

    public String host = "127.0.0.1";
    public int port = 21213;
    public boolean customPos = false;   // false = top center
    public int posX = 0, posY = 0;
    public float scale = 1.0f;

    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("nowplaying_follow.json");

    public void load() {
        try {
            if (!Files.exists(file)) { save(); return; }
            JsonObject o = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            if (o.has("host")) host = o.get("host").getAsString().trim();
            if (o.has("port")) port = o.get("port").getAsInt();
            if (o.has("customPos")) customPos = o.get("customPos").getAsBoolean();
            if (o.has("posX")) posX = o.get("posX").getAsInt();
            if (o.has("posY")) posY = o.get("posY").getAsInt();
            if (o.has("scale")) scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, o.get("scale").getAsFloat()));
        } catch (Exception ignored) {}
    }

    public void save() {
        try {
            JsonObject o = new JsonObject();
            o.addProperty("host", host);
            o.addProperty("port", port);
            o.addProperty("customPos", customPos);
            o.addProperty("posX", posX);
            o.addProperty("posY", posY);
            o.addProperty("scale", scale);
            Files.writeString(file, o.toString());
        } catch (Exception ignored) {}
    }
}
