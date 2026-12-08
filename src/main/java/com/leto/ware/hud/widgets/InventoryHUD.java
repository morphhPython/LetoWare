package com.leto.ware.hud.widgets;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.render.Render2D;
import com.leto.ware.theme.Palette;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

public class InventoryHUD extends HudElement {

    public InventoryHUD() {
        super("Inventory", "Inventory grid and armour durability.", 0.845f, 0.62f);
    }

    @Override
    public float width(DrawContext ctx) {
        return 162;
    }

    @Override
    public float height(DrawContext ctx) {
        return 62;
    }

    @Override
    public void draw(DrawContext ctx, float tickDelta) {
        Palette palette = LetoWare.get().themes().current();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return;
        }
        Render2D.rounded(ctx, 0, 0, 162, 62, 6, palette.alpha(palette.card(), 205));

        // armour column
        float ax = 6;
        for (int i = 3; i >= 0; i--) {
            ItemStack stack = mc.player.getEquippedStack(com.leto.ware.util.PlayerUtil.ARMOR_SLOTS[i]);
            if (stack.isEmpty()) {
                continue;
            }
            Render2D.rounded(ctx, ax, 6, 14, 14, 3, palette.alpha(palette.border(), 40));
            ctx.drawItem(stack, (int) ax - 2, (int) 4);
            float durability = stack.isDamageable() && stack.getMaxDamage() > 0
                    ? 1f - (float) stack.getDamage() / stack.getMaxDamage() : 1f;
            Render2D.rounded(ctx, ax, 20, 14, 1.5f, 1, palette.alpha(palette.border(), 60));
            Render2D.rounded(ctx, ax, 20, 14 * durability, 1.5f, 1,
                    durability > 0.35f ? palette.accent() : palette.danger());
            ax += 17;
        }

        // inventory grid 9x3
        float gx = 6;
        float gy = 26;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int slot = 9 + row * 9 + col;
                ItemStack stack = mc.player.getInventory().getStack(slot);
                float x = gx + col * 16;
                float y = gy + row * 12;
                Render2D.rounded(ctx, x, y, 14, 11, 2, palette.alpha(palette.border(), 26));
                if (!stack.isEmpty()) {
                    ctx.drawItem(stack, (int) x - 2, (int) y - 4);
                }
            }
        }
    }
}
