package com.leto.ware.modules.render;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Projection;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Recolours entities and shows them through walls.
 *
 * Two parts, because a colour swap alone is invisible: the model layer is made
 * translucent (the mixin reads shouldDraw), and a filled screen-space silhouette
 * in the same colour is drawn for every matching entity. The silhouette is what
 * makes chams actually read as chams through a wall.
 */
public class Chams extends Module {

    private static Chams instance;

    public enum ChamsTarget {PLAYERS, MOBS, ANIMALS, ITEMS}

    private final MultiSetting<ChamsTarget> targets = multi("Targets", "Entities to recolor.",
            ChamsTarget.PLAYERS, ChamsTarget.MOBS);
    private final ColorSetting visible = new ColorSetting("Visible", "Colour for visible entities.", 0xFF2FD97A);
    private final ColorSetting hidden = new ColorSetting("Hidden", "Colour through walls.", 0xFF1E8F52);
    private final NumberSetting visibleAlpha = number("Visible alpha", "Opacity percent when visible.", 55, 0, 100, 1, "%");
    private final NumberSetting hiddenAlpha = number("Hidden alpha", "Opacity percent through walls.", 35, 0, 100, 1, "%");

    private final BoolSetting silhouette = bool("Silhouette", "Draw the through-wall fill.", true);
    private final BoolSetting translucentModel = bool("Translucent model", "Swap the entity render layer.", true);

    public Chams() {
        super("Chams", "Recolours entity models.", Category.RENDER);
        instance = this;
        settings.add(visible);
        settings.add(hidden);
    }

    public static Chams get() {
        return instance;
    }

    public int colorFor(boolean visibleSide) {
        if (!enabled()) {
            return -1;
        }
        int base = visibleSide ? visible.argb() : hidden.argb();
        int alpha = (int) ((visibleSide ? visibleAlpha.value() : hiddenAlpha.value()) / 100f * 255);
        return (base & 0x00FFFFFF) | (alpha << 24);
    }

    public boolean shouldDraw(Entity entity) {
        if (!enabled()) {
            return false;
        }
        if (entity instanceof PlayerEntity) {
            return targets.has(ChamsTarget.PLAYERS);
        }
        if (entity instanceof Monster) {
            return targets.has(ChamsTarget.MOBS);
        }
        if (entity instanceof net.minecraft.entity.passive.AnimalEntity) {
            return targets.has(ChamsTarget.ANIMALS);
        }
        if (entity instanceof ItemEntity) {
            return targets.has(ChamsTarget.ITEMS);
        }
        return false;
    }

    /** Consulted by the renderer mixin; only players are known by state snapshot. */
    public boolean shouldDrawPlayers() {
        return enabled() && translucentModel.value() && targets.has(ChamsTarget.PLAYERS);
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!inGame() || !silhouette.value()) {
            return;
        }
        for (Entity entity : collect()) {
            Projection.Rect rect = Projection.bounds(entity.getBoundingBox());
            if (!rect.valid()) {
                rect = Projection.approx(entity.getBoundingBox(), entity.getHeight(), entity.getWidth());
            }
            if (!rect.valid() || rect.width() < 2 || rect.height() < 2) {
                continue;
            }
            boolean seen = isVisible(entity);
            int color = colorFor(seen);
            Render2D.rect(ctx, rect.x1(), rect.y1(), rect.width(), rect.height(), color);
        }
    }

    /** Rough occlusion test: the entity's centre must be in front of solid terrain. */
    private boolean isVisible(Entity entity) {
        if (mc.player == null) {
            return true;
        }
        var hit = mc.player.getEntityWorld().raycast(new net.minecraft.world.RaycastContext(
                mc.player.getEyePos(),
                entity.getEntityPos().add(0, entity.getHeight() * 0.5, 0),
                net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
                net.minecraft.world.RaycastContext.FluidHandling.NONE,
                mc.player));
        return hit.getType() == net.minecraft.util.hit.HitResult.Type.MISS;
    }

    private List<Entity> collect() {
        List<Entity> out = new ArrayList<>();
        if (mc.world == null || mc.player == null) {
            return out;
        }
        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player || !shouldDraw(entity)) {
                continue;
            }
            out.add(entity);
        }
        return out;
    }
}
