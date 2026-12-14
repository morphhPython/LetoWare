package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render2D;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

/**
 * Sky decoration drawn above the player's head.
 *
 * <p>This does not replace the vanilla sky shader - that lives in
 * {@code DimensionEffects} and swapping it means owning a render pass. Instead
 * the aurora is ribbons of lines on a dome high above the camera, which renders
 * on top of whatever the dimension already draws and works in the nether and the
 * end as well.
 *
 * <p>The dome is centred on the camera, not on the player: a sky object anchored
 * to the feet slides out of view the moment you fly up, and the whole point is
 * that it stays overhead.
 */
public class CustomSky extends Module {

    public enum Style {
        AURORA("aurora"),
        VORONOI("voronoi"),
        STARS("stars");

        private final String label;

        Style(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final EnumSetting<Style> style = mode("Sky", "What to draw overhead.", Style.AURORA);
    private final ColorSetting primary = color("Primary", "First colour.", 0xFF4DFFC4);
    private final ColorSetting secondary = color("Secondary", "Second colour.", 0xFF7A5BFF);
    private final NumberSetting height = number("Height", "Dome height above the camera.", 90.0, 20.0, 200.0, 5.0);
    private final NumberSetting radius = number("Radius", "Dome radius.", 140.0, 30.0, 260.0, 5.0);
    private final NumberSetting density = number("Density", "Ribbons or points.", 6, 1, 16, 1);
    private final NumberSetting speed = number("Speed", "Drift speed.", 0.35, 0.0, 3.0, 0.05);
    private final BoolSetting overworld = bool("Overworld only", "Skip the nether and the end.", false);

    public CustomSky() {
        super("CustomSky", "Aurora and star dome above you.", Category.RENDER);
        settings.add(primary);
        settings.add(secondary);
    }

    private ColorSetting color(String name, String description, int argb) {
        return new ColorSetting(name, description, argb);
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame() || mc.world == null) {
            return;
        }
        if (overworld.value() && mc.world.getRegistryKey() != net.minecraft.world.World.OVERWORLD) {
            return;
        }
        Vec3d centre = camera.getCameraPos().add(0, height.value(), 0);
        double seconds = (System.currentTimeMillis() % 3_600_000L) / 1000.0;
        int one = primary.argb();
        int two = secondary.argb();

        switch (style.get()) {
            case AURORA -> aurora(centre, seconds, one, two);
            case VORONOI -> voronoi(centre, seconds, one, two);
            case STARS -> stars(centre, seconds, one, two);
        }
    }

    /** Horizontal ribbons that drift and change width along their length. */
    private void aurora(Vec3d centre, double seconds, int one, int two) {
        int ribbons = (int) density.value();
        int segments = 64;
        for (int ribbon = 0; ribbon < ribbons; ribbon++) {
            double phase = seconds * speed.value() + ribbon * 0.9;
            double yOffset = (ribbon - ribbons / 2.0) * 6.0;
            double thickness = 2.4 + Math.sin(phase) * 1.2;
            Vec3d previousTop = null;
            Vec3d previousBottom = null;
            for (int i = 0; i <= segments; i++) {
                double a = Math.PI * 2.0 * i / segments;
                double wave = Math.sin(a * 3.0 + phase) * 8.0;
                double r = radius.value() * (0.65 + 0.25 * Math.cos(a * 2.0 + phase));
                Vec3d base = centre.add(Math.cos(a) * r, yOffset + wave, Math.sin(a) * r);
                Vec3d top = base.add(0, thickness, 0);
                Vec3d bottom = base.add(0, -thickness, 0);
                float blend = (float) ((Math.sin(a + phase) + 1.0) * 0.5);
                int tint = Render3D.fade(Render2D.lerpColor(one, two, blend), 0.55f);
                if (previousTop != null) {
                    Render3D.line(previousTop, top, tint);
                    Render3D.line(previousBottom, bottom, tint);
                }
                previousTop = top;
                previousBottom = bottom;
            }
        }
    }

    /** Broken cells: lines between jittered lattice points, which reads as a sky grid. */
    private void voronoi(Vec3d centre, double seconds, int one, int two) {
        int cells = (int) density.value() * 3;
        int segments = 36;
        for (int i = 0; i < cells; i++) {
            double a = Math.PI * 2.0 * (i / (double) cells) + seconds * speed.value() * 0.2;
            double r = radius.value();
            Vec3d anchor = centre.add(Math.cos(a) * r, Math.sin(a * 2.0) * 18.0, Math.sin(a) * r);
            Vec3d previous = null;
            for (int s = 0; s <= segments; s++) {
                double t = s / (double) segments;
                double wobble = Math.sin(t * 12.0 + seconds * speed.value() * 2.0 + i) * 6.0;
                Vec3d point = anchor.add(Math.cos(a + t) * wobble, Math.cos(t * 9.0) * 5.0,
                        Math.sin(a + t) * wobble);
                if (previous != null) {
                    int tint = Render3D.fade(Render2D.lerpColor(one, two, (float) t), 0.40f);
                    Render3D.line(previous, point, tint);
                }
                previous = point;
            }
        }
    }

    /** Point field: short vertical ticks, the cheap way to fake a star dome. */
    private void stars(Vec3d centre, double seconds, int one, int two) {
        int count = (int) density.value() * 90;
        // A fixed pseudo-random field: multiplying by irrationals gives a stable
        // scatter without keeping a list of points between frames.
        for (int i = 0; i < count; i++) {
            double a = i * 2.399963;
            double b = i * 1.618034;
            double r = radius.value() * (0.55 + 0.45 * fract(b));
            double y = (fract(b * 2.7) - 0.5) * 2.0 * 55.0;
            double twinkle = 0.5 + 0.5 * Math.sin(seconds * 2.0 + i * 0.7);
            Vec3d point = centre.add(Math.cos(a) * r, y, Math.sin(a) * r);
            Vec3d tip = point.add(0, 0.8 + twinkle * 1.6, 0);
            int tint = Render3D.fade(i % 3 == 0 ? one : two, 0.35f + (float) twinkle * 0.5f);
            Render3D.line(point, tip, tint);
        }
    }

    private static double fract(double value) {
        return value - Math.floor(value);
    }
}
