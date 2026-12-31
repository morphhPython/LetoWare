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
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;

/** Screen-space item boxes with name, count and distance. */
public class ItemESP extends Module {

    private final NumberSetting range = number("Range", "Search radius.", 48.0, 4.0, 128.0, 1.0);
    private final NumberSetting scale = number("Scale", "Label scale.", 1.0, 0.5, 2.0, 0.05);
    private final NumberSetting fillAlpha = number("Fill alpha", "Box fill opacity percent.", 20, 0, 100, 1, "%");

    private final BoolSetting boxes = bool("Boxes", "Draw item boxes.", true);
    private final BoolSetting labels = bool("Labels", "Draw item names and counts.", true);
    private final BoolSetting onlyValuable = bool("Valuable only", "Skip junk items.", false);
    private final BoolSetting distance = bool("Distance", "Append distance.", true);

    public ItemESP() {
        super("ItemESP", "Highlights dropped items.", Category.RENDER);
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!inGame() || mc.player == null) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        double limitSq = range.value() * range.value();
        float s = scale.floatValue();
        int fillColor = (palette.accent() & 0x00FFFFFF) | ((int) (fillAlpha.value() / 100f * 255) << 24);
        int color = palette.accent();
        for (Entity entity : EntityCache.entities()) {
            if (!(entity instanceof ItemEntity item) || item.squaredDistanceTo(mc.player) > limitSq) {
                continue;
            }
            if (onlyValuable.value() && !valuable(item.getStack())) {
                continue;
            }
            Projection.Rect rect = Projection.bounds(item.getBoundingBox());
            if (!rect.valid()) {
                rect = Projection.approx(item.getBoundingBox(), 0.5f, 0.5f);
            }
            if (!rect.valid()) {
                continue;
            }
            if (boxes.value()) {
                Render2D.rect(ctx, rect.x1(), rect.y1(), rect.width(), rect.height(), fillColor);
                Render2D.rect(ctx, rect.x1(), rect.y1(), rect.width(), 1f, color);
                Render2D.rect(ctx, rect.x1(), rect.y2() - 1f, rect.width(), 1f, color);
                Render2D.rect(ctx, rect.x1(), rect.y1(), 1f, rect.height(), color);
                Render2D.rect(ctx, rect.x2() - 1f, rect.y1(), 1f, rect.height(), color);
            }
            if (labels.value()) {
                ItemStack stack = item.getStack();
                StringBuilder text = new StringBuilder(stack.getName().getString());
                if (stack.getCount() > 1) {
                    text.append(" x").append(stack.getCount());
                }
                if (distance.value()) {
                    text.append("  ").append((int) Math.round(Math.sqrt(item.squaredDistanceTo(mc.player)))).append('m');
                }
                String label = text.toString();
                Render2D.textScaledShadow(ctx, label,
                        rect.centerX() - Render2D.textWidth(label) * s / 2f,
                        rect.y1() - 11 * s, s, color);
            }
        }
    }

    private boolean valuable(ItemStack stack) {
        String name = stack.getName().getString().toLowerCase();
        return name.contains("diamond") || name.contains("netherite") || name.contains("emerald")
                || name.contains("gold") || name.contains("iron") || name.contains("ancient")
                || name.contains("totem") || name.contains("elytra") || name.contains("shulker");
    }
}
