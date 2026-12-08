package com.leto.ware.hud.widgets;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.render.Render2D;
import com.leto.ware.theme.Palette;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

public class ArmorHUD extends HudElement {

    public ArmorHUD() {
        super("Armor", "Armour pieces and durability below the crosshair.", 0.47f, 0.90f);
    }

    @Override
    public float width(DrawContext ctx) {
        return 76;
    }

    @Override
    public float height(DrawContext ctx) {
        return 20;
    }

    @Override
    public void draw(DrawContext ctx, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        Render2D.rounded(ctx, 0, 0, 76, 20, 5, palette.alpha(palette.card(), 190));

        float x = 6;
        for (int i = 3; i >= 0; i--) {
            ItemStack stack = mc.player.getEquippedStack(com.leto.ware.util.PlayerUtil.ARMOR_SLOTS[i]);
            if (stack.isEmpty()) {
                x += 16;
                continue;
            }
            ctx.drawItem(stack, (int) x, 0);
            if (stack.isDamageable() && stack.getMaxDamage() > 0) {
                float durability = 1f - (float) stack.getDamage() / stack.getMaxDamage();
                Render2D.rounded(ctx, x + 2, 17, 12, 1.5f, 1, palette.alpha(palette.border(), 60));
                Render2D.rounded(ctx, x + 2, 17, 12 * durability, 1.5f, 1,
                        durability > 0.3f ? palette.accent() : palette.danger());
            }
            x += 16;
        }
    }
}
