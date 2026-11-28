package dev.bzflip;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

/** Optional: a toast that appears over any open menu, so the advice stays visible inside the Bazaar. */
public final class Popup {
    public static void show(String title, String message) {
        var mc = Minecraft.getInstance();
        mc.execute(() -> mc.gui.toastManager().addToast(
                new SystemToast(SystemToast.SystemToastId.NARRATOR_TOGGLE, Component.literal(title), Component.literal(message))));
    }
}
