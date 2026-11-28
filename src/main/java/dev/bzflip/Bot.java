package dev.bzflip;

import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Tick-driven step runner (one task at a time) plus the three Bazaar flows. */
public final class Bot {
    static final class Abort extends RuntimeException { Abort(String m) { super(m); } }
    interface Step { boolean run(); }
    record Named(String name, Step step) {}

    final Deque<Named> steps = new ArrayDeque<>();
    final Queue<String> msgs = new ConcurrentLinkedQueue<>();
    final Random rnd = new Random();
    int wait, stepTicks;
    public volatile String statusText = "idle";
    public volatile int abortStreak = 0;          // failed tasks in a row (auto mode pauses itself at 3)
    String label = ""; Runnable onDone, onFail;

    public boolean busy() { return !steps.isEmpty(); }
    public void stop() { steps.clear(); statusText = "idle"; }
    public void onMessage(String m) { msgs.add(m); while (msgs.size() > 60) msgs.poll(); }

    void start(String label, List<Named> s, Runnable done, Runnable fail) {
        this.label = label; steps.clear(); steps.addAll(s); onDone = done; onFail = fail; wait = 0; stepTicks = 0;
    }

    public void tick(Config c) {
        if (steps.isEmpty()) return;
        if (wait > 0) { wait--; return; }
        var s = steps.peek();
        statusText = label + ": " + s.name();
        try {
            if (s.step().run()) {
                steps.poll(); stepTicks = 0;
                wait = (c.actionDelayMs + rnd.nextInt(c.actionJitterMs + 1)) / 50;
                if (steps.isEmpty()) { statusText = "idle"; abortStreak = 0; if (onDone != null) onDone.run(); }
            } else if (++stepTicks > c.stepTimeoutSec * 20) throw new Abort("timed out at " + s.name());
        } catch (Abort e) {
            steps.clear(); statusText = "idle"; abortStreak++;
            GameBridge.say("§c" + label + " aborted: " + e.getMessage());
            GameBridge.closeScreen();
            if (onFail != null) onFail.run();
        }
    }

    // ---- step helpers ----
    Named cmd(String t) { return new Named("/" + t, () -> { GameBridge.cmd(t); return true; }); }
    Named title(String part) { return new Named("wait '" + part + "'", () -> GameBridge.title().contains(part)); }
    Named click(String n) { return new Named("click '" + n + "'", () -> GameBridge.clickByName(n)); }
    Named item(String n) { return new Named("open '" + n + "'", () -> GameBridge.clickItem(n)); }
    Named clearMsgs() { return new Named("clear", () -> { msgs.clear(); return true; }); }
    Named msg(String ok, String... bad) {
        return new Named("message '" + ok + "'", () -> {
            String m;
            while ((m = msgs.poll()) != null) {
                if (m.contains(ok)) return true;
                for (var b : bad) if (m.contains(b)) throw new Abort(m);
            }
            return false;
        });
    }

    /** Place a buy order at "top order +0.1", checking the price shown before confirming. */
    public void placeBuy(Config c, BzEngine.Flip f, long qty, Orders o) {
        var pos = new Orders.Pos(f.id(), f.name(), qty, f.buyAt());
        var s = new ArrayList<Named>();
        s.add(clearMsgs());
        s.add(cmd("bazaar " + f.name()));
        s.add(item(f.name()));
        s.add(click(c.createBuyBtn));
        s.add(click(c.customAmountBtn));
        s.add(new Named("type amount", () -> GameBridge.fillSign(Long.toString(qty))));
        s.add(click(c.topOrderBtn));
        s.add(title(c.confirmTitle));
        s.add(new Named("price check", () -> {
            double ppu = GameBridge.pricePerUnit();
            if (ppu < 0) return stepTicks > 10;                     // price not shown: carry on after half a second
            if (ppu > f.buyAt() * 1.03) throw new Abort("price is now " + ppu + ", expected about " + f.buyAt());
            pos.buyUnit = ppu; pos.cost = ppu * qty;
            return true;
        }));
        s.add(clearMsgs());
        s.add(click(c.confirmBuyBtn));
        s.add(msg("Buy Order Setup", "enough coins", "cannot", "Insufficient"));
        start("Buy order " + f.name(), s, () -> {
            pos.stage = Orders.Stage.BUY_OPEN; pos.stageAt = System.currentTimeMillis();
            if (o.open.stream().noneMatch(x -> x.name.equals(f.name()) && x.stage == Orders.Stage.BUY_OPEN)) o.open.add(pos);
            GameBridge.say(String.format("§aBuy order placed: %,d x %s at %.1f (will sell near %.1f)", qty, f.name(), pos.buyUnit, f.sellAt()));
        }, null);
    }

    /** Claim (or cancel) an order, then list whatever came back as a sell offer at "best offer -0.1". */
    public void claimThenSell(Config c, Orders.Pos p, Orders o) {
        Orders.Stage stage = p.stage;
        boolean buySide = stage == Orders.Stage.BUY_OPEN || stage == Orders.Stage.BUY_FILLED;
        String side = buySide ? "BUY" : "SELL";
        var s = new ArrayList<Named>();
        s.add(clearMsgs());
        s.add(cmd("bazaar"));
        s.add(click(c.manageBtn));
        s.add(new Named("open order", () -> GameBridge.clickBoth(side, p.name)));
        s.add(new Named("claim result", () -> {
            String m;
            while ((m = msgs.poll()) != null) if (m.contains("Claimed") || m.toLowerCase().contains("cancel")) return true;
            return false;
        }));
        s.add(new Named("close", () -> { GameBridge.closeScreen(); return true; }));
        Runnable fail = failFor(p, o);
        start("Claim " + p.name, s, () -> {
            if (!buySide && stage == Orders.Stage.SELL_FILLED) {      // coins claimed; the "Claimed ... coins" chat line books the profit
                if (o.open.contains(p)) o.close(p, p.sellUnit * p.qty * (1 - c.taxPct / 100));
                return;
            }
            if (GameBridge.hasItem(p.name)) sellHeld(c, p, o);
            else { o.open.remove(p); GameBridge.say("§7" + p.name + ": nothing left to sell (order was cancelled)."); }
        }, fail);
    }

    static Runnable failFor(Orders.Pos p, Orders o) {
        return () -> {
            p.retryAt = System.currentTimeMillis() + 60_000;
            if (++p.fails >= 3) { o.open.remove(p); GameBridge.say("§eGave up on " + p.name + ". Check /bazaar > Manage Orders yourself."); }
        };
    }

    /** List items already in the inventory as a sell offer. */
    public void sellHeld(Config c, Orders.Pos p, Orders o) {
        Runnable fail = failFor(p, o);
        var s = new ArrayList<Named>();
        s.add(clearMsgs());
        s.add(cmd("bazaar " + p.name));
        s.add(item(p.name));
        s.add(click(c.createSellBtn));
        s.add(click(c.bestOfferBtn));
        s.add(title(c.confirmTitle));
        s.add(new Named("price check", () -> {
            double ppu = GameBridge.pricePerUnit();
            if (ppu < 0) return stepTicks > 10;
            if (ppu * (1 - c.taxPct / 100) < p.buyUnit * 1.002) throw new Abort("selling at " + ppu + " would lose money; will retry in a minute");
            p.sellUnit = ppu;
            return true;
        }));
        s.add(clearMsgs());
        s.add(click(c.confirmSellBtn));
        s.add(msg("Sell Offer Setup", "enough", "cannot"));
        start("Sell offer " + p.name, s, () -> {
            p.stage = Orders.Stage.SELL_OPEN; p.stageAt = System.currentTimeMillis(); p.fails = 0;
            GameBridge.say(String.format("§aSell offer placed: %s at %.1f", p.name, p.sellUnit));
        }, () -> { p.stage = Orders.Stage.HOLDING; fail.run(); });
    }

    // ---- semi-auto: navigation only, you do the buying ----
    /** /bazaar <item>, then click the search result so the item's own page is open. */
    public void openPage(Config c, String name, boolean click, Runnable done) {
        var s = new ArrayList<Named>();
        s.add(clearMsgs());
        s.add(cmd("bazaar " + name));
        if (click) s.add(item(name));
        start("Open " + name, s, done, null);
    }

    /** /bazaar, then Manage Orders (to collect or cancel by hand). */
    public void openManage(Config c, Runnable done) {
        var s = new ArrayList<Named>();
        s.add(cmd("bazaar"));
        s.add(click(c.manageBtn));
        start("Open Manage Orders", s, done, null);
    }
}
