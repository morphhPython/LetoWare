package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.KeySetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.setting.KeyInput;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * Symbol above the head on a keypress.
 *
 * <p>Every shape is a list of points in a 2D unit space and a matching index
 * list, so a new emote is one array. The plane is built per frame from the
 * camera direction: the symbol always faces the viewer, which is the only thing
 * that makes a flat line drawing readable from any angle.
 *
 * <p>The keypress is polled through {@link KeyInput} rather than a mixin key
 * callback because the module already ticks every client tick, and a mixin on
 * the keyboard handler would fire while a screen is open.
 */
public class Emotes extends Module {

    public enum Symbol {
        HEART("heart"),
        STAR("star"),
        SKULL("skull"),
        NOTE("note"),
        CROSS("cross");

        private final String label;

        Symbol(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final EnumSetting<Symbol> symbol = mode("Emote", "Symbol drawn above you.", Symbol.HEART);
    private final KeySetting trigger = key("Trigger", "Key that plays the emote.");
    private final NumberSetting size = number("Size", "Symbol size in blocks.", 0.45, 0.1, 1.5, 0.05);
    private final NumberSetting height = number("Height", "Height above the feet.", 2.6, 1.0, 5.0, 0.1);
    private final NumberSetting duration = number("Duration", "How long it stays up.", 1.6, 0.3, 8.0, 0.1, "s");
    private final NumberSetting rise = number("Rise", "Blocks the symbol floats up.", 0.5, 0.0, 2.0, 0.05);
    private final BoolSetting others = bool("Others", "Show the emote above other players too.", false);

    private final List<PlayerEmote> active = new ArrayList<>();
    private boolean wasDown;

    public Emotes() {
        super("Emotes", "Plays a symbol above your head on a key.", Category.RENDER);
    }

    @Override
    public void onDisable() {
        active.clear();
        wasDown = false;
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            active.clear();
            return;
        }
        long now = System.currentTimeMillis();
        active.removeIf(e -> now - e.born > (long) (duration.value() * 1000.0));

        int key = trigger.get();
        boolean down = key != org.lwjgl.glfw.GLFW.GLFW_KEY_UNKNOWN && KeyInput.isDown(key);
        if (down && !wasDown && mc.currentScreen == null) {
            push(mc.player, now);
        }
        wasDown = down;
    }

    private void push(net.minecraft.entity.player.PlayerEntity player, long now) {
        active.add(new PlayerEmote(player, symbol.get(), now));
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame() || active.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        long life = (long) (duration.value() * 1000.0);
        int base = 0xFFF2F6FF;
        float scale = (float) size.value();

        Vec3d eye = camera.getCameraPos();
        for (PlayerEmote emote : active) {
            long age = now - emote.born;
            if (age > life) {
                continue;
            }
            if (emote.player != mc.player && !others.value()) {
                continue;
            }
            if (emote.player.isRemoved()) {
                continue;
            }
            float progress = age / (float) life;
            Vec3d centre = emote.player.getLerpedPos(tickDelta)
                    .add(0, height.value() + rise.value() * progress, 0);
            // Fade in fast, hold, fade out at the tail.
            float alpha = progress < 0.12f ? progress / 0.12f : 1.0f - Math.max(0f, (progress - 0.7f) / 0.3f);
            int tint = Render3D.fade(base, Math.max(0f, alpha));

            Vec3d forward = centre.subtract(eye);
            if (forward.lengthSquared() < 0.0001) {
                continue;
            }
            forward = forward.normalize();
            // Screen-plane basis: right = forward x worldUp, up = right x forward.
            // The old up vector was negated and drew every symbol upside down.
            Vec3d right = forward.crossProduct(new Vec3d(0, 1, 0));
            if (right.lengthSquared() < 0.0001) {
                right = new Vec3d(1, 0, 0);
            }
            right = right.normalize();
            Vec3d up = right.crossProduct(forward).normalize();

            drawShape(emote.symbol, centre, right, up, scale, tint);
        }
    }

    /** Points are unit-space; the transform puts them on the camera plane. */
    private void drawShape(Symbol shape, Vec3d centre, Vec3d right, Vec3d up, float scale, int color) {
        float[][] points = points(shape);
        int[][] edges = edges(shape);
        Vec3d[] world = new Vec3d[points.length];
        for (int i = 0; i < points.length; i++) {
            world[i] = centre.add(right.multiply(points[i][0] * scale))
                    .add(up.multiply(points[i][1] * scale));
        }
        for (int[] edge : edges) {
            Render3D.line(world[edge[0]], world[edge[1]], color);
        }
    }

    private static float[][] points(Symbol shape) {
        return switch (shape) {
            case HEART -> new float[][]{
                    {0f, -0.9f}, {-0.55f, -0.25f}, {-0.62f, 0.28f}, {-0.30f, 0.62f},
                    {0f, 0.32f}, {0.30f, 0.62f}, {0.62f, 0.28f}, {0.55f, -0.25f}
            };
            case STAR -> new float[][]{
                    {0f, 0.9f}, {0.22f, 0.30f}, {0.85f, 0.28f}, {0.34f, -0.10f},
                    {0.52f, -0.72f}, {0f, -0.36f}, {-0.52f, -0.72f}, {-0.34f, -0.10f},
                    {-0.85f, 0.28f}, {-0.22f, 0.30f}
            };
            case SKULL -> new float[][]{
                    {-0.55f, 0.55f}, {0.55f, 0.55f}, {0.62f, 0.0f}, {0.30f, -0.30f},
                    {0.30f, -0.70f}, {-0.30f, -0.70f}, {-0.30f, -0.30f}, {-0.62f, 0.0f},
                    {-0.22f, 0.18f}, {0.22f, 0.18f}
            };
            case NOTE -> new float[][]{
                    {0.10f, 0.80f}, {0.55f, 0.62f}, {0.55f, -0.20f}, {0.10f, -0.02f},
                    {0.10f, -0.60f}, {-0.30f, -0.45f}, {-0.30f, -0.15f}, {0.10f, -0.30f}
            };
            case CROSS -> new float[][]{
                    {-0.35f, 0.85f}, {0.35f, 0.85f}, {0.35f, 0.30f}, {0.85f, 0.30f},
                    {0.85f, -0.30f}, {0.35f, -0.30f}, {0.35f, -0.85f}, {-0.35f, -0.85f},
                    {-0.35f, -0.30f}, {-0.85f, -0.30f}, {-0.85f, 0.30f}, {-0.35f, 0.30f}
            };
        };
    }

    private static int[][] edges(Symbol shape) {
        return switch (shape) {
            case HEART -> new int[][]{
                    {0, 1}, {1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 6}, {6, 7}, {7, 0}
            };
            case STAR -> new int[][]{
                    {0, 1}, {1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 6}, {6, 7}, {7, 8}, {8, 9}, {9, 0}
            };
            case SKULL -> new int[][]{
                    {0, 1}, {1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 6}, {6, 7}, {7, 0},
                    {8, 9}
            };
            case NOTE -> new int[][]{
                    {0, 1}, {1, 2}, {0, 3}, {3, 2}, {3, 6}, {6, 5}, {5, 4}, {4, 3}, {2, 4}
            };
            case CROSS -> new int[][]{
                    {0, 1}, {1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 6}, {6, 7}, {7, 8},
                    {8, 9}, {9, 10}, {10, 11}, {11, 0}
            };
        };
    }

    private static final class PlayerEmote {
        private final net.minecraft.entity.player.PlayerEntity player;
        private final Symbol symbol;
        private final long born;

        private PlayerEmote(net.minecraft.entity.player.PlayerEntity player, Symbol symbol, long born) {
            this.player = player;
            this.symbol = symbol;
            this.born = born;
        }
    }
}
