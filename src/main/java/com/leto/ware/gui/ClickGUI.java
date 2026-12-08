package com.leto.ware.gui;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.modules.render.BowSkin;
import com.leto.ware.modules.render.SwordSkin;
import com.leto.ware.modules.render.TotemSkin;
import com.leto.ware.radio.RadioManager;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.KeySetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.setting.Setting;
import com.leto.ware.theme.Palette;
import com.leto.ware.util.SkinPack;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ClickGUI extends Screen {

    public static final int HEADER_HEIGHT = 44;
    public static final int SIDEBAR_WIDTH = 134;
    private static final int CARD_HEIGHT = 48;
    private static final int ROW_HEIGHT = 30;

    private static String lastCategory = "Combat";

    private String selected = lastCategory;
    private String search = "";
    private boolean searchFocused;
    private float scroll;
    private float targetScroll;
    private float openProgress;

    private float panelX;
    private float panelY;
    private float panelW;
    private float panelH;

    private final List<Card> cards = new ArrayList<>();
    private final List<SettingRow> rows = new ArrayList<>();

    private Setting capturing;
    private Module capturingBind;
    private boolean draggingSlider;
    private SettingRow draggingRow;
    private Module expanded;

    private String newConfig = "";
    private boolean configFieldFocused;
    private float themeSwatchY;
    private float themeResetY;
    private float configCreateY;

    private boolean draggingRadio;
    private float radioVolumeX;
    private float radioVolumeY;
    private float radioVolumeW;
    private float radioPauseY;

    /** Skins tab: which weapon class is on screen, plus the last frame's grid. */
    private String skinPage = "Knives";
    private final List<SkinCell> skinCells = new ArrayList<>();

    /** Accent swatches offered under Themes; the client repaints live on click. */
    private static final int[] ACCENTS = {
            0x2FD97A, 0x1E8F52, 0x2FA8D9, 0x6E7BFF, 0xA463F3, 0xE0433F, 0xE8A33D, 0xD7E3EC
    };

    public ClickGUI() {
        super(Text.literal("LetoWare"));
    }

    public static void open() {
        var mc = LetoWare.mc();
        // The panel walks live modules and world state; opening it on the title
        // screen with no player attached used to take the render thread down.
        if (mc == null || mc.player == null) {
            return;
        }
        mc.setScreen(LetoWare.get().modules().clickGui);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ------------------------------------------------------------------ layout

    private void layout() {
        panelW = Math.min(578, width - 40);
        panelH = Math.min(408, height - 40);
        panelX = (width - panelW) / 2f;
        panelY = (height - panelH) / 2f;
    }

    private List<Module> visibleModules() {
        List<Module> out = new ArrayList<>();
        boolean all = selected.equals("All") || selected.equals("Search") || selected.equals("Favourites");
        for (Module module : LetoWare.get().modules().all()) {
            if (selected.equals("Favourites")) {
                if (!module.favourite()) {
                    continue;
                }
            } else if (selected.equals("Search")) {
                if (!matches(module)) {
                    continue;
                }
            } else if (!all && !module.category().label().equals(selected)) {
                continue;
            }
            out.add(module);
        }
        return out;
    }

    private boolean matches(Module module) {
        if (search.isBlank()) {
            return true;
        }
        String needle = search.toLowerCase(Locale.ROOT);
        return module.name().toLowerCase(Locale.ROOT).contains(needle)
                || module.description().toLowerCase(Locale.ROOT).contains(needle)
                || module.category().label().toLowerCase(Locale.ROOT).contains(needle);
    }

    private float contentX() {
        return panelX + SIDEBAR_WIDTH;
    }

    private float contentY() {
        return panelY + HEADER_HEIGHT;
    }

    private float contentW() {
        return panelW - SIDEBAR_WIDTH;
    }

    private float contentH() {
        return panelH - HEADER_HEIGHT;
    }

    private float columnWidth() {
        return (contentW() - 26) / 2f;
    }

    // ------------------------------------------------------------------ render

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        layout();
        openProgress = Math.min(1f, openProgress + delta * 0.14f);
        Palette palette = LetoWare.get().themes().current();

        // backdrop
        Render2D.rect(ctx, 0, 0, width, height, 0x99000000);
        Render2D.gradientV(ctx, 0, 0, width, height, 0x66000000, 0xAA000000);

        float scale = 0.94f + 0.06f * ease(openProgress);
        var matrices = ctx.getMatrices();
        matrices.pushMatrix();
        matrices.translate(panelX + panelW / 2f, panelY + panelH / 2f);
        matrices.scale(scale, scale);
        matrices.translate(-(panelX + panelW / 2f), -(panelY + panelH / 2f));

        drawPanel(ctx, palette);
        drawSidebar(ctx, palette, mouseX, mouseY);
        drawHeader(ctx, palette, mouseX, mouseY);
        drawContent(ctx, palette, mouseX, mouseY);
        drawFooter(ctx, palette);

        matrices.popMatrix();

        if (capturing != null || capturingBind != null) {
            String hint = capturingBind != null
                    ? "press a key to bind  -  backspace clears"
                    : "press a key to bind  -  esc clears";
            Render2D.textCentered(ctx, hint, panelX + panelW / 2f,
                    panelY + panelH - 14, palette.textDim());
        }
        super.render(ctx, mouseX, mouseY, delta);
    }

    private float ease(float t) {
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    private void drawPanel(DrawContext ctx, Palette palette) {
        Render2D.shadow(ctx, panelX, panelY, panelW, panelH, 12, 90);
        Render2D.rounded(ctx, panelX, panelY, panelW, panelH, 12, palette.panel());
        Render2D.rounded(ctx, panelX, panelY, panelW, 1, 1, palette.border());
        // sidebar tint
        Render2D.rounded(ctx, panelX, panelY, SIDEBAR_WIDTH, panelH, 12, palette.alpha(palette.card(), 140));
        Render2D.rounded(ctx, panelX + SIDEBAR_WIDTH - 1, panelY + 12, 1, panelH - 24, 0,
                palette.alpha(palette.border(), 30));
    }

    private void drawSidebar(DrawContext ctx, Palette palette, int mouseX, int mouseY) {
        float x = panelX + 14;
        float y = panelY + 16;

        // logo mark
        Render2D.rounded(ctx, x, y, 22, 22, 6, palette.accent());
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x + 4, y + 3);
        Render2D.textScaled(ctx, "L", 3, 2, 2f, palette.alpha(palette.background(), 255));
        ctx.getMatrices().popMatrix();
        Render2D.text(ctx, "leto", x + 29, y + 4, palette.text());
        Render2D.text(ctx, "ware", x + 29 + Render2D.textWidth("leto"), y + 4, palette.accent());
        Render2D.text(ctx, "1.21.11", x + 29, y + 13, palette.textMuted());
        Render2D.text(ctx, "v" + LetoWare.VERSION, x + 29 + Render2D.textWidth("1.21.11  "),
                y + 13, palette.accent());

        float cy = y + 38;
        Render2D.label(ctx, "general", x, cy, palette.textMuted());
        cy += 14;

        for (String entry : new String[]{"All", "Favourites", "Combat", "Movement", "Render", "Skins", "Player", "World", "HUD", "Misc", "Exploit", "Radio"}) {
            boolean active = selected.equals(entry);
            boolean hover = Render2D.hovered(mouseX, mouseY, x, cy, SIDEBAR_WIDTH - 24, 19);
            if (active) {
                Render2D.rounded(ctx, x, cy, SIDEBAR_WIDTH - 24, 19, 6, palette.accentSoft());
                Render2D.rounded(ctx, x, cy + 4, 2, 11, 1, palette.accent());
            } else if (hover) {
                Render2D.rounded(ctx, x, cy, SIDEBAR_WIDTH - 24, 19, 6, palette.alpha(palette.cardHover(), 190));
            }
            Render2D.text(ctx, entry, x + 12, cy + 5, active ? palette.text() : palette.textDim());
            cy += 21;
        }

        // bottom: theme + account
        float by = panelY + panelH - 62;
        Render2D.rounded(ctx, x, by, SIDEBAR_WIDTH - 24, 22, 6, palette.alpha(palette.card(), 210));
        Render2D.rounded(ctx, x + 7, by + 8, 6, 6, 2, palette.accent());
        Render2D.text(ctx, "Themes", x + 19, by + 7, palette.text());
        Render2D.textRight(ctx, LetoWare.get().themes().current().name(), x + SIDEBAR_WIDTH - 30, by + 7,
                palette.textMuted());

        Render2D.rounded(ctx, x, by + 26, SIDEBAR_WIDTH - 24, 26, 6, palette.alpha(palette.card(), 210));
        Render2D.rounded(ctx, x + 5, by + 30, 18, 18, 5, palette.accentSoft());
        Render2D.text(ctx, "you", x + 9, by + 35, palette.accent());
        Render2D.text(ctx, com.leto.ware.modules.misc.NameProtect.replace(LetoWare.mc().getSession().getUsername()), x + 29, by + 30, palette.text());
        Render2D.text(ctx, "licence active", x + 29, by + 39, palette.textMuted());
    }

    private void drawHeader(DrawContext ctx, Palette palette, int mouseX, int mouseY) {
        float x = contentX() + 14;
        float y = panelY + 12;
        float searchW = contentW() - 60;

        Render2D.rounded(ctx, x, y, searchW, 22, 6,
                searchFocused ? palette.alpha(palette.cardHover(), 240) : palette.alpha(palette.card(), 200));
        Render2D.rounded(ctx, x + 8, y + 8, 6, 6, 3, searchFocused ? palette.accent() : palette.textMuted());
        String shown = search.isEmpty() && !searchFocused ? "Search something..." : search;
        Render2D.text(ctx, shown, x + 22, y + 7,
                search.isEmpty() ? palette.textMuted() : palette.text());
        if (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0) {
            Render2D.rect(ctx, x + 22 + Render2D.textWidth(search), y + 7, 1, 9, palette.accent());
        }

        float closeX = x + searchW + 8;
        boolean closeHover = Render2D.hovered(mouseX, mouseY, closeX, y, 22, 22);
        Render2D.rounded(ctx, closeX, y, 22, 22, 6,
                closeHover ? palette.alpha(palette.danger(), 60) : palette.alpha(palette.card(), 200));
        Render2D.textCentered(ctx, "x", closeX + 11, y + 7, closeHover ? palette.danger() : palette.textDim());
    }

    // ------------------------------------------------------------------ content

    private void drawContent(DrawContext ctx, Palette palette, int mouseX, int mouseY) {
        cards.clear();
        rows.clear();

        if (selected.equals("Themes")) {
            drawThemes(ctx, palette, mouseX, mouseY);
            return;
        }
        if (selected.equals("Configs")) {
            drawConfigs(ctx, palette, mouseX, mouseY);
            return;
        }
        if (selected.equals("Radio")) {
            drawRadio(ctx, palette, mouseX, mouseY);
            return;
        }
        if (selected.equals("Skins")) {
            drawSkins(ctx, palette, mouseX, mouseY);
            return;
        }

        float headerPad = 0;

        float cx = contentX() + 12;
        float cy = contentY() + 8 + headerPad;
        float colW = columnWidth();
        float available = contentH() - 16 - headerPad;

        scroll += (targetScroll - scroll) * 0.25f;
        float offset = scroll;

        Render2D.scissor(ctx, cx - 4, cy, contentW() - 12, available);

        float[] heights = new float[2];
        float startY = cy - offset;

        for (Module module : visibleModules()) {
            int column = heights[0] <= heights[1] ? 0 : 1;
            float x = cx + column * (colW + 12);
            float y = startY + heights[column];

            float cardHeight = CARD_HEIGHT + (expanded == module ? expandedHeight(module) : 0);
            boolean hover = Render2D.hovered(mouseX, mouseY, x, y, colW, CARD_HEIGHT)
                    && mouseY > cy && mouseY < cy + available;
            drawCard(ctx, palette, module, x, y, colW, cardHeight, hover, mouseX, mouseY);
            cards.add(new Card(module, x, y, colW, cardHeight));

            heights[column] += cardHeight + 10;
        }

        Render2D.unscissor(ctx);

        float total = Math.max(heights[0], heights[1]);
        maxScroll = Math.max(0, total - available + 10);
        targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
        scroll = Math.max(0, Math.min(maxScroll, scroll));

        if (visibleModules().isEmpty()) {
            Render2D.textCentered(ctx, "nothing here", cx + contentW() / 2f - 12, cy + 40, palette.textMuted());
        }
    }

    private float maxScroll;

    // ------------------------------------------------------------------ skins

    /**
     * Visual skin picker. Every preset is a card with its real texture drawn on
     * it, so the choice is made the way it is made in CS: look at the thing,
     * click the thing. The first card on each page turns the skin off.
     */
    private void drawSkins(DrawContext ctx, Palette palette, int mouseX, int mouseY) {
        skinCells.clear();
        float x = contentX() + 14;
        float y = contentY() + 10;

        String[] pages = {"Knives", "Bows", "Totems"};
        float cursor = x;
        for (String page : pages) {
            float w = Render2D.textWidth(page) + 22;
            boolean active = skinPage.equals(page);
            boolean hover = Render2D.hovered(mouseX, mouseY, cursor, y, w, 20);
            Render2D.rounded(ctx, cursor, y, w, 20, 6, active ? palette.accentSoft()
                    : hover ? palette.alpha(palette.cardHover(), 220) : palette.alpha(palette.card(), 170));
            Render2D.text(ctx, page, cursor + 11, y + 6, active ? palette.text() : palette.textDim());
            cursor += w + 6;
        }
        Render2D.textRight(ctx, currentSkin().toLowerCase(Locale.ROOT),
                contentX() + contentW() - 16, y + 6, palette.accent());

        List<SkinOption> options = skinOptions();
        float gap = 8;
        float cardW = (contentW() - 28 - gap * 2) / 3f;
        float cardH = 86;
        float gridY = y + 28;

        for (int i = 0; i < options.size(); i++) {
            SkinOption option = options.get(i);
            float cx = x + (i % 3) * (cardW + gap);
            float cy = gridY + (i / 3) * (cardH + gap);
            boolean hover = Render2D.hovered(mouseX, mouseY, cx, cy, cardW, cardH);

            Render2D.rounded(ctx, cx, cy, cardW, cardH, 8,
                    option.selected() ? palette.accent() : palette.alpha(palette.card(), 180));
            Render2D.rounded(ctx, cx + 1, cy + 1, cardW - 2, cardH - 2, 7,
                    hover ? palette.alpha(palette.cardHover(), 240) : palette.alpha(palette.card(), 210));

            float preview = 46;
            float px = cx + (cardW - preview) / 2f;
            float py = cy + 10;
            if (option.art() != null) {
                SkinPreview.draw(ctx, option.group() + "/" + option.key(), option.art(), px, py, preview);
            } else {
                Render2D.border(ctx, px, py, preview, preview, 1, palette.alpha(palette.border(), 150));
                Render2D.textCentered(ctx, option.note(), cx + cardW / 2f, py + preview / 2f - 4,
                        palette.textMuted());
            }
            Render2D.textCentered(ctx, option.label(), cx + cardW / 2f, cy + cardH - 18,
                    option.selected() ? palette.accent() : palette.text());

            skinCells.add(new SkinCell(i, cx, cy, cardW, cardH));
        }

        Render2D.text(ctx, "images: " + trimText(
                        com.leto.ware.config.ConfigManager.home().resolve("skins").toString(),
                        contentW() - 70),
                x, contentY() + contentH() - 16, palette.textMuted());
    }

    private List<SkinOption> skinOptions() {
        List<SkinOption> out = new ArrayList<>();
        if (skinPage.equals("Bows")) {
            BowSkin module = LetoWare.get().modules().get(BowSkin.class);
            for (SkinPack.Bow value : SkinPack.Bow.values()) {
                out.add(new SkinOption("Bows", skinLabel(value), SkinPack.artKey(value),
                        SkinPack.previewBow(value), module.setting().get() == value, "no png"));
            }
        } else if (skinPage.equals("Totems")) {
            TotemSkin module = LetoWare.get().modules().get(TotemSkin.class);
            for (SkinPack.Totem value : SkinPack.Totem.values()) {
                out.add(new SkinOption("Totems", skinLabel(value), SkinPack.artKey(value),
                        SkinPack.previewTotem(value), module.setting().get() == value, "no png"));
            }
        } else {
            SwordSkin module = LetoWare.get().modules().get(SwordSkin.class);
            for (SkinPack.Sword value : SkinPack.Sword.values()) {
                out.add(new SkinOption("Knives", skinLabel(value), SkinPack.artKey(value),
                        SkinPack.previewSword(value), module.setting().get() == value, "no png"));
            }
        }
        return out;
    }

    private String currentSkin() {
        return switch (skinPage) {
            case "Bows" -> LetoWare.get().modules().get(BowSkin.class).setting().displayValue();
            case "Totems" -> LetoWare.get().modules().get(TotemSkin.class).setting().displayValue();
            default -> LetoWare.get().modules().get(SwordSkin.class).setting().displayValue();
        };
    }

    private void applySkin(int index) {
        switch (skinPage) {
            case "Bows" -> {
                SkinPack.Bow[] values = SkinPack.Bow.values();
                if (index >= 0 && index < values.length) {
                    LetoWare.get().modules().get(BowSkin.class).choose(values[index]);
                }
            }
            case "Totems" -> {
                SkinPack.Totem[] values = SkinPack.Totem.values();
                if (index >= 0 && index < values.length) {
                    LetoWare.get().modules().get(TotemSkin.class).choose(values[index]);
                }
            }
            default -> {
                SkinPack.Sword[] values = SkinPack.Sword.values();
                if (index >= 0 && index < values.length) {
                    LetoWare.get().modules().get(SwordSkin.class).choose(values[index]);
                }
            }
        }
    }

    private static String skinLabel(Enum<?> value) {
        if (value.name().equals("NONE")) {
            return "Off";
        }
        String raw = value.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
    }

    private void drawCard(DrawContext ctx, Palette palette, Module module, float x, float y, float w,
                          float h, boolean hover, int mouseX, int mouseY) {
        boolean on = module.enabled();
        Render2D.rounded(ctx, x, y, w, h, 8, on ? palette.alpha(palette.cardHover(), 235) : palette.alpha(palette.card(), 180));
        if (on) {
            Render2D.rounded(ctx, x + 1, y + 1, w - 2, h - 2, 7, palette.accentSoft());
            Render2D.rounded(ctx, x, y, 2, h, 1, palette.accent());
        }
        if (hover) {
            Render2D.rounded(ctx, x, y, w, h, 8, palette.alpha(0xFFFFFF, 6));
        }

        Render2D.text(ctx, module.name(), x + 12, y + 8, palette.text());
        Render2D.text(ctx, module.description(), x + 12, y + 19, palette.textMuted());

        // The suffix is live state (target name, mode, speed). Give it the right
        // side of the card so it never collides with the name, and clip it short.
        // A suffix touching world state can throw on the very first frame - the
        // panel drops the text instead of taking the render thread with it.
        String live;
        try {
            live = module.suffix();
        } catch (RuntimeException ignored) {
            live = "";
        }
        if (!live.isBlank()) {
            String suffix = live;
            int max = (int) (w - 70 - Render2D.textWidth(module.name()));
            if (Render2D.textWidth(suffix) > max) {
                suffix = trim(suffix, Math.max(12, max));
            }
            Render2D.textRight(ctx, suffix, x + w - 46, y + 8, palette.accent());
        }

        // favourite: filled square when pinned, empty outline when not
        boolean starHover = Render2D.hovered(mouseX, mouseY, x + w - 44, y + 6, 14, 14);
        if (module.favourite()) {
            Render2D.rounded(ctx, x + w - 39, y + 10, 6, 6, 2, palette.accent());
        } else {
            Render2D.rounded(ctx, x + w - 39, y + 10, 6, 6, 2,
                    starHover ? palette.alpha(palette.text(), 160) : palette.alpha(palette.border(), 60));
        }

        // settings gear
        boolean gearHover = Render2D.hovered(mouseX, mouseY, x + w - 24, y + 6, 15, 15);
        Render2D.rounded(ctx, x + w - 24, y + 6, 15, 15, 4,
                expanded == module ? palette.accentSoft() : palette.alpha(palette.border(), gearHover ? 40 : 20));
        Render2D.text(ctx, expanded == module ? "-" : "+", x + w - 19, y + 8,
                expanded == module ? palette.accent() : palette.textDim());

        // bind pill: every module has one, including the ones with no settings
        boolean bindHover = Render2D.hovered(mouseX, mouseY, x + 10, y + 30, w - 60, 13);
        String bindLabel = capturingBind == module
                ? "press a key..."
                : "bind " + Setting.keyName(module.bind());
        Render2D.rounded(ctx, x + 10, y + 30, Math.min(w - 60, Render2D.textWidth(bindLabel) + 12), 13, 4,
                bindHover ? palette.alpha(palette.border(), 45) : palette.alpha(palette.border(), 18));
        Render2D.text(ctx, bindLabel, x + 16, y + 32,
                capturingBind == module ? palette.accent() : palette.textMuted());

        if (expanded == module) {
            float ry = y + CARD_HEIGHT;
            for (Setting<?> setting : module.settings()) {
                if (!setting.visible()) {
                    continue;
                }
                float rowH = rowHeight(setting);
                drawSettingRow(ctx, palette, setting, x, ry, w, rowH, mouseX, mouseY);
                rows.add(new SettingRow(setting, x, ry, w - 16, rowH));
                ry += rowH;
            }
        }
    }

    /** Hard cut with an ellipsis - the vanilla font has no growable text node. */
    private String trim(String text, int maxWidth) {
        StringBuilder out = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (Render2D.textWidth(out + String.valueOf(c) + "..") > maxWidth) {
                break;
            }
            out.append(c);
        }
        return out + "..";
    }

    private float expandedHeight(Module module) {
        float total = 0;
        for (Setting<?> setting : module.settings()) {
            if (setting.visible()) {
                total += rowHeight(setting);
            }
        }
        return total + 4;
    }

    private float rowHeight(Setting<?> setting) {
        if (setting instanceof MultiSetting<?> multi) {
            return 26 + (int) Math.ceil(multi.constants().length / 2f) * 14;
        }
        if (setting instanceof NumberSetting) {
            return ROW_HEIGHT + 6;
        }
        if (setting instanceof KeySetting) {
            return 26;
        }
        return ROW_HEIGHT;
    }

    private void drawSettingRow(DrawContext ctx, Palette palette, Setting<?> setting, float x, float y,
                                float w, float h, int mouseX, int mouseY) {
        boolean hover = Render2D.hovered(mouseX, mouseY, x, y, w, h);
        if (hover) {
            Render2D.rounded(ctx, x + 6, y, w - 12, h, 5, palette.alpha(0xFFFFFF, 5));
        }
        Render2D.text(ctx, setting.name(), x + 12, y + 5, palette.text());
        Render2D.text(ctx, setting.description(), x + 12, y + 15, palette.textMuted());

        float controlRight = x + w - 12;

        if (setting instanceof BoolSetting bool) {
            Render2D.rounded(ctx, controlRight - 18, y + 8, 18, 10, 5,
                    bool.value() ? palette.accent() : palette.alpha(palette.border(), 45));
            Render2D.rounded(ctx, controlRight - 18 + (bool.value() ? 9 : 1), y + 9, 8, 8, 4,
                    bool.value() ? palette.alpha(palette.background(), 255) : palette.textMuted());
        } else if (setting instanceof NumberSetting number) {
            float barX = x + 12;
            float barW = w - 24;
            float barY = y + 26;
            Render2D.rounded(ctx, barX, barY, barW, 4, 2, palette.alpha(palette.border(), 45));
            float fill = (float) number.fraction();
            Render2D.rounded(ctx, barX, barY, barW * fill, 4, 2, palette.accent());
            Render2D.rounded(ctx, barX + barW * fill - 3, barY - 2, 6, 8, 3, palette.text());
            Render2D.textRight(ctx, number.displayValue(), controlRight, y + 5, palette.accent());
        } else if (setting instanceof EnumSetting<?> mode) {
            Render2D.rounded(ctx, controlRight - 92, y + 5, 92, 16, 4, palette.alpha(palette.border(), 25));
            Render2D.textRight(ctx, "<", controlRight - 86, y + 9, palette.textMuted());
            Render2D.textCentered(ctx, mode.displayValue(), controlRight - 44, y + 9, palette.text());
            Render2D.text(ctx, ">", controlRight - 12, y + 9, palette.textMuted());
        } else if (setting instanceof MultiSetting<?> multi) {
            float chipY = y + 24;
            float chipX = x + 12;
            for (Object constant : multi.constants()) {
                @SuppressWarnings("unchecked")
                Enum<?> e = (Enum<?>) constant;
                String label = e.name().charAt(0) + e.name().substring(1).toLowerCase(Locale.ROOT).replace('_', ' ');
                float chipW = Render2D.textWidth(label) + 14;
                boolean active = multi.get().contains(e);
                Render2D.rounded(ctx, chipX, chipY, chipW, 12, 3,
                        active ? palette.accentSoft() : palette.alpha(palette.border(), 25));
                Render2D.text(ctx, label, chipX + 7, chipY + 2, active ? palette.accent() : palette.textMuted());
                chipX += chipW + 4;
                if (chipX > x + w - 60) {
                    chipX = x + 12;
                    chipY += 14;
                }
            }
        } else if (setting instanceof KeySetting key) {
            String label = key.displayValue();
            float pillW = Render2D.textWidth(label) + 16;
            Render2D.rounded(ctx, controlRight - pillW, y + 5, pillW, 14, 4,
                    key.listening() ? palette.accentSoft() : palette.alpha(palette.border(), 30));
            Render2D.text(ctx, label, controlRight - pillW + 8, y + 8,
                    key.listening() ? palette.accent() : palette.textDim());
        } else if (setting instanceof ColorSetting color) {
            Render2D.rounded(ctx, controlRight - 16, y + 6, 16, 10, 3, color.argb());
        }
    }

    // ------------------------------------------------------------------ themes

    private void drawThemes(DrawContext ctx, Palette palette, int mouseX, int mouseY) {
        float x = contentX() + 14;
        float y = contentY() + 10;
        Render2D.label(ctx, "palettes", x, y, palette.textMuted());
        y += 22;

        int col = 0;
        for (Palette preset : LetoWare.get().themes().presets()) {
            boolean active = LetoWare.get().themes().current().name().equals(preset.name());
            float cx = x + col * 122;
            boolean hover = Render2D.hovered(mouseX, mouseY, cx, y, 114, 40);
            Render2D.rounded(ctx, cx, y, 114, 40, 7, palette.alpha(palette.card(), hover ? 235 : 190));
            Render2D.rounded(ctx, cx + 8, y + 8, 10, 10, 3, preset.accent());
            Render2D.text(ctx, preset.name(), cx + 24, y + 8, active ? palette.text() : palette.textDim());
            Render2D.rounded(ctx, cx + 8, y + 24, 98, 6, 3, palette.alpha(0x0A0F0D, 255));
            Render2D.rounded(ctx, cx + 8, y + 24, 60, 6, 3, preset.accent());
            if (active) {
                Render2D.rounded(ctx, cx, y, 2, 40, 1, palette.accent());
            }
            col++;
            if (col >= 3) {
                col = 0;
                y += 48;
            }
        }

        y += 14;
        Render2D.label(ctx, "custom accent", x, y, palette.textMuted());
        y += 16;
        themeSwatchY = y;
        Render2D.text(ctx, "click a swatch", x + 8 * 26 + 6, y + 3, palette.textMuted());
        for (int i = 0; i < ACCENTS.length; i++) {
            float sx = x + i * 24;
            boolean hover = Render2D.hovered(mouseX, mouseY, sx, y, 18, 18);
            int accent = ACCENTS[i] | 0xFF000000;
            Render2D.rounded(ctx, sx, y, 18, 18, 5, accent);
            if (hover) {
                Render2D.rounded(ctx, sx - 1, y - 1, 20, 20, 6, palette.alpha(palette.text(), 40));
                Render2D.rounded(ctx, sx, y, 18, 18, 5, accent);
            }
            boolean picked = LetoWare.get().themes().customAccent()
                    && LetoWare.get().themes().accentOverride() == accent;
            if (picked) {
                Render2D.rounded(ctx, sx + 5, y + 5, 8, 8, 4, palette.alpha(0x000000, 200));
            }
        }

        y += 26;
        themeResetY = y;
        boolean resetHover = Render2D.hovered(mouseX, mouseY, x, y, 96, 18);
        Render2D.rounded(ctx, x, y, 96, 18, 5,
                resetHover ? palette.alpha(palette.danger(), 50) : palette.alpha(palette.card(), 190));
        Render2D.text(ctx, "reset accent", x + 12, y + 5, resetHover ? palette.danger() : palette.textDim());
    }

    // ------------------------------------------------------------------ configs

    private void drawConfigs(DrawContext ctx, Palette palette, int mouseX, int mouseY) {
        float x = contentX() + 14;
        float y = contentY() + 10;
        Render2D.label(ctx, "configs", x, y, palette.textMuted());
        y += 18;
        configCreateY = y;

        // create row
        Render2D.rounded(ctx, x, y, contentW() - 130, 22, 6,
                palette.alpha(palette.card(), configFieldFocused ? 240 : 190));
        String shown = newConfig.isEmpty() && !configFieldFocused ? "new config name" : newConfig;
        Render2D.text(ctx, shown, x + 10, y + 7,
                newConfig.isEmpty() ? palette.textMuted() : palette.text());
        if (configFieldFocused && (System.currentTimeMillis() / 500) % 2 == 0) {
            Render2D.rect(ctx, x + 10 + Render2D.textWidth(newConfig), y + 7, 1, 9, palette.accent());
        }
        boolean createHover = Render2D.hovered(mouseX, mouseY, x + contentW() - 122, y, 74, 22);
        Render2D.rounded(ctx, x + contentW() - 122, y, 74, 22, 6,
                createHover ? palette.accent() : palette.alpha(palette.accentSoft(), 255));
        Render2D.textCentered(ctx, "create", x + contentW() - 85, y + 7,
                createHover ? palette.alpha(palette.background(), 255) : palette.accent());
        boolean saveHover = Render2D.hovered(mouseX, mouseY, x + contentW() - 42, y, 42, 22);
        Render2D.rounded(ctx, x + contentW() - 42, y, 42, 22, 6,
                saveHover ? palette.alpha(palette.cardHover(), 240) : palette.alpha(palette.card(), 190));
        Render2D.textCentered(ctx, "save", x + contentW() - 21, y + 7, palette.textDim());
        y += 30;

        for (String name : new ArrayList<>(LetoWare.get().config().names())) {
            boolean active = name.equals(LetoWare.get().config().active());
            Render2D.rounded(ctx, x, y, contentW() - 28, 24, 6, palette.alpha(palette.card(), active ? 235 : 175));
            Render2D.rounded(ctx, x + 8, y + 9, 6, 6, 2, active ? palette.accent() : palette.alpha(palette.border(), 60));
            Render2D.text(ctx, name, x + 22, y + 8, palette.text());
            Render2D.textRight(ctx, active ? "active" : "load", x + contentW() - 62, y + 8,
                    active ? palette.accent() : palette.textMuted());
            Render2D.textRight(ctx, "delete", x + contentW() - 34, y + 8, palette.danger());
            y += 28;
        }
    }

    /**
     * Bottom strip: the anti-cheat profile the combat modules are obeying right
     * now, plus how many modules are live. Both are read-only, so they sit here
     * instead of taking a card slot.
     */
    // ------------------------------------------------------------------ radio

    private static final int RADIO_PER_COLUMN = 11;
    private static final float RADIO_ROW = 21f;
    private static final float RADIO_GAP = 2f;

    private com.leto.ware.modules.misc.Radio radioModule() {
        Module module = LetoWare.get().modules().byName("Radio");
        return module instanceof com.leto.ware.modules.misc.Radio radio ? radio : null;
    }

    private float radioListTop() {
        return contentY() + 54;
    }

    private float radioColumnWidth() {
        return (contentW() - 42) / 2f;
    }

    private void drawRadio(DrawContext ctx, Palette palette, int mouseX, int mouseY) {
        RadioManager radio = RadioManager.get();
        float cx = contentX() + 14;
        float top = contentY() + 8;

        Render2D.rounded(ctx, cx, top, contentW() - 28, 40, 7, palette.alpha(palette.card(), 200));
        Render2D.rounded(ctx, cx, top, 3, 40, 2, palette.accent());
        Render2D.label(ctx, "now playing", cx + 12, top + 6, palette.textMuted());
        Render2D.text(ctx, radio.station().name(), cx + 12, top + 15, palette.text());
        String line = radio.track().isEmpty() ? radio.station().genre() : radio.track();
        Render2D.text(ctx, trimText(line, contentW() - 150), cx + 12, top + 26, palette.textDim());

        String state = radio.paused() ? "paused" : radio.playing() ? "live" : "off";
        int stateColor = radio.paused() ? palette.textMuted()
                : radio.playing() ? palette.accent() : palette.danger();
        Render2D.textRight(ctx, state, contentX() + contentW() - 28, top + 6, stateColor);

        // station list
        java.util.List<RadioManager.Station> stations = radio.stations();
        float colW = radioColumnWidth();
        for (int i = 0; i < stations.size(); i++) {
            int column = i / RADIO_PER_COLUMN;
            int row = i % RADIO_PER_COLUMN;
            float x = cx + column * (colW + 14);
            float y = radioListTop() + row * (RADIO_ROW + RADIO_GAP);
            boolean active = i == radio.stationIndex();
            boolean hover = Render2D.hovered(mouseX, mouseY, x, y, colW, RADIO_ROW);
            if (active) {
                Render2D.rounded(ctx, x, y, colW, RADIO_ROW, 5, palette.accentSoft());
                Render2D.rounded(ctx, x + 5, y + 6, 2, 9, 1, palette.accent());
            } else if (hover) {
                Render2D.rounded(ctx, x, y, colW, RADIO_ROW, 5, palette.alpha(palette.cardHover(), 170));
            }

            RadioManager.Station station = stations.get(i);
            Render2D.text(ctx, trimText(station.name(), colW - 60), x + 11, y + 3,
                    active ? palette.text() : palette.textDim());
            Render2D.label(ctx, trimText(station.genre(), colW - 24), x + 11, y + 12, palette.textMuted());
            if (radio.playing() && active && !radio.paused()) {
                Render2D.textRight(ctx, ">", x + colW - 10, y + 6, palette.accent());
            }
        }

        // volume + transport
        float base = contentY() + contentH() - 44;
        radioVolumeX = cx + 54;
        radioVolumeY = base + 8;
        radioVolumeW = 118;
        radioPauseY = base - 1;

        Render2D.label(ctx, "volume", cx, base + 4, palette.textMuted());
        Render2D.rounded(ctx, radioVolumeX, radioVolumeY, radioVolumeW, 4, 2,
                palette.alpha(palette.border(), 90));
        Render2D.rounded(ctx, radioVolumeX, radioVolumeY, radioVolumeW * radio.volume(), 4, 2, palette.accent());
        Render2D.rounded(ctx, radioVolumeX + radioVolumeW * radio.volume() - 2, radioVolumeY - 3, 4, 10, 2,
                palette.text());
        Render2D.text(ctx, Math.round(radio.volume() * 100) + "%", radioVolumeX + radioVolumeW + 9,
                base + 4, palette.textDim());

        boolean pauseHover = Render2D.hovered(mouseX, mouseY, cx, radioPauseY, 92, 20);
        Render2D.rounded(ctx, cx, radioPauseY, 92, 20, 5,
                pauseHover ? palette.alpha(palette.cardHover(), 220) : palette.alpha(palette.card(), 190));
        com.leto.ware.modules.misc.Radio module = radioModule();
        boolean paused = module != null && module.pausedSetting();
        Render2D.textCentered(ctx, paused ? "resume" : "pause", cx + 46, radioPauseY + 6,
                pauseHover ? palette.text() : palette.textDim());
    }

    private int radioIndexAt(double mouseX, double mouseY) {
        if (!selected.equals("Radio")) {
            return -1;
        }
        float cx = contentX() + 14;
        float colW = radioColumnWidth();
        java.util.List<RadioManager.Station> stations = RadioManager.get().stations();
        for (int i = 0; i < stations.size(); i++) {
            int column = i / RADIO_PER_COLUMN;
            int row = i % RADIO_PER_COLUMN;
            float x = cx + column * (colW + 14);
            float y = radioListTop() + row * (RADIO_ROW + RADIO_GAP);
            if (Render2D.hovered(mouseX, mouseY, x, y, colW, RADIO_ROW)) {
                return i;
            }
        }
        return -1;
    }

    private void tuneStation(int index) {
        com.leto.ware.modules.misc.Radio module = radioModule();
        if (module != null) {
            module.tune(index);
        } else {
            RadioManager.get().play(index);
        }
    }

    private void toggleRadioPause() {
        com.leto.ware.modules.misc.Radio module = radioModule();
        if (module != null) {
            module.togglePause();
        } else {
            RadioManager radio = RadioManager.get();
            radio.setPaused(!radio.paused());
        }
    }

    private void applyRadioVolume(double mouseX) {
        float fraction = (float) ((mouseX - radioVolumeX) / radioVolumeW);
        fraction = Math.max(0f, Math.min(1f, fraction));
        int percent = Math.round(fraction * 100f);
        RadioManager.get().setVolume(percent / 100f);
        com.leto.ware.modules.misc.Radio module = radioModule();
        if (module != null) {
            module.setVolumePercent(percent);
        }
    }

    private static String trimText(String text, float maxWidth) {
        if (text == null) {
            return "";
        }
        if (Render2D.textWidth(text) <= maxWidth) {
            return text;
        }
        String cut = text;
        while (cut.length() > 3 && Render2D.textWidth(cut + "...") > maxWidth) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "...";
    }

    private void drawFooter(DrawContext ctx, Palette palette) {
        float y = panelY + panelH - 20;
        float x = contentX() + 16;
        Render2D.rect(ctx, contentX() + 1, y - 6, contentW() - 2, 1, palette.alpha(palette.border(), 28));

        String profile = "ac: " + com.leto.ware.bypass.Bypass.detected();
        Render2D.text(ctx, profile, x, y, palette.textMuted());

        int enabled = 0;
        for (Module module : LetoWare.get().modules().all()) {
            if (module.enabled()) {
                enabled++;
            }
        }
        String stats = enabled + " live  -  " + LetoWare.get().modules().all().size() + " total";
        Render2D.textRight(ctx, stats, panelX + panelW - 18, y, palette.textDim());
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        return onClick(click.x(), click.y(), click.button());
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        return onDrag(click.x(), click.y(), click.button(), deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        return onRelease(click.x(), click.y(), click.button());
    }

    @Override
    public boolean charTyped(CharInput input) {
        return onChar((char) input.codepoint(), input.modifiers());
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        return onKey(input.key(), input.scancode(), input.modifiers());
    }

    private boolean onClick(double mouseX, double mouseY, int button) {
        Palette palette = LetoWare.get().themes().current();
        float x = contentX() + 14;

        // close
        if (Render2D.hovered(mouseX, mouseY, contentX() + 14 + (contentW() - 60) + 8, panelY + 12, 22, 22)) {
            close();
            return true;
        }
        // search
        if (Render2D.hovered(mouseX, mouseY, contentX() + 14, panelY + 12, contentW() - 60, 22)) {
            searchFocused = true;
            return true;
        }
        searchFocused = false;

        // sidebar - hit test uses the panel edge, not the content edge; using the
        // content x here shifted every tab a whole sidebar to the right.
        float sx = panelX + 14;
        float sy = panelY + 16 + 38 + 14;
        String[] entries = {"All", "Favourites", "Combat", "Movement", "Render", "Skins", "Player", "World", "HUD", "Misc", "Exploit", "Radio"};
        for (String entry : entries) {
            if (Render2D.hovered(mouseX, mouseY, sx, sy, SIDEBAR_WIDTH - 24, 19)) {
                selected = entry;
                lastCategory = entry;
                scroll = 0;
                targetScroll = 0;
                expanded = null;
                return true;
            }
            sy += 21;
        }
        // themes button
        float by = panelY + panelH - 62;
        if (Render2D.hovered(mouseX, mouseY, sx, by, SIDEBAR_WIDTH - 24, 22)) {
            selected = "Themes";
            return true;
        }
        if (Render2D.hovered(mouseX, mouseY, sx, by + 26, SIDEBAR_WIDTH - 24, 26)) {
            selected = "Configs";
            return true;
        }

        // radio actions live above the module grid
        if (selected.equals("Radio")) {
            int index = radioIndexAt(mouseX, mouseY);
            if (index >= 0) {
                tuneStation(index);
                return true;
            }
            if (Render2D.hovered(mouseX, mouseY, radioVolumeX, radioVolumeY - 6, radioVolumeW + 12, 18)) {
                draggingRadio = true;
                applyRadioVolume(mouseX);
                return true;
            }
            if (Render2D.hovered(mouseX, mouseY, contentX() + 14, radioPauseY, 92, 20)) {
                toggleRadioPause();
                return true;
            }
            return true;
        }

        // skins: page pills first, then the card that was clicked
        if (selected.equals("Skins")) {
            float py = contentY() + 10;
            float cursor = contentX() + 14;
            for (String page : new String[]{"Knives", "Bows", "Totems"}) {
                float w = Render2D.textWidth(page) + 22;
                if (Render2D.hovered(mouseX, mouseY, cursor, py, w, 20)) {
                    skinPage = page;
                    return true;
                }
                cursor += w + 6;
            }
            for (SkinCell cell : skinCells) {
                if (Render2D.hovered(mouseX, mouseY, cell.x(), cell.y(), cell.w(), cell.h())) {
                    applySkin(cell.index());
                    return true;
                }
            }
            return true;
        }

        // theme swatches
        if (selected.equals("Themes")) {
            float ty = contentY() + 32;
            int col = 0;
            for (Palette preset : LetoWare.get().themes().presets()) {
                float tx = contentX() + 14 + col * 122;
                if (Render2D.hovered(mouseX, mouseY, tx, ty, 114, 40)) {
                    LetoWare.get().themes().select(preset);
                    LetoWare.get().themes().clearCustomAccent();
                    return true;
                }
                col++;
                if (col >= 3) {
                    col = 0;
                    ty += 48;
                }
            }
            for (int i = 0; i < ACCENTS.length; i++) {
                float ax = contentX() + 14 + i * 24;
                if (Render2D.hovered(mouseX, mouseY, ax, themeSwatchY, 18, 18)) {
                    LetoWare.get().themes().setCustomAccent(ACCENTS[i] | 0xFF000000);
                    return true;
                }
            }
            if (Render2D.hovered(mouseX, mouseY, contentX() + 14, themeResetY, 96, 18)) {
                LetoWare.get().themes().clearCustomAccent();
                return true;
            }
            return true;
        }

        // config actions
        if (selected.equals("Configs")) {
            if (Render2D.hovered(mouseX, mouseY, x, configCreateY, contentW() - 130, 22)) {
                configFieldFocused = true;
                return true;
            }
            if (Render2D.hovered(mouseX, mouseY, x + contentW() - 122, configCreateY, 74, 22)) {
                commitNewConfig();
                return true;
            }
            if (Render2D.hovered(mouseX, mouseY, x + contentW() - 42, configCreateY, 42, 22)) {
                LetoWare.get().config().save();
                return true;
            }
            configFieldFocused = false;

            float cy = configCreateY + 30;
            for (String name : new ArrayList<>(LetoWare.get().config().names())) {
                if (Render2D.hovered(mouseX, mouseY, x, cy, contentW() - 28, 24)) {
                    if (mouseX > x + contentW() - 70 && mouseX < x + contentW() - 40) {
                        LetoWare.get().config().load(name);
                    } else if (mouseX > x + contentW() - 40) {
                        LetoWare.get().config().delete(name);
                    }
                    return true;
                }
                cy += 28;
            }
            return true;
        }
        configFieldFocused = false;

        // module cards
        for (Card card : cards) {
            Module module = card.module();
            if (button == 1 && Render2D.hovered(mouseX, mouseY, card.x(), card.y(), card.w(), CARD_HEIGHT)) {
                module.toggle();
                return true;
            }
            if (button == 0) {
                if (Render2D.hovered(mouseX, mouseY, card.x() + card.w() - 24, card.y() + 6, 15, 15)) {
                    expanded = expanded == module ? null : module;
                    capturingBind = null;
                    return true;
                }
                if (Render2D.hovered(mouseX, mouseY, card.x() + card.w() - 44, card.y() + 6, 14, 14)) {
                    module.setFavourite(!module.favourite());
                    return true;
                }
                if (Render2D.hovered(mouseX, mouseY, card.x() + 10, card.y() + 30, card.w() - 60, 13)) {
                    capturingBind = capturingBind == module ? null : module;
                    capturing = null;
                    return true;
                }
                if (Render2D.hovered(mouseX, mouseY, card.x(), card.y(), card.w(), CARD_HEIGHT)) {
                    module.toggle();
                    return true;
                }
            }
        }

        // setting rows
        for (SettingRow row : rows) {
            Setting<?> setting = row.setting();
            if (!Render2D.hovered(mouseX, mouseY, row.x(), row.y(), row.w(), row.h())) {
                continue;
            }
            if (button == 1) {
                setting.reset();
                return true;
            }
            if (setting instanceof BoolSetting bool) {
                bool.toggle();
            } else if (setting instanceof NumberSetting number) {
                draggingSlider = true;
                draggingRow = row;
                applySlider(number, row, mouseX);
            } else if (setting instanceof EnumSetting<?> mode) {
                boolean right = mouseX > row.x() + row.w() - 46;
                mode.cycle(right ? 1 : -1);
            } else if (setting instanceof KeySetting key) {
                key.startListening();
                capturing = key;
            } else if (setting instanceof MultiSetting<?> multi) {
                float chipY = row.y() + 24;
                float chipX = row.x() + 12;
                for (Object constant : multi.constants()) {
                    @SuppressWarnings("unchecked")
                    Enum<?> e = (Enum<?>) constant;
                    String label = e.name().charAt(0) + e.name().substring(1).toLowerCase(Locale.ROOT).replace('_', ' ');
                    float chipW = Render2D.textWidth(label) + 14;
                    if (Render2D.hovered(mouseX, mouseY, chipX, chipY, chipW, 12)) {
                        toggleChip(multi, e);
                        break;
                    }
                    chipX += chipW + 4;
                    if (chipX > row.x() + row.w() - 60) {
                        chipX = row.x() + 12;
                        chipY += 14;
                    }
                }
            }
            return true;
        }

        return false;
    }

    private void applySlider(NumberSetting number, SettingRow row, double mouseX) {
        float barX = row.x() + 12;
        float barW = row.w() - 24;
        double fraction = Math.max(0, Math.min(1, (mouseX - barX) / barW));
        number.set(number.min() + fraction * (number.max() - number.min()));
    }

    /** Config names become file names: strip anything the filesystem would reject. */
    private void commitNewConfig() {
        String name = newConfig.trim().replaceAll("[^A-Za-z0-9_-]", "");
        if (name.isEmpty()) {
            return;
        }
        LetoWare.get().config().create(name);
        newConfig = "";
        configFieldFocused = false;
    }

    private boolean onDrag(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (draggingRadio) {
            applyRadioVolume(mouseX);
            return true;
        }
        if (draggingSlider && draggingRow != null && draggingRow.setting() instanceof NumberSetting number) {
            applySlider(number, draggingRow, mouseX);
            return true;
        }
        return false;
    }

    private boolean onRelease(double mouseX, double mouseY, int button) {
        draggingRadio = false;
        draggingSlider = false;
        draggingRow = null;
        return false;
    }

    /**
     * MultiSetting is generic per module, so the chip loop only has the erased
     * type. The constant came from that same setting's constants() array, so the
     * cast is sound - it just cannot be proved by the compiler.
     */
    @SuppressWarnings("unchecked")
    private static void toggleChip(MultiSetting<?> multi, Enum<?> constant) {
        ((MultiSetting) multi).toggle(constant);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseX > contentX() && mouseY > contentY()) {
            targetScroll -= (float) verticalAmount * 26f;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private boolean onChar(char chr, int modifiers) {
        if (searchFocused) {
            search += chr;
            selected = "Search";
            scroll = 0;
            targetScroll = 0;
            return true;
        }
        if (configFieldFocused && (Character.isLetterOrDigit(chr) || chr == '_' || chr == '-')) {
            if (newConfig.length() < 24) {
                newConfig += chr;
            }
            return true;
        }
        return false;
    }

    private boolean onKey(int keyCode, int scanCode, int modifiers) {
        if (capturingBind != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_BACKSPACE
                    || keyCode == GLFW.GLFW_KEY_DELETE) {
                capturingBind.setBind(GLFW.GLFW_KEY_UNKNOWN);
            } else if (keyCode != GLFW.GLFW_KEY_RIGHT_SHIFT) {
                // Right shift is the menu key: binding it would make the menu
                // impossible to close from the keyboard.
                capturingBind.setBind(keyCode);
            }
            capturingBind = null;
            return true;
        }
        if (configFieldFocused) {
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !newConfig.isEmpty()) {
                newConfig = newConfig.substring(0, newConfig.length() - 1);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                commitNewConfig();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                configFieldFocused = false;
                newConfig = "";
                return true;
            }
        }
        if (capturing != null) {
            if (keyCode != GLFW.GLFW_KEY_ESCAPE) {
                capturing.onKey(keyCode);
            } else {
                capturing.onKey(GLFW.GLFW_KEY_UNKNOWN);
            }
            capturing = null;
            return true;
        }
        if (searchFocused) {
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
                search = search.substring(0, search.length() - 1);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                searchFocused = false;
                search = "";
                if (selected.equals("Search")) {
                    selected = lastCategory;
                }
                return true;
            }
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT || keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return false;
    }

    public record Card(Module module, float x, float y, float w, float h) {
    }

    public record SettingRow(Setting<?> setting, float x, float y, float w, float h) {
    }

    private record SkinCell(int index, float x, float y, float w, float h) {
    }

    private record SkinOption(String group, String label, String key,
                              java.awt.image.BufferedImage art, boolean selected, String note) {
    }
}
