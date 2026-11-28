package dev.bzflip;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.*;

/** Open orders (one Pos per flip), budget rules and the profit ledger. */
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
    public volatile double sessionProfit = 0;
    static final Pattern CLAIMED = Pattern.compile("Claimed ([\\d,]+(?:\\.\\d+)?) coins from selling");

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

    public void onMessage(String msg) {
        if (!msg.contains("[Bazaar]")) return;
        boolean filled = msg.contains("was filled");
        for (var p : open) {
            if (!msg.contains(p.name)) continue;
            if (filled && msg.contains("Buy Order") && p.stage == Stage.BUY_OPEN) {
                p.stage = Stage.BUY_FILLED; p.stageAt = System.currentTimeMillis();
                GameBridge.say("§aBuy order filled: " + p.name);
                return;
            }
            if (filled && msg.contains("Sell Offer") && p.stage == Stage.SELL_OPEN) {
                p.stage = Stage.SELL_FILLED; p.stageAt = System.currentTimeMillis();
                GameBridge.say("§aSell offer filled: " + p.name);
                return;
            }
        }
        Matcher m = CLAIMED.matcher(msg);
        if (m.find()) {
            double revenue = Double.parseDouble(m.group(1).replace(",", ""));
            for (var p : open) {
                if (!msg.contains(p.name) || (p.stage != Stage.SELL_OPEN && p.stage != Stage.SELL_FILLED)) continue;
                close(p, revenue);
                return;
            }
        }
    }

    public void close(Pos p, double revenue) {
        double profit = revenue - p.cost;
        history.add(new Trade(System.currentTimeMillis(), p.name, p.qty, p.cost, revenue, profit));
        sessionProfit += profit;
        open.remove(p);
        GameBridge.say(String.format("§a§lDONE §r§a%s: profit %,.0f coins", p.name, profit));
    }
}
