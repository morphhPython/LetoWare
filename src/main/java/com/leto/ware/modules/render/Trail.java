package com.leto.ware.modules.render;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.theme.Palette;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Player path, drawn as one of four shapes.
 *
 * <p>Every style reads the same point queue; only the geometry changes. The
 * queue is the expensive part (one Vec3d per tick), so switching styles costs
 * nothing and the cap keeps a long session from growing the deque without
 * bound. The queue is snapshotted to an array once per frame: looking up
 * neighbours through the deque per point would copy it n times a frame.
 */
public class Trail extends Module {

    public enum Style {
        BAR("bar"),
        RIBBON("ribbon"),
        SPIRAL("spiral"),
        SPEAR("spear");

        private final String label;

        Style(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final EnumSetting<Style> style = mode("Style", "Trail shape.", Style.RIBBON);
    private final NumberSetting length = number("Length", "Points kept in the trail.", 60, 10, 300, 5);
    private final NumberSetting width = number("Width", "Bar height or ribbon half width.", 0.9, 0.05, 3.0, 0.05);
    private final NumberSetting fade = number("Fade", "Fade out sharpness.", 0.9, 0.1, 1.0, 0.05);
    private final NumberSetting spacing = number("Spacing", "Minimum blocks between samples.", 0.12, 0.02, 1.0, 0.02);
    private final NumberSetting turns = number("Coils", "Spiral turns per block.", 1.2, 0.2, 5.0, 0.1);

    private record Point(Vec3d pos, long time) {
    }

    private final Deque<Point> points = new ArrayDeque<>();

    public Trail() {
        super("Trail", "Shows your recent path.", Category.RENDER);
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            points.clear();
            return;
        }
        Vec3d now = mc.player.getEntityPos();
        Point last = points.peekLast();
        if (last != null && last.pos().squaredDistanceTo(now) < spacing.value() * spacing.value()) {
            return;
        }
        points.addLast(new Point(now, System.currentTimeMillis()));
        while (points.size() > length.intValue()) {
            points.pollFirst();
        }
    }

    @Override
    public void onDisable() {
        points.clear();
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame() || points.size() < 2) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        Point[] list = points.toArray(new Point[0]);
        switch (style.get()) {
            case BAR -> bar(list, palette);
            case RIBBON -> ribbon(list, palette);
            case SPIRAL -> spiral(list, palette);
            case SPEAR -> spear(list, palette);
        }
    }

    private int tint(Palette palette, int index, int total) {
        // pow(t, fade) keeps the head bright and the tail geometric instead of
        // linear, which is what makes a long trail readable at a glance.
        float t = (float) index / Math.max(1, total - 1);
        float alpha = (float) Math.pow(t, fade.value());
        return palette.alpha(palette.accent(), (int) (alpha * 204));
    }

    private void bar(Point[] list, Palette palette) {
        Vec3d previous = null;
        for (int i = 0; i < list.length; i++) {
            Vec3d bottom = list[i].pos();
            int color = tint(palette, i, list.length);
            Render3D.line(bottom, bottom.add(0, width.value() * 2.0, 0), color);
            if (previous != null) {
                Render3D.line(previous, bottom, color);
            }
            previous = bottom;
        }
    }

    private void ribbon(Point[] list, Palette palette) {
        Vec3d previousLeft = null;
        Vec3d previousRight = null;
        for (int i = 0; i < list.length; i++) {
            Vec3d side = perpendicular(directionAt(list, i)).multiply(width.value());
            Vec3d left = list[i].pos().add(side);
            Vec3d right = list[i].pos().subtract(side);
            int color = tint(palette, i, list.length);
            if (previousLeft != null) {
                Render3D.line(previousLeft, left, color);
                Render3D.line(previousRight, right, color);
                if (i % 4 == 0) {
                    // Rungs are sparse: a rung every point turns the band into
                    // a ladder and reads as noise at speed.
                    Render3D.line(left, right, color);
                }
            }
            previousLeft = left;
            previousRight = right;
        }
    }

    private void spiral(Point[] list, Palette palette) {
        double time = (System.currentTimeMillis() % 60_000L) / 1000.0;
        Vec3d previous = null;
        int perSegment = 8;
        for (int i = 0; i < list.length; i++) {
            Vec3d side = perpendicular(directionAt(list, i));
            Vec3d up = new Vec3d(0, 1, 0);
            Vec3d prev = null;
            int color = tint(palette, i, list.length);
            for (int s = 0; s <= perSegment; s++) {
                double phase = time * 4.0
                        + (i + s / (double) perSegment) * turns.value() * Math.PI * 2.0;
                Vec3d offset = side.multiply(Math.cos(phase) * width.value() * 0.6)
                        .add(up.multiply(Math.sin(phase) * width.value() * 0.6));
                Vec3d sample = list[i].pos().add(offset).add(0, width.value() * 0.4, 0);
                if (prev != null) {
                    Render3D.line(prev, sample, color);
                }
                prev = sample;
            }
            if (previous != null && i % 2 == 0) {
                Render3D.line(previous, list[i].pos(), color);
            }
            previous = list[i].pos();
        }
    }

    private void spear(Point[] list, Palette palette) {
        Vec3d previous = null;
        for (int i = 0; i < list.length; i++) {
            Vec3d shaft = list[i].pos().add(0, 1.1, 0);
            if (previous != null) {
                float t = (float) i / Math.max(1, list.length - 1);
                int color = tint(palette, i, list.length);
                Render3D.line(previous, shaft, color);
                // Two fins that grow toward the head, so the shape reads as a
                // spear instead of a rope.
                if (i % 3 == 0) {
                    Vec3d side = perpendicular(directionAt(list, i))
                            .multiply(width.value() * 0.5 * t);
                    Render3D.line(shaft, shaft.add(side), color);
                    Render3D.line(shaft, shaft.subtract(side), color);
                }
            }
            previous = shaft;
        }
        Vec3d last = list[list.length - 1].pos().add(0, 1.1, 0);
        Vec3d dir = directionAt(list, list.length - 1);
        Vec3d tip = last.add(dir.multiply(width.value() * 1.6));
        Vec3d side = perpendicular(dir).multiply(width.value() * 0.7);
        int tipColor = palette.alpha(palette.accent(), 230);
        Render3D.line(tip, last.add(side), tipColor);
        Render3D.line(tip, last.subtract(side), tipColor);
        Render3D.line(last, tip, tipColor);
    }

    private static Vec3d directionAt(Point[] list, int index) {
        int from = Math.max(0, index - 1);
        int to = Math.min(list.length - 1, index + 1);
        Vec3d delta = list[to].pos().subtract(list[from].pos());
        if (delta.horizontalLengthSquared() < 1.0E-6) {
            return new Vec3d(0, 0, 1);
        }
        return new Vec3d(delta.x, 0, delta.z).normalize();
    }

    private static Vec3d perpendicular(Vec3d dir) {
        return new Vec3d(-dir.z, 0, dir.x);
    }

    @Override
    public String suffix() {
        return style.get().toString();
    }
}
