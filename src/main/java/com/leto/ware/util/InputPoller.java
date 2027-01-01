package com.leto.ware.util;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Set;

/**
 * Polled bind handling.
 *
 * The client does not inject into Keyboard/Mouse: a mixin target that shifts
 * between Minecraft builds silently breaks every bind at once, and a crash in
 * keyboard handling takes the whole game down. Polling GLFW state once per
 * client tick costs a handful of native calls and cannot desync.
 *
 * Edge detection lives here. The held-set is updated on release as well as on
 * press: only adding on press left the key latched forever, so the second tap
 * was swallowed and a bind could only ever switch a module on.
 */
public final class InputPoller {

    private static final Set<Integer> keysDown = new HashSet<>();
    private static boolean middleDown;
    private static boolean guiDown;
    private static boolean consumeGui;

    private InputPoller() {
    }

    public static void tick(MinecraftClient mc) {
        if (mc.getWindow() == null) {
            clear();
            return;
        }
        // A screen owns the keyboard. Binds must not fire while chat or an
        // inventory is open, or typing a module name would toggle it.
        if (mc.currentScreen != null) {
            clear();
            return;
        }
        net.minecraft.client.util.Window window = mc.getWindow();

        pollGuiKey(window, mc);
        pollBinds(window);
        pollMouse(window);
    }

    private static void pollGuiKey(net.minecraft.client.util.Window window, MinecraftClient mc) {
        boolean down = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
        if (down && !guiDown && !consumeGui) {
            LetoWare.get().modules().clickGui.open();
        }
        guiDown = down;
    }

    /** Called when the ClickGUI closes so the opening key does not immediately reopen it. */
    public static void swallowGuiKey() {
        consumeGui = true;
        guiDown = true;
    }

    public static void releaseGuiKey() {
        consumeGui = false;
    }

    private static void pollBinds(net.minecraft.client.util.Window window) {
        Set<Integer> watched = new HashSet<>();
        for (Module module : LetoWare.get().modules().all()) {
            int key = module.bind();
            if (key == GLFW.GLFW_KEY_UNKNOWN || key < 0) {
                continue;
            }
            watched.add(key);
        }
        // Keys still latched from a previous tick are polled too, so a bind that
        // was cleared while the key was held still releases cleanly.
        watched.addAll(keysDown);

        for (int key : watched) {
            boolean down = InputUtil.isKeyPressed(window, key);
            boolean was = keysDown.contains(key);
            if (down && !was) {
                keysDown.add(key);
                LetoWare.get().modules().onKey(key);
            } else if (!down && was) {
                keysDown.remove(key);
                for (Module module : LetoWare.get().modules().all()) {
                    if (module.bind() == key && module.holdBind() && module.enabled()) {
                        module.toggle();
                    }
                }
            }
        }
    }

    private static void pollMouse(net.minecraft.client.util.Window window) {
        boolean down = GLFW.glfwGetMouseButton(window.getHandle(), GLFW.GLFW_MOUSE_BUTTON_MIDDLE) == GLFW.GLFW_PRESS;
        if (down && !middleDown) {
            LetoWare.get().modules().middleClick();
        }
        middleDown = down;
    }

    private static void clear() {
        keysDown.clear();
        middleDown = false;
        guiDown = false;
    }
}
