package com.leto.ware.hud.widgets;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.render.Render2D;
import com.leto.ware.theme.Palette;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffectUtil;

import java.util.ArrayList;
import java.util.List;

public class EffectList extends HudElement {

    public EffectList() {
        super("Effects", "Active status effects with remaining time.", 0.30f, 0.015f);
    }

    private List<StatusEffectInstance> effects() {
        List<StatusEffectInstance> list = new ArrayList<>();
        if (MinecraftClient.getInstance().player != null) {
            list.addAll(MinecraftClient.getInstance().player.getStatusEffects());
        }
        return list;
    }

    @Override
    public float width(DrawContext ctx) {
        int max = 110;
        for (StatusEffectInstance effect : effects()) {
            max = Math.max(max, Render2D.textWidth(name(effect)) + 74);
        }
        return max;
    }

    @Override
    public float height(DrawContext ctx) {
        return 20 + effects().size() * 13;
    }

    private String name(StatusEffectInstance effect) {
        String raw = effect.getEffectType().value().getName().getString();
        return raw + (effect.getAmplifier() > 0 ? " " + (effect.getAmplifier() + 1) : "");
    }

    private String time(StatusEffectInstance effect) {
        if (effect.isInfinite()) {
            return "**:**";
        }
        int total = effect.getDuration() / 20;
        return String.format("%02d:%02d", total / 60, total % 60);
    }

    @Override
    public void draw(DrawContext ctx, float tickDelta) {
        Palette palette = LetoWare.get().themes().current();
        float width = width(ctx);
        Render2D.rounded(ctx, 0, 0, width, height(ctx), 6, palette.alpha(palette.card(), 205));
        Render2D.text(ctx, "Potions", 8, 6, palette.textDim());
        Render2D.textRight(ctx, String.valueOf(effects().size()), width - 8, 6, palette.textMuted());

        float y = 20;
        for (StatusEffectInstance effect : effects()) {
            int color = effect.getEffectType().value().getColor() | 0xFF000000;
            Render2D.rounded(ctx, 8, y + 2, 5, 5, 1, color);
            Render2D.text(ctx, name(effect), 18, y, palette.text());
            Render2D.textRight(ctx, time(effect), width - 8, y, palette.textDim());
            y += 13;
        }
    }
}
