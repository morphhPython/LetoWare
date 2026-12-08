package com.leto.ware.hud.widgets;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.render.Render2D;
import com.leto.ware.theme.Palette;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class CooldownList extends HudElement {

    public CooldownList() {
        super("Cooldowns", "Item cooldowns from the hotbar.", 0.50f, 0.015f);
    }

    private record Entry(String name, float progress) {
    }

    private List<Entry> cooldowns() {
        List<Entry> list = new ArrayList<>();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return list;
        }
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.isEmpty()) {
                continue;
            }
            float progress = mc.player.getItemCooldownManager().getCooldownProgress(stack, 0f);
            if (progress > 0.01f) {
                list.add(new Entry(stack.getName().getString(), progress));
            }
        }
        // Offhand too - totems and shields live there.
        ItemStack offhand = mc.player.getOffHandStack();
        if (!offhand.isEmpty()) {
            float progress = mc.player.getItemCooldownManager().getCooldownProgress(offhand, 0f);
            if (progress > 0.01f) {
                list.add(new Entry(offhand.getName().getString(), progress));
            }
        }
        return list;
    }

    @Override
    public float width(DrawContext ctx) {
        int max = 104;
        for (Entry entry : cooldowns()) {
            max = Math.max(max, Render2D.textWidth(entry.name()) + 50);
        }
        return max;
    }

    @Override
    public float height(DrawContext ctx) {
        return 20 + Math.max(1, cooldowns().size()) * 13;
    }

    @Override
    public void draw(DrawContext ctx, float tickDelta) {
        Palette palette = LetoWare.get().themes().current();
        float width = width(ctx);
        Render2D.rounded(ctx, 0, 0, width, height(ctx), 6, palette.alpha(palette.card(), 205));
        Render2D.text(ctx, "Cooldowns", 8, 6, palette.textDim());

        float y = 20;
        List<Entry> entries = cooldowns();
        if (entries.isEmpty()) {
            Render2D.text(ctx, "none", 8, y, palette.textMuted());
            return;
        }
        for (Entry entry : entries) {
            Render2D.text(ctx, entry.name(), 8, y, palette.text());
            Render2D.textRight(ctx, Math.round(entry.progress() * 100) + "%", width - 8, y, palette.accent());
            Render2D.rounded(ctx, 8, y + 10, (width - 16), 1.5f, 1, palette.alpha(palette.border(), 60));
            Render2D.rounded(ctx, 8, y + 10, (width - 16) * entry.progress(), 1.5f, 1, palette.accent());
            y += 13;
        }
    }
}
