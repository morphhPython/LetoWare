package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Ripple under the feet on take-off.
 *
 * <p>One ring per jump, anchored where the player left the ground, expanding and
 * fading over half a second. The anchor matters: a ring that follows the player
 * into the air reads as an aura, not as a jump.
 *
 * <p>Only the local player is tracked. Watching everyone else would mean a
 * per-entity state table for a cosmetic that nobody looks at from ten blocks
 * away, and the cost shows up in crowded lobbies.
 */
public class JumpFX extends Module {

    private static final int MAX_RINGS = 12;
    private static final long LIFE_MS = 520L;

    private final ColorSetting color = color("Colour", "Ring colour.", 0xFF7CF5C4);
    private final NumberSetting size = number("Size", "Start radius.", 0.25, 0.05, 1.2, 0.05);
    private final NumberSetting grow = number("Grow", "Radius at the end of the animation.", 1.1,
            0.0, 3.0, 0.05);
    private final NumberSetting height = number("Height", "Vertical offset of the ring.", 0.05,
            -0.5, 1.5, 0.05);
    private final BoolSetting doubleJump = bool("Air jump", "Also draw when jumping off a block in mid air.",
            true);

    private final List<Ring> rings = new ArrayList<>();
    private boolean wasOnGround = true;

    public JumpFX() {
        super("JumpFX", "Ripple under the feet on take-off.", Category.RENDER);
        settings.add(color);
    }

    private ColorSetting color(String name, String description, int argb) {
        return new ColorSetting(name, description, argb);
    }

    @Override
    public void onDisable() {
        rings.clear();
        wasOnGround = true;
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            rings.clear();
            return;
        }
        boolean onGround = mc.player.isOnGround();
        boolean rising = mc.player.getVelocity().y > 0.0;
        boolean jumped = wasOnGround && !onGround && rising;
        boolean steppedOff = !wasOnGround && !onGround && mc.player.getVelocity().y > -0.02
                && mc.player.age % 2 == 0;
        if (jumped || (doubleJump.value() && steppedOff && mc.player.getVelocity().y > 0.16)) {
            long now = System.currentTimeMillis();
            rings.removeIf(ring -> now - ring.born > LIFE_MS);
            if (rings.size() < MAX_RINGS) {
                rings.add(new Ring(mc.player.getEntityPos(), now));
            }
        }
        wasOnGround = onGround;
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame() || rings.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        int base = color.argb();
        for (Iterator<Ring> it = rings.iterator(); it.hasNext(); ) {
            Ring ring = it.next();
            long age = now - ring.born;
            if (age > LIFE_MS) {
                it.remove();
                continue;
            }
            float life = age / (float) LIFE_MS;
            float radius = (float) (size.value() + grow.value() * life);
            float strength = 0.82f * (1.0f - life);
            if (strength <= 0.02f) {
                continue;
            }
            Vec3d centre = ring.origin.add(0, height.value(), 0);
            int tint = Render3D.fade(base, strength);
            int segments = 24;
            Vec3d prev = null;
            for (int i = 0; i <= segments; i++) {
                double angle = i * (Math.PI * 2 / segments);
                Vec3d point = centre.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
                if (prev != null) {
                    Render3D.line(prev, point, tint);
                }
                prev = point;
            }
            // Second ring a step behind the first: one expanding circle reads as
            // a HUD element, two read as a shockwave.
            int inner = Render3D.fade(base, strength * 0.5f);
            Vec3d prevInner = null;
            for (int i = 0; i <= segments; i++) {
                double angle = -i * (Math.PI * 2 / segments);
                double r = radius * 0.62;
                Vec3d point = centre.add(Math.cos(angle) * r, 0.01, Math.sin(angle) * r);
                if (prevInner != null) {
                    Render3D.line(prevInner, point, inner);
                }
                prevInner = point;
            }
        }
    }

    private static final class Ring {
        private final Vec3d origin;
        private final long born;

        private Ring(Vec3d origin, long born) {
            this.origin = origin;
            this.born = born;
        }
    }
}
