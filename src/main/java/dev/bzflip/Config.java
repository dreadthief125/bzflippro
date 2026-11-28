package dev.bzflip;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.*;

/** Edit config/bzflipper.json, or use the control panel (/bzflip ui). */
public class Config {
    // behaviour
    public boolean autoExecute = false;     // full auto: the mod places, collects and lists orders itself
    public boolean semiAuto = false;        // semi-auto: you press a key, it opens the exact item page and tells you what to buy
    public boolean semiAutoOpen = false;    // semi-auto only: also open the page by itself when a new best flip appears
    public boolean semiClick = true;        // semi-auto: let the mod click the search result so the item page opens for you
    public int semiKey = 66;                // GLFW key code for the semi-auto key (66 = B)
    // money
    public double taxPct = 1.25;            // Bazaar sell tax (lower with the community upgrade)
    public double maxFractionPerItem = 0.20; // of portfolio = purse + coins tied up in open orders
    public double maxCommittedFraction = 0.60;
    public double reserveFraction = 0.10;
    public int maxOpenOrders = 5;
    public long purseOverride = 0;
    // flip quality
    public double minMarginPct = 2, maxMarginPct = 25;
    public double minProfitPerUnit = 1.0;
    public double minFlowPerHour = 300;     // items/hour that really trade (weekly volume / 168, weaker side)
    public double flowShare = 0.25;         // share of the hourly flow one order tries to capture
    public double holdHours = 1.0;
    public long minOrderProfit = 20_000;
    public long maxOrderItems = 71_680;
    public double minReliability = 0.5;     // share of recent scans with a similar spread
    public int minSnapshots = 6;            // price history needed before trusting a product (warm-up)
    public double maxPriceJump = 0.08;      // skip if best prices moved more than this vs recent median
    public double maxSpreadVsMedian = 2.0;  // skip if the spread is suddenly this many times wider
    public int maxBuyAgeMin = 20, maxSellAgeMin = 45;
    public List<String> ignoredIds = new ArrayList<>();
    // timing
    public int peekMs = 3000, actionDelayMs = 250, actionJitterMs = 150, stepTimeoutSec = 6;
    // control panel
    public boolean uiEnabled = true;
    public int uiPort = 8766;
    // GUI text: verify these on the server
    public String manageBtn = "Manage Orders", createBuyBtn = "Create Buy Order", createSellBtn = "Create Sell Offer",
            customAmountBtn = "Custom Amount", topOrderBtn = "Top Order +0.1", bestOfferBtn = "Best Offer -0.1",
            confirmTitle = "Confirm", confirmBuyBtn = "Buy Order", confirmSellBtn = "Sell Offer";

    static final Gson G = new GsonBuilder().setPrettyPrinting().create();
    static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("bzflipper.json"); }
    public static Config load() {
        try { if (Files.exists(path())) return G.fromJson(Files.readString(path()), Config.class); }
        catch (Exception ignored) {}
        Config c = new Config(); c.save(); return c;
    }
    public void save() { try { Files.writeString(path(), G.toJson(this)); } catch (Exception ignored) {} }
}
