package com.nowplaying;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

import java.awt.Color;
import java.util.List;

/**
 * Mouse mode: frees the cursor so the player can be dragged, resized and clicked,
 * and shows the J settings popup. Mouse and keys are read straight from GLFW so this does not depend on
 * Minecraft's screen-input method signatures.
 */
public class NowPlayingScreen extends Screen {
    private static final int PWID = 222, PHT = 240;
    private static final int[] SWATCH = {0x1DB954, 0x3B82F6, 0x8B5CF6, 0xEF4444, 0xEC4899};

    private static final int D_NONE = 0, D_MOVE = 1, D_RESIZE = 2, D_HUE = 3, D_ALPHA = 4, D_SIZE = 5;

    private final PlayerUi ui;
    private final Settings st;
    private final SpotifyService sp;

    private boolean popup;
    private TextFieldWidget field;
    private String keepText = "";

    private boolean prevDown = true, keysInit = false;
    private boolean prevJ, prevH, prevEnter;
    private int drag = D_NONE;
    private float dragDX, dragDY;
    private boolean dirty = false;
    private String lastText = "";
    private long changedAt = 0;
    private int popX, popY;

    public NowPlayingScreen(PlayerUi ui, Settings st, SpotifyService sp, boolean openPopup) {
        super(Text.literal("Now Playing"));
        this.ui = ui;
        this.st = st;
        this.sp = sp;
        this.popup = openPopup;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    protected void init() {
        if (field != null) keepText = field.getText();
        field = new TextFieldWidget(this.textRenderer, 0, 0, 100, 12, Text.literal("Search"));
        field.setDrawsBackground(false);
        field.setMaxLength(80);
        field.setText(keepText);
        field.visible = false;
        this.addDrawableChild(field);
    }

    public void removed() {
        st.save();
    }

    // The default background would blur the game; we want it fully visible.
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
    }

    // ---------- main loop ----------
    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        long win = mc.getWindow().getHandle();
        int jKey = NowPlayingClient.keyCode(NowPlayingClient.settingsKey);
        int hKey = NowPlayingClient.keyCode(NowPlayingClient.mouseKey);

        boolean down = GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean jd = jKey >= 0 && GLFW.glfwGetKey(win, jKey) == GLFW.GLFW_PRESS;
        boolean hd = hKey >= 0 && GLFW.glfwGetKey(win, hKey) == GLFW.GLFW_PRESS;
        boolean enter = GLFW.glfwGetKey(win, GLFW.GLFW_KEY_ENTER) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(win, GLFW.GLFW_KEY_KP_ENTER) == GLFW.GLFW_PRESS;
        if (!keysInit) { keysInit = true; prevJ = jd; prevH = hd; prevEnter = enter; prevDown = true; }

        boolean typing = field != null && field.isFocused() && field.visible;
        boolean pressed = down && !prevDown, released = !down && prevDown;
        boolean jEdge = jd && !prevJ, hEdge = hd && !prevH, enterEdge = enter && !prevEnter;
        prevDown = down; prevJ = jd; prevH = hd; prevEnter = enter;

        // keys (ignored while typing a search so J and H can be typed)
        if (!typing) {
            if (jEdge) {
                if (popup) { close(); return; }
                popup = true;
            }
            if (hEdge) { close(); return; }
        }

        placePopup();
        if (pressed) onPress(mouseX, mouseY);
        else if (down && drag != D_NONE) onDrag(mouseX, mouseY);
        if (released) {
            drag = D_NONE;
            if (dirty) { st.save(); dirty = false; }
        }

        // search box: Enter searches right away; a pause in typing also searches
        String text = field.getText();
        ui.searchText = text;
        ui.searchFocused = typing;
        if (!text.equals(lastText)) { lastText = text; changedAt = System.currentTimeMillis(); }
        if (ui.tab == 1 && typing) {
            String q = text.trim();
            if (enterEdge && !q.isEmpty()) {
                sp.search(q);
            } else if (q.length() >= 2 && !q.equals(sp.lastQuery) && System.currentTimeMillis() - changedAt > 900) {
                sp.search(q);
            }
        }

        // draw
        ui.render(ctx, mc, mouseX, mouseY, true);
        boolean showField = ui.searchVisible();
        field.visible = showField;
        if (showField) {
            field.setX(Math.round(ui.fieldX()));
            field.setY(Math.round(ui.fieldY() + (ui.fieldH() - 12) / 2f));
            field.setWidth(Math.max(40, Math.round(ui.fieldW())));
            field.render(ctx, mouseX, mouseY, delta);
        } else if (field.isFocused()) {
            field.setFocused(false);
            this.setFocused(null);
        }
        if (popup) drawPopup(ctx, mc, mouseX, mouseY);
    }

    // ---------- scrolling ----------
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int h = ui.hit((float) mouseX, (float) mouseY);
        if (h == PlayerUi.H_ROW || h == PlayerUi.H_PANEL || h == PlayerUi.H_FIELD) {
            ui.scrollBy(verticalAmount > 0 ? -1 : 1);
            return true;
        }
        return false;
    }

    // ---------- helpers ----------
    private void placePopup() {
        boolean cardLeft = ui.px + PlayerUi.W * ui.s / 2f < this.width / 2f;
        popX = cardLeft ? this.width - PWID - 10 : 10;
        popY = Math.max(4, (this.height - PHT) / 2);
    }

    /** Switch from the automatic spot/size to a saved one at the card's current place. */
    private void pin() {
        if (!st.customPos) {
            st.customPos = true;
            st.posX = Math.round(ui.px);
            st.posY = Math.round(ui.py);
            st.scale = ui.s;
        }
    }

    private void focusField(boolean on) {
        field.setFocused(on);
        this.setFocused(on ? field : null);
    }

    // ---------- clicks ----------
    private void onPress(float mx, float my) {
        if (popup && Gfx.in(mx, my, popX, popY, PWID, PHT)) { popupPress(mx - popX, my - popY, mx); return; }
        int h = st.hudVisible ? ui.hit(mx, my) : PlayerUi.H_NONE;
        if (h != PlayerUi.H_FIELD) focusField(false);
        switch (h) {
            case PlayerUi.H_PREV -> sp.previous();
            case PlayerUi.H_NEXT -> sp.next();
            case PlayerUi.H_PLAY -> sp.togglePlay();
            case PlayerUi.H_GEAR -> popup = !popup;
            case PlayerUi.H_ARROW -> {
                ui.expanded = !ui.expanded;
                if (ui.expanded) ui.onExpand();
            }
            case PlayerUi.H_TAB_Q -> { ui.tab = 0; sp.refreshQueue(true); }
            case PlayerUi.H_TAB_S -> ui.tab = 1;
            case PlayerUi.H_SHUFFLE -> sp.setShuffle(!sp.shuffle);
            case PlayerUi.H_REPEAT -> sp.cycleRepeat();
            case PlayerUi.H_FIELD -> focusField(true);
            case PlayerUi.H_ROW -> {
                List<Track> list = ui.currentList();
                int idx = ui.currentScroll() + ui.hitRow;
                if (idx >= 0 && idx < list.size()) {
                    Track t = list.get(idx);
                    if (!t.uri().isEmpty()) {
                        sp.playUri(t.uri());
                        sp.toast("Playing: " + t.name());
                    }
                }
            }
            case PlayerUi.H_RESIZE -> {
                pin();
                drag = D_RESIZE;
                dragDX = (mx - ui.px) - PlayerUi.W * ui.s;
            }
            case PlayerUi.H_CARD -> {
                if (st.editMode && !st.locked) {
                    pin();
                    drag = D_MOVE;
                    dragDX = mx - ui.px;
                    dragDY = my - ui.py;
                }
            }
            default -> { }
        }
    }

    private void onDrag(float mx, float my) {
        if (drag == D_MOVE) {
            float cw = PlayerUi.W * ui.s, ch = PlayerUi.H * ui.s;
            st.posX = Math.round(Gfx.clamp(mx - dragDX, 0, Math.max(0, this.width - cw)));
            st.posY = Math.round(Gfx.clamp(my - dragDY, 0, Math.max(0, this.height - ch)));
            dirty = true;
        } else if (drag == D_RESIZE) {
            float ns = (mx - dragDX - ui.px) / PlayerUi.W;
            ns = Math.min(ns, (this.width - ui.px) / PlayerUi.W);
            ns = Math.min(ns, (this.height - ui.py) / PlayerUi.H);
            st.scale = Gfx.clamp(ns, Settings.MIN_SCALE, Settings.MAX_SCALE);
            dirty = true;
        } else {
            applySlider(mx);
        }
    }

    private void applySlider(float mx) {
        float t = Gfx.clamp((mx - (popX + 12)) / (PWID - 24), 0f, 1f);
        if (drag == D_HUE) {
            st.accent = Color.HSBtoRGB(t, 0.85f, 0.95f) & 0xFFFFFF;
        } else if (drag == D_ALPHA) {
            st.alpha = Settings.MIN_ALPHA + t * (Settings.MAX_ALPHA - Settings.MIN_ALPHA);
        } else if (drag == D_SIZE) {
            pin();
            st.scale = Settings.MIN_SCALE + t * (Settings.MAX_SCALE - Settings.MIN_SCALE);
        }
        dirty = true;
    }

    private void popupPress(float rx, float ry, float mx) {
        if (Gfx.in(rx, ry, PWID - 26, 8, 16, 16)) { popup = false; return; }
        if (Gfx.in(rx, ry, 12, 32, PWID - 24, 18)) { st.hudVisible = !st.hudVisible; st.save(); return; }
        for (int i = 0; i < SWATCH.length; i++) {
            if (Gfx.in(rx, ry, 12 + i * 26, 70, 18, 18)) { st.accent = SWATCH[i]; st.save(); return; }
        }
        if (Gfx.in(rx, ry, 12, 90, PWID - 24, 18)) { drag = D_HUE; applySlider(mx); return; }
        if (Gfx.in(rx, ry, 12, 122, PWID - 24, 16)) { drag = D_ALPHA; applySlider(mx); return; }
        if (Gfx.in(rx, ry, 12, 150, PWID - 24, 16)) { drag = D_SIZE; applySlider(mx); return; }
        if (Gfx.in(rx, ry, 12, 172, PWID - 24, 16)) { st.editMode = !st.editMode; st.save(); return; }
        if (Gfx.in(rx, ry, 12, 192, PWID - 24, 16)) { st.locked = !st.locked; st.save(); return; }
        int half = (PWID - 30) / 2;
        if (Gfx.in(rx, ry, 12, 214, half, 18)) { st.customPos = false; st.save(); return; }
        if (Gfx.in(rx, ry, 18 + half, 214, half, 18)) { st.scale = 1.0f; st.save(); }
    }

    // ---------- settings popup ----------
    private void drawPopup(DrawContext ctx, MinecraftClient mc, int mx, int my) {
        TextRenderer tr = mc.textRenderer;
        int acc = 0xFF000000 | st.accent;
        float rx = mx - popX, ry = my - popY;
        Gfx.roundRect(ctx, popX, popY, PWID, PHT, 14, Gfx.col(225, 0x0E0E10));
        Gfx.outline(ctx, popX, popY, PWID, PHT, 14, Gfx.col(50, 0xFFFFFF));

        Gfx.text(ctx, tr, Text.literal("Settings").formatted(Formatting.BOLD), popX + 12, popY + 10, 1.2f, 0xFFFFFFFF);
        Gfx.text(ctx, tr, "x", popX + PWID - 22, popY + 9, 1.2f, Gfx.in(rx, ry, PWID - 26, 8, 16, 16) ? acc : 0xFFB8B8B8);

        // hide / show
        boolean hov = Gfx.in(rx, ry, 12, 32, PWID - 24, 18);
        Gfx.roundRect(ctx, popX + 12, popY + 32, PWID - 24, 18, 9, st.hudVisible ? Gfx.col(hov ? 80 : 45, 0xFFFFFF) : acc);
        Gfx.textCentered(ctx, tr, st.hudVisible ? "Hide HUD" : "Show HUD", popX + PWID / 2f, popY + 37, 0.95f,
                st.hudVisible ? 0xFFFFFFFF : 0xFF0E0E10);

        // accent
        Gfx.text(ctx, tr, "Accent color", popX + 12, popY + 58, 0.9f, 0xFFB8B8B8);
        for (int i = 0; i < SWATCH.length; i++) {
            int x = popX + 12 + i * 26, y = popY + 70;
            Gfx.roundRect(ctx, x, y, 18, 18, 9, 0xFF000000 | SWATCH[i]);
            if (SWATCH[i] == st.accent) Gfx.outline(ctx, x - 2, y - 2, 22, 22, 11, 0xFFFFFFFF);
        }
        int bx = popX + 12, bw = PWID - 24;
        for (int i = 0; i < bw; i++) {
            ctx.fill(bx + i, popY + 94, bx + i + 1, popY + 104, 0xFF000000 | (Color.HSBtoRGB(i / (float) bw, 0.85f, 0.95f) & 0xFFFFFF));
        }
        float[] hsb = Color.RGBtoHSB((st.accent >> 16) & 0xFF, (st.accent >> 8) & 0xFF, st.accent & 0xFF, null);
        Gfx.roundRect(ctx, bx + Math.round(hsb[0] * bw) - 3, popY + 92, 6, 14, 3, 0xFFFFFFFF);

        slider(ctx, tr, "Transparency  " + Math.round((1f - st.alpha) * 100) + "%", popY + 114, popY + 126,
                (st.alpha - Settings.MIN_ALPHA) / (Settings.MAX_ALPHA - Settings.MIN_ALPHA), acc);
        slider(ctx, tr, "UI size  " + Math.round(st.scale * 100) + "%", popY + 142, popY + 154,
                (st.scale - Settings.MIN_SCALE) / (Settings.MAX_SCALE - Settings.MIN_SCALE), acc);

        toggle(ctx, tr, "Edit mode (move + resize)", popY + 172, st.editMode, acc);
        toggle(ctx, tr, "Lock position", popY + 192, st.locked, acc);

        int half = (PWID - 30) / 2;
        button(ctx, tr, "Reset position", popX + 12, popY + 214, half, Gfx.in(rx, ry, 12, 214, half, 18));
        button(ctx, tr, "Reset size", popX + 18 + half, popY + 214, half, Gfx.in(rx, ry, 18 + half, 214, half, 18));
    }

    private void slider(DrawContext ctx, TextRenderer tr, String label, int labelY, int barY, float t, int acc) {
        Gfx.text(ctx, tr, label, popX + 12, labelY, 0.9f, 0xFFB8B8B8);
        int bx = popX + 12, bw = PWID - 24;
        Gfx.roundRect(ctx, bx, barY, bw, 8, 4, Gfx.col(70, 0xFFFFFF));
        int fw = Math.round(bw * Gfx.clamp(t, 0f, 1f));
        if (fw > 0) Gfx.roundRect(ctx, bx, barY, Math.max(fw, 4), 8, 4, acc);
        Gfx.roundRect(ctx, bx + fw - 5, barY - 2, 10, 12, 5, 0xFFFFFFFF);
    }

    private void toggle(DrawContext ctx, TextRenderer tr, String label, int y, boolean on, int acc) {
        Gfx.text(ctx, tr, label, popX + 12, y + 3, 0.9f, 0xFFD6D6D6);
        int x = popX + PWID - 12 - 30;
        Gfx.roundRect(ctx, x, y + 1, 30, 14, 7, on ? acc : Gfx.col(70, 0xFFFFFF));
        Gfx.roundRect(ctx, on ? x + 18 : x + 2, y + 3, 10, 10, 5, 0xFFFFFFFF);
    }

    private void button(DrawContext ctx, TextRenderer tr, String label, int x, int y, int w, boolean hov) {
        Gfx.roundRect(ctx, x, y, w, 18, 9, Gfx.col(hov ? 80 : 45, 0xFFFFFF));
        Gfx.textCentered(ctx, tr, label, x + w / 2f, y + 5, 0.9f, 0xFFFFFFFF);
    }
}
