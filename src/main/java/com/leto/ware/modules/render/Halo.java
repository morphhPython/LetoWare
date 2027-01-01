package com.leto.ware.modules.render;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.theme.Palette;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * Floating ring above the head. Two concentric rings with a slow counter-spin
 * and a vertical bob, drawn as world lines so it tracks the camera like every
 * other 3D cosmetic. Self and others can be toggled separately; the second ring
 * uses the palette danger colour on enemies so friend and foe are readable at a
 * glance.
 */
public class Halo extends Module {

    private enum ColorMode {Theme, Custom}

    private final NumberSetting radius = number("Radius", "Ring radius.", 0.36, 0.1, 1.0, 0.01);
    private final NumberSetting height = number("Height", "Float height above the head.", 0.32, 0.0, 1.5, 0.01);
    private final NumberSetting segments = number("Segments", "Segments per ring.", 28, 8, 64, 1);
    private final NumberSetting spin = number("Spin", "Degrees per tick.", 1.2, 0, 15, 0.1);
    private final NumberSetting bob = number("Bob", "Vertical float amplitude.", 0.04, 0.0, 0.2, 0.005);

    private final BoolSetting inner = bool("Inner ring", "Draw the counter-spinning inner ring.", true);
    private final BoolSetting self = bool("Self", "Draw on yourself.", true);
    private final BoolSetting others = bool("Others", "Draw on other players.", true);
    private final EnumSetting<ColorMode> colorMode = mode("Color", "Ring palette.", ColorMode.Theme);
    private final ColorSetting color = new ColorSetting("Custom color", "Ring colour when Custom is selected.", 0xFFFFD166);

    private float angle;

    public Halo() {
        super("Halo", "Floating cosmetic halo above the head.", Category.RENDER);
    }

    @Override
    public void onTick() {
        angle += spin.floatValue();
        if (angle > 360f) {
            angle -= 360f;
        }
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame() || mc.player == null || mc.world == null) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        int primary = colorMode.is(ColorMode.Custom) ? color.argb() : palette.accent();

        if (self.value()) {
            drawHalo(mc.player, primary, palette.accent(), tickDelta);
        }
        if (others.value()) {
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player == mc.player) {
                    continue;
                }
                double dist = mc.player.squaredDistanceTo(player);
                if (dist > 64 * 64) {
                    continue;
                }
                boolean friend = com.leto.ware.util.Friends.isFriend(player.getName().getString());
                int main = colorMode.is(ColorMode.Custom) ? primary
                        : friend ? 0xFF4FA3FF : palette.accent();
                int second = friend ? 0xFF4FA3FF : palette.danger();
                drawHalo(player, main, second, tickDelta);
            }
        }
    }

    private void drawHalo(PlayerEntity player, int primary, int secondary, float tickDelta) {
        Vec3d pos = player.getLerpedPos(tickDelta);
        if (pos == null) {
            pos = player.getEntityPos();
        }
        double phase = (System.currentTimeMillis() % 4000L) / 4000.0 * Math.PI * 2.0;
        double y = pos.y + player.getHeight() + height.value() + Math.sin(phase) * bob.value();
        int segs = segments.intValue();

        ring(pos.x, y, pos.z, radius.value(), angle, segs, primary);
        if (inner.value()) {
            float innerRadius = radius.floatValue() * 0.62f;
            int innerColor = Render3D.fade(primary, 0.65f);
            ring(pos.x, y + 0.03, pos.z, innerRadius, -angle * 1.6f, Math.max(8, segs - 8), innerColor);
        }
        // A single short stem ties the ring to the head without drawing a cone.
        double stemA = Math.toRadians(angle);
        Vec3d stem = new Vec3d(pos.x + Math.cos(stemA) * radius.value() * 0.62,
                y + 0.03, pos.z + Math.sin(stemA) * radius.value() * 0.62);
        Render3D.line(stem, new Vec3d(pos.x + Math.cos(stemA) * radius.value(),
                y, pos.z + Math.sin(stemA) * radius.value()), secondary);
    }

    private static void ring(double cx, double y, double cz, double r, float startAngle,
                             int segs, int color) {
        double prevX = 0, prevZ = 0;
        boolean hasPrev = false;
        for (int i = 0; i <= segs; i++) {
            double a = Math.toRadians((360.0 / segs) * i + startAngle);
            double x = cx + Math.cos(a) * r;
            double z = cz + Math.sin(a) * r;
            if (hasPrev) {
                Render3D.line(new Vec3d(prevX, y, prevZ), new Vec3d(x, y, z), color);
            }
            prevX = x;
            prevZ = z;
            hasPrev = true;
        }
    }

    @Override
    public String suffix() {
        return colorMode.is(ColorMode.Custom) ? "custom" : "theme";
    }
}
