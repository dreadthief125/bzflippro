package dev.bzflip;

import org.lwjgl.glfw.GLFW;

/** Optional: raw key polling (for the semi-auto key) and clipboard, straight through GLFW. */
public final class Keys {
    public static boolean pressed(int key) {
        long w = GLFW.glfwGetCurrentContext();
        return w != 0 && GLFW.glfwGetKey(w, key) == GLFW.GLFW_PRESS;
    }
    public static void copy(String text) {
        long w = GLFW.glfwGetCurrentContext();
        if (w != 0) GLFW.glfwSetClipboardString(w, text);
    }
}
