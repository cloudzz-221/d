package com.nowplaying;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Edit mode for the follow alert: drag to move, corner handle to resize. Press the edit key or Esc to finish. */
public class FollowEditScreen extends Screen {
    private final FollowAlert alert;
    private final FollowSettings fs;
    private final TikFinityClient tik;

    private boolean prevDown = true, prevKey = true, init = false;
    private int drag = 0;            // 1 move, 2 resize
    private float dx, dy;
    private boolean dirty = false;

    public FollowEditScreen(FollowAlert alert, FollowSettings fs, TikFinityClient tik) {
        super(Text.literal("Follow alert editor"));
        this.alert = alert;
        this.fs = fs;
        this.tik = tik;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
    }

    public void removed() {
        fs.save();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        long win = mc.getWindow().getHandle();
        int code = NowPlayingClient.keyCode(NowPlayingClient.followEditKey);
        boolean down = GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean key = code >= 0 && GLFW.glfwGetKey(win, code) == GLFW.GLFW_PRESS;
        if (!init) { init = true; prevDown = down; prevKey = key; }
        boolean pressed = down && !prevDown, released = !down && prevDown, keyEdge = key && !prevKey;
        prevDown = down;
        prevKey = key;
        if (keyEdge) { close(); return; }

        alert.layout(mc);
        if (pressed) {
            if (alert.onHandle(mouseX, mouseY)) {
                pin();
                drag = 2;
                dx = (mouseX - alert.px) - FollowAlert.W * alert.s;
            } else if (alert.onCard(mouseX, mouseY)) {
                pin();
                drag = 1;
                dx = mouseX - alert.px;
                dy = mouseY - alert.py;
            }
        } else if (down && drag == 1) {
            fs.posX = Math.round(Gfx.clamp(mouseX - dx, 0, Math.max(0, this.width - FollowAlert.W * alert.s)));
            fs.posY = Math.round(Gfx.clamp(mouseY - dy, 0, Math.max(0, this.height - FollowAlert.H * alert.s)));
            dirty = true;
        } else if (down && drag == 2) {
            float ns = (mouseX - dx - alert.px) / FollowAlert.W;
            ns = Math.min(ns, (this.width - alert.px) / FollowAlert.W);
            ns = Math.min(ns, (this.height - alert.py) / FollowAlert.H);
            fs.scale = Gfx.clamp(ns, FollowSettings.MIN_SCALE, FollowSettings.MAX_SCALE);
            dirty = true;
        }
        if (released) {
            drag = 0;
            if (dirty) { fs.save(); dirty = false; }
        }

        alert.renderPreview(ctx, mc, mouseX, mouseY);

        var tr = mc.textRenderer;
        String hint = "Follow alert edit mode  -  drag to move, corner to resize  -  press N or Esc to finish";
        String status = tik.connected ? "TikFinity: connected" : "TikFinity: waiting for the desktop app on port " + fs.port + "...";
        float hy = this.height - 34;
        float hw = Gfx.width(tr, hint, 0.9f);
        Gfx.roundRect(ctx, Math.round(this.width / 2f - hw / 2f - 10), Math.round(hy - 5), Math.round(hw + 20), 32, 10, 0xC80D0D10);
        Gfx.textCentered(ctx, tr, hint, this.width / 2f, hy, 0.9f, 0xFFFFFFFF);
        Gfx.textCentered(ctx, tr, status, this.width / 2f, hy + 12, 0.85f, tik.connected ? 0xFF7CE38B : 0xFFFFB86B);
    }

    private void pin() {
        if (!fs.customPos) {
            fs.customPos = true;
            fs.posX = Math.round(alert.px);
            fs.posY = Math.round(alert.py);
        }
    }
}
