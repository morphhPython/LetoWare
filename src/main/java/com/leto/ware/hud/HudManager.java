package com.leto.ware.hud;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render2D;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class HudManager {

    private static final class Notice {
        final String text;
        final boolean on;
        long born = System.currentTimeMillis();

        Notice(String text, boolean on) {
            this.text = text;
            this.on = on;
        }
    }

    private final List<HudElement> elements = new ArrayList<>();
    private final List<Notice> notices = new ArrayList<>();

    public void init() {
        elements.sort((a, b) -> a.name().compareTo(b.name()));
    }

    public void registerAll() {
        Elements.register(this);
    }

    public void add(HudElement element) {
        elements.add(element);
        LetoWare.get().modules().register(element);
    }

    public List<HudElement> elements() {
        return elements;
    }

    public void onModuleToggle(Module module, boolean on) {
        if (!(module instanceof HudElement)) {
            notices.add(new Notice(module.name(), on));
        }
        if (notices.size() > 6) {
            notices.remove(0);
        }
    }

    public void onTick() {
        LetoWare.get().config().tickAutoSave();
        long now = System.currentTimeMillis();
        notices.removeIf(n -> now - n.born > 2600L);
    }

    public void renderNotifications(DrawContext ctx) {
        Palette palette = LetoWare.get().themes().current();
        float screenW = ctx.getScaledWindowWidth();
        float baseY = ctx.getScaledWindowHeight() - 60f;
        long now = System.currentTimeMillis();

        for (int i = 0; i < notices.size(); i++) {
            Notice notice = notices.get(i);
            float age = (now - notice.born) / 2600f;
            float alpha = age > 0.75f ? 1f - (age - 0.75f) / 0.25f : 1f;
            float slide = Math.min(1f, age / 0.12f);
            float width = Render2D.textWidth(notice.text) + 44;
            float x = screenW - width - 8 + (1 - slide) * (width + 10);
            float y = baseY - i * 26;
            int tint = notice.on ? palette.accent() : palette.danger();

            // Glass sheet, then a fade veil so the tail of the animation still
            // reads as one surface instead of the sheet popping out.
            Render2D.glow(ctx, x, y, width, 20, 6, tint, 0.35f * alpha);
            Render2D.glass(ctx, x, y, width, 20, 6, 0.25f + 0.35f * alpha);
            if (alpha < 0.999f) {
                Render2D.rounded(ctx, x, y, width, 20, 6,
                        palette.alpha(palette.background(), (int) ((1f - alpha) * 220)));
            }
            Render2D.rounded(ctx, x + 1, y + 3, 2.5f, 14, 2,
                    palette.alpha(tint, (int) (255 * alpha)));
            Render2D.glow(ctx, x + 1, y + 3, 2.5f, 14, 2, tint, 0.5f * alpha);
            Render2D.text(ctx, notice.text, x + 12, y + 6,
                    palette.alpha(notice.on ? palette.text() : palette.textDim(), (int) (255 * alpha)));
            Render2D.text(ctx, notice.on ? "+" : "-", x + width - 14, y + 6,
                    palette.alpha(tint, (int) (255 * alpha)));
        }
    }

    public HudElement byName(String name) {
        for (HudElement element : elements) {
            if (element.name().equalsIgnoreCase(name)) {
                return element;
            }
        }
        return null;
    }
}
