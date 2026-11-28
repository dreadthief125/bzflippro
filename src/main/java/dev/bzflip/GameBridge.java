package dev.bzflip;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.PlayerTeam;
import java.lang.reflect.Field;
import java.util.regex.*;

/**
 * Every Minecraft-version-specific call lives here. If 26.2 renamed something, this is the only file to fix.
 */
public final class GameBridge {
    static final Pattern PURSE = Pattern.compile("(?:Purse|Piggy): ([\\d,]+)");
    static final Pattern PPU = Pattern.compile("Price per unit: ([\\d,]+(?:\\.\\d+)?)");
    static Minecraft mc() { return Minecraft.getInstance(); }
    /** 26.2 moved the open-screen field from Minecraft to Gui. */
    public static net.minecraft.client.gui.screens.Screen screen() { return mc().gui.screen(); }

    public static void say(String s) {
        var m = mc();
        m.execute(() -> { if (m.player != null) m.player.sendSystemMessage(Component.literal("§6[BZ Flipper] §r" + s)); });
    }
    /** Big action-bar text. Reflection, so a renamed method just means chat-only instead of a failed build. */
    public static void overlay(String text) {
        var m = mc();
        m.execute(() -> {
            try {
                for (var meth : m.gui.getClass().getMethods())
                    if (meth.getName().equals("setOverlayMessage") && meth.getParameterCount() == 2) {
                        meth.invoke(m.gui, Component.literal(text), false);
                        return;
                    }
            } catch (Throwable ignored) {}
        });
    }
    public static void cmd(String c) { mc().getConnection().sendCommand(c); }   // no leading slash
    public static String title() { return screen() instanceof AbstractContainerScreen<?> s ? s.getTitle().getString() : ""; }
    public static void closeScreen() { var m = mc(); if (m.player != null && screen() != null) m.player.closeContainer(); }

    public static long purse() {
        try {
            var sb = mc().level.getScoreboard();
            var obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
            if (obj != null) for (var e : sb.listPlayerScores(obj)) {
                String line = PlayerTeam.formatNameForTeam(sb.getPlayersTeam(e.owner()), Component.literal(e.owner())).getString();
                Matcher m = PURSE.matcher(line);
                if (m.find()) return Long.parseLong(m.group(1).replace(",", ""));
            }
        } catch (Throwable ignored) {}
        return BzMod.cfg.purseOverride > 0 ? BzMod.cfg.purseOverride : -1;
    }

    static Slot find(String name, boolean inventory) {
        var m = mc();
        if (!(screen() instanceof AbstractContainerScreen<?> s)) return null;
        for (Slot sl : s.getMenu().slots) {
            if ((sl.container == m.player.getInventory()) != inventory) continue;
            ItemStack st = sl.getItem();
            if (!st.isEmpty() && st.getHoverName().getString().contains(name)) return sl;
        }
        return null;
    }
    static void click(Slot sl) {
        var m = mc();
        var menu = ((AbstractContainerScreen<?>) screen()).getMenu();
        m.gameMode.handleContainerInput(menu.containerId, sl.index, 0, ContainerInput.PICKUP, m.player);
    }
    public static boolean clickByName(String name) { var s = find(name, false); if (s == null) return false; click(s); return true; }
    public static boolean clickInventoryItem(String name) { var s = find(name, true); if (s == null) return false; click(s); return true; }

    public static boolean hasItem(String name) {
        var inv = mc().player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (inv.getItem(i).getHoverName().getString().contains(name)) return true;
        return false;
    }

    /** Fills the first line of an open sign editor and closes it (which sends the sign packet). */
    public static boolean fillSign(String text) {
        if (!(screen() instanceof AbstractSignEditScreen ss)) return false;
        try {
            for (Class<?> c = ss.getClass(); c != null; c = c.getSuperclass())
                for (Field f : c.getDeclaredFields())
                    if (f.getType() == String[].class) {
                        f.setAccessible(true);
                        ((String[]) f.get(ss))[0] = text;
                        ss.onClose();
                        return true;
                    }
        } catch (Exception ignored) {}
        return false;
    }

    static String hover(Slot sl) { return sl.getItem().getHoverName().getString(); }

    /** Item in the open menu: exact name first (so "Enchanted Diamond" beats "Enchanted Diamond Block"). */
    public static boolean clickItem(String name) {
        if (!(screen() instanceof AbstractContainerScreen<?> s)) return false;
        var m = mc();
        for (int pass = 0; pass < 2; pass++)
            for (Slot sl : s.getMenu().slots) {
                if (sl.container == m.player.getInventory() || sl.getItem().isEmpty()) continue;
                String h = hover(sl);
                if (pass == 0 ? h.equalsIgnoreCase(name) : h.contains(name)) { click(sl); return true; }
            }
        return false;
    }

    /** A menu slot whose name contains both words, e.g. "BUY" and "Enchanted Diamond". */
    public static boolean clickBoth(String a, String b) {
        if (!(screen() instanceof AbstractContainerScreen<?> s)) return false;
        var m = mc();
        for (Slot sl : s.getMenu().slots) {
            if (sl.container == m.player.getInventory() || sl.getItem().isEmpty()) continue;
            String h = hover(sl);
            if (h.contains(a) && h.contains(b)) { click(sl); return true; }
        }
        return false;
    }

    /** "Price per unit: N" from any slot tooltip in the open menu, or -1 if not shown. */
    public static double pricePerUnit() {
        if (!(screen() instanceof AbstractContainerScreen<?> s)) return -1;
        var m = mc();
        for (Slot sl : s.getMenu().slots) {
            if (sl.container == m.player.getInventory() || sl.getItem().isEmpty()) continue;
            var sb = new StringBuilder();
            for (Component c : sl.getItem().getTooltipLines(Item.TooltipContext.EMPTY, m.player, TooltipFlag.NORMAL))
                sb.append(c.getString()).append('\n');
            Matcher mt = PPU.matcher(sb);
            if (mt.find()) return Double.parseDouble(mt.group(1).replace(",", ""));
        }
        return -1;
    }

    // ---- optional extras, looked up by reflection so a build without them still works ----
    static Object call(String cls, String method, Class<?>[] types, Object... args) {
        try { return Class.forName(cls, true, GameBridge.class.getClassLoader()).getMethod(method, types).invoke(null, args); }
        catch (Throwable t) { return null; }
    }
    /** Toast that shows on top of any open menu. */
    public static void popup(String title, String message) { call("dev.bzflip.Popup", "show", new Class<?>[]{String.class, String.class}, title, message); }
    public static void copy(String text) { call("dev.bzflip.Keys", "copy", new Class<?>[]{String.class}, text); }
    public static boolean keyDown(int key) { return Boolean.TRUE.equals(call("dev.bzflip.Keys", "pressed", new Class<?>[]{int.class}, key)); }
}
