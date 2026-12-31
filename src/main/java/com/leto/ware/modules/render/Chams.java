package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Projection;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.EntityCache;
import com.leto.ware.util.Visibility;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Recolours entities and shows them through walls.
 *
 * <p>Reads the tick snapshot and a 120 ms line-of-sight cache: the old version
 * cast one world raycast per entity per frame, which is the most expensive
 * per-frame operation a render module can do.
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

    public boolean shouldDrawPlayers() {
        return enabled() && translucentModel.value() && targets.has(ChamsTarget.PLAYERS);
    }

    @Override
    public void onDisable() {
        Visibility.clear();
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!inGame() || !silhouette.value() || mc.player == null) {
            return;
        }
        for (Entity entity : EntityCache.entities()) {
            if (entity == mc.player || !shouldDraw(entity)) {
                continue;
            }
            Projection.Rect rect = Projection.bounds(entity.getBoundingBox());
            if (!rect.valid()) {
                rect = Projection.approx(entity.getBoundingBox(), entity.getHeight(), entity.getWidth());
            }
            if (!rect.valid() || rect.width() < 2 || rect.height() < 2) {
                continue;
            }
            int color = colorFor(Visibility.visible(entity));
            Render2D.rect(ctx, rect.x1(), rect.y1(), rect.width(), rect.height(), color);
        }
    }
}
