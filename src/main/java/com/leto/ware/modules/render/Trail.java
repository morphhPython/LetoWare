package com.leto.ware.modules.render;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.theme.Palette;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Deque;

public class Trail extends Module {

    private final NumberSetting length = number("Length", "Points kept in the trail.", 60, 10, 300, 5);
    private final NumberSetting width = number("Width", "Vertical bar height.", 1.8, 0.2, 3.0, 0.1);
    private final NumberSetting fade = number("Fade", "Fade out sharpness.", 0.9, 0.1, 1.0, 0.05);

    private record Point(Vec3d pos, long time) {
    }

    private final Deque<Point> points = new ArrayDeque<>();

    public Trail() {
        super("Trail", "Shows your recent path.", Category.RENDER);
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        points.addLast(new Point(mc.player.getEntityPos(), System.currentTimeMillis()));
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
        Vec3d previous = null;
        int index = 0;
        int total = points.size();
        for (Point point : points) {
            float alpha = (float) Math.pow((double) index / total, fade.value());
            int color = palette.alpha(palette.accent(), (int) (alpha * 204));
            Vec3d bottom = point.pos();
            Vec3d top = bottom.add(0, width.value(), 0);
            Render3D.line(bottom, top, color);
            if (previous != null) {
                Render3D.line(previous, bottom, color);
            }
            previous = bottom;
            index++;
        }
    }

    @Override
    public String suffix() {
        return String.valueOf(points.size());
    }
}
