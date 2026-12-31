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
 * Wings on the player model, drawn as world-space line geometry.
 *
 * <p>They are built in body space: a local frame where x is the player's right,
 * y is up and z points behind the back. Every preset is a list of ribs and a
 * membrane polyline in that frame, so the only thing a style changes is the
 * numbers - the transform, the flap and the colour handling are shared.
 *
 * <p>Flap is a sine on the tip height, not a rotation of the whole wing. Rotating
 * the model would need a matrix per wing and a clip against the body; moving the
 * tips is enough to read as motion at the distance people actually see this.
 */
public class Wings extends Module {

    public enum Style {
        ANGEL("angel"),
        DEMON("demon"),
        DRAGON("dragon"),
        BUTTERFLY("butterfly");

        private final String label;

        Style(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final int MAX_PLAYERS = 16;

    private final EnumSetting<Style> style = mode("Style", "Wing shape.", Style.ANGEL);
    private final ColorSetting color = color("Colour", "Wing colour.", 0xFFDCE8FF);
    private final NumberSetting size = number("Size", "Wingspan multiplier.", 1.0, 0.4, 2.0, 0.05);
    private final NumberSetting height = number("Height", "Root height on the body.", 1.35, 0.8, 2.0, 0.05);
    private final NumberSetting flap = number("Flap", "Flaps per second while idle.", 0.6, 0.0, 4.0, 0.05);
    private final NumberSetting steepness = number("Lift", "How far the tips rise.", 0.6, 0.0, 1.5, 0.05);
    private final BoolSetting self = bool("Self", "Draw on your own back.", true);
    private final BoolSetting others = bool("Others", "Draw on everyone else.", true);

    public Wings() {
        super("Wings", "Cosmetic wings on player models.", Category.RENDER);
        settings.add(color);
    }

    private ColorSetting color(String name, String description, int argb) {
        return new ColorSetting(name, description, argb);
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame()) {
            return;
        }
        List<PlayerEntity> players = collect();
        if (players.isEmpty()) {
            return;
        }
        double seconds = (System.currentTimeMillis() % 3_600_000L) / 1000.0;
        double phase = seconds * flap.value() * Math.PI * 2.0;
        int base = color.argb();
        float span = (float) size.value();
        float root = (float) height.value();
        float lift = (float) steepness.value();

        for (PlayerEntity player : players) {
            Vec3d pos = player.getLerpedPos(tickDelta);
            if (!Render3D.inRange(pos, 64)) {
                continue;
            }
            float yaw = (float) Math.toRadians(player.getBodyYaw());
            // Local frame: forward is the facing direction, so "behind" is the
            // negative of it and "right" is forward turned 90 degrees.
            double forwardX = -Math.sin(yaw);
            double forwardZ = Math.cos(yaw);
            double rightX = Math.cos(yaw);
            double rightZ = Math.sin(yaw);
            // Root height is an absolute offset from the feet (default 1.35 is
            // upper back / shoulder-blade height). The old root+1.1 put the
            // wings at 2.45, floating above the head.
            Vec3d shoulder = pos.add(0, root, 0)
                    .add(-forwardX * 0.20, 0, -forwardZ * 0.20);

            for (int side = -1; side <= 1; side += 2) {
                drawWing(shoulder, rightX * side, rightZ * side, forwardX, forwardZ,
                        span, lift, phase, base, player);
            }
        }
    }

    private void drawWing(Vec3d shoulder, double rightX, double rightZ, double forwardX, double forwardZ,
                          float span, float lift, double phase, int base, PlayerEntity player) {
        Style shape = style.get();
        int ribs = switch (shape) {
            case ANGEL -> 5;
            case DEMON -> 4;
            case DRAGON -> 4;
            case BUTTERFLY -> 3;
        };
        float sweep = switch (shape) {
            case ANGEL -> 0.22f;
            case DEMON -> 0.12f;
            case DRAGON -> 0.30f;
            case BUTTERFLY -> 0.08f;
        };

        Vec3d[] tips = new Vec3d[ribs];
        for (int i = 0; i < ribs; i++) {
            float t = ribs == 1 ? 0f : i / (float) (ribs - 1);
            float tipSpan = span * (shape == Style.BUTTERFLY ? 0.85f : 1.0f);
            float tipLift = lift * (0.25f + t * 0.85f);
            // The flap lifts the whole fan; the phase offset per rib keeps the
            // wing from moving as one rigid board.
            double beat = Math.sin(phase + i * 0.25) * 0.10 * lift;
            float y = (float) (tipLift + beat);
            float z = -sweep * (0.35f + t);
            tips[i] = shoulder.add(rightX * tipSpan * t,
                    y,
                    rightZ * tipSpan * t).add(forwardX * z, 0, forwardZ * z);
        }

        int edge = (base & 0x00FFFFFF) | 0xC0000000;
        int rib = (base & 0x00FFFFFF) | 0x70000000;
        for (Vec3d tip : tips) {
            Render3D.line(shoulder, tip, rib);
        }
        for (int i = 0; i + 1 < tips.length; i++) {
            Render3D.line(tips[i], tips[i + 1], edge);
        }
        // Trailing edge back to the lower back closes the membrane. Anchor it
        // at the same behind-the-back depth as the shoulder root so the wing
        // stays attached to the torso instead of hanging in front of it.
        Vec3d lowerBack = shoulder.add(-forwardX * 0.04, -0.42, -forwardZ * 0.04);
        Render3D.line(tips[tips.length - 1], lowerBack, edge);

        if (shape == Style.DEMON) {
            // Claw spikes: short lines past every other tip.
            for (int i = 0; i < tips.length; i += 2) {
                Vec3d tip = tips[i];
                Render3D.line(tip, tip.add(rightX * 0.16, 0.12, rightZ * 0.16), edge);
            }
        } else if (shape == Style.BUTTERFLY) {
            // Second lobe: butterflies read as two rounded pairs, not one fan.
            Vec3d lobe = shoulder.add(rightX * span * 0.55, -0.28, rightZ * span * 0.55);
            Render3D.line(shoulder, lobe, rib);
            Render3D.line(lobe, tips[tips.length - 1], edge);
        } else if (shape == Style.ANGEL) {
            // Feather strokes along the longest rib.
            for (int i = 1; i <= 3; i++) {
                float t = i / 4f;
                Vec3d along = shoulder.add(rightX * span * t * 0.85,
                        lift * t * 0.55,
                        rightZ * span * t * 0.85);
                Render3D.line(along, along.add(rightX * 0.10, -0.16, rightZ * 0.10), rib);
            }
        }
    }

    private List<PlayerEntity> collect() {
        List<PlayerEntity> out = new ArrayList<>();
        if (mc.world == null || mc.player == null) {
            return out;
        }
        if (self.value()) {
            out.add(mc.player);
        }
        if (others.value()) {
            for (Entity entity : EntityCache.entities()) {
                if (out.size() >= MAX_PLAYERS) {
                    break;
                }
                if (entity instanceof PlayerEntity player && player != mc.player
                        && player.isAlive() && !player.isInvisible()) {
                    out.add(player);
                }
            }
        }
        return out;
    }
}
