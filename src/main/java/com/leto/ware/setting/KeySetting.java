package com.leto.ware.setting;

import org.lwjgl.glfw.GLFW;

/** A keybind that can live on a module or inside a module's settings. */
public class KeySetting extends Setting<Integer> {

    private boolean listening;

    public KeySetting(String name, String description, int key) {
        super(name, description, key);
    }

    public int key() {
        return get();
    }

    public boolean isDown() {
        return get() != GLFW.GLFW_KEY_UNKNOWN && KeyInput.isDown(get());
    }

    public void startListening() {
        listening = true;
    }

    public boolean listening() {
        return listening;
    }

    @Override
    public boolean onKey(int key) {
        if (!listening) {
            return false;
        }
        set(key == GLFW.GLFW_KEY_ESCAPE ? GLFW.GLFW_KEY_UNKNOWN : key);
        listening = false;
        return true;
    }

    @Override
    public String displayValue() {
        return listening ? "..." : Setting.keyName(get());
    }
}
