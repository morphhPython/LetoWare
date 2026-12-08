package com.leto.ware.hud.widgets;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.Setting;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

public class KeybindList extends HudElement {

    public KeybindList() {
        super("KeybindList", "Every bound module and its key.", 0.012f, 0.30f);
    }

    private List<Module> bound() {
        List<Module> list = new ArrayList<>();
        for (Module module : LetoWare.get().modules().all()) {
            if (module.bind() != org.lwjgl.glfw.GLFW.GLFW_KEY_UNKNOWN) {
                list.add(module);
            }
        }
        return list;
    }

    @Override
    public float width(DrawContext ctx) {
        int max = 92;
        for (Module module : bound()) {
            max = Math.max(max, Render2D.textWidth(module.name()) + 48);
        }
        return max;
    }

    @Override
    public float height(DrawContext ctx) {
        return 20 + bound().size() * 13;
    }

    @Override
    public void draw(DrawContext ctx, float tickDelta) {
        Palette palette = LetoWare.get().themes().current();
        float width = width(ctx);
        Render2D.rounded(ctx, 0, 0, width, height(ctx), 6, palette.alpha(palette.card(), 205));
        Render2D.text(ctx, "Keybinds", 8, 6, palette.textDim());
        Render2D.textRight(ctx, String.valueOf(bound().size()), width - 8, 6, palette.textMuted());

        float y = 20;
        for (Module module : bound()) {
            boolean on = module.enabled();
            Render2D.text(ctx, module.name(), 8, y, on ? palette.text() : palette.textMuted());
            String key = Setting.keyName(module.bind());
            float keyWidth = Render2D.textWidth(key) + 10;
            Render2D.rounded(ctx, width - keyWidth - 8, y - 1, keyWidth, 11, 3,
                    on ? palette.accentSoft() : palette.alpha(palette.border(), 40));
            Render2D.text(ctx, key, width - keyWidth - 3, y, on ? palette.accent() : palette.textMuted());
            y += 13;
        }
    }
}
