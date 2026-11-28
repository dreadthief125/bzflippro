package dev.bzflip;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.*;

/**
 * Open orders (one Pos per flip), budget rules and the profit ledger. Orders are tracked from the game's own
 * chat messages, so it works the same whether the mod placed them or you did (semi-auto / manual).
 */
public final class Orders {
    public enum Stage { BUY_OPEN, BUY_FILLED, HOLDING, SELL_OPEN, SELL_FILLED }   // HOLDING = items in inventory, waiting to be listed
    public static final class Pos {
        public final String id, name; public final long qty;
        public volatile double buyUnit, sellUnit, cost;
        public volatile Stage stage = Stage.BUY_OPEN;
        public volatile long stageAt = System.currentTimeMillis(), retryAt = 0;
        public volatile int fails;
        public Pos(String id, String name, long qty, double buyUnit) {
            this.id = id; this.name = name; this.qty = qty; this.buyUnit = buyUnit; this.cost = qty * buyUnit;
        }
    }
    public record Trade(long time, String name, long qty, double cost, double revenue, double profit) {}

    public final List<Pos> open = new CopyOnWriteArrayList<>();
    public final List<Trade> history = new CopyOnWriteArrayList<>();
    public volatile double sessionProfit = 0, lifetimeProfit = 0;
    public final long sessionStart = System.currentTimeMillis();
    static final Pattern CLAIMED = Pattern.compile("Claimed ([\\d,]+(?:\\.\\d+)?) coins from selling");
    static final Pattern CLAIMED_ITEMS = Pattern.compile("Claimed ([\\d,]+)x (.+?) worth");
    static final Pattern BUY_SETUP = Pattern.compile("Buy Order Setup! ([\\d,]+)x (.+?) for ([\\d,]+(?:\\.\\d+)?) coins");
    static final Pattern SELL_SETUP = Pattern.compile("Sell Offer Setup! ([\\d,]+)x (.+?) for ([\\d,]+(?:\\.\\d+)?) coins");

    static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("bzflipper-trades.json"); }
    static double num(String s) { return Double.parseDouble(s.replace(",", "")); }

    public synchronized void load() {
        try {
            if (!Files.exists(file())) return;
            for (var e : JsonParser.parseString(Files.readString(file())).getAsJsonArray()) {
                var o = e.getAsJsonObject();
                var t = new Trade(o.get("time").getAsLong(), o.get("name").getAsString(), o.get("qty").getAsLong(),
                        o.get("cost").getAsDouble(), o.get("revenue").getAsDouble(), o.get("profit").getAsDouble());
                history.add(t); lifetimeProfit += t.profit();
            }
        } catch (Exception ignored) {}
    }

    public synchronized void save() {
        try {
            var arr = new JsonArray();
            int from = Math.max(0, history.size() - 500);
            for (int i = from; i < history.size(); i++) {
                var t = history.get(i); var o = new JsonObject();
                o.addProperty("time", t.time()); o.addProperty("name", t.name()); o.addProperty("qty", t.qty());
                o.addProperty("cost", t.cost()); o.addProperty("revenue", t.revenue()); o.addProperty("profit", t.profit());
                arr.add(o);
            }
            Files.writeString(file(), arr.toString());
        } catch (Exception ignored) {}
    }

    public double committed() { return open.stream().mapToDouble(p -> p.cost).sum(); }

    /** Portfolio = purse + coins tied up in open orders, so big orders can't hide by shrinking the purse. */
    public boolean allows(Config c, double cost, long purse) {
        if (purse <= 0) return false;
        double committed = committed(), port = purse + committed;
        if (cost > port * c.maxFractionPerItem) return false;
        if (purse - cost < port * c.reserveFraction) return false;
        if (committed + cost > port * c.maxCommittedFraction) return false;
        return open.size() < c.maxOpenOrders;
    }

    Pos find(String msg, Stage... stages) {
        for (var p : open) {
            if (!msg.contains(p.name)) continue;
            for (var s : stages) if (p.stage == s) return p;
        }
        return null;
    }

    public void onMessage(String msg) {
        if (!msg.contains("[Bazaar]")) return;
        Matcher m = BUY_SETUP.matcher(msg);
        if (m.find()) {
            long qty = (long) num(m.group(1)); String name = m.group(2).trim(); double total = num(m.group(3));
            String id = BzMod.engine.idByName.getOrDefault(name, name.toUpperCase().replace(' ', '_'));
            open.add(new Pos(id, name, qty, qty > 0 ? total / qty : 0));
            return;
        }
        m = SELL_SETUP.matcher(msg);
        if (m.find()) {
            var p = find(msg, Stage.BUY_FILLED, Stage.HOLDING, Stage.BUY_OPEN);
            if (p != null) {
                long qty = (long) num(m.group(1));
                p.sellUnit = qty > 0 ? num(m.group(3)) / qty : 0;
                p.stage = Stage.SELL_OPEN; p.stageAt = System.currentTimeMillis(); p.fails = 0;
            }
            return;
        }
        boolean filled = msg.contains("was filled");
        if (filled && msg.contains("Buy Order")) {
            var p = find(msg, Stage.BUY_OPEN);
            if (p != null) { p.stage = Stage.BUY_FILLED; p.stageAt = System.currentTimeMillis(); GameBridge.say("§aBuy order filled: " + p.name); BzMod.onFilled(p); }
            return;
        }
        if (filled && msg.contains("Sell Offer")) {
            var p = find(msg, Stage.SELL_OPEN);
            if (p != null) { p.stage = Stage.SELL_FILLED; p.stageAt = System.currentTimeMillis(); GameBridge.say("§aSell offer filled: " + p.name); BzMod.onFilled(p); }
            return;
        }
        m = CLAIMED.matcher(msg);
        if (m.find()) {
            var p = find(msg, Stage.SELL_OPEN, Stage.SELL_FILLED);
            if (p != null) close(p, num(m.group(1)));
            return;
        }
        m = CLAIMED_ITEMS.matcher(msg);
        if (m.find()) {
            var p = find(msg, Stage.BUY_FILLED);
            if (p != null) { p.stage = Stage.HOLDING; p.stageAt = System.currentTimeMillis(); }
        }
    }

    public void close(Pos p, double revenue) {
        double profit = revenue - p.cost;
        history.add(new Trade(System.currentTimeMillis(), p.name, p.qty, p.cost, revenue, profit));
        sessionProfit += profit; lifetimeProfit += profit;
        open.remove(p);
        save();
        GameBridge.say(String.format("§a§lDONE §r§a%s: profit %,.0f coins", p.name, profit));
    }
}
