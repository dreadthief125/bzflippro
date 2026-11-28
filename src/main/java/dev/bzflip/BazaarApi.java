package dev.bzflip;

import com.google.gson.*;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.zip.GZIPInputStream;

/**
 * Public Hypixel bazaar feed (no key needed).
 * The API's names are crossed: buy_summary holds the SELL OFFERS (what you pay to buy instantly, lowest first)
 * and sell_summary holds the BUY ORDERS (what you get selling instantly, highest first). Taking the min/max
 * of the lists means we don't depend on their sort order.
 */
public final class BazaarApi {
    static final HttpClient H = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    /** bid = highest buy order, ask = lowest sell offer. */
    public record Product(String id, double bid, double ask, double buyWeek, double sellWeek, long bidOrders, long askOrders) {}
    public record Snapshot(long lastUpdated, List<Product> products) {}

    public static Snapshot fetch() throws Exception {
        var req = HttpRequest.newBuilder(URI.create("https://api.hypixel.net/v2/skyblock/bazaar"))
                .header("User-Agent", "bzflipper").header("Accept-Encoding", "gzip")
                .timeout(Duration.ofSeconds(20)).build();
        var r = H.send(req, HttpResponse.BodyHandlers.ofByteArray());
        if (r.statusCode() != 200) throw new RuntimeException("Hypixel API returned HTTP " + r.statusCode());
        byte[] b = r.body();
        if (r.headers().firstValue("content-encoding").orElse("").contains("gzip"))
            b = new GZIPInputStream(new ByteArrayInputStream(b)).readAllBytes();
        var o = JsonParser.parseString(new String(b, StandardCharsets.UTF_8)).getAsJsonObject();
        if (!o.has("products")) throw new RuntimeException("Unexpected Hypixel reply");
        var out = new ArrayList<Product>();
        for (var e : o.getAsJsonObject("products").entrySet()) {
            try {
                var p = e.getValue().getAsJsonObject();
                var offers = p.getAsJsonArray("buy_summary");     // sell offers
                var orders = p.getAsJsonArray("sell_summary");    // buy orders
                var q = p.getAsJsonObject("quick_status");
                if (offers == null || orders == null || q == null || offers.size() == 0 || orders.size() == 0) continue;
                double ask = Double.MAX_VALUE; long askN = 0;
                for (var x : offers) {
                    var a = x.getAsJsonObject(); double v = a.get("pricePerUnit").getAsDouble();
                    if (v < ask) { ask = v; askN = a.get("orders").getAsLong(); }
                }
                double bid = -1; long bidN = 0;
                for (var x : orders) {
                    var a = x.getAsJsonObject(); double v = a.get("pricePerUnit").getAsDouble();
                    if (v > bid) { bid = v; bidN = a.get("orders").getAsLong(); }
                }
                out.add(new Product(e.getKey(), bid, ask, q.get("buyMovingWeek").getAsDouble(),
                        q.get("sellMovingWeek").getAsDouble(), bidN, askN));
            } catch (Exception ignored) {}
        }
        return new Snapshot(o.get("lastUpdated").getAsLong(), out);
    }
}
