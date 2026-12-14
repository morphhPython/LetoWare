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
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * Cape drawn as a cloth grid on the player's back.
 *
 * <p>A grid rather than a quad because a quad cannot bend: the cape is a
 * {@code columns x rows} mesh whose lower rows drift with the player's speed and
 * a sine wave, which is the whole reason a cape reads as cloth instead of a
 * billboard. Speed comes from the entity's own velocity, so a falling player's
 * cape lifts without any extra state.
 *
 * <p>Same world-space approach as the wings: no entity renderer ownership, no
 * model part lookup, no crash surface.
 */
public class Capes extends Module {

    public enum Style {
        PLAIN("plain"),
        LONG("long"),
        TATTERED("tattered");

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

    private final EnumSetting<Style> style = mode("Cape", "Cape shape.", Style.PLAIN);
    private final ColorSetting color = color("Colour", "Cloth colour.", 0xFF6E5BFF);
    private final NumberSetting width = number("Width", "Half width at the shoulders.", 0.28, 0.1, 0.6, 0.01);
    private final NumberSetting length = number("Length", "Cape length.", 0.95, 0.3, 1.8, 0.05);
    private final NumberSetting sway = number("Sway", "Wave amplitude.", 0.06, 0.0, 0.3, 0.01);
    private final BoolSetting self = bool("Self", "Draw your own cape.", true);
    private final BoolSetting others = bool("Others", "Draw on other players.", true);
    private final BoolSetting hideVanilla = bool("Hide vanilla", "Skip players that already wear a cape.", true);

    public Capes() {
        super("Capes", "Cloth cape drawn on the player model.", Category.RENDER);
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
        int base = color.argb();
        int columns = style.get() == Style.TATTERED ? 5 : 4;
        int rows = style.get() == Style.LONG ? 6 : 4;

        for (PlayerEntity player : players) {
            Vec3d pos = player.getLerpedPos(tickDelta);
            if (!Render3D.inRange(pos, 64)) {
                continue;
            }
            float yaw = (float) Math.toRadians(player.getBodyYaw());
            // Body frame: forward is where the player looks, back is its negative.
            double forwardX = -Math.sin(yaw);
            double forwardZ = Math.cos(yaw);
            double rightX = Math.cos(yaw);
            double rightZ = Math.sin(yaw);

            Vec3d anchor = pos.add(0, 1.42, 0)
                    .add(-forwardX * 0.13, 0, -forwardZ * 0.13);
            double speed = Math.sqrt(player.getVelocity().x * player.getVelocity().x
                    + player.getVelocity().z * player.getVelocity().z);
            // The cape trails behind by both the body direction and the motion:
            // running forward lifts it, strafing pulls it sideways.
            Vec3d lift = new Vec3d(-forwardX * (0.10 + speed * 0.35),
                    0.06 + speed * 0.12,
                    -forwardZ * (0.10 + speed * 0.35));

            Vec3d[][] grid = new Vec3d[rows + 1][columns + 1];
            for (int row = 0; row <= rows; row++) {
                float v = row / (float) rows;
                double half = width.value() * (1.0 - v * 0.25);
                for (int col = 0; col <= columns; col++) {
                    float u = col / (float) columns - 0.5f;
                    double wave = Math.sin(seconds * 2.0 + v * 3.0 + u * 2.0) * sway.value() * v;
                    double drop = length.value() * v;
                    // Tattered capes lose their bottom edge in steps.
                    if (style.get() == Style.TATTERED && row == rows && col % 2 == 0) {
                        drop *= 0.72;
                    }
                    grid[row][col] = anchor
                            .add(rightX * half * u * 2.0, -drop + wave, rightZ * half * u * 2.0)
                            .add(lift.multiply(v));
                }
            }

            for (int row = 0; row <= rows; row++) {
                for (int col = 0; col <= columns; col++) {
                    // Alpha falls off down the cloth so the hem fades out.
                    int tint = Render3D.fade(base, 0.85f - (row / (float) rows) * 0.35f);
                    if (col < columns) {
                        Render3D.line(grid[row][col], grid[row][col + 1], tint);
                    }
                    if (row < rows) {
                        Render3D.line(grid[row][col], grid[row + 1][col], tint);
                    }
                }
            }
        }
    }

    private List<PlayerEntity> collect() {
        List<PlayerEntity> out = new ArrayList<>();
        if (mc.world == null || mc.player == null) {
            return out;
        }
        if (self.value() && !(hideVanilla.value() && mc.player.getEquippedStack(
                net.minecraft.entity.EquipmentSlot.CHEST).isOf(net.minecraft.item.Items.ELYTRA))) {
            out.add(mc.player);
        }
        if (others.value()) {
            for (Entity entity : mc.world.getEntities()) {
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
