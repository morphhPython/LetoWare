package com.leto.ware.gui;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.render.Render2D;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * HUD layout editor.
 *
 * Widgets store their position as a fraction of the screen, so a layout built at
 * one resolution survives the next one. Dragging works in pixels and converts on
 * release; snapping is 6px against the screen edges and the other widgets.
 */
public class HudEditor extends Screen {

    private static final float SNAP = 6f;

    /** Bounds captured during render; hit testing never re-measures text. */
    private final Map<HudElement, float[]> bounds = new IdentityHashMap<>();
    private HudElement dragging;
    private float grabOffsetX;
    private float grabOffsetY;
    private float dragW;
    private float dragH;

    private boolean guideX;
    private boolean guideY;
    private float guideAtX;
    private float guideAtY;

    public HudEditor() {
        super(Text.literal("LetoWare HUD"));
    }

    public static void open() {
        LetoWare.mc().setScreen(LetoWare.get().modules().hudEditor);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        Palette palette = LetoWare.get().themes().current();
        Render2D.rect(ctx, 0, 0, width, height, 0x66000000);
        bounds.clear();

        if (guideX) {
            Render2D.rect(ctx, guideAtX, 0, 1, height, palette.alpha(palette.accent(), 110));
        }
        if (guideY) {
            Render2D.rect(ctx, 0, guideAtY, width, 1, palette.alpha(palette.accent(), 110));
        }

        List<HudElement> elements = LetoWare.get().hud().elements();
        for (HudElement element : elements) {
            if (!element.enabled()) {
                continue;
            }
            element.onRender2D(ctx, delta);
        }

        for (HudElement element : elements) {
            if (!element.enabled()) {
                continue;
            }
            float w = element.width(ctx) * element.scale();
            float h = element.height(ctx) * element.scale();
            float x = element.x() * width;
            float y = element.y() * height;
            bounds.put(element, new float[]{x, y, w, h});

            boolean hover = Render2D.hovered(mouseX, mouseY, x, y, w, h);
            boolean active = dragging == element;
            Render2D.rounded(ctx, x - 2, y - 2, w + 4, h + 4, 5,
                    active ? palette.alpha(palette.accent(), 60)
                            : hover ? palette.accentSoft() : palette.alpha(0xFFFFFF, 8));
            String label = element.name() + "  " + Math.round(element.scale() * 100) + "%";
            Render2D.text(ctx, label, x, y - 11, active ? palette.accent() : palette.textDim());
        }

        drawPanel(ctx, palette, mouseX, mouseY, elements);

        Render2D.textCentered(ctx, "drag to move  -  scroll to scale  -  click a name to toggle  -  esc to save",
                width / 2f, height - 20, palette.textMuted());
        super.render(ctx, mouseX, mouseY, delta);
    }

    private void drawPanel(DrawContext ctx, Palette palette, int mouseX, int mouseY, List<HudElement> elements) {
        float px = width - 186;
        float py = 20;
        float panelH = 34 + elements.size() * 16;
        Render2D.panel(ctx, px, py, 168, panelH, 8);
        Render2D.text(ctx, "HUD elements", px + 10, py + 8, palette.text());
        Render2D.textRight(ctx, String.valueOf(elements.size()), px + 158, py + 8, palette.textMuted());

        float cy = py + 26;
        for (HudElement element : elements) {
            boolean on = element.enabled();
            boolean hover = Render2D.hovered(mouseX, mouseY, px + 8, cy - 2, 150, 14);
            Render2D.text(ctx, element.name(), px + 10, cy,
                    hover ? palette.accent() : (on ? palette.textDim() : palette.textMuted()));
            Render2D.rounded(ctx, px + 150, cy + 1, 8, 8, 2, on ? palette.accent() : palette.alpha(palette.border(), 45));
            cy += 16;
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        return onClick(click.x(), click.y(), click.button());
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        return onDrag(click.x(), click.y(), click.button(), deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        return onRelease(click.x(), click.y(), click.button());
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        return onKey(input.key(), input.scancode(), input.modifiers());
    }

    private boolean onClick(double mouseX, double mouseY, int button) {
        float px = width - 186;
        float cy = 20 + 26;
        for (HudElement element : LetoWare.get().hud().elements()) {
            if (Render2D.hovered(mouseX, mouseY, px + 8, cy - 2, 150, 14)) {
                element.toggle();
                return true;
            }
            cy += 16;
        }

        for (HudElement element : LetoWare.get().hud().elements()) {
            float[] box = bounds.get(element);
            if (box == null) {
                continue;
            }
            if (Render2D.hovered(mouseX, mouseY, box[0], box[1], box[2], box[3])) {
                if (button == 1) {
                    element.toggle();
                    return true;
                }
                dragging = element;
                dragW = box[2];
                dragH = box[3];
                grabOffsetX = (float) mouseX - box[0];
                grabOffsetY = (float) mouseY - box[1];
                return true;
            }
        }
        return false;
    }

    private boolean onDrag(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (dragging == null) {
            return false;
        }
        float nx = (float) mouseX - grabOffsetX;
        float ny = (float) mouseY - grabOffsetY;

        guideX = false;
        guideY = false;

        if (snapAxis(nx, dragW, width)) {
            guideX = true;
            guideAtX = snappedX;
            nx = snappedX;
        }
        if (snapAxis(ny, dragH, height)) {
            guideY = true;
            guideAtY = snappedY;
            ny = snappedY;
        }

        float maxX = Math.max(0, width - dragW);
        float maxY = Math.max(0, height - dragH);
        nx = Math.max(0, Math.min(maxX, nx));
        ny = Math.max(0, Math.min(maxY, ny));

        dragging.setX(nx / width);
        dragging.setY(ny / height);
        return true;
    }

    private float snappedX;
    private float snappedY;

    /** Snaps a rect start on one axis to the screen edges and every other widget. */
    private boolean snapAxis(float start, float size, float limit) {
        float best = Float.MAX_VALUE;
        float target = start;

        if (Math.abs(start) < SNAP) {
            best = Math.abs(start);
            target = 0;
        }
        if (Math.abs(start + size - limit) < SNAP && Math.abs(start + size - limit) < best) {
            best = Math.abs(start + size - limit);
            target = limit - size;
        }

        for (float[] other : bounds.values()) {
            if (dragging != null && other == bounds.get(dragging)) {
                continue;
            }
            float otherStart = other[0];
            float otherSize = limit > 0 && limit == width ? other[2] : other[3];
            if (Math.abs(start - otherStart) < SNAP && Math.abs(start - otherStart) < best) {
                best = Math.abs(start - otherStart);
                target = otherStart;
            }
        }

        if (best == Float.MAX_VALUE) {
            return false;
        }
        if (limit == width) {
            snappedX = target;
        } else {
            snappedY = target;
        }
        return true;
    }

    private boolean onRelease(double mouseX, double mouseY, int button) {
        if (dragging != null) {
            dragging = null;
            guideX = false;
            guideY = false;
            LetoWare.get().config().markDirty();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        for (HudElement element : LetoWare.get().hud().elements()) {
            float[] box = bounds.get(element);
            if (box == null) {
                continue;
            }
            if (Render2D.hovered(mouseX, mouseY, box[0], box[1], box[2], box[3])) {
                element.scaleSetting().set(element.scaleSetting().value() + Math.signum(verticalAmount) * 0.05);
                LetoWare.get().config().markDirty();
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private boolean onKey(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            LetoWare.get().config().save();
            close();
            return true;
        }
        return false;
    }
}
