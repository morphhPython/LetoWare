package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * mcgui JumpCircles: a ground ring or wave burst spawned when the player jumps.
 * Life, radius, wave strength/radius/time, distortion and colour are exposed.
 */
public class JumpCircles extends Module {

    public enum Mode {Circle, Wave}

    private static final int MAX_EFFECTS = 16;

    private final EnumSetting<Mode> mode = mode("Mode", "Jump ring style.", Mode.Circle);
    private final NumberSetting lifetime = number("Lifetime", "Effect duration in seconds.", 1.0, 0.1, 10.0, 0.1, "s");
    private final NumberSetting radius = number("Radius", "Final ring radius.", 1.0, 0.1, 5.0, 0.1);
    private final NumberSetting waveStrength = number("Wave strength", "Wave amplitude multiplier.", 1.0, 0.0, 5.0, 0.1);
    private final NumberSetting waveRadius = number("Wave radius", "Secondary wave radius.", 1.0, 0.0, 5.0, 0.1);
    private final NumberSetting waveTime = number("Wave time", "Wave travel duration in seconds.", 1.0, 0.1, 10.0, 0.1, "s");
    private final NumberSetting distortion = number("Distortion", "Radial noise 0-1.", 0.0, 0.0, 1.0, 0.05);
    private final ColorSetting color = new ColorSetting("Color", "Ring colour.", 0xFFFFFFFF);

    private final List<Effect> effects = new ArrayList<>();
    private boolean wasOnGround = true;

    public JumpCircles() {
        super("JumpCircles", "mcgui-style ground circles on jump.", Category.RENDER);
        settings.add(color);
    }

    @Override
    public void onDisable() {
        effects.clear();
        wasOnGround = true;
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.player == null) {
            effects.clear();
            return;
        }
        boolean ground = mc.player.isOnGround();
        if (wasOnGround && !ground && mc.player.getVelocity().y > 0.0) {
            long now = System.currentTimeMillis();
            effects.removeIf(e -> now - e.born > (long) (lifetime.value() * 1000.0));
            if (effects.size() < MAX_EFFECTS) {
                effects.add(new Effect(mc.player.getEntityPos(), now));
            }
        }
        wasOnGround = ground;
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame() || effects.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        int base = color.argb();
        long lifeMs = (long) (lifetime.value() * 1000.0);
        long waveMs = (long) (waveTime.value() * 1000.0);
        for (Iterator<Effect> it = effects.iterator(); it.hasNext(); ) {
            Effect e = it.next();
            long age = now - e.born;
            long total = Math.max(lifeMs, waveMs);
            if (age > total) {
                it.remove();
                continue;
            }
            float p = Math.min(1f, age / (float) Math.max(1L, lifeMs));
            float fade = Math.max(0f, 1f - p);
            double r = radius.value() * (0.25 + p * 0.85);
            Vec3d center = e.origin.add(0, 0.06, 0);
            int segments = 48;
            double amp = distortion.value() * 0.35 * r;
            if (mode.get() == Mode.Circle) {
                drawRing(center, r, segments, Render3D.fade(base, fade * 0.9f), amp, p);
                drawRing(center, r * 0.72, segments, Render3D.fade(base, fade * 0.4f), amp * 0.5, p + 0.3);
            } else {
                float wp = Math.min(1f, age / (float) Math.max(1L, waveMs));
                float wfade = Math.max(0f, 1f - wp);
                double wr = waveRadius.value() * wp;
                for (int i = 0; i < 3; i++) {
                    double rr = wr + i * 0.18 * waveRadius.value();
                    double lift = Math.sin((wp * 3.0 + i * 0.6) * Math.PI) * waveStrength.value() * 0.25;
                    drawRing(center.add(0, lift, 0), rr, segments,
                            Render3D.fade(base, wfade * (0.9f - i * 0.22f)), amp, wp + i * 0.2);
                }
            }
        }
    }

    private void drawRing(Vec3d center, double r, int segments, int color, double amp, double phase) {
        Vec3d prev = null;
        for (int i = 0; i <= segments; i++) {
            double a = i * (Math.PI * 2.0 / segments);
            double rr = r + (amp > 0 ? Math.sin(a * 5.0 + phase * 9.0) * amp : 0.0);
            Vec3d p = new Vec3d(center.x + Math.cos(a) * rr, center.y, center.z + Math.sin(a) * rr);
            if (prev != null) {
                Render3D.line(prev, p, color);
            }
            prev = p;
        }
    }

    private record Effect(Vec3d origin, long born) {
    }
}
