package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.EntityCache;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.List;

/**
 * Cosmetic accessories drawn on player models in body space: hats (TopHat,
 * Halo, Crown, Cap, Beanie, Horns, Antenna), glasses (Sunglasses, Round, Visor),
 * ears (Cat, Fox, Bunny), scarf and backpack. Pure world-space line geometry
 * around the interpolated player position, bounded to 16 players per frame.
 */
public class Accessories extends Module {

    public enum Hat {None, TopHat, Halo, Crown, Cap, Beanie, Horns, Antenna}
    public enum Glasses {None, Sunglasses, Round, Visor}
    public enum Ears {None, Cat, Fox, Bunny}

    private static final int MAX_PLAYERS = 16;

    private final EnumSetting<Hat> hat = mode("Hat", "Hat style.", Hat.TopHat);
    private final EnumSetting<Glasses> glasses = mode("Glasses", "Glasses style.", Glasses.Sunglasses);
    private final EnumSetting<Ears> ears = mode("Ears", "Animal ears.", Ears.None);
    private final BoolSetting scarf = bool("Scarf", "Draw a scarf and tail.", false);
    private final BoolSetting backpack = bool("Backpack", "Draw a backpack with straps.", false);
    private final ColorSetting main = new ColorSetting("Main colour", "Primary accessory colour.", 0xFF2B3140);
    private final ColorSetting accent = new ColorSetting("Accent colour", "Secondary accessory colour.", 0xFF36A7FF);
    private final NumberSetting scale = number("Scale", "Accessory size multiplier.", 1.0, 0.6, 1.6, 0.05);
    private final BoolSetting self = bool("Self", "Draw on your own model.", true);
    private final BoolSetting others = bool("Others", "Draw on other players.", true);

    public Accessories() {
        super("Accessories", "Hats, glasses, ears, scarf and backpack cosmetics.", Category.RENDER);
        settings.add(main);
        settings.add(accent);
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame() || mc.player == null) {
            return;
        }
        List<PlayerEntity> players = collect();
        if (players.isEmpty()) {
            return;
        }
        double time = (System.currentTimeMillis() % 3_600_000L) / 1000.0;
        for (PlayerEntity player : players) {
            Vec3d pos = player.getLerpedPos(tickDelta);
            if (!Render3D.inRange(pos, 64)) {
                continue;
            }
            double yaw = Math.toRadians(player.getBodyYaw());
            Frame f = new Frame(pos, Math.cos(yaw), Math.sin(yaw), -Math.sin(yaw), Math.cos(yaw), scale.value(), time);
            drawHat(f, player);
            drawGlasses(f);
            drawEars(f);
            if (scarf.value()) {
                drawScarf(f);
            }
            if (backpack.value()) {
                drawBackpack(f);
            }
        }
    }

    private List<PlayerEntity> collect() {
        List<PlayerEntity> out = new ArrayList<>();
        if (self.value()) {
            out.add(mc.player);
        }
        if (others.value()) {
            for (Entity entity : EntityCache.entities()) {
                if (out.size() >= MAX_PLAYERS) {
                    break;
                }
                if (!(entity instanceof PlayerEntity player) || player == mc.player) {
                    continue;
                }
                if (!player.isAlive() || player.isInvisible() || player.isSpectator()) {
                    continue;
                }
                out.add(player);
            }
        }
        return out;
    }

    private void drawHat(Frame f, PlayerEntity player) {
        int c = main.argb();
        int a = accent.argb();
        double bob = Math.sin(f.time * 2.0 + player.getId()) * 0.02;
        switch (hat.get()) {
            case TopHat -> {
                f.ring(0, 1.78, 0.34, 16, c);
                for (int i = 0; i < 12; i++) {
                    double ang = i * Math.PI * 2.0 / 12;
                    f.line(Math.cos(ang) * 0.20, 1.78, Math.sin(ang) * 0.20,
                            Math.cos(ang) * 0.20, 2.14, Math.sin(ang) * 0.20, c);
                }
                f.ring(0, 2.14, 0.20, 12, c);
                f.ring(0, 1.86, 0.205, 12, a);
            }
            case Halo -> {
                double y = 2.12 + bob;
                f.ring(0, y, 0.28, 24, a);
                f.ring(0, y + 0.03, 0.24, 24, Render3D.fade(c, 0.7f));
            }
            case Crown -> {
                f.ring(0, 1.80, 0.22, 12, a);
                int spikes = 7;
                for (int i = 0; i < spikes; i++) {
                    double a0 = i * Math.PI * 2.0 / spikes;
                    double a1 = (i + 0.5) * Math.PI * 2.0 / spikes;
                    double a2 = (i + 1) * Math.PI * 2.0 / spikes;
                    double x0 = Math.cos(a0) * 0.22, z0 = Math.sin(a0) * 0.22;
                    double x1 = Math.cos(a1) * 0.26, z1 = Math.sin(a1) * 0.26;
                    double x2 = Math.cos(a2) * 0.22, z2 = Math.sin(a2) * 0.22;
                    double tip = i % 2 == 0 ? 2.08 : 1.98;
                    f.line(x0, 1.80, z0, x1, tip, z1, a);
                    f.line(x1, tip, z1, x2, 1.80, z2, a);
                    f.dot(x1, tip, z1, 0.025, c);
                }
            }
            case Cap -> {
                f.arcForward(0, 1.80, 0.30, 1.2, 12, c);
                f.ring(0, 1.84, 0.28, 16, c);
                f.ring(0, 1.93, 0.20, 12, c);
                f.dot(0, 1.99, 0, 0.035, a);
            }
            case Beanie -> {
                f.ring(0, 1.78, 0.27, 16, c);
                f.ring(0, 1.86, 0.25, 16, c);
                f.ring(0, 1.94, 0.18, 14, c);
                f.dot(0, 2.03, 0, 0.055, a);
            }
            case Horns -> {
                for (int side = -1; side <= 1; side += 2) {
                    double x = side * 0.18;
                    f.line(x, 1.80, 0.02, x * 1.6, 1.94, 0.02, c);
                    f.line(x * 1.6, 1.94, 0.02, x * 1.75, 2.08, 0.04, c);
                    f.line(x * 1.75, 2.08, 0.04, x * 1.55, 2.20, 0.06, a);
                }
            }
            case Antenna -> {
                for (int side = -1; side <= 1; side += 2) {
                    double x = side * 0.10;
                    f.line(x, 1.80, 0, x * 1.5, 2.05, 0, c);
                    f.line(x * 1.5, 2.05, 0, x * 1.8, 2.23, 0, c);
                    f.dot(x * 1.8, 2.25, 0, 0.045, a);
                }
            }
            default -> {
            }
        }
    }

    private void drawGlasses(Frame f) {
        int c = main.argb();
        int a = accent.argb();
        double y = 1.68;
        double z = 0.21;
        switch (glasses.get()) {
            case Sunglasses -> {
                for (int side = -1; side <= 1; side += 2) {
                    double x0 = side * 0.115;
                    double x1 = side * 0.025;
                    double lo = Math.min(x0, x1), hi = Math.max(x0, x1);
                    f.rectFront(lo, y - 0.04, hi, y + 0.04, z, c);
                    for (int i = 1; i <= 3; i++) {
                        double yy = y - 0.04 + i * 0.02;
                        f.line(lo + 0.01, yy, z, hi - 0.01, yy, z, Render3D.fade(a, 0.35f));
                    }
                    f.line(side * 0.115, y + 0.035, z, side * 0.19, y + 0.03, 0.03, c);
                }
                f.line(-0.025, y + 0.01, z, 0.025, y + 0.01, z, c);
            }
            case Round -> {
                for (int side = -1; side <= 1; side += 2) {
                    double cx = side * 0.07;
                    int segs = 10;
                    double prevX = 0, prevY = 0;
                    for (int i = 0; i <= segs; i++) {
                        double ang = i * Math.PI * 2.0 / segs;
                        double px = cx + Math.cos(ang) * 0.045;
                        double py = y + Math.sin(ang) * 0.045;
                        if (i > 0) {
                            f.line(prevX, prevY, z, px, py, z, c);
                        }
                        prevX = px;
                        prevY = py;
                    }
                    f.line(side * 0.115, y + 0.01, z, side * 0.19, y + 0.01, 0.03, c);
                }
                f.line(-0.025, y + 0.01, z, 0.025, y + 0.01, z, c);
            }
            case Visor -> {
                f.rectFront(-0.15, y - 0.045, 0.15, y + 0.035, z, Render3D.fade(a, 0.85f));
                for (int i = 1; i <= 4; i++) {
                    double yy = y - 0.045 + i * 0.016;
                    f.line(-0.14, yy, z, 0.14, yy, z, Render3D.fade(c, 0.6f));
                }
                f.line(-0.15, y + 0.035, z, -0.19, y + 0.02, 0.02, c);
                f.line(0.15, y + 0.035, z, 0.19, y + 0.02, 0.02, c);
            }
            default -> {
            }
        }
    }

    private void drawEars(Frame f) {
        int c = main.argb();
        int a = accent.argb();
        switch (ears.get()) {
            case Cat -> {
                for (int side = -1; side <= 1; side += 2) {
                    double bx = side * 0.20;
                    double ax = side * 0.16;
                    f.line(bx, 1.84, 0.02, side * 0.10, 1.84, 0.02, c);
                    f.line(side * 0.10, 1.84, 0.02, ax, 1.88, 0.10, c);
                    f.line(ax, 1.88, 0.10, bx, 1.84, 0.02, c);
                    f.line(side * 0.15, 1.86, 0.04, ax, 1.98, 0.06, c);
                    f.line(ax, 1.98, 0.06, side * 0.19, 1.86, 0.03, c);
                    f.line(side * 0.125, 1.84, 0.02, ax, 1.97, 0.05, a);
                    f.line(ax, 1.97, 0.05, side * 0.10, 1.84, 0.02, a);
                }
            }
            case Fox -> {
                for (int side = -1; side <= 1; side += 2) {
                    f.line(side * 0.20, 1.82, 0.0, side * 0.16, 2.12, 0.02, c);
                    f.line(side * 0.16, 2.12, 0.02, side * 0.08, 1.86, 0.02, c);
                    f.line(side * 0.08, 1.86, 0.02, side * 0.20, 1.82, 0.0, c);
                    f.line(side * 0.155, 2.05, 0.02, side * 0.11, 1.86, 0.02, a);
                    f.line(side * 0.11, 1.86, 0.02, side * 0.16, 2.12, 0.02, a);
                }
            }
            case Bunny -> {
                for (int side = -1; side <= 1; side += 2) {
                    double cx = side * 0.11;
                    double prevX = 0, prevY = 0;
                    int segs = 10;
                    for (int i = 0; i <= segs; i++) {
                        double ang = i * Math.PI * 2.0 / segs;
                        double px = cx + Math.cos(ang) * 0.045;
                        double py = 2.02 + Math.sin(ang) * 0.23;
                        if (i > 0) {
                            f.line(prevX, prevY, 0, px, py, 0, c);
                        }
                        prevX = px;
                        prevY = py;
                    }
                    f.line(cx, 1.86, 0.02, cx, 2.20, 0.02, a);
                }
            }
            default -> {
            }
        }
    }

    private void drawScarf(Frame f) {
        int c = main.argb();
        int a = accent.argb();
        f.ring(0, 1.44, 0.19, 16, c);
        f.ring(0, 1.50, 0.20, 16, c);
        f.ring(0, 1.47, 0.195, 16, Render3D.fade(a, 0.65f));
        double px = 0.08, py = 1.44, pz = -0.19;
        for (int i = 1; i <= 6; i++) {
            double t = i / 6.0;
            double x = 0.08 + Math.sin(f.time * 2.0 + i * 0.7) * 0.025 * t;
            double y = 1.44 - t * 0.62;
            double z = -0.19 - t * 0.10 - Math.abs(Math.sin(f.time * 1.4 + i)) * 0.015;
            f.line(px, py, pz, x, y, z, i % 2 == 0 ? c : a);
            px = x;
            py = y;
            pz = z;
        }
    }

    private void drawBackpack(Frame f) {
        int c = main.argb();
        int a = accent.argb();
        // Eight corners of the pack behind the torso.
        double x0 = -0.17, x1 = 0.17;
        double y0 = 1.00, y1 = 1.44;
        double z0 = -0.36, z1 = -0.14;
        Vec3d[] corners = {
                f.pt(x0, y0, z0), f.pt(x1, y0, z0), f.pt(x1, y0, z1), f.pt(x0, y0, z1),
                f.pt(x0, y1, z0), f.pt(x1, y1, z0), f.pt(x1, y1, z1), f.pt(x0, y1, z1)
        };
        int[][] edges = {
                {0, 1}, {1, 2}, {2, 3}, {3, 0},
                {4, 5}, {5, 6}, {6, 7}, {7, 4},
                {0, 4}, {1, 5}, {2, 6}, {3, 7}
        };
        for (int[] e : edges) {
            Render3D.line(corners[e[0]], corners[e[1]], c);
        }
        // Pocket on the back face (z0).
        f.rectBack(-0.11, 1.08, 0.11, 1.30, z0, a);
        // Straps across the chest.
        f.line(-0.15, 1.46, 0.10, 0.12, 1.16, 0.17, a);
        f.line(0.15, 1.46, 0.10, -0.12, 1.16, 0.17, a);
    }

    /** Body-local frame. right/forward are unit XZ axes, scale multiplies lengths. */
    private static final class Frame {
        final Vec3d origin;
        final double rx, rz, fx, fz, scale, time;

        Frame(Vec3d origin, double rx, double rz, double fx, double fz, double scale, double time) {
            this.origin = origin;
            this.rx = rx;
            this.rz = rz;
            this.fx = fx;
            this.fz = fz;
            this.scale = scale;
            this.time = time;
        }

        Vec3d pt(double x, double y, double z) {
            return origin.add((rx * x * scale) + (fx * z * scale), y * scale, (rz * x * scale) + (fz * z * scale));
        }

        void line(double x1, double y1, double z1, double x2, double y2, double z2, int color) {
            Render3D.line(pt(x1, y1, z1), pt(x2, y2, z2), color);
        }

        void ring(double cx, double y, double radius, int segs, int color) {
            Vec3d prev = null;
            for (int i = 0; i <= segs; i++) {
                double ang = i * Math.PI * 2.0 / segs;
                Vec3d p = pt(cx + Math.cos(ang) * radius, y, Math.sin(ang) * radius);
                if (prev != null) {
                    Render3D.line(prev, p, color);
                }
                prev = p;
            }
        }

        void arcForward(double cx, double y, double radius, double spanRad, int segs, int color) {
            Vec3d prev = null;
            for (int i = 0; i <= segs; i++) {
                double ang = -spanRad + (i / (double) segs) * spanRad * 2.0;
                double x = cx + Math.sin(ang) * radius;
                double z = Math.cos(ang) * radius * 0.9;
                Vec3d p = pt(x, y, z);
                if (prev != null) {
                    Render3D.line(prev, p, color);
                }
                prev = p;
            }
        }

        void rectFront(double x0, double y0, double x1, double y1, double z, int color) {
            line(x0, y0, z, x1, y0, z, color);
            line(x1, y0, z, x1, y1, z, color);
            line(x1, y1, z, x0, y1, z, color);
            line(x0, y1, z, x0, y0, z, color);
        }

        void rectBack(double x0, double y0, double x1, double y1, double z, int color) {
            rectFront(x0, y0, x1, y1, z, color);
        }

        void dot(double x, double y, double z, double size, int color) {
            line(x - size, y, z, x + size, y, z, color);
            line(x, y - size, z, x, y + size, z, color);
            line(x, y, z - size, x, y, z + size, color);
        }
    }
}
