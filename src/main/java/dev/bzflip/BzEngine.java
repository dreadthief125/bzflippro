package dev.bzflip;

import java.util.*;

/**
 * Finds bazaar flips: put a buy order just above the best buy order, a sell offer just below the best sell offer,
 * keep the spread minus tax. A product only counts if it really trades (weekly volume), the spread is stable
 * versus recent snapshots (guards against price manipulation) and the order is worth the trouble.
 */
public final class BzEngine {
    public record Flip(String id, String name, double buyAt, double sellAt, double profitUnit, double margin,
                       double flow, long capQty, double coinsPerHour) {}

    final Map<String, ArrayDeque<double[]>> hist = new HashMap<>();   // id -> [bid, ask] recent snapshots
    public volatile List<Flip> flips = List.of();
    public volatile String debug = "No scan has finished yet.", lastError = "";
    public volatile long lastUpdated = 0, lastScanAt = 0;
    public volatile int productCount = 0;
    double missProfit = -1e18; String missText = "none";

    static double r1(double x) { return Math.round(x * 10) / 10.0; }
    static double median(double[] a) { Arrays.sort(a); return a[a.length / 2]; }

    /** ENCHANTED_DIAMOND -> Enchanted Diamond (what you'd type into /bazaar). */
    public static String displayName(String id) {
        String t = id.endsWith("_ITEM") ? id.substring(0, id.length() - 5) : id;
        var sb = new StringBuilder();
        for (String w : t.split("_")) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1).toLowerCase());
        }
        return sb.toString();
    }

    public synchronized void refresh(Config c, BazaarApi.Snapshot s, double coinsPerItem) {
        var out = new ArrayList<Flip>();
        int considered = 0, crossed = 0, noSpread = 0, lowFlow = 0, small = 0, big = 0, warming = 0, unstable = 0,
                noBudget = 0, smallOrder = 0;
        missProfit = -1e18; missText = "none";
        for (var p : s.products()) {
            if (c.ignoredIds.contains(p.id()) || p.id().contains(":")) continue;
            considered++;
            var h = hist.computeIfAbsent(p.id(), k -> new ArrayDeque<>());
            boolean warm = h.size() >= c.minSnapshots;
            double[] snapshot = {p.bid(), p.ask()};
            try {
                if (p.ask() <= p.bid()) { crossed++; continue; }
                double buyAt = r1(p.bid() + 0.1), sellAt = r1(p.ask() - 0.1);
                if (sellAt <= buyAt) { noSpread++; continue; }
                double flow = Math.min(p.buyWeek(), p.sellWeek()) / 168.0;     // weaker side limits how fast both orders fill
                if (flow < c.minFlowPerHour) { lowFlow++; continue; }
                double profit = sellAt * (1 - c.taxPct / 100) - buyAt;
                double margin = 100 * profit / buyAt;
                String name = displayName(p.id());
                if (profit < c.minProfitPerUnit || margin < c.minMarginPct) {
                    if (profit > missProfit) { missProfit = profit; missText = String.format("%s (buy %.1f, sell %.1f, profit %.2f/unit, %.1f%%)", name, buyAt, sellAt, profit, margin); }
                    small++; continue;
                }
                if (margin > c.maxMarginPct) { big++; continue; }
                if (!warm) { warming++; continue; }
                double[] bids = h.stream().mapToDouble(x -> x[0]).toArray(), asks = h.stream().mapToDouble(x -> x[1]).toArray();
                double[] spreads = h.stream().mapToDouble(x -> x[1] - x[0]).toArray();
                double mb = median(bids), ma = median(asks), ms = median(spreads);
                if (Math.abs(p.bid() / mb - 1) > c.maxPriceJump || Math.abs(p.ask() / ma - 1) > c.maxPriceJump
                        || (p.ask() - p.bid()) > ms * c.maxSpreadVsMedian + 0.05) { unstable++; continue; }
                long cap = (long) Math.min(c.maxOrderItems, Math.min(Math.floor(flow * c.holdHours * c.flowShare), Math.floor(coinsPerItem / buyAt)));
                if (cap <= 0) { noBudget++; continue; }
                if (profit * cap < c.minOrderProfit) { smallOrder++; continue; }
                double perHour = profit * Math.min(flow * c.flowShare, cap / c.holdHours);
                out.add(new Flip(p.id(), name, buyAt, sellAt, profit, margin, flow, cap, perHour));
            } finally {
                h.add(snapshot);
                if (h.size() > 30) h.pollFirst();
            }
        }
        out.sort(Comparator.comparingDouble(Flip::coinsPerHour).reversed());
        flips = out; productCount = considered; lastUpdated = s.lastUpdated(); lastScanAt = System.currentTimeMillis();
        debug = String.format("Checked %,d products. Rejected: %d too little trading, %d spread too thin or crossed, %d profit/margin too small, "
                        + "%d margin suspiciously high, %d price unstable (possible manipulation), %d still warming up (needs %d snapshots), "
                        + "%d no budget, %d order too small to bother. PASSED: %d. Closest miss: %s.",
                considered, lowFlow, crossed + noSpread, small, big, unstable, warming, c.minSnapshots, noBudget, smallOrder, out.size(), missText);
    }
}
