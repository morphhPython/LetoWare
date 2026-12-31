package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.util.EntityCache;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * Cosmetic orbit geometry around players - the "custom model" layer.
 *
 * <p>Building a real replacement model would mean owning the entity render
 * pipeline (model part lookups, ride height, pose stack inheritance) and every
 * one of those steps is where a cosmetic feature turns into a crash. The halo,
 * the orbit rings and the aura column are drawn in world space after entities
 * instead, so they inherit the camera matrix for free and can never desynchronise
 * the player model. The player still sees the thing they wanted: their own body
 * wearing something nobody else has.
 *
 * <p>All geometry is a fixed segment count. A ring is 64 line pairs; adding a
 * player adds 64 more. The list is capped because a lobby with two hundred
 * players would otherwise rebuild the line buffer every frame.
 */
public class PlayerModel extends Module {

    public enum Style {
        HALO, ORBIT, AURA, CROWN
    }

    private static final int SEGMENTS = 64;
    private static final int MAX_PLAYERS = 24;

    private final EnumSetting<Style> style = mode("Style",
            "Halo sits on the head, orbit circles the body, aura is a column.", Style.HALO);
    private final ColorSetting color = color("Colour", "Ring colour.", 0xFF7CF5C4);
    private final NumberSetting size = number("Size", "Ring radius in blocks.", 0.55, 0.2, 1.6, 0.05);
    private final NumberSetting height = number("Height", "Where the ring sits on the body.", 2.05, 0.0, 3.0, 0.05);
    private final NumberSetting speed = number("Spin", "Degrees per second.", 55, 0, 360, 5);
    private final NumberSetting thickness = number("Thickness", "Concentric rings drawn per player.", 3, 1, 6, 1);
    private final BoolSetting self = bool("Self", "Draw the ring on your own model.", true);
    private final BoolSetting others = bool("Others", "Draw the ring on everyone else.", true);

    public PlayerModel() {
        super("PlayerModel", "Orbit geometry around player models.", Category.RENDER);
        settings.add(color);
    }

    /** Local helper so the constructor reads in declaration order. */
    private ColorSetting color(String name, String description, int argb) {
        return new ColorSetting(name, description, argb);
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame()) {
            return;
        }
        List<PlayerEntity> targets = collect();
        if (targets.isEmpty()) {
            return;
        }

        float phase = (float) ((System.currentTimeMillis() % 3_600_000L) / 1000.0)
                * (float) speed.value() / 57.29578f;
        int rings = (int) thickness.value();
        int base = color.argb();

        for (PlayerEntity target : targets) {
            Vec3d center = target.getLerpedPos(tickDelta);
            if (!Render3D.inRange(center, 96)) {
                continue;
            }
            float radius = (float) size.value();
            float lift = (float) height.value();

            switch (style.get()) {
                case HALO -> {
                    float y = lift * 0.95f;
                    for (int r = 0; r < rings; r++) {
                        float spread = radius * (1f + r * 0.10f);
                        int alpha = Math.max(24, 210 - r * 52);
                        ring(center, y + r * 0.03f, spread, phase + r * 0.22f, tint(base, alpha));
                    }
                }
                case ORBIT -> {
                    // Two inclined rings crossing at the body centre: reads as a
                    // gyroscope rather than a flat disc, which is the point.
                    for (int r = 0; r < rings; r++) {
                        float spread = radius * (1.35f + r * 0.08f);
                        int alpha = Math.max(22, 190 - r * 48);
                        ring(center, lift * 0.55f + r * 0.05f, spread,
                                phase + r * 0.28f, tint(base, alpha));
                        tiltedRing(center, lift * 0.55f, spread * 0.92f,
                                phase * -1.2f + r * 0.31f, tint(base, alpha / 2));
                    }
                }
                case AURA -> {
                    // Vertical column: 16 verticals spaced on the circle. Cheaper
                    // than a filled cylinder and reads better through grass.
                    int columns = 24;
                    float top = lift;
                    for (int r = 0; r < rings; r++) {
                        float spread = radius * (0.55f + r * 0.16f);
                        int alpha = Math.max(18, 130 - r * 30);
                        int line = tint(base, alpha);
                        for (int i = 0; i < columns; i++) {
                            double a = phase + i * (Math.PI * 2 / columns);
                            double x = Math.cos(a) * spread;
                            double z = Math.sin(a) * spread;
                            double wave = Math.sin(phase * 2 + i * 0.6) * 0.06;
                            Render3D.line(center.add(x, 0.05 + wave, z),
                                    center.add(x, top + wave, z), line);
                        }
                    }
                    ring(center, 0.06f, radius * 1.1f, phase, tint(base, 120));
                }
                case CROWN -> {
                    // Short spikes fanning off the head - the loudest of the four.
                    int spikes = 10;
                    for (int i = 0; i < spikes; i++) {
                        double a = phase * 0.6 + i * (Math.PI * 2 / spikes);
                        double x = Math.cos(a) * radius * 0.8;
                        double z = Math.sin(a) * radius * 0.8;
                        double tip = lift + 0.34 + Math.sin(phase * 1.4 + i) * 0.10;
                        Render3D.line(center.add(x, lift - 0.10, z),
                                center.add(x * 1.16, tip, z * 1.16), tint(base, 200));
                    }
                    ring(center, lift - 0.12f, radius * 0.86f, phase, tint(base, 150));
                }
                default -> {
                }
            }
        }
    }

    private List<PlayerEntity> collect() {
        List<PlayerEntity> out = new ArrayList<>();
        if (mc.world == null || mc.player == null) {
            return out;
        }
        boolean lookAtSelf = self.value();
        boolean lookAtOthers = others.value();
        if (lookAtSelf) {
            out.add(mc.player);
        }
        if (lookAtOthers) {
            for (Entity entity : EntityCache.entities()) {
                if (out.size() >= MAX_PLAYERS) {
                    break;
                }
                if (!(entity instanceof PlayerEntity player) || player == mc.player) {
                    continue;
                }
                if (player.isInvisible() || !player.isAlive()) {
                    continue;
                }
                out.add(player);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ geometry

    private void ring(Vec3d center, float y, float radius, float phase, int color) {
        Vec3d prev = null;
        for (int i = 0; i <= SEGMENTS; i++) {
            double a = phase + i * (Math.PI * 2 / SEGMENTS);
            Vec3d point = center.add(Math.cos(a) * radius, y, Math.sin(a) * radius);
            if (prev != null) {
                Render3D.line(prev, point, color);
            }
            prev = point;
        }
    }

    /** Ring rotated about X so it cuts through the body instead of lying flat. */
    private void tiltedRing(Vec3d center, float y, float radius, float phase, int color) {
        Vec3d prev = null;
        for (int i = 0; i <= SEGMENTS; i++) {
            double a = phase + i * (Math.PI * 2 / SEGMENTS);
            double x = Math.cos(a) * radius;
            double z = Math.sin(a) * radius * 0.55;
            Vec3d point = center.add(x, y + Math.sin(a) * radius * 0.55, z);
            if (prev != null) {
                Render3D.line(prev, point, color);
            }
            prev = point;
        }
    }

    private static int tint(int argb, int alpha) {
        return (argb & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
    }
}
