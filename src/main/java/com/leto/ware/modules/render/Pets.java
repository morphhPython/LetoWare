package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

/**
 * A small companion drawn in world space, orbiting the player.
 *
 * <p>The pet is line geometry on a smoothed orbit, not an entity: spawning a
 * fake entity would need a client world registration and would show up in every
 * ESP the client runs. Instead the body is a set of relative vertices rotated
 * around the owner once per frame, which also means the pet inherits the camera
 * matrix for free and never desynchronises on a teleport.
 *
 * <p>The orbit is damped toward the wanted position instead of being snapped to
 * it: a pet glued to a point reads as a HUD marker, and the lag is what makes it
 * look like it is following.
 */
public class Pets extends Module {

    public enum Kind {
        ORB("orb"),
        WISP("wisp"),
        IMP("imp"),
        CUBE("cube");

        private final String label;

        Kind(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final int TRAIL_MAX = 24;

    private final EnumSetting<Kind> kind = mode("Pet", "Companion shape.", Kind.WISP);
    private final ColorSetting color = color("Colour", "Pet colour.", 0xFF8FE3FF);
    private final NumberSetting radius = number("Radius", "Orbit radius around you.", 1.5, 0.4, 4.0, 0.1);
    private final NumberSetting height = number("Height", "Height above the feet.", 1.9, 0.2, 4.0, 0.1);
    private final NumberSetting speed = number("Speed", "Orbit speed, degrees per tick.", 3.0, 0.2, 20.0, 0.2);
    private final NumberSetting size = number("Size", "Body scale.", 0.22, 0.05, 0.7, 0.01);
    private final NumberSetting follow = number("Follow", "Damping, lower is laggier.", 0.28, 0.05, 1.0, 0.01);
    private final BoolSetting trail = bool("Trail", "Leave a fading trail behind the pet.", true);
    private final BoolSetting bob = bool("Bob", "Vertical bobbing.", true);

    private final Deque<Vec3d> points = new ArrayDeque<>();
    private Vec3d smoothed;
    private double angle;

    public Pets() {
        super("Pets", "A companion that orbits you.", Category.RENDER);
        settings.add(color);
    }

    private ColorSetting color(String name, String description, int argb) {
        return new ColorSetting(name, description, argb);
    }

    @Override
    public void onDisable() {
        points.clear();
        smoothed = null;
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            points.clear();
            smoothed = null;
            return;
        }
        angle += speed.value();
        if (angle > 360.0) {
            angle -= 360.0;
        }
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame()) {
            return;
        }
        Vec3d owner = mc.player.getLerpedPos(tickDelta);
        Vec3d wanted = orbitPoint(owner);
        if (smoothed == null) {
            smoothed = wanted;
        } else {
            smoothed = smoothed.add(wanted.subtract(smoothed).multiply(follow.value()));
        }

        int base = color.argb();
        if (trail.value()) {
            points.addLast(smoothed);
            while (points.size() > TRAIL_MAX) {
                points.pollFirst();
            }
            int index = 0;
            int total = points.size();
            Vec3d previous = null;
            for (Iterator<Vec3d> it = points.iterator(); it.hasNext(); ) {
                Vec3d point = it.next();
                float fade = total <= 1 ? 1f : index / (float) (total - 1);
                int tint = Render3D.fade(base, fade * fade * 0.66f);
                if (previous != null) {
                    Render3D.line(previous, point, tint);
                }
                previous = point;
                index++;
            }
        }

        drawBody(smoothed, base);
    }

    private Vec3d orbitPoint(Vec3d owner) {
        double radians = Math.toRadians(angle);
        double y = height.value();
        if (bob.value()) {
            y += Math.sin(Math.toRadians(angle * 2.0)) * 0.14;
        }
        return owner.add(Math.cos(radians) * radius.value(), y, Math.sin(radians) * radius.value());
    }

    private void drawBody(Vec3d centre, int base) {
        float s = (float) size.value();
        int edge = (base & 0x00FFFFFF) | 0xD0000000;
        int faint = (base & 0x00FFFFFF) | 0x60000000;

        switch (kind.get()) {
            case ORB -> {
                sphere(centre, s, edge, faint);
            }
            case WISP -> {
                // Core plus three rotating wisps: the whole point is that it
                // reads as something alive at the edge of vision.
                Vec3d core = centre;
                Render3D.line(core.add(-s, 0, 0), core.add(s, 0, 0), edge);
                Render3D.line(core.add(0, -s, 0), core.add(0, s, 0), edge);
                Render3D.line(core.add(0, 0, -s), core.add(0, 0, s), edge);
                for (int i = 0; i < 3; i++) {
                    double a = Math.toRadians(angle * 3.0 + i * 120.0);
                    double r = s * 1.8;
                    Vec3d start = core.add(Math.cos(a) * r, Math.sin(a) * r * 0.6, Math.sin(a) * r);
                    Vec3d end = start.add(Math.cos(a + 1.2) * s * 0.7,
                            Math.sin(a + 1.2) * s * 0.4,
                            Math.sin(a + 1.2) * s * 0.7);
                    Render3D.line(start, end, i == 0 ? edge : faint);
                }
            }
            case IMP -> {
                // Body box, two horns, a tail - a creature, not a sprite.
                Render3D.box(new net.minecraft.util.math.Box(
                        centre.add(-s * 0.6, -s * 0.7, -s * 0.6),
                        centre.add(s * 0.6, s * 0.7, s * 0.6)), edge);
                Render3D.line(centre.add(-s * 0.4, s * 0.7, 0), centre.add(-s * 0.9, s * 1.5, 0), edge);
                Render3D.line(centre.add(s * 0.4, s * 0.7, 0), centre.add(s * 0.9, s * 1.5, 0), edge);
                double wag = Math.sin(Math.toRadians(angle * 4.0)) * s * 0.8;
                Render3D.line(centre.add(0, -s * 0.2, -s * 0.6),
                        centre.add(wag, -s * 1.1, -s * 1.6), faint);
            }
            case CUBE -> {
                Vec3d a = centre.add(-s, -s, -s);
                Vec3d b = centre.add(s, s, s);
                Render3D.box(new net.minecraft.util.math.Box(a, b), edge);
                // Corner ticks so the box has a direction even when it is still.
                Render3D.line(centre.add(s, s, s), centre.add(s * 1.8, s * 1.8, s * 1.8), faint);
            }
            default -> {
            }
        }
    }

    private void sphere(Vec3d centre, float radius, int edge, int faint) {
        int segments = 12;
        for (int ring = 0; ring < 3; ring++) {
            double tilt = ring * Math.PI / 3.0;
            Vec3d previous = null;
            for (int i = 0; i <= segments; i++) {
                double a = i * (Math.PI * 2 / segments) + Math.toRadians(angle * 2.0);
                Vec3d point = centre.add(Math.cos(a) * radius,
                        Math.sin(a) * Math.sin(tilt) * radius,
                        Math.sin(a) * Math.cos(tilt) * radius);
                if (previous != null) {
                    Render3D.line(previous, point, ring == 0 ? edge : faint);
                }
                previous = point;
            }
        }
    }
}
