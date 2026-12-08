package com.leto.ware.setting;

import org.lwjgl.glfw.GLFW;
import com.leto.ware.LetoWare;

/** Thin GLFW wrapper so setting classes stay free of mixin access. */
public final class KeyInput {

    private KeyInput() {
    }

    public static boolean isDown(int key) {
        long handle = LetoWare.mc().getWindow().getHandle();
        return GLFW.glfwGetKey(handle, key) == GLFW.GLFW_PRESS;
    }
}
