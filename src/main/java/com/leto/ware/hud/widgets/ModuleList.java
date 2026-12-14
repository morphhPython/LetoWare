package com.leto.ware.hud.widgets;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render2D;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Enabled modules, right aligned.
 *
 * <p>The list is rebuilt four times a second, not three times per frame. The old
 * version called {@code active()} from width, height and draw, and each call
 * sorted every module and ran {@code textWidth} on each label - so a frame with
 * fifty modules did a hundred and fifty string sorts and several hundred font
 * measurements for a list that changes when a module toggles, not per frame.
 */
public class ModuleList extends HudElement {

    private static final long CACHE_MS = 150L;

    private record Row(String text, int width) {
    }

    private final List<Row> rows = new ArrayList<>();
    private long cachedAt;
    private float cachedWidth = 60f;

    public ModuleList() {
        super("ModuleList", "Enabled modules, right aligned.", 0.845f, 0.04f);
    }

    private void refresh() {
        long now = System.currentTimeMillis();
        if (now - cachedAt < CACHE_MS) {
            return;
        }
        cachedAt = now;

        List<Module> active = new ArrayList<>();
        for (Module module : LetoWare.get().modules().all()) {
            if (module.enabled()) {
                active.add(module);
            }
        }

        rows.clear();
        int max = 60;
        for (Module module : active) {
            String suffix = module.suffix();
            String text = suffix == null || suffix.isBlank() ? module.name() : module.name() + " " + suffix;
            int width = Render2D.textWidth(text);
            rows.add(new Row(text, width));
            max = Math.max(max, width + 14);
        }
        rows.sort(Comparator.comparingInt(Row::width).reversed());
        cachedWidth = max;
    }

    @Override
    public float width(DrawContext ctx) {
        refresh();
        return cachedWidth;
    }

    @Override
    public float height(DrawContext ctx) {
        refresh();
        return Math.max(8, rows.size() * 12 + 4);
    }

    @Override
    public void draw(DrawContext ctx, float tickDelta) {
        Palette palette = LetoWare.get().themes().current();
        refresh();
        float width = cachedWidth;
        float y = 0;
        for (Row row : rows) {
            // One sheet per row: the glass reads as a stack of small panes, which
            // is cheaper than one tall sheet with internal dividers and keeps the
            // accent rail attached to the row it belongs to.
            Render2D.glass(ctx, 0, y, width - 3, 10, 2, 0f);
            Render2D.gradientH(ctx, width - 5, y, 2.5f, 10,
                    palette.accent(), palette.alpha(palette.accent(), 120));
            Render2D.glow(ctx, width - 5, y, 2.5f, 10, 1, palette.accent(), 0.55f);
            Render2D.text(ctx, row.text(), 6, y + 1, palette.text());
            y += 12;
        }
    }
}
