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
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Screen-space entity boxes.
 *
 * The 3D line renderer produced green hitbox outlines that only showed where the
 * vanilla hitbox already was, and nothing at all through a wall. This version
 * projects the entity box to the screen and draws it in the 2D pass, so the box
 * is crisp at any distance, visible through terrain, and always matches the
 * label next to it.
 */
public class ESP extends Module {

    private final NumberSetting range = number("Range", "Maximum render distance.", 96.0, 8.0, 256.0, 1.0);
    private final NumberSetting lineWidth = number("Thickness", "Border thickness.", 1.0, 0.5, 3.0, 0.5);
    private final NumberSetting fillAlpha = number("Fill alpha", "Fill opacity percent.", 16, 0, 100, 1, "%");
    private final NumberSetting bracketLength = number("Brackets", "Corner bracket length percent.", 22, 4, 50, 1, "%");
    private final NumberSetting healthBar = number("Health bar", "Health bar width.", 2.0, 0.0, 6.0, 0.5);

    private final BoolSetting players = bool("Players", "Draw players.", true);
    private final BoolSetting mobs = bool("Mobs", "Draw hostile mobs.", true);
    private final BoolSetting animals = bool("Animals", "Draw passive mobs.", false);
    private final BoolSetting items = bool("Items", "Draw dropped items.", false);
    private final BoolSetting invisibles = bool("Invisible", "Draw invisible entities.", true);
    private final BoolSetting fill = bool("Fill", "Filled boxes.", true);
    private final BoolSetting brackets = bool("Corner brackets", "CS-style corner only box.", true);
    private final BoolSetting healthColor = bool("Health color", "Tint the box by health.", true);
    private final BoolSetting names = bool("Names", "Draw names above the box.", true);
    private final BoolSetting health = bool("Health", "Append health to the label.", true);
    private final BoolSetting distance = bool("Distance", "Append distance to the label.", false);
    private final BoolSetting friends = bool("Friends", "Highlight friends separately.", true);

    public ESP() {
        super("ESP", "Screen-space entity boxes.", Category.RENDER);
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!inGame()) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        List<Entity> targets = collect();

        for (Entity entity : targets) {
            // Interpolated position: the tick box lags one tick behind a moving
            // player, which read as the box trailing the model.
            net.minecraft.util.math.Box worldBox = Projection.lerpedBox(entity, tickDelta);
            Projection.Rect rect = Projection.bounds(worldBox);
            if (!rect.valid()) {
                rect = Projection.approx(worldBox, entity.getHeight(), entity.getWidth());
            }
            if (!rect.valid() || rect.width() < 2 || rect.height() < 2) {
                continue;
            }
            int color = color(entity, palette);
            drawBox(ctx, rect, color);

            if (healthBar.value() > 0 && entity instanceof LivingEntity living) {
                drawHealth(ctx, rect, living, palette);
            }
            if (names.value()) {
                String label = label(entity);
                Render2D.textCentered(ctx, label, rect.centerX(), rect.y1() - 10, color);
            }
        }
    }

    private void drawBox(DrawContext ctx, Projection.Rect rect, int color) {
        if (fill.value()) {
            int a = (int) (fillAlpha.value() / 100f * 255);
            Render2D.rect(ctx, rect.x1(), rect.y1(), rect.width(), rect.height(),
                    (color & 0x00FFFFFF) | (a << 24));
        }
        if (brackets.value()) {
            float len = Math.min(Math.min(rect.width(), rect.height()) * (bracketLength.floatValue() / 100f),
                    Math.min(rect.width(), rect.height()) * 0.5f);
            float t = (float) lineWidth.value();
            // four corners, two strokes each
            Render2D.rect(ctx, rect.x1(), rect.y1(), len, t, color);
            Render2D.rect(ctx, rect.x1(), rect.y1(), t, len, color);
            Render2D.rect(ctx, rect.x2() - len, rect.y1(), len, t, color);
            Render2D.rect(ctx, rect.x2() - t, rect.y1(), t, len, color);
            Render2D.rect(ctx, rect.x1(), rect.y2() - t, len, t, color);
            Render2D.rect(ctx, rect.x1(), rect.y2() - len, t, len, color);
            Render2D.rect(ctx, rect.x2() - len, rect.y2() - t, len, t, color);
            Render2D.rect(ctx, rect.x2() - t, rect.y2() - len, t, len, color);
        } else {
            float t = (float) lineWidth.value();
            Render2D.rect(ctx, rect.x1(), rect.y1(), rect.width(), t, color);
            Render2D.rect(ctx, rect.x1(), rect.y2() - t, rect.width(), t, color);
            Render2D.rect(ctx, rect.x1(), rect.y1(), t, rect.height(), color);
            Render2D.rect(ctx, rect.x2() - t, rect.y1(), t, rect.height(), color);
        }
    }

    private void drawHealth(DrawContext ctx, Projection.Rect rect, LivingEntity living, Palette palette) {
        float ratio = com.leto.ware.util.PlayerUtil.healthRatio(living);
        float w = (float) healthBar.value();
        float x = rect.x1() - w - 2;
        Render2D.rect(ctx, x, rect.y1(), w, rect.height(), 0x90000000);
        float h = rect.height() * ratio;
        int c = ratio > 0.5f ? palette.accent() : ratio > 0.25f ? 0xFFE8A33D : palette.danger();
        Render2D.rect(ctx, x, rect.y2() - h, w, h, c);
    }

    private String label(Entity entity) {
        StringBuilder sb = new StringBuilder(entity.getName().getString());
        if (health.value() && entity instanceof LivingEntity living) {
            sb.append(" ").append(String.format("%.1f", living.getHealth()));
        }
        if (distance.value() && mc.player != null) {
            sb.append(" ").append(String.format("%.0fm", mc.player.distanceTo(entity)));
        }
        return sb.toString();
    }

    private List<Entity> collect() {
        List<Entity> out = new ArrayList<>();
        if (mc.world == null || mc.player == null) {
            return out;
        }
        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player) {
                continue;
            }
            if (mc.player.distanceTo(entity) > range.value()) {
                continue;
            }
            if (entity.isInvisible() && !invisibles.value()) {
                continue;
            }
            if (entity instanceof PlayerEntity) {
                if (!players.value()) {
                    continue;
                }
            } else if (entity instanceof ItemEntity) {
                if (!items.value()) {
                    continue;
                }
            } else if (entity instanceof Monster) {
                if (!mobs.value()) {
                    continue;
                }
            } else if (entity instanceof LivingEntity) {
                if (!animals.value()) {
                    continue;
                }
            } else {
                continue;
            }
            out.add(entity);
        }
        // Nearest last so the closest box wins the overlap.
        out.sort(Comparator.comparingDouble((Entity e) -> mc.player.squaredDistanceTo(e)).reversed());
        return out;
    }

    private int color(Entity entity, Palette palette) {
        if (entity instanceof PlayerEntity player && friends.value()
                && com.leto.ware.util.Friends.isFriend(player.getName().getString())) {
            return 0xFF4FA3FF;
        }
        if (healthColor.value() && entity instanceof LivingEntity living) {
            float ratio = com.leto.ware.util.PlayerUtil.healthRatio(living);
            return ratio > 0.5f ? palette.accent() : ratio > 0.25f ? 0xFFE8A33D : palette.danger();
        }
        if (entity instanceof PlayerEntity) {
            return palette.accent();
        }
        if (entity instanceof ItemEntity) {
            return 0xFFE8E8E8;
        }
        return palette.danger();
    }
}
