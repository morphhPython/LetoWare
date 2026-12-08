package com.leto.ware.modules.render;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.theme.Palette;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

/** A ring of lines above the head - the classic cosmetic with a soft base. */
public class ChinaHat extends Module {

    private final NumberSetting radius = number("Radius", "Hat base radius.", 0.42, 0.1, 1.0, 0.01);
    private final NumberSetting height = number("Height", "Hat tip height.", 0.45, 0.05, 1.5, 0.01);
    private final NumberSetting segments = number("Segments", "Ring segments.", 24, 6, 64, 1);
    private final NumberSetting rotateSpeed = number("Spin", "Degrees per tick.", 1.5, 0, 20, 0.5);

    private final BoolSetting self = bool("Self", "Draw on yourself.", true);
    private final BoolSetting others = bool("Others", "Draw on other players.", false);

    private float angle;

    public ChinaHat() {
        super("ChinaHat", "Cosmetic ring above the head.", Category.RENDER);
    }

    @Override
    public void onTick() {
        angle += rotateSpeed.floatValue();
        if (angle > 360) {
            angle -= 360;
        }
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame()) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        if (self.value()) {
            drawHat(mc.player.getEntityPos(), palette.accent());
        }
        if (others.value()) {
            for (var player : mc.world.getPlayers()) {
                if (player != mc.player && mc.player.distanceTo(player) < 64) {
                    drawHat(player.getEntityPos(), palette.danger());
                }
            }
        }
    }

    private void drawHat(Vec3d base, int color) {
        int segs = segments.intValue();
        double top = base.y + mc.player.getHeight() + height.value();
        for (int i = 0; i < segs; i++) {
            double a1 = Math.toRadians((360.0 / segs) * i + angle);
            double a2 = Math.toRadians((360.0 / segs) * (i + 1) + angle);
            Vec3d p1 = new Vec3d(base.x + Math.cos(a1) * radius.value(), base.y + mc.player.getHeight(), base.z + Math.sin(a1) * radius.value());
            Vec3d p2 = new Vec3d(base.x + Math.cos(a2) * radius.value(), base.y + mc.player.getHeight(), base.z + Math.sin(a2) * radius.value());
            Render3D.line(p1, p2, color);
            if (i % 3 == 0) {
                Render3D.line(p1, new Vec3d(base.x, top, base.z), color);
            }
        }
    }
}
