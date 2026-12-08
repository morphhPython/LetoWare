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

public class ModuleList extends HudElement {

    public ModuleList() {
        super("ModuleList", "Enabled modules, right aligned.", 0.845f, 0.04f);
    }

    private List<Module> active() {
        List<Module> list = new ArrayList<>();
        for (Module module : LetoWare.get().modules().all()) {
            if (module.enabled() && (module.suffix().isEmpty() || !module.suffix().isBlank())) {
                list.add(module);
            }
        }
        list.sort(Comparator.comparingInt((Module m) -> -Render2D.textWidth(label(m))));
        return list;
    }

    private String label(Module module) {
        return module.suffix().isBlank() ? module.name() : module.name() + " " + module.suffix();
    }

    @Override
    public float width(DrawContext ctx) {
        int max = 60;
        for (Module module : active()) {
            max = Math.max(max, Render2D.textWidth(label(module)) + 14);
        }
        return max;
    }

    @Override
    public float height(DrawContext ctx) {
        return Math.max(8, active().size() * 12 + 4);
    }

    @Override
    public void draw(DrawContext ctx, float tickDelta) {
        Palette palette = LetoWare.get().themes().current();
        List<Module> list = active();
        float width = width(ctx);
        float y = 0;
        for (Module module : list) {
            String text = label(module);
            Render2D.rounded(ctx, width - 2, y, 2, 10, 1, palette.accent());
            Render2D.rounded(ctx, 0, y, width - 3, 10, 2, palette.alpha(palette.card(), 190));
            Render2D.text(ctx, text, 6, y + 1, palette.text());
            y += 12;
        }
    }
}
