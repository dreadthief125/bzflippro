package dev.bzflip;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Modes: alert (tells you), semi (you press a key, it opens the item page and tells you how much to buy),
 * auto (it does everything). Commands (not /bz, that is Hypixel's):
 * /bzflip on | off | stop | status | debug | ui | gui | next | mode alert|semi|auto | purse <n>
 */
public class BzMod implements ClientModInitializer {
    public static Config cfg;
    static final BzEngine engine = new BzEngine();
    static final Orders orders = new Orders();
    static final Bot bot = new Bot();
    static volatile boolean on = false, reported = false;
    static volatile long purseCache = -1;
    static int cooldown = 0, purseTick = 0;
    static boolean keyWas = false;
    static final Map<String, Long> alerted = new ConcurrentHashMap<>(), suggested = new ConcurrentHashMap<>();
    static String lastShownError = "";
    // the last thing semi-auto told the player to do (shown on the control panel)
    static volatile BzEngine.Flip sugFlip;
    static volatile long sugQty, sugAt;

    @Override public void onInitializeClient() {
        cfg = Config.load();
        orders.load();
        Dashboard.start(cfg);
        Runtime.getRuntime().addShutdownHook(new Thread(orders::save));
        var t = new Thread(BzMod::pollLoop, "bzflip-poll");
        t.setDaemon(true);
        t.start();

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null) return;
            if (++purseTick % 20 == 0) purseCache = GameBridge.purse();   // read on the game thread
            if (!on) return;
            if (cfg.semiAuto && !cfg.autoExecute && mc.gui.screen() == null) {
                boolean down = GameBridge.keyDown(cfg.semiKey);
                if (down && !keyWas) nextAction();
                keyWas = down;
            }
            bot.tick(cfg);
            if (cfg.autoExecute && bot.abortStreak >= 3) {                  // circuit breaker
                setMode("alert");
                bot.abortStreak = 0;
                GameBridge.say("§cAuto mode paused after 3 failed actions in a row. Check the button names in config/bzflipper.json, then switch it back on.");
            }
            if (bot.busy()) return;
            if (cooldown > 0) { cooldown--; return; }
            if (mc.gui.screen() != null) return;
            if (cfg.autoExecute) pickNext();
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

    // ---------------- modes ----------------
    static String mode() { return cfg.autoExecute ? "auto" : cfg.semiAuto ? "semi" : "alert"; }

    static void setMode(String m) {
        cfg.autoExecute = m.equals("auto");
        cfg.semiAuto = m.equals("semi");
        cfg.save();
    }

    static void cycleMode() {
        String m = mode();
        setMode(m.equals("alert") ? "semi" : m.equals("semi") ? "auto" : "alert");
        GameBridge.say("Mode: " + mode());
    }

    static double coinsPerItem() {
        double purse = Math.max(0, purseCache), port = purse + orders.committed();
        return Math.max(0, Math.min(port * cfg.maxFractionPerItem, purse - port * cfg.reserveFraction));
    }

    static long qtyFor(BzEngine.Flip f, long purse) {
        double port = purse + orders.committed();
        double afford = Math.min(port * cfg.maxFractionPerItem, purse - port * cfg.reserveFraction);
        return (long) Math.min(f.capQty(), Math.floor(afford / f.buyAt()));
    }

    // ---------------- scanning ----------------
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
                    if (cfg.semiAuto && cfg.semiAutoOpen && !cfg.autoExecute) {
                        var mc = net.minecraft.client.Minecraft.getInstance();
                        mc.execute(() -> { if (mc.gui.screen() == null && !bot.busy() && sugAge() > 60_000) nextAction(); });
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

    static long sugAge() { return System.currentTimeMillis() - sugAt; }

    // ---------------- full auto ----------------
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
        for (var f : engine.flips) {
            if (orders.open.stream().anyMatch(x -> x.id.equals(f.id()))) continue;
            long qty = qtyFor(f, purse);
            if (qty <= 0 || qty * f.profitUnit() < cfg.minOrderProfit) continue;
            if (!orders.allows(cfg, qty * f.buyAt(), purse)) continue;
            bot.placeBuy(cfg, f, qty, orders);
            cooldown = 20;
            return;
        }
    }

    // ---------------- semi-auto ----------------
    /** The semi-auto key / "Open next flip": handle whatever needs attention, else open the best flip. */
    static void nextAction() {
        if (!on) { GameBridge.say("Scanning is off. Type /bzflip on first."); return; }
        if (bot.busy()) return;
        long now = System.currentTimeMillis();
        for (var p : orders.open) {
            switch (p.stage) {
                case BUY_FILLED -> {
                    tell("COLLECT " + p.name, "Your buy order is filled. Click the BUY " + p.name + " order to collect the items.");
                    bot.openManage(cfg, () -> tell("COLLECT " + p.name, "Click the BUY " + p.name + " order."));
                    return;
                }
                case HOLDING -> {
                    var st = engine.flips.stream().filter(f -> f.id().equals(p.id)).findFirst().orElse(null);
                    String price = st != null ? String.format("about %.1f", st.sellAt()) : "the best offer minus 0.1";
                    tell("SELL " + String.format("%,d", p.qty) + " x " + p.name, "Create Sell Offer, then Best Offer -0.1 (" + price + "). Don't sell below " + String.format("%.1f", p.buyUnit / (1 - cfg.taxPct / 100)) + ".");
                    bot.openPage(cfg, p.name, cfg.semiClick, () -> tell("SELL " + String.format("%,d", p.qty) + " x " + p.name, "Create Sell Offer, then Best Offer -0.1."));
                    return;
                }
                case SELL_FILLED -> {
                    tell("COLLECT COINS", p.name + " sold. Click the SELL " + p.name + " order to collect your coins.");
                    bot.openManage(cfg, () -> tell("COLLECT COINS", "Click the SELL " + p.name + " order."));
                    return;
                }
                case BUY_OPEN -> {
                    if (now - p.stageAt > cfg.maxBuyAgeMin * 60_000L) {
                        tell("STALE ORDER " + p.name, "Not filled for " + cfg.maxBuyAgeMin + " minutes. Click it in Manage Orders to cancel and free the coins.");
                        bot.openManage(cfg, () -> tell("STALE ORDER " + p.name, "Click the BUY " + p.name + " order to cancel it."));
                        return;
                    }
                }
                default -> {}
            }
        }
        long purse = purseCache;
        for (var f : engine.flips) {
            if (orders.open.stream().anyMatch(x -> x.id.equals(f.id()))) continue;
            long qty = qtyFor(f, purse);
            if (qty <= 0 || qty * f.profitUnit() < cfg.minOrderProfit) continue;
            suggest(f, qty);
            return;
        }
        GameBridge.say("No flips right now. /bzflip debug shows why.");
    }

    static void suggest(BzEngine.Flip f, long qty) {
        sugFlip = f; sugQty = qty; sugAt = System.currentTimeMillis();
        suggested.put(f.id(), sugAt);
        double total = qty * f.buyAt(), profit = qty * f.profitUnit();
        String title = String.format("BUY %,d x %s", qty, f.name());
        String msg = String.format("Buy order at %.1f each (about %,.0f coins). Sell at %.1f later. Profit about %,.0f. Amount is on your clipboard.",
                f.buyAt(), total, f.sellAt(), profit);
        GameBridge.say("§e§l" + title + " §r§e" + msg);
        GameBridge.copy(Long.toString(qty));
        bot.openPage(cfg, f.name(), cfg.semiClick, () -> GameBridge.popup(title, msg));
    }

    static void tell(String title, String msg) {
        GameBridge.say("§e§l" + title + " §r§e" + msg);
        GameBridge.overlay("§e§l" + title);
        GameBridge.popup(title, msg);
    }

    /** An order of yours just filled: nudge in semi mode. */
    static void onFilled(Orders.Pos p) {
        if (cfg.semiAuto && !cfg.autoExecute)
            tell(p.stage == Orders.Stage.SELL_FILLED ? "SOLD " + p.name : "FILLED " + p.name, "Press the semi-auto key (or /bzflip next) to continue.");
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
            GameBridge.say(String.format("§a%s: buy order at %.1f, sell offer at %.1f, profit %.2f each (%.1f%%), about %,.0f traded per hour%s",
                    f.name(), f.buyAt(), f.sellAt(), f.profitUnit(), f.margin(), f.flow(), cfg.semiAuto ? "  §7(press the key to open it)" : ""));
            if (cfg.semiAuto && n == 1) GameBridge.popup("Flip found: " + f.name(), String.format("Profit about %.2f each. Press the semi-auto key to open it.", f.profitUnit()));
        }
    }

    static void openGui() {
        if (GameBridge.call("dev.bzflip.FlipScreen", "open", new Class<?>[0]) == null && !flipScreenExists())
            GameBridge.say("The in-game panel isn't part of this build. Use /bzflip ui (control panel in your browser).");
    }

    static boolean flipScreenExists() {
        try { Class.forName("dev.bzflip.FlipScreen", false, BzMod.class.getClassLoader()); return true; } catch (Throwable t) { return false; }
    }

    static void handle(String arg) {
        String[] a = arg.split(" ");
        switch (a[0]) {
            case "on" -> { on = true; reported = false; GameBridge.say("Scanning the Bazaar. Type /bzflip ui or /bzflip gui for the control panel."); }
            case "off" -> { on = false; bot.stop(); GameBridge.say("Off."); }
            case "stop" -> { bot.stop(); GameBridge.say("Current task cancelled."); }
            case "mode" -> {
                String m = a.length > 1 ? a[1] : "";
                if (m.equals("alert") || m.equals("semi") || m.equals("auto")) { setMode(m); GameBridge.say("Mode: " + m); }
                else GameBridge.say("Use /bzflip mode alert, semi or auto.");
            }
            case "auto" -> { setMode(a.length > 1 && a[1].equals("on") ? "auto" : "alert"); GameBridge.say("Mode: " + mode()); }
            case "next" -> nextAction();
            case "gui" -> openGui();
            case "purse" -> { if (a.length > 1) { cfg.purseOverride = Long.parseLong(a[1]); cfg.save(); } GameBridge.say("purse override = " + cfg.purseOverride); }
            case "debug" -> GameBridge.say(engine.debug);
            case "ui" -> GameBridge.say("Control panel: open http://localhost:" + cfg.uiPort + " in a browser on this computer.");
            default -> GameBridge.say(String.format("on=%s mode=%s purse=%,d tiedUp=%,.0f orders=%d flips=%d lastScan=%s%s",
                    on, mode(), purseCache, orders.committed(), orders.open.size(), engine.flips.size(),
                    engine.lastScanAt == 0 ? "never" : ((System.currentTimeMillis() - engine.lastScanAt) / 1000) + "s ago",
                    engine.lastError.isEmpty() ? "" : " lastError=" + engine.lastError));
        }
    }
}
