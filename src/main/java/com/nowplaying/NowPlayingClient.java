package com.nowplaying;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class NowPlayingClient implements ClientModInitializer {
    public static final SpotifyService SPOTIFY = new SpotifyService();
    public static final Settings SETTINGS = new Settings();
    public static final ArtCache ART = new ArtCache();
    public static final PlayerUi UI = new PlayerUi(SPOTIFY, SETTINGS, ART);
    public static final FollowSettings FOLLOW_SETTINGS = new FollowSettings();
    public static final TikFinityClient TIKFINITY = new TikFinityClient(FOLLOW_SETTINGS);
    public static final FollowAlert FOLLOW_ALERT = new FollowAlert(TIKFINITY, FOLLOW_SETTINGS, SETTINGS);

    public static KeyBinding loginKey, settingsKey, mouseKey, followEditKey;

    /** GLFW key code a keybinding is currently set to, or -1 if it is not a keyboard key. */
    public static int keyCode(KeyBinding kb) {
        try {
            InputUtil.Key k = InputUtil.fromTranslationKey(kb.getBoundKeyTranslationKey());
            if (k.getCategory() == InputUtil.Type.KEYSYM) return k.getCode();
        } catch (Exception ignored) {}
        return -1;
    }

    @Override
    public void onInitializeClient() {
        SETTINGS.load();
        SPOTIFY.start();
        FOLLOW_SETTINGS.load();
        TIKFINITY.start();

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("nowplaying", "main"));
        loginKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.nowplaying.login", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, category));
        settingsKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.nowplaying.settings", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, category));
        mouseKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.nowplaying.mouse", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, category));
        followEditKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.nowplaying.follow_edit", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_N, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (loginKey.wasPressed()) SPOTIFY.login();
            while (settingsKey.wasPressed()) open(client, true);
            while (mouseKey.wasPressed()) open(client, false);
            while (followEditKey.wasPressed()) {
                if (client.currentScreen == null && client.player != null) {
                    client.setScreen(new FollowEditScreen(FOLLOW_ALERT, FOLLOW_SETTINGS, TIKFINITY));
                }
            }
        });

        HudElementRegistry.attachElementAfter(
                VanillaHudElements.MISC_OVERLAYS,
                Identifier.of("nowplaying", "hud"),
                (ctx, tickCounter) -> {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    if (mc.options.hudHidden) return;
                    // while the mouse screen is open it draws the player itself
                    if (mc.currentScreen instanceof NowPlayingScreen) return;
                    if (UI.expanded) UI.expanded = false;   // collapse smoothly after closing the screen
                    UI.render(ctx, mc, -9999f, -9999f, false);
                });

        // follow alert, drawn above the music player
        HudElementRegistry.attachElementAfter(
                Identifier.of("nowplaying", "hud"),
                Identifier.of("nowplaying", "follow_alert"),
                (ctx, tickCounter) -> {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    if (mc.options.hudHidden) return;
                    if (mc.currentScreen instanceof FollowEditScreen) return;   // the editor draws the preview
                    FOLLOW_ALERT.renderLive(ctx, mc);
                });
    }

    private static void open(MinecraftClient client, boolean withSettings) {
        if (client.currentScreen == null && client.player != null) {
            client.setScreen(new NowPlayingScreen(UI, SETTINGS, SPOTIFY, withSettings));
        }
    }
}
