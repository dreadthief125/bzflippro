package dev.bzflip;

import com.google.gson.*;
import com.sun.net.httpserver.*;
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Executors;

/** Control panel at http://localhost:8766 (this computer only). Writes need a custom header other websites can't send. */
public final class Dashboard {
    static final Set<String> TUNABLE = Set.of("taxPct", "minMarginPct", "maxMarginPct", "minProfitPerUnit", "minFlowPerHour",
            "flowShare", "minOrderProfit", "maxFractionPerItem", "maxCommittedFraction", "reserveFraction", "maxOpenOrders",
            "maxBuyAgeMin", "maxSellAgeMin", "minReliability");

    public static void start(Config c) {
        if (!c.uiEnabled) return;
        try {
            var s = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), c.uiPort), 0);
            s.createContext("/", Dashboard::page);
            s.createContext("/api/state", Dashboard::state);
            s.createContext("/api/cmd", Dashboard::cmd);
            s.createContext("/api/config", Dashboard::config);
            s.setExecutor(Executors.newFixedThreadPool(2, r -> { var t = new Thread(r, "bzflip-ui"); t.setDaemon(true); return t; }));
            s.start();
        } catch (Exception e) {
            System.err.println("[bzflipper] control panel not started: " + e);
        }
    }

    static boolean hostOk(HttpExchange ex) {
        String h = ex.getRequestHeaders().getFirst("Host");
        int p = BzMod.cfg.uiPort;
        return h != null && (h.equals("localhost:" + p) || h.equals("127.0.0.1:" + p));
    }
    static boolean writeOk(HttpExchange ex) {
        return hostOk(ex) && "POST".equals(ex.getRequestMethod()) && ex.getRequestHeaders().getFirst("X-Flipper") != null;
    }
    static void send(HttpExchange ex, int code, String type, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(code, b.length);
        try (var os = ex.getResponseBody()) { os.write(b); }
        ex.close();
    }

    static void page(HttpExchange ex) throws IOException {
        if (!hostOk(ex)) { send(ex, 403, "text/plain", "forbidden"); return; }
        if (!ex.getRequestURI().getPath().equals("/")) { send(ex, 404, "text/plain", "not found"); return; }
        send(ex, 200, "text/html; charset=utf-8", DashboardPage.HTML);
    }

    static void state(HttpExchange ex) throws IOException {
        if (!hostOk(ex)) { send(ex, 403, "text/plain", "forbidden"); return; }
        try { send(ex, 200, "application/json", buildState().toString()); }
        catch (Exception e) { send(ex, 500, "text/plain", String.valueOf(e)); }
    }

    static JsonObject buildState() {
        var cfg = BzMod.cfg; var engine = BzMod.engine; var orders = BzMod.orders;
        long now = System.currentTimeMillis();
        var o = new JsonObject();
        o.addProperty("on", BzMod.on);
        o.addProperty("auto", cfg.autoExecute);
        o.addProperty("mode", BzMod.mode());
        o.addProperty("lifetime", orders.lifetimeProfit);
        double hours = (now - orders.sessionStart) / 3.6e6;
        o.addProperty("profitPerHour", hours > 0.05 ? orders.sessionProfit / hours : 0);
        o.addProperty("key", cfg.semiKey >= 65 && cfg.semiKey <= 90 ? String.valueOf((char) cfg.semiKey) : "key " + cfg.semiKey);
        var sf = BzMod.sugFlip;
        if (sf != null) {
            var sg = new JsonObject();
            sg.addProperty("name", sf.name()); sg.addProperty("qty", BzMod.sugQty);
            sg.addProperty("buy", sf.buyAt()); sg.addProperty("sell", sf.sellAt());
            sg.addProperty("total", BzMod.sugQty * sf.buyAt()); sg.addProperty("profit", BzMod.sugQty * sf.profitUnit());
            sg.addProperty("ageSec", BzMod.sugAge() / 1000);
            o.add("suggestion", sg);
        }
        o.addProperty("purse", BzMod.purseCache);
        o.addProperty("committed", orders.committed());
        o.addProperty("sessionProfit", orders.sessionProfit);
        o.addProperty("scanAgo", engine.lastScanAt == 0 ? -1 : (now - engine.lastScanAt) / 1000);
        o.addProperty("products", engine.productCount);
        o.addProperty("error", engine.lastError);
        o.addProperty("debug", engine.debug);
        o.addProperty("status", BzMod.bot.statusText);
        o.addProperty("flipCount", engine.flips.size());
        var flips = new JsonArray(); int n = 0;
        for (var f : engine.flips) {
            if (n++ >= 30) break;
            var j = new JsonObject();
            j.addProperty("name", f.name()); j.addProperty("buy", f.buyAt()); j.addProperty("sell", f.sellAt());
            j.addProperty("profit", f.profitUnit()); j.addProperty("margin", f.margin()); j.addProperty("flow", f.flow());
            j.addProperty("qty", f.capQty()); j.addProperty("perHour", f.coinsPerHour());
            j.addProperty("id", f.id()); j.addProperty("rel", f.reliability()); j.addProperty("top", f.topOrders());
            var series = engine.series(f.id());
            var bs = new JsonArray(); for (double v : series[0]) bs.add(v);
            var as = new JsonArray(); for (double v : series[1]) as.add(v);
            j.add("bids", bs); j.add("asks", as);
            flips.add(j);
        }
        o.add("flips", flips);
        var open = new JsonArray();
        for (var p : orders.open) {
            var j = new JsonObject();
            j.addProperty("name", p.name); j.addProperty("stage", p.stage.name()); j.addProperty("qty", p.qty);
            j.addProperty("buy", p.buyUnit); j.addProperty("sell", p.sellUnit); j.addProperty("cost", p.cost);
            open.add(j);
        }
        o.add("open", open);
        var trades = new JsonArray(); var h = orders.history;
        for (int i = h.size() - 1; i >= Math.max(0, h.size() - 50); i--) {
            var t = h.get(i); var j = new JsonObject();
            j.addProperty("name", t.name()); j.addProperty("qty", t.qty()); j.addProperty("cost", t.cost());
            j.addProperty("revenue", t.revenue()); j.addProperty("profit", t.profit());
            trades.add(j);
        }
        o.add("trades", trades);
        var st = new JsonObject();
        for (var k : TUNABLE) {
            try { st.addProperty(k, (Number) Config.class.getField(k).get(cfg)); } catch (Exception ignored) {}
        }
        o.add("settings", st);
        return o;
    }

    static void cmd(HttpExchange ex) throws IOException {
        if (!writeOk(ex)) { send(ex, 403, "text/plain", "forbidden"); return; }
        try {
            var body = JsonParser.parseString(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            String cmd = switch (body.get("action").getAsString()) {
                case "on" -> "on"; case "off" -> "off"; case "stop" -> "stop";
                case "auto_on" -> "auto on"; case "auto_off" -> "auto off";
                case "mode_alert" -> "mode alert"; case "mode_semi" -> "mode semi"; case "mode_auto" -> "mode auto";
                case "next" -> "next"; case "gui" -> "gui";
                default -> null;
            };
            if (cmd == null) { send(ex, 400, "text/plain", "bad action"); return; }
            net.minecraft.client.Minecraft.getInstance().execute(() -> BzMod.handle(cmd));   // game thread
            send(ex, 200, "application/json", "{\"ok\":true}");
        } catch (Exception e) { send(ex, 500, "text/plain", String.valueOf(e)); }
    }

    static void config(HttpExchange ex) throws IOException {
        if (!writeOk(ex)) { send(ex, 403, "text/plain", "forbidden"); return; }
        try {
            var body = JsonParser.parseString(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            String k = body.get("key").getAsString();
            if (!TUNABLE.contains(k)) { send(ex, 400, "text/plain", "unknown setting"); return; }
            var f = Config.class.getField(k);
            double d = body.get("value").getAsDouble();
            if (d < 0) { send(ex, 400, "text/plain", "must be positive"); return; }
            if (k.contains("Fraction")) d = Math.min(d, 1);
            if (f.getType() == long.class) f.setLong(BzMod.cfg, (long) d);
            else if (f.getType() == int.class) f.setInt(BzMod.cfg, (int) d);
            else f.setDouble(BzMod.cfg, d);
            BzMod.cfg.save();
            send(ex, 200, "application/json", "{\"ok\":true}");
        } catch (Exception e) { send(ex, 500, "text/plain", String.valueOf(e)); }
    }
}
