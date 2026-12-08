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
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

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
        if (!inGame()) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        for (ItemEntity item : collect()) {
            Projection.Rect rect = Projection.bounds(item.getBoundingBox());
            if (!rect.valid()) {
                rect = Projection.approx(item.getBoundingBox(), 0.5f, 0.5f);
            }
            if (!rect.valid()) {
                continue;
            }
            int color = palette.accent();
            if (boxes.value()) {
                int a = (int) (fillAlpha.value() / 100f * 255);
                Render2D.rect(ctx, rect.x1(), rect.y1(), rect.width(), rect.height(),
                        (color & 0x00FFFFFF) | (a << 24));
                Render2D.rect(ctx, rect.x1(), rect.y1(), rect.width(), 1f, color);
                Render2D.rect(ctx, rect.x1(), rect.y2() - 1f, rect.width(), 1f, color);
                Render2D.rect(ctx, rect.x1(), rect.y1(), 1f, rect.height(), color);
                Render2D.rect(ctx, rect.x2() - 1f, rect.y1(), 1f, rect.height(), color);
            }
            if (labels.value()) {
                ItemStack stack = item.getStack();
                String text = stack.getName().getString();
                if (stack.getCount() > 1) {
                    text += " x" + stack.getCount();
                }
                if (distance.value() && mc.player != null) {
                    text += String.format("  %.0fm", mc.player.distanceTo(item));
                }
                Render2D.textScaledShadow(ctx, text, rect.centerX() - Render2D.textWidth(text) * scale.floatValue() / 2f,
                        rect.y1() - 11 * scale.floatValue(), scale.floatValue(), color);
            }
        }
    }

    private List<ItemEntity> collect() {
        List<ItemEntity> out = new ArrayList<>();
        if (mc.world == null || mc.player == null) {
            return out;
        }
        for (net.minecraft.entity.Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof ItemEntity item)) {
                continue;
            }
            if (mc.player.distanceTo(item) > range.value()) {
                continue;
            }
            if (onlyValuable.value() && !valuable(item.getStack())) {
                continue;
            }
            out.add(item);
        }
        out.sort(Comparator.comparingDouble((ItemEntity e) -> mc.player.squaredDistanceTo(e)).reversed());
        return out;
    }

    private boolean valuable(ItemStack stack) {
        String name = stack.getName().getString().toLowerCase();
        return name.contains("diamond") || name.contains("netherite") || name.contains("emerald")
                || name.contains("gold") || name.contains("iron") || name.contains("ancient")
                || name.contains("totem") || name.contains("elytra") || name.contains("shulker");
    }
}
