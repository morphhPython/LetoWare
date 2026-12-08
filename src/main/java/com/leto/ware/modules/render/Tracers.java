package com.leto.ware.modules.render;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Projection;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * Lines from the bottom of the screen to each entity.
 *
 * Drawn in the 2D pass: a world-space line needs a vertex format the 1.21.11
 * line layer does not accept without a width element, and through-wall lines
 * never ordered correctly against terrain. A screen-space line has neither
 * problem and is what every CS-style client actually draws.
 */
public class Tracers extends Module {

    private final NumberSetting range = number("Range", "Maximum tracer distance.", 128.0, 8.0, 512.0, 1.0);
    private final NumberSetting originY = number("Origin Y", "Screen height the lines start from, 0 = top, 1 = bottom.",
            1.0, 0.0, 1.0, 0.01);
    private final NumberSetting thickness = number("Thickness", "Line thickness.", 1.5, 1.0, 4.0, 0.5);

    private final BoolSetting players = bool("Players", "Trace players.", true);
    private final BoolSetting mobs = bool("Mobs", "Trace hostile mobs.", false);
    private final BoolSetting friends = bool("Friends only", "Only trace friends.", false);
    private final BoolSetting healthColor = bool("Health color", "Tint by health.", true);

    public Tracers() {
        super("Tracers", "Lines to every entity.", Category.RENDER);
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!inGame()) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        float width = ctx.getScaledWindowWidth();
        float height = ctx.getScaledWindowHeight();
        float startX = width / 2f;
        float startY = height * (float) originY.value();

        for (Entity entity : collect()) {
            Projection.Screen screen = Projection.of(entity.getEntityPos().add(0, entity.getHeight() * 0.5, 0));
            if (!screen.visible()) {
                continue;
            }
            int color = color(entity, palette);
            drawLine(ctx, startX, startY, screen.x(), screen.y(), (float) thickness.value(), color);
        }
    }

    /** Bresenham-free line: sample the segment and stamp square segments. */
    private void drawLine(DrawContext ctx, float x1, float y1, float x2, float y2, float t, int color) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length < 1f) {
            return;
        }
        int steps = (int) Math.min(600, Math.max(1, length));
        for (int i = 0; i <= steps; i++) {
            float f = i / (float) steps;
            float x = x1 + dx * f;
            float y = y1 + dy * f;
            Render2D.rect(ctx, x - t / 2f, y - t / 2f, t, t, color);
        }
    }

    private List<Entity> collect() {
        List<Entity> out = new ArrayList<>();
        if (mc.world == null || mc.player == null) {
            return out;
        }
        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player || mc.player.distanceTo(entity) > range.value()) {
                continue;
            }
            boolean friend = entity instanceof PlayerEntity player
                    && com.leto.ware.util.Friends.isFriend(player.getName().getString());
            if (friends.value() && !friend) {
                continue;
            }
            if (entity instanceof PlayerEntity) {
                if (!players.value()) {
                    continue;
                }
            } else if (entity instanceof Monster) {
                if (!mobs.value()) {
                    continue;
                }
            } else {
                continue;
            }
            out.add(entity);
        }
        return out;
    }

    private int color(Entity entity, Palette palette) {
        if (entity instanceof PlayerEntity player
                && com.leto.ware.util.Friends.isFriend(player.getName().getString())) {
            return 0xFF4FA3FF;
        }
        if (healthColor.value() && entity instanceof LivingEntity living) {
            float ratio = com.leto.ware.util.PlayerUtil.healthRatio(living);
            return ratio > 0.5f ? palette.accent() : ratio > 0.25f ? 0xFFE8A33D : palette.danger();
        }
        return palette.accent();
    }
}
