package com.leto.ware.modules.render;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Projection;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.theme.Palette;
import com.leto.ware.util.EntityCache;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Lines from the bottom of the screen to each entity, read from the shared
 * tick snapshot and drawn with the span-based line routine.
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
        if (!inGame() || mc.player == null) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        float width = ctx.getScaledWindowWidth();
        float height = ctx.getScaledWindowHeight();
        float startX = width / 2f;
        float startY = height * (float) originY.value();
        double limitSq = range.value() * range.value();
        float lineWidth = thickness.floatValue();

        for (Entity entity : EntityCache.entities()) {
            if (entity == mc.player || entity.squaredDistanceTo(mc.player) > limitSq) {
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
            Projection.Screen screen = Projection.of(entity.getEntityPos().add(0, entity.getHeight() * 0.5, 0));
            if (!screen.visible()) {
                continue;
            }
            Render2D.line(ctx, startX, startY, screen.x(), screen.y(), lineWidth, color(entity, friend, palette));
        }
    }

    private int color(Entity entity, boolean friend, Palette palette) {
        if (friend) {
            return 0xFF4FA3FF;
        }
        if (healthColor.value() && entity instanceof LivingEntity living) {
            float ratio = com.leto.ware.util.PlayerUtil.healthRatio(living);
            return ratio > 0.5f ? palette.accent() : ratio > 0.25f ? 0xFFE8A33D : palette.danger();
        }
        return palette.accent();
    }
}
