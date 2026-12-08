package com.leto.ware.gui;

import com.leto.ware.LetoWare;
import com.leto.ware.alts.AltManager;
import com.leto.ware.render.Render2D;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Offline account switcher. One column, one input line, three actions - the
 * same shape as the client's other panels so it does not feel bolted on.
 */
public class AltManagerScreen extends Screen {

    private static final float PANEL_W = 300f;
    private static final float ROW_H = 30f;
    private static final int ROWS = 7;

    private final Screen parent;
    private String input = "";
    private int selected = -1;

    public AltManagerScreen(Screen parent) {
        super(Text.literal("Accounts"));
        this.parent = parent;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private float panelH() {
        return 236f;
    }

    private float panelX() {
        return width / 2f - PANEL_W / 2f;
    }

    private float panelY() {
        return height / 2f - panelH() / 2f;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        Palette palette = LetoWare.get().themes().current();
        int accent = palette.accent();

        Render2D.rect(ctx, 0, 0, width, height, 0xFF050706);
        Render2D.rounded(ctx, width * 0.15f - 200, height * 0.2f - 120, 400, 240, 200,
                (accent & 0x00FFFFFF) | 0x0E000000);
        Render2D.rounded(ctx, width * 0.85f - 200, height * 0.8f - 120, 400, 240, 200,
                (accent & 0x00FFFFFF) | 0x08000000);

        float x = panelX();
        float y = panelY();
        Render2D.panel(ctx, x, y, PANEL_W, panelH(), 10);

        Render2D.text(ctx, "Accounts", x + 16, y + 14, 0xFFFFFFFF);
        Render2D.textRight(ctx, "all accounts in one place", x + PANEL_W - 16, y + 16,
                0xFF6E7A72);

        // input row
        float inputY = y + 38;
        Render2D.rounded(ctx, x + 16, inputY, PANEL_W - 32, 26, 6, 0xFF0E1310);
        Render2D.outline(ctx, x + 16, inputY, PANEL_W - 32, 26, 6, palette.alpha(accent, 80));
        String shown = input.isEmpty() ? "enter nickname..." : input;
        Render2D.text(ctx, shown, x + 26, inputY + 9, input.isEmpty() ? 0xFF55605A : 0xFFE4EAE6);
        Render2D.rounded(ctx, x + 26 + Render2D.textWidth(shown) + 1, inputY + 7, 1, 12, 0, accent);

        float listY = inputY + 34;
        List<String> names = AltManager.names();
        String active = AltManager.current();
        int first = Math.max(0, Math.min(selected - ROWS / 2, Math.max(0, names.size() - ROWS)));
        for (int i = 0; i < ROWS && first + i < names.size(); i++) {
            int index = first + i;
            String name = names.get(index);
            float rowY = listY + i * (ROW_H - 4);
            boolean hovered = Render2D.hovered(mouseX, mouseY, x + 16, rowY, PANEL_W - 32, ROW_H - 6);
            boolean chosen = index == selected;
            Render2D.rounded(ctx, x + 16, rowY, PANEL_W - 32, ROW_H - 6, 5,
                    chosen ? palette.accentSoft() : hovered ? 0xFF151B17 : 0xFF0E1310);
            Render2D.rounded(ctx, x + 24, rowY + 11, 4, 4, 2,
                    name.equalsIgnoreCase(active) ? accent : 0xFF3C4640);
            Render2D.text(ctx, name, x + 34, rowY + 8, 0xFFE4EAE6);
            if (name.equalsIgnoreCase(active)) {
                Render2D.textRight(ctx, "active", x + PANEL_W - 24, rowY + 8, accent);
            }
        }
        if (names.isEmpty()) {
            Render2D.text(ctx, "no accounts yet - type a nick below", x + 24, listY + 8, 0xFF55605A);
        }

        float actionsY = y + panelH() - 40;
        button(ctx, palette, "Login", x + 16, actionsY, 82, mouseX, mouseY);
        button(ctx, palette, "Add", x + 104, actionsY, 82, mouseX, mouseY);
        button(ctx, palette, "Delete", x + 192, actionsY, 92, mouseX, mouseY);

        back(ctx, palette, x + 16, y + panelH() - 40, mouseX, mouseY);
    }

    private void button(DrawContext ctx, Palette palette, String label,
                        float x, float y, float w, int mouseX, int mouseY) {
        boolean hovered = Render2D.hovered(mouseX, mouseY, x, y, w, 26);
        Render2D.rounded(ctx, x, y, w, 26, 6, hovered ? palette.accentSoft() : 0xFF101512);
        Render2D.outline(ctx, x, y, w, 26, 6,
                hovered ? palette.alpha(palette.accent(), 110) : 0x22FFFFFF);
        Render2D.textCentered(ctx, label, x + w / 2f, y + 9, hovered ? 0xFFFFFFFF : 0xFFD3DAD5);
    }

    private void back(DrawContext ctx, Palette palette, float x, float y, int mouseX, int mouseY) {
        boolean hovered = Render2D.hovered(mouseX, mouseY, x + PANEL_W - 32 - 60, y, 60, 26);
        Render2D.text(ctx, "Back", x + PANEL_W - 32 - Render2D.textWidth("Back"),
                y + 9, hovered ? palette.accent() : 0xFF6E7A72);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        float x = panelX();
        float y = panelY();
        float mx = (float) click.x();
        float my = (float) click.y();

        if (Render2D.hovered(mx, my, x + PANEL_W - 32 - 60, y + panelH() - 40, 60, 26)) {
            client.setScreen(parent);
            return true;
        }
        if (Render2D.hovered(mx, my, x + 16, y + panelH() - 40, 82, 26)) {
            List<String> names = AltManager.names();
            if (selected >= 0 && selected < names.size()) {
                AltManager.login(names.get(selected));
                client.setScreen(parent);
            }
            return true;
        }
        if (Render2D.hovered(mx, my, x + 104, y + panelH() - 40, 82, 26)) {
            AltManager.add(input);
            input = "";
            selected = AltManager.names().size() - 1;
            return true;
        }
        if (Render2D.hovered(mx, my, x + 192, y + panelH() - 40, 92, 26)) {
            List<String> names = AltManager.names();
            if (selected >= 0 && selected < names.size()) {
                AltManager.remove(names.get(selected));
                selected = Math.max(-1, Math.min(selected, names.size() - 1));
            }
            return true;
        }

        float listY = y + 72;
        List<String> names = AltManager.names();
        int first = Math.max(0, Math.min(selected - ROWS / 2, Math.max(0, names.size() - ROWS)));
        for (int i = 0; i < ROWS && first + i < names.size(); i++) {
            float rowY = listY + i * (ROW_H - 4);
            if (Render2D.hovered(mx, my, x + 16, rowY, PANEL_W - 32, ROW_H - 6)) {
                selected = first + i;
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean charTyped(CharInput input) {
        int cp = input.codepoint();
        if (cp >= 32 && cp < 127 && this.input.length() < 16) {
            this.input += (char) cp;
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!this.input.isEmpty()) {
                this.input = this.input.substring(0, this.input.length() - 1);
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            AltManager.add(this.input);
            this.input = "";
            selected = AltManager.names().size() - 1;
            return true;
        }
        return super.keyPressed(input);
    }
}
