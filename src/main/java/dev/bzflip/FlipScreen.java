package dev.bzflip;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.*;

/**
 * Optional in-game panel (/bzflip gui). Loaded by reflection, so if a Minecraft update renames something in here
 * the rest of the mod still builds and runs (the build workflow drops this file and retries).
 * Animations: fade and slide on open, pulsing status dot, counting numbers, staggered rows, bars that grow.
 */
public final class FlipScreen extends Screen {
    final long openedAt = System.nanoTime();
    long last = openedAt;
    double shownPurse, shownTied, shownProfit, shownPph;
    final Map<String, Double> bars = new HashMap<>();
    Button start, mode;

    public FlipScreen() { super(Component.literal("BZ Flipper")); }

    /** Called through reflection by /bzflip gui. */
    public static void open() {
        var mc = Minecraft.getInstance();
        mc.execute(() -> mc.gui.setScreen(new FlipScreen()));
    }

    @Override protected void init() {
        int w = 96, gap = 8, y = this.height - 28, x0 = (this.width - (4 * w + 3 * gap)) / 2;
        start = addRenderableWidget(Button.builder(Component.literal("Start"), b -> BzMod.handle(BzMod.on ? "off" : "on"))
                .bounds(x0, y, w, 20).build());
        mode = addRenderableWidget(Button.builder(Component.literal("Mode"), b -> BzMod.cycleMode())
                .bounds(x0 + (w + gap), y, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Open next flip"), b -> { this.onClose(); BzMod.handle("next"); })
                .bounds(x0 + 2 * (w + gap), y, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> this.onClose())
                .bounds(x0 + 3 * (w + gap), y, w, 20).build());
    }

    @Override public boolean isPauseScreen() { return false; }

    static int argb(double a, int rgb) { return ((int) (Math.max(0, Math.min(1, a)) * 255) << 24) | (rgb & 0xFFFFFF); }
    static double ease(double k) { k = Math.max(0, Math.min(1, k)); return 1 - Math.pow(1 - k, 3); }
    static String fmt(double v) {
        double a = Math.abs(v);
        String s = a >= 1e9 ? String.format("%.2fB", a / 1e9) : a >= 1e6 ? String.format("%.2fM", a / 1e6)
                : a >= 1e3 ? String.format("%.1fk", a / 1e3) : String.format("%.0f", a);
        return v < 0 ? "-" + s : s;
    }

    void txt(GuiGraphicsExtractor g, String s, int x, int y, int rgb, double a) {
        g.text(this.minecraft.font, s, x, y, argb(a, rgb), false);
    }
    int w(String s) { return this.minecraft.font.width(s); }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1e9);
        last = now;
        double t = (now - openedAt) / 1e9, k = Math.min(1, dt * 8);
        double fade = ease(t / 0.35);

        start.setMessage(Component.literal(BzMod.on ? "Stop" : "Start"));
        mode.setMessage(Component.literal("Mode: " + BzMod.mode()));
        var orders = BzMod.orders; var engine = BzMod.engine;
        double hours = (System.currentTimeMillis() - orders.sessionStart) / 3.6e6;
        shownPurse += (Math.max(0, BzMod.purseCache) - shownPurse) * k;
        shownTied += (orders.committed() - shownTied) * k;
        shownProfit += (orders.sessionProfit - shownProfit) * k;
        shownPph += ((hours > 0.05 ? orders.sessionProfit / hours : 0) - shownPph) * k;

        int m = 18, top = 16 + (int) ((1 - fade) * 14), pw = this.width - 2 * m, bottom = this.height - 40;
        g.fill(m, top, m + pw, bottom, argb(0.86 * fade, 0x0D1117));
        g.fill(m, top, m + (int) (pw * ease(t / 0.7)), top + 2, argb(fade, 0xF5B84B));

        // header: pulsing status dot, title, status text
        double pulse = 0.55 + 0.45 * Math.sin(t * 3.2);
        g.fill(m + 12, top + 13, m + 20, top + 21, argb((BzMod.on ? pulse : 0.8) * fade, BzMod.on ? 0x3ECF8E : 0x8B98A8));
        txt(g, "BZ Flipper", m + 28, top + 13, 0xFFFFFF, fade);
        String status = !BzMod.on ? "Stopped" : engine.lastScanAt == 0 ? "Starting..." : "Scanning, " + engine.flips.size() + " flips";
        txt(g, status, m + pw - 12 - w(status), top + 13, 0x8B98A8, fade);

        // stat cards
        String[] labels = {"PURSE", "IN ORDERS", "PROFIT", "PER HOUR"};
        double[] vals = {shownPurse, shownTied, shownProfit, shownPph};
        int cw = (pw - 24 - 3 * 8) / 4, cy = top + 32;
        for (int i = 0; i < 4; i++) {
            double e = ease((t - 0.08 * i - 0.1) / 0.4);
            int cx = m + 12 + i * (cw + 8), dy = (int) ((1 - e) * 10);
            g.fill(cx, cy + dy, cx + cw, cy + dy + 30, argb(0.9 * e, 0x1B2330));
            txt(g, labels[i], cx + 6, cy + dy + 5, 0x8B98A8, e);
            boolean neg = i >= 2 && vals[i] < 0;
            txt(g, fmt(vals[i]), cx + 6, cy + dy + 17, i >= 2 ? (neg ? 0xFF6B6B : 0x3ECF8E) : 0xFFFFFF, e);
        }

        // flips (left) and orders (right)
        int colTop = cy + 42, leftW = (int) ((pw - 36) * 0.62), rightX = m + 12 + leftW + 12, rightW = pw - 36 - leftW;
        txt(g, "Best flips", m + 12, colTop, 0xF5B84B, fade);
        txt(g, "Your orders", rightX, colTop, 0xF5B84B, fade);
        int rowH = 13, maxRows = Math.max(1, (bottom - colTop - 22) / rowH);
        var flips = engine.flips;
        double best = flips.isEmpty() ? 1 : Math.max(1, flips.get(0).coinsPerHour());
        for (int i = 0; i < Math.min(maxRows, flips.size()); i++) {
            var f = flips.get(i);
            double e = ease((t - 0.3 - i * 0.05) / 0.35);
            int ry = colTop + 14 + i * rowH + (int) ((1 - e) * 8);
            double target = f.coinsPerHour() / best, cur = bars.getOrDefault(f.id(), 0.0);
            cur += (target - cur) * k;
            bars.put(f.id(), cur);
            g.fill(m + 12, ry - 1, m + 12 + (int) (leftW * cur), ry + 10, argb(0.35 * e, 0x3ECF8E));
            txt(g, f.name(), m + 15, ry, 0xFFFFFF, e);
            String right = String.format("%.1f > %.1f  +%.2f  %s/h", f.buyAt(), f.sellAt(), f.profitUnit(), fmt(f.coinsPerHour()));
            txt(g, right, m + 12 + leftW - 4 - w(right), ry, 0xBFEFD8, e);
        }
        if (flips.isEmpty()) txt(g, BzMod.on ? "No flips yet. Price history builds for a few minutes." : "Press Start to scan.", m + 15, colTop + 14, 0x8B98A8, fade);

        var open = orders.open;
        for (int i = 0; i < Math.min(maxRows, open.size()); i++) {
            var p = open.get(i);
            double e = ease((t - 0.35 - i * 0.05) / 0.35);
            int ry = colTop + 14 + i * rowH + (int) ((1 - e) * 8);
            String stage = switch (p.stage) {
                case BUY_OPEN -> "buying"; case BUY_FILLED -> "collect"; case HOLDING -> "list it";
                case SELL_OPEN -> "selling"; case SELL_FILLED -> "get coins";
            };
            txt(g, p.name, rightX, ry, 0xFFFFFF, e);
            txt(g, stage, rightX + rightW - w(stage), ry, 0xF5B84B, e);
        }
        if (open.isEmpty()) txt(g, "No orders yet.", rightX, colTop + 14, 0x8B98A8, fade);

        var sg = BzMod.sugFlip;
        if (sg != null && BzMod.sugAge() < 900_000) {
            String line = String.format("Last suggestion: buy %,d x %s at %.1f", BzMod.sugQty, sg.name(), sg.buyAt());
            txt(g, line, m + 12, bottom - 12, 0xF5B84B, fade);
        }
    }
}
