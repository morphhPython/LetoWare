package com.leto.ware.hud;

import com.leto.ware.LetoWare;
import com.leto.ware.render.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Drag-to-place HUD editor.
 *
 * The hit boxes are captured during the render pass, not recomputed in tick:
 * width()/height() are content dependent and can change between frames (a module
 * list that just gained a row, an effect that just expired), and measuring them
 * a second time from tick meant the grab box and the drawn box disagreed. Every
 * widget that draws gets a real rect, and every widget is draggable - enabled or
 * not - so the layout can be arranged before anything is switched on.
 *
 * Positions are stored normalised 0..1, so a window resize keeps the layout.
 */
public final class HudEditor {

    /** One measured widget from the last rendered frame. */
    private record Box(HudElement element, float x, float y, float w, float h) {
        boolean contains(double mx, double my, float pad) {
            return mx >= x - pad && mx <= x + w + pad && my >= y - pad && my <= y + h + pad;
        }
    }

    /** Minimum grab size, so an empty list widget is still holdable. */
    private static final float MIN_W = 24f;
    private static final float MIN_H = 12f;
    private static final float GRAB_PAD = 3f;

    private static final List<Box> boxes = new ArrayList<>();

    private static HudElement dragging;
    private static float grabDX;
    private static float grabDY;
    private static boolean wasDown;

    private HudEditor() {
    }

    public static boolean active(MinecraftClient mc) {
        return mc.currentScreen instanceof ChatScreen;
    }

    public static boolean dragging() {
        return dragging != null;
    }

    /** Called from the HUD render hook. Measures every widget and draws the guides. */
    public static void render(DrawContext ctx) {
        boxes.clear();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!active(mc)) {
            return;
        }
        float screenW = ctx.getScaledWindowWidth();
        float screenH = ctx.getScaledWindowHeight();
        double mx = mc.mouse.getScaledX(mc.getWindow());
        double my = mc.mouse.getScaledY(mc.getWindow());

        for (HudElement element : LetoWare.get().hud().elements()) {
            float w = Math.max(MIN_W, element.width(ctx) * element.scale());
            float h = Math.max(MIN_H, element.height(ctx) * element.scale());
            float x = element.x() * screenW;
            float y = element.y() * screenH;
            Box box = new Box(element, x, y, w, h);
            boxes.add(box);

            boolean hover = box.contains(mx, my, GRAB_PAD);
            int border;
            if (dragging == element) {
                border = 0xFFFFD24A;
            } else if (hover) {
                border = 0xFF2FD97A;
            } else {
                border = element.enabled() ? 0x6030FF80 : 0x40FFFFFF;
            }
            Render2D.border(ctx, x, y, w, h, 2, border);
            Render2D.text(ctx, element.name(), x + 2, y - 10, hover ? 0xFFFFFFFF : 0xFF8FE0AE);
        }

        Render2D.text(ctx, "HUD editor - hold LMB on a widget and drag it anywhere",
                6, screenH - 12, 0xFF8FE0AE);
    }

    /** Called from the client tick. */
    public static void tick(MinecraftClient mc) {
        if (!active(mc) || mc.getWindow() == null) {
            dragging = null;
            wasDown = false;
            return;
        }
        boolean down = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(),
                GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        // Mouse.getX is raw window pixels; every rect here is GUI-scaled. Reading
        // the raw value put the grab point at half the cursor position on a 2x GUI,
        // which is why hovering the widget did nothing and a spot across the screen
        // grabbed it instead.
        double mouseX = mc.mouse.getScaledX(mc.getWindow());
        double mouseY = mc.mouse.getScaledY(mc.getWindow());

        if (down && !wasDown) {
            dragging = pick(mouseX, mouseY);
            if (dragging != null) {
                float screenW = mc.getWindow().getScaledWidth();
                float screenH = mc.getWindow().getScaledHeight();
                grabDX = (float) mouseX - dragging.x() * screenW;
                grabDY = (float) mouseY - dragging.y() * screenH;
            }
        } else if (!down) {
            dragging = null;
        }
        wasDown = down;

        if (dragging != null) {
            float screenW = Math.max(1f, mc.getWindow().getScaledWidth());
            float screenH = Math.max(1f, mc.getWindow().getScaledHeight());
            dragging.setX(((float) mouseX - grabDX) / screenW);
            dragging.setY(((float) mouseY - grabDY) / screenH);
        }
    }

    /** Topmost box wins: the last one drawn is the one the eye sees on top. */
    private static HudElement pick(double mouseX, double mouseY) {
        for (int i = boxes.size() - 1; i >= 0; i--) {
            Box box = boxes.get(i);
            if (box.contains(mouseX, mouseY, GRAB_PAD)) {
                return box.element();
            }
        }
        return null;
    }
}
