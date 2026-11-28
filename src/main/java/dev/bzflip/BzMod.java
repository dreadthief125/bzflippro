package dev.bzflip;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Commands (not /bz, that is Hypixel's): /bzflip on | off | stop | status | debug | ui | auto on|off | purse <n> */
public class BzMod implements ClientModInitializer {
    public static Config cfg;
    static final BzEngine engine = new BzEngine();
    static final Orders orders = new Orders();
    static final Bot bot = new Bot();
    static volatile boolean on = false, reported = false;
    static volatile long purseCache = -1;
    static int cooldown = 0, purseTick = 0;
    static final Map<String, Long> alerted = new ConcurrentHashMap<>();
    static String lastShownError = "";

    @Override public void onInitializeClient() {
        cfg = Config.load();
        Dashboard.start(cfg);
        var t = new Thread(BzMod::pollLoop, "bzflip-poll");
        t.setDaemon(true);
        t.start();

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null) return;
            if (++purseTick % 20 == 0) purseCache = GameBridge.purse();   // read on the game thread
            if (!on) return;
            bot.tick(cfg);
            if (bot.busy()) return;
            if (cooldown > 0) { cooldown--; return; }
            if (!cfg.autoExecute || mc.gui.screen() != null) return;
            pickNext();
        });
        ClientReceiveMessageEvents.GAME.register((m, overlay) -> {
            String s = m.getString();
            bot.onMessage(s);
            orders.onMessage(s);
        });
        ClientSendMessageEvents.ALLOW_COMMAND.register(cmd -> {
            if (!cmd.equals("bzflip") && !cmd.startsWith("bzflip ")) return true;
            handle(cmd.length() > 6 ? cmd.substring(7).trim() : "status");
            return false;
        });
    }

    static double coinsPerItem() {
        double purse = Math.max(0, purseCache), port = purse + orders.committed();
        return Math.max(0, Math.min(port * cfg.maxFractionPerItem, purse - port * cfg.reserveFraction));
    }

    /** The bazaar feed refreshes every few seconds; fetch whenever it changes. */
    static void pollLoop() {
        long lastSeen = 0;
        while (true) {
            try {
                if (!on) { Thread.sleep(1000); continue; }
                var snap = BazaarApi.fetch();
                if (snap.lastUpdated() != lastSeen) {
                    lastSeen = snap.lastUpdated();
                    engine.refresh(cfg, snap, coinsPerItem());
                    engine.lastError = "";
                    alert();
                    if (!reported) {
                        reported = true;
                        GameBridge.say("§7Scan working: " + engine.productCount + " products checked. Type /bzflip ui for the control panel. "
                                + "Flips appear after about " + cfg.minSnapshots + " scans of price history.");
                    }
                }
                Thread.sleep(cfg.peekMs);
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                e.printStackTrace();
                String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                engine.lastError = msg;
                if (!msg.equals(lastShownError)) { lastShownError = msg; GameBridge.say("§cScan failed: " + msg); }
                try { Thread.sleep(5000); } catch (InterruptedException i) { return; }
            }
        }
    }

    /** Claims and listings first (that is where the money comes back), then new buy orders. */
    static void pickNext() {
        long now = System.currentTimeMillis(), purse = purseCache;
        for (var p : orders.open) {
            if (now < p.retryAt) continue;
            switch (p.stage) {
                case HOLDING -> { bot.sellHeld(cfg, p, orders); cooldown = 20; return; }
                case BUY_FILLED, SELL_FILLED -> { bot.claimThenSell(cfg, p, orders); cooldown = 20; return; }
                case BUY_OPEN -> {
                    if (now - p.stageAt > cfg.maxBuyAgeMin * 60_000L) { bot.claimThenSell(cfg, p, orders); cooldown = 20; return; }
                }
                case SELL_OPEN -> {
                    if (now - p.stageAt > cfg.maxSellAgeMin * 60_000L) { bot.claimThenSell(cfg, p, orders); cooldown = 20; return; }
                }
            }
        }
        if (orders.open.size() >= cfg.maxOpenOrders) return;
        double port = purse + orders.committed();
        double afford = Math.min(port * cfg.maxFractionPerItem, purse - port * cfg.reserveFraction);
        for (var f : engine.flips) {
            if (orders.open.stream().anyMatch(x -> x.id.equals(f.id()))) continue;
            long qty = (long) Math.min(f.capQty(), Math.floor(afford / f.buyAt()));
            if (qty <= 0 || qty * f.profitUnit() < cfg.minOrderProfit) continue;
            if (!orders.allows(cfg, qty * f.buyAt(), purse)) continue;
            bot.placeBuy(cfg, f, qty, orders);
            cooldown = 20;
            return;
        }
    }

    static void alert() {
        if (cfg.autoExecute) return;
        long now = System.currentTimeMillis();
        int n = 0;
        for (var f : engine.flips) {
            if (n++ >= 3) break;
            Long last = alerted.get(f.id());
            if (last != null && now - last < 300_000) continue;
            alerted.put(f.id(), now);
            GameBridge.say(String.format("§a%s: buy order at %.1f, sell offer at %.1f, profit %.2f each (%.1f%%), about %,.0f traded per hour",
                    f.name(), f.buyAt(), f.sellAt(), f.profitUnit(), f.margin(), f.flow()));
        }
    }

    static void handle(String arg) {
        String[] a = arg.split(" ");
        switch (a[0]) {
            case "on" -> { on = true; reported = false; GameBridge.say("Scanning the Bazaar. Type /bzflip ui for the control panel."); }
            case "off" -> { on = false; bot.stop(); GameBridge.say("Off."); }
            case "stop" -> { bot.stop(); GameBridge.say("Current task cancelled."); }
            case "auto" -> { cfg.autoExecute = a.length > 1 && a[1].equals("on"); cfg.save(); GameBridge.say("autoExecute = " + cfg.autoExecute); }
            case "purse" -> { if (a.length > 1) { cfg.purseOverride = Long.parseLong(a[1]); cfg.save(); } GameBridge.say("purse override = " + cfg.purseOverride); }
            case "debug" -> GameBridge.say(engine.debug);
            case "ui" -> GameBridge.say("Control panel: open http://localhost:" + cfg.uiPort + " in a browser on this computer.");
            default -> GameBridge.say(String.format("on=%s auto=%s purse=%,d tiedUp=%,.0f orders=%d flips=%d lastScan=%s%s",
                    on, cfg.autoExecute, purseCache, orders.committed(), orders.open.size(), engine.flips.size(),
                    engine.lastScanAt == 0 ? "never" : ((System.currentTimeMillis() - engine.lastScanAt) / 1000) + "s ago",
                    engine.lastError.isEmpty() ? "" : " lastError=" + engine.lastError));
        }
    }
}
