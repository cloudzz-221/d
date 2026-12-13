package com.nowplaying;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;

import java.util.Random;

/**
 * "[USERNAME] HAS JOINED THE CLOUDZZ COMMUNITY".
 * Stationary; only its opacity animates. Each alert lasts exactly 2 seconds including both fades.
 */
public class FollowAlert {
    public static final int W = 232, H = 58;
    static final long TOTAL = 2000, FADE_IN = 220, FADE_OUT = 320;

    private final TikFinityClient tik;
    private final FollowSettings fs;
    private final Settings st;   // accent color shared with the music player

    public float px, py, s;
    private String current = null;
    private long startedAt = 0;

    public FollowAlert(TikFinityClient tik, FollowSettings fs, Settings st) {
        this.tik = tik;
        this.fs = fs;
        this.st = st;
    }

    /** Opacity at time t (ms) into an alert; 0 at and after TOTAL. */
    static float alphaAt(long t) {
        float a;
        if (t < 0 || t >= TOTAL) return 0f;
        if (t < FADE_IN) a = t / (float) FADE_IN;
        else if (t > TOTAL - FADE_OUT) a = (TOTAL - t) / (float) FADE_OUT;
        else a = 1f;
        a = Gfx.clamp(a, 0f, 1f);
        return a * a * (3f - 2f * a);
    }

    public void layout(MinecraftClient mc) {
        int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        float sc = Gfx.clamp(fs.scale, FollowSettings.MIN_SCALE, FollowSettings.MAX_SCALE);
        sc = Math.max(0.3f, Math.min(sc, Math.min((sw - 4f) / W, (sh - 4f) / H)));
        s = sc;
        if (fs.customPos) { px = fs.posX; py = fs.posY; }
        else { px = (sw - W * s) / 2f; py = 30; }
        px = Math.round(Gfx.clamp(px, 0, Math.max(0, sw - W * s)));
        py = Math.round(Gfx.clamp(py, 0, Math.max(0, sh - H * s)));
    }

    /** Normal gameplay: plays queued followers one after another. */
    public void renderLive(DrawContext ctx, MinecraftClient mc) {
        long now = System.currentTimeMillis();
        if (current != null && now - startedAt >= TOTAL) current = null;
        if (current == null) {
            String next = tik.followers.poll();
            if (next == null) return;
            current = next;
            startedAt = now;
        }
        long t = now - startedAt;
        float a = alphaAt(t);
        if (a <= 0.01f) return;
        layout(mc);
        draw(ctx, mc.textRenderer, current, a, t, current.hashCode());
    }

    /** Edit mode: full-opacity preview with outline and resize handle. */
    public void renderPreview(DrawContext ctx, MinecraftClient mc, float mx, float my) {
        layout(mc);
        long t = System.currentTimeMillis() % TOTAL;
        draw(ctx, mc.textRenderer, "USERNAME", 1f, t, 7);
        Matrix3x2fStack m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(px, py);
        m.scale(s, s);
        Gfx.outline(ctx, -3, -3, W + 6, H + 6, 17, 0x99FFFFFF);
        float lx = (mx - px) / s, ly = (my - py) / s;
        int hc = Gfx.in(lx, ly, W - 12, H - 12, 12, 12) ? (0xFF000000 | st.accent) : 0xCCFFFFFF;
        for (int off = 3; off <= 9; off += 3) {
            for (int k = 0; k <= off; k++) ctx.fill(W - 2 - off + k, H - 2 - k, W - 1 - off + k, H - 1 - k, hc);
        }
        m.popMatrix();
    }

    public boolean onHandle(float mx, float my) {
        float lx = (mx - px) / s, ly = (my - py) / s;
        return Gfx.in(lx, ly, W - 12, H - 12, 14, 14);
    }

    public boolean onCard(float mx, float my) {
        float lx = (mx - px) / s, ly = (my - py) / s;
        return Gfx.in(lx, ly, -3, -3, W + 6, H + 6);
    }

    private static int fade(int argb, float a) {
        int alpha = Math.round(((argb >>> 24) & 0xFF) * a);
        return (alpha << 24) | (argb & 0xFFFFFF);
    }

    private void draw(DrawContext ctx, TextRenderer tr, String name, float a, long t, int seed) {
        int acc = st.accent;
        Matrix3x2fStack m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(px, py);
        m.scale(s, s);

        // soft accent glow
        for (int i = 4; i >= 1; i--) {
            int g = i * 2;
            Gfx.roundRect(ctx, -g, -g, W + g * 2, H + g * 2, 14 + g, Gfx.col(Math.round((26 - i * 5) * a), acc));
        }
        // card
        Gfx.roundRect(ctx, 0, 0, W, H, 14, Gfx.col(Math.round(215 * a), 0x0D0D10));
        Gfx.outline(ctx, 0, 0, W, H, 14, Gfx.col(Math.round(110 * a), acc));

        // follow icon (person with a plus)
        int ix = 12, iy = (H - 32) / 2;
        Gfx.roundRect(ctx, ix, iy, 32, 32, 9, Gfx.col(Math.round(55 * a), acc));
        Gfx.outline(ctx, ix, iy, 32, 32, 9, Gfx.col(Math.round(150 * a), acc));
        int white = fade(0xFFFFFFFF, a);
        Gfx.roundRect(ctx, ix + 10, iy + 7, 9, 9, 4, white);
        Gfx.roundRect(ctx, ix + 6, iy + 18, 17, 8, 4, white);
        int accA = fade(0xFF000000 | acc, a);
        ctx.fill(ix + 23, iy + 4, ix + 25, iy + 12, accA);
        ctx.fill(ix + 20, iy + 7, ix + 28, iy + 9, accA);

        // text
        if (a > 0.04f) {
            float tx = 54, avail = W - tx - 12;
            Gfx.text(ctx, tr, Gfx.fit(tr, name.toUpperCase(), avail, 1.25f, true), tx, 8, 1.25f, fade(0xFFFFFFFF, a));
            Gfx.text(ctx, tr, "HAS JOINED THE", tx, 23, 0.72f, fade(0xFFB8B8B8, a));
            Gfx.text(ctx, tr, Gfx.fit(tr, "CLOUDZZ COMMUNITY", avail, 1.25f, true), tx, 32, 1.25f, accA);
        }

        // delicate pixel particles drifting upward inside the card
        Random r = new Random(seed);
        for (int i = 0; i < 12; i++) {
            float x = 50 + r.nextFloat() * (W - 60);
            float speed = 0.008f + r.nextFloat() * 0.012f;
            float off = r.nextFloat() * (H - 8);
            float y = H - 5 - ((t * speed + off) % (H - 10));
            float tw = 0.35f + 0.65f * (float) Math.abs(Math.sin(t / 260.0 + i));
            int size = r.nextFloat() < 0.3f ? 2 : 1;
            int c = r.nextBoolean() ? acc : 0xFFFFFF;
            ctx.fill(Math.round(x), Math.round(y), Math.round(x) + size, Math.round(y) + size,
                    Gfx.col(Math.round(170 * tw * a), c));
        }
        m.popMatrix();
    }
}
