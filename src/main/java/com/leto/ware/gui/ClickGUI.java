package com.leto.ware.gui;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Module;
import com.leto.ware.modules.render.AxeSkin;
import com.leto.ware.modules.render.BlockSkin;
import com.leto.ware.modules.render.BowSkin;
import com.leto.ware.modules.render.ShieldSkin;
import com.leto.ware.modules.render.SpearSkin;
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
import com.leto.ware.setting.StringSetting;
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

/**
 * The panel. One glass sheet, a rail of categories, a search line, and cards.
 *
 * <p>Every clickable rectangle is recorded while it is drawn and the click
 * handler walks those same records. Hit tests that recompute geometry in a
 * second place drift the moment a column count changes - that is how the theme
 * picker ended up selecting the card above the cursor. Draw once, remember,
 * hit-test the memory.
 */
public class ClickGUI extends Screen {

    public static final int HEADER_HEIGHT = 50;
    public static final int SIDEBAR_WIDTH = 138;

    private static final int CARD_HEIGHT = 52;
    private static final float CARD_GAP = 10;
    private static final int ROW_HEIGHT = 30;

    private static final String[] NAV = {
            "All", "Favourites", "Combat", "Movement", "Render", "Skins",
            "Player", "World", "HUD", "Misc", "Exploit", "Radio"
    };
    private static final String[] SKIN_PAGES = {
            "Knives", "Spears", "Axes", "Maces", "Shields", "Bows", "Totems", "Blocks"
    };

    private static String lastCategory = "Combat";

    private String selected = lastCategory;
    private String search = "";
    private boolean searchFocused;
    private float scroll;
    private float targetScroll;
    private float maxScroll;
    private float pageScroll;
    private float pageTargetScroll;
    private float pageMaxScroll;
    private float openProgress;

    private float panelX;
    private float panelY;
    private float panelW;
    private float panelH;

    /** Everything drawn this frame that can be clicked. */
    private final List<Card> cards = new ArrayList<>();
    private final List<SettingRow> rows = new ArrayList<>();
    private final List<Chip> chips = new ArrayList<>();
    private final List<SkinCell> skinCells = new ArrayList<>();
    private final List<TabHit> skinTabs = new ArrayList<>();
    private final List<ThemeHit> themeHits = new ArrayList<>();
    private final List<AccentHit> accentHits = new ArrayList<>();
    private final List<ConfigHit> configHits = new ArrayList<>();
    private Hit resetAccentHit;
    private Hit configFieldHit;
    private Hit configCreateHit;
    private Hit configSaveHit;
    private Hit customAccentHit;

    // ---- RGB colour picker popup state ------------------------------------
    private static final float PICKER_W = 200f;
    private static final float PICKER_H = 240f;
    private static final int[] PICKER_PRESETS = {
            0xFFFFFFFF, 0xFF111111, 0xFFEF4B84, 0xFFFF6B36,
            0xFFE8A33D, 0xFF2FD97A, 0xFF36A7FF, 0xFF9B5CFF
    };
    private ColorSetting pickerSetting;
    private boolean pickerAccent;
    private int pickerColor = 0xFFFFFFFF;
    private float pickerHue;
    private float pickerSat;
    private float pickerVal;
    private float pickerX;
    private float pickerY;
    private String pickerHex = "FFFFFF";
    private boolean pickerHexEdit;
    private int pickerDrag = -1; // 0 = SV square, 1 = hue strip, 2..4 = R/G/B

    private Setting capturing;
    private Module capturingBind;
    private boolean draggingSlider;
    private SettingRow draggingRow;
    private Module expanded;

    private String newConfig = "";
    private boolean configFieldFocused;
    private StringSetting editingString;

    private boolean draggingRadio;
    private float radioVolumeX;
    private float radioVolumeY;
    private float radioVolumeW;
    private float radioPauseY;

    private String skinPage = "Knives";

    private static final int[] ACCENTS = {
            0x2FD97A, 0x1E8F52, 0x2FA8D9, 0x6E7BFF, 0xA463F3, 0xE0433F, 0xE8A33D, 0xD7E3EC
    };

    public ClickGUI() {
        super(Text.literal("LetoWare"));
    }

    public static void open() {
        var mc = LetoWare.mc();
        if (mc == null || mc.player == null) {
            return;
        }
        mc.setScreen(LetoWare.get().modules().clickGui);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void removed() {
        closeColorPicker();
        SkinPreview.clear();
        super.removed();
    }

    // ------------------------------------------------------------------ layout

    private void layout() {
        panelW = Math.min(648, width - 40);
        panelH = Math.min(438, height - 40);
        panelX = (width - panelW) / 2f;
        panelY = (height - panelH) / 2f;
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
        return (contentW() - 28 - CARD_GAP) / 2f;
    }

    private float gridTop() {
        return contentY() + 10;
    }

    private float gridBottom() {
        return panelY + panelH - 30;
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

    // ------------------------------------------------------------------ render

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        layout();
        openProgress = Math.min(1f, openProgress + delta * 0.18f);
        Palette palette = LetoWare.get().themes().current();

        drawBackdrop(ctx, palette);

        drawPanel(ctx, palette);
        drawRail(ctx, palette, mouseX, mouseY);
        drawHeader(ctx, palette, mouseX, mouseY);
        drawContent(ctx, palette, mouseX, mouseY);
        drawFooter(ctx, palette);

        if (capturing != null || capturingBind != null) {
            String hint = capturingBind != null
                    ? "press a key to bind  -  backspace clears"
                    : "press a key to bind  -  esc clears";
            Render2D.textCentered(ctx, hint, panelX + panelW / 2f,
                    panelY + panelH + 8, palette.textDim());
        }
        drawColorPicker(ctx, palette, mouseX, mouseY);
        super.render(ctx, mouseX, mouseY, delta);
    }

    private void drawBackdrop(DrawContext ctx, Palette palette) {
        float t = ease(openProgress);
        Render2D.rect(ctx, 0, 0, width, height, (int) (0xB4 * t) << 24);
        Render2D.gradientV(ctx, 0, 0, width, height,
                palette.alpha(0x000000, (int) (40 * t)),
                palette.alpha(0x000000, (int) (110 * t)));
        Render2D.glow(ctx, panelX + panelW * 0.5f - panelW * 0.30f, panelY + panelH * 0.72f,
                panelW * 0.6f, panelH * 0.34f, 120, palette.accent(), 0.22f * t);
    }

    private float ease(float t) {
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    private void drawPanel(DrawContext ctx, Palette palette) {
        com.leto.ware.modules.render.ShaderHUD.decorate(ctx, panelX, panelY, panelW, panelH, 16);
        Render2D.shadow(ctx, panelX, panelY + 2, panelW, panelH, 16, 130);

        // Body: translucent so the world keeps moving behind the sheet.
        Render2D.rounded(ctx, panelX, panelY, panelW, panelH, 16,
                palette.alpha(palette.panel(), 184));
        com.leto.ware.modules.render.ShaderHUD.wash(ctx, panelX, panelY, panelW, panelH, 16);
        Render2D.gradientV(ctx, panelX + 1, panelY + 1, panelW - 2, panelH * 0.5f,
                palette.alpha(0xFFFFFF, 12), palette.alpha(0xFFFFFF, 0));
        Render2D.gradientV(ctx, panelX + 1, panelY + panelH * 0.62f, panelW - 2, panelH * 0.38f,
                palette.alpha(palette.accent(), 0), palette.alpha(palette.accent(), 12));
        Render2D.roundedStroke(ctx, panelX, panelY, panelW, panelH, 16,
                palette.alpha(0xFFFFFF, 24));

        float inset = Math.min(panelW * 0.2f, 96f);
        Render2D.rounded(ctx, panelX + inset, panelY + 1, panelW - inset * 2, 1, 0,
                palette.alpha(0xFFFFFF, 62));

        // Rail pane: one shade deeper, hairline edge, no second border.
        Render2D.rounded(ctx, panelX + 1, panelY + 1, SIDEBAR_WIDTH - 1, panelH - 2, 15,
                palette.alpha(0x000000, 44));
        Render2D.gradientV(ctx, panelX + 1, panelY + 1, SIDEBAR_WIDTH - 1, panelH - 2,
                palette.alpha(0xFFFFFF, 7), palette.alpha(0x000000, 26));
        Render2D.rect(ctx, panelX + SIDEBAR_WIDTH, panelY + 18, 1, panelH - 36,
                palette.alpha(0xFFFFFF, 9));
        Render2D.rect(ctx, panelX + SIDEBAR_WIDTH + 1, panelY + 18, 1, panelH - 36,
                palette.alpha(0x000000, 70));
    }

    private void drawRail(DrawContext ctx, Palette palette, int mouseX, int mouseY) {
        float x = panelX + 14;
        float y = panelY + 14;

        Render2D.glow(ctx, x, y, 24, 24, 8, palette.accent(), 0.55f);
        Render2D.rounded(ctx, x, y, 24, 24, 8, palette.accent());
        Render2D.gradientV(ctx, x + 1, y + 1, 22, 11, palette.alpha(0xFFFFFF, 60), palette.alpha(0xFFFFFF, 0));
        Render2D.textScaled(ctx, "L", x + 7, y + 6, 1.6f, palette.alpha(palette.background(), 255));

        Render2D.text(ctx, "leto", x + 32, y + 2, palette.text());
        Render2D.text(ctx, "ware", x + 32 + Render2D.textWidth("leto"), y + 2, palette.accent());
        Render2D.label(ctx, "1.21.11  v" + LetoWare.VERSION, x + 32, y + 13, palette.textMuted());
        Render2D.textRight(ctx, com.leto.ware.bypass.Bypass.profile().label(),
                x + SIDEBAR_WIDTH - 42, y + 13, palette.accent());

        float cy = y + 46;
        Render2D.label(ctx, "browse", x + 2, cy, palette.textMuted());
        cy += 15;

        for (String entry : NAV) {
            boolean active = selected.equals(entry);
            boolean hover = Render2D.hovered(mouseX, mouseY, x, cy, SIDEBAR_WIDTH - 28, 19);
            if (active) {
                Render2D.rounded(ctx, x, cy, SIDEBAR_WIDTH - 28, 19, 6,
                        palette.alpha(palette.accent(), 26));
                Render2D.roundedStroke(ctx, x, cy, SIDEBAR_WIDTH - 28, 19, 6,
                        palette.alpha(palette.accent(), 70));
                Render2D.rounded(ctx, x + 4, cy + 5, 2, 9, 1, palette.accent());
            } else if (hover) {
                Render2D.rounded(ctx, x, cy, SIDEBAR_WIDTH - 28, 19, 6,
                        palette.alpha(0xFFFFFF, 9));
            }
            Render2D.text(ctx, entry, x + 14, cy + 5,
                    active ? palette.text() : hover ? palette.textDim() : palette.textMuted());

            int live = liveCount(entry);
            if (live > 0) {
                String badge = Integer.toString(live);
                Render2D.textRight(ctx, badge, x + SIDEBAR_WIDTH - 38, cy + 5,
                        active ? palette.accent() : palette.alpha(palette.accent(), 130));
            }
            cy += 21;
        }

        float by = panelY + panelH - 66;
        boolean themesHover = Render2D.hovered(mouseX, mouseY, x, by, SIDEBAR_WIDTH - 28, 22);
        boolean themesActive = selected.equals("Themes");
        if (themesActive || themesHover) {
            Render2D.rounded(ctx, x, by, SIDEBAR_WIDTH - 28, 22, 6,
                    palette.alpha(palette.accent(), themesActive ? 26 : 12));
        }
        Render2D.rounded(ctx, x + 6, by + 8, 6, 6, 2, palette.accent());
        Render2D.text(ctx, "Themes", x + 18, by + 7,
                themesActive ? palette.text() : palette.textDim());
        Render2D.textRight(ctx, LetoWare.get().themes().current().name(),
                x + SIDEBAR_WIDTH - 34, by + 7, palette.textMuted());

        // Account row doubles as the configs entry, same as before.
        float ay = by + 26;
        boolean accountHover = Render2D.hovered(mouseX, mouseY, x, ay, SIDEBAR_WIDTH - 28, 28);
        if (accountHover) {
            Render2D.rounded(ctx, x, ay, SIDEBAR_WIDTH - 28, 28, 7, palette.alpha(0xFFFFFF, 9));
        }
        Render2D.rounded(ctx, x + 5, ay + 5, 18, 18, 6, palette.alpha(palette.accent(), 46));
        Render2D.text(ctx, "you", x + 9, ay + 10, palette.accent());
        Render2D.text(ctx, com.leto.ware.modules.misc.NameProtect.replace(LetoWare.mc().getSession().getUsername()),
                x + 29, ay + 5, palette.text());
        Render2D.text(ctx, "configs", x + 29, ay + 15, palette.textMuted());
    }

    private int liveCount(String category) {
        int count = 0;
        for (Module module : LetoWare.get().modules().all()) {
            if (module.enabled() && module.category().label().equals(category)) {
                count++;
            }
        }
        return count;
    }

    private void drawHeader(DrawContext ctx, Palette palette, int mouseX, int mouseY) {
        float x = contentX() + 14;
        float y = panelY + 13;
        float closeSize = 26;
        float searchW = contentW() - 14 - 14 - closeSize - 8;

        boolean hover = Render2D.hovered(mouseX, mouseY, x, y, searchW, closeSize);
        Render2D.rounded(ctx, x, y, searchW, closeSize, 8,
                palette.alpha(0x000000, searchFocused ? 92 : 66));
        Render2D.roundedStroke(ctx, x, y, searchW, closeSize, 8,
                searchFocused ? palette.alpha(palette.accent(), 150)
                        : palette.alpha(0xFFFFFF, hover ? 18 : 10));

        // Magnifier: ring plus handle, drawn from primitives.
        float mx = x + 10;
        float my = y + 8;
        Render2D.rounded(ctx, mx, my, 8, 8, 4,
                palette.alpha(searchFocused ? palette.accent() : palette.textMuted(), 0));
        Render2D.roundedStroke(ctx, mx, my, 8, 8, 4,
                searchFocused ? palette.accent() : palette.textMuted());
        Render2D.rect(ctx, mx + 7, my + 7, 3, 1, searchFocused ? palette.accent() : palette.textMuted());

        String shown = search.isEmpty() && !searchFocused ? "search modules" : search;
        Render2D.text(ctx, shown, x + 24, y + 8,
                search.isEmpty() ? palette.textMuted() : palette.text());
        if (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0) {
            Render2D.rect(ctx, x + 24 + Render2D.textWidth(search), y + 8, 1, 9, palette.accent());
        }

        float closeX = x + searchW + 8;
        boolean closeHover = Render2D.hovered(mouseX, mouseY, closeX, y, closeSize, closeSize);
        Render2D.rounded(ctx, closeX, y, closeSize, closeSize, 8,
                palette.alpha(closeHover ? palette.danger() : 0xFFFFFF, closeHover ? 30 : 8));
        Render2D.roundedStroke(ctx, closeX, y, closeSize, closeSize, 8,
                palette.alpha(0xFFFFFF, closeHover ? 40 : 12));
        Render2D.textCentered(ctx, "x", closeX + closeSize / 2f, y + 9,
                closeHover ? palette.text() : palette.textDim());

        Render2D.rect(ctx, contentX() + 1, panelY + HEADER_HEIGHT - 1, contentW() - 2, 1,
                palette.alpha(0xFFFFFF, 8));
    }

    // ------------------------------------------------------------------ content

    private void drawContent(DrawContext ctx, Palette palette, int mouseX, int mouseY) {
        cards.clear();
        rows.clear();
        chips.clear();
        skinCells.clear();
        skinTabs.clear();
        themeHits.clear();
        accentHits.clear();
        configHits.clear();
        resetAccentHit = null;
        customAccentHit = null;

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

        float cx = contentX() + 14;
        float cy = gridTop();
        float colW = columnWidth();
        float available = gridBottom() - gridTop();

        scroll += (targetScroll - scroll) * 0.28f;
        float offset = scroll;

        Render2D.scissor(ctx, cx - 4, cy, contentW() - 20, available);

        float[] heights = new float[2];
        float startY = cy - offset;

        for (Module module : visibleModules()) {
            int column = heights[0] <= heights[1] ? 0 : 1;
            float x = cx + column * (colW + CARD_GAP);
            float y = startY + heights[column];

            float cardHeight = CARD_HEIGHT + (expanded == module ? expandedHeight(module) : 0);
            boolean hover = Render2D.hovered(mouseX, mouseY, x, y, colW, CARD_HEIGHT)
                    && mouseY > cy - 2 && mouseY < cy + available + 2;
            drawCard(ctx, palette, module, x, y, colW, cardHeight, hover, mouseX, mouseY);
            cards.add(new Card(module, x, y, colW, cardHeight));

            heights[column] += cardHeight + CARD_GAP;
        }

        Render2D.unscissor(ctx);

        float total = Math.max(heights[0], heights[1]);
        maxScroll = Math.max(0, total - available + 10);
        targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
        scroll = Math.max(0, Math.min(maxScroll, scroll));

        if (visibleModules().isEmpty()) {
            Render2D.textCentered(ctx, search.isBlank() ? "nothing here" : "no match for \"" + search + "\"",
                    cx + contentW() / 2f - 16, cy + 40, palette.textMuted());
        }
    }

    private void drawCard(DrawContext ctx, Palette palette, Module module, float x, float y, float w,
                          float h, boolean hover, int mouseX, int mouseY) {
        boolean on = module.enabled();
        boolean open = expanded == module;

        int fill = on
                ? Render2D.lerpColor(palette.alpha(palette.card(), 150), palette.alpha(palette.accent(), 34), 0.55f)
                : palette.alpha(palette.card(), hover ? 168 : 116);
        com.leto.ware.modules.render.ShaderHUD.decorate(ctx, x, y, w, h, 9);
        Render2D.rounded(ctx, x, y, w, h, 9, fill);
        com.leto.ware.modules.render.ShaderHUD.wash(ctx, x, y, w, h, 9);
        if (on) {
            Render2D.glow(ctx, x, y, w, h, 9, palette.accent(), 0.16f);
        }
        Render2D.roundedStroke(ctx, x, y, w, h, 9,
                on ? palette.alpha(palette.accent(), 82)
                        : palette.alpha(0xFFFFFF, hover ? 22 : 8));

        if (on) {
            Render2D.rounded(ctx, x + 5, y + 11, 2, h - 22, 1, palette.accent());
            Render2D.glow(ctx, x + 5, y + 11, 2, h - 22, 1, palette.accent(), 0.5f);
        }

        float nameX = x + 14;
        Render2D.text(ctx, module.name(), nameX, y + 9,
                on ? palette.text() : palette.textDim());

        drawSwitch(ctx, palette, x + w - 34, y + 9, 20, 10, on, hover);

        String live;
        try {
            live = module.suffix();
        } catch (RuntimeException ignored) {
            live = "";
        }
        if (!live.isBlank()) {
            int max = (int) (w - 100 - Render2D.textWidth(module.name()));
            String suffix = Render2D.textWidth(live) > max ? trim(live, Math.max(14, max)) : live;
            Render2D.textRight(ctx, suffix, x + w - 42, y + 10,
                    on ? palette.alpha(palette.accent(), 220) : palette.textMuted());
        }

        Render2D.text(ctx, trimText(module.description(), w - 28), nameX, y + 22,
                palette.textMuted());

        // Action strip: bind always when set, gear and pin on hover.
        float stripY = y + CARD_HEIGHT - 19;
        String bind = "bind " + Setting.keyName(module.bind());
        boolean hasBind = module.bind() != GLFW.GLFW_KEY_UNKNOWN;
        if (hover || hasBind || capturingBind == module) {
            String label = capturingBind == module ? "press a key" : bind;
            float chipW = Render2D.textWidth(label) + 16;
            boolean bindHover = Render2D.hovered(mouseX, mouseY, x + 12, stripY, chipW, 14);
            Render2D.rounded(ctx, x + 12, stripY, chipW, 14, 5,
                    palette.alpha(capturingBind == module ? palette.accent()
                            : 0xFFFFFF, capturingBind == module ? 46 : bindHover ? 18 : 9));
            Render2D.text(ctx, label, x + 20, stripY + 3,
                    capturingBind == module ? palette.accent() : palette.textMuted());
        }

        if (hover || open) {
            float gearX = x + w - 30;
            float pinX = x + w - 50;
            boolean gearHover = Render2D.hovered(mouseX, mouseY, gearX, stripY - 1, 16, 16);
            boolean pinHover = Render2D.hovered(mouseX, mouseY, pinX, stripY - 1, 16, 16);

            Render2D.rounded(ctx, gearX, stripY - 1, 16, 16, 5,
                    palette.alpha(open ? palette.accent() : 0xFFFFFF, open ? 34 : gearHover ? 18 : 8));
            Render2D.textCentered(ctx, open ? "-" : "+", gearX + 8, stripY + 2,
                    open ? palette.accent() : palette.textDim());

            Render2D.rounded(ctx, pinX, stripY - 1, 16, 16, 5,
                    palette.alpha(module.favourite() ? palette.accent() : 0xFFFFFF,
                            module.favourite() ? 34 : pinHover ? 18 : 8));
            Render2D.rounded(ctx, pinX + 6, stripY + 6, 4, 4, 1,
                    module.favourite() ? palette.accent()
                            : palette.alpha(palette.textMuted(), pinHover ? 220 : 150));
        }

        if (open) {
            Render2D.rect(ctx, x + 14, y + CARD_HEIGHT, w - 28, 1, palette.alpha(0xFFFFFF, 10));
            float ry = y + CARD_HEIGHT + 2;
            for (Setting<?> setting : module.settings()) {
                if (!setting.visible()) {
                    continue;
                }
                float rowH = rowHeight(setting, w - 28);
                drawSettingRow(ctx, palette, setting, x, ry, w, rowH, mouseX, mouseY);
                rows.add(new SettingRow(setting, x, ry, w - 16, rowH));
                ry += rowH;
            }
        }
    }

    private void drawSwitch(DrawContext ctx, Palette palette, float x, float y, float w, float h,
                            boolean on, boolean hover) {
        int radius = (int) (h / 2f);
        Render2D.rounded(ctx, x, y, w, h, radius,
                on ? palette.accent() : palette.alpha(0x000000, hover ? 130 : 96));
        Render2D.roundedStroke(ctx, x, y, w, h, radius,
                on ? palette.alpha(0xFFFFFF, 60) : palette.alpha(0xFFFFFF, 20));
        float knob = h - 2;
        Render2D.rounded(ctx, on ? x + w - knob - 1 : x + 1, y + 1, knob, knob, (int) (knob / 2f),
                on ? palette.alpha(palette.background(), 255) : palette.textMuted());
    }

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
        float total = 4;
        for (Setting<?> setting : module.settings()) {
            if (setting.visible()) {
                total += rowHeight(setting, columnWidth() - 28);
            }
        }
        return total;
    }

    private float rowHeight(Setting<?> setting, float width) {
        if (setting instanceof MultiSetting<?> multi) {
            return 22 + multiLines(multi, width) * 15;
        }
        if (setting instanceof NumberSetting) {
            return ROW_HEIGHT + 6;
        }
        if (setting instanceof KeySetting) {
            return 26;
        }
        if (setting instanceof StringSetting) {
            return 42;
        }
        return ROW_HEIGHT;
    }

    private int multiLines(MultiSetting<?> multi, float width) {
        int lines = 1;
        float cursor = 0;
        for (Object constant : multi.constants()) {
            Enum<?> e = (Enum<?>) constant;
            float chipW = Render2D.textWidth(chipLabel(e)) + 16;
            if (cursor > 0 && cursor + chipW > width) {
                lines++;
                cursor = 0;
            }
            cursor += chipW + 5;
        }
        return lines;
    }

    private static String chipLabel(Enum<?> e) {
        String raw = e.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
    }

    private void drawSettingRow(DrawContext ctx, Palette palette, Setting<?> setting, float x, float y,
                                float w, float h, int mouseX, int mouseY) {
        boolean hover = Render2D.hovered(mouseX, mouseY, x, y, w, h);
        if (hover) {
            Render2D.rounded(ctx, x + 8, y + 1, w - 16, h - 2, 6, palette.alpha(0xFFFFFF, 7));
        }
        Render2D.text(ctx, setting.name(), x + 16, y + 5, palette.text());
        Render2D.text(ctx, setting.description(), x + 16, y + 15, palette.textMuted());

        float right = x + w - 14;

        if (setting instanceof BoolSetting bool) {
            drawSwitch(ctx, palette, right - 20, y + 8, 20, 10, bool.value(), hover);
        } else if (setting instanceof NumberSetting number) {
            float barX = x + 16;
            float barW = w - 32;
            float barY = y + 28;
            Render2D.rounded(ctx, barX, barY, barW, 3, 2, palette.alpha(0x000000, 120));
            float fill = (float) number.fraction();
            if (fill > 0.005f) {
                Render2D.rounded(ctx, barX, barY, barW * fill, 3, 2, palette.accent());
                Render2D.glow(ctx, barX, barY - 1, barW * fill, 5, 2, palette.accent(), 0.35f);
            }
            Render2D.rounded(ctx, barX + barW * fill - 2, barY - 4, 4, 11, 2, palette.text());
            Render2D.textRight(ctx, number.displayValue(), right, y + 5, palette.accent());
        } else if (setting instanceof EnumSetting<?> mode) {
            float wellW = 96;
            boolean left = Render2D.hovered(mouseX, mouseY, right - wellW, y + 7, wellW / 2f, 16);
            boolean rightArrow = Render2D.hovered(mouseX, mouseY, right - wellW / 2f, y + 7, wellW / 2f, 16);
            Render2D.rounded(ctx, right - wellW, y + 7, wellW, 16, 5, palette.alpha(0x000000, 90));
            Render2D.roundedStroke(ctx, right - wellW, y + 7, wellW, 16, 5,
                    palette.alpha(0xFFFFFF, hover ? 20 : 10));
            Render2D.textCentered(ctx, mode.displayValue(), right - wellW / 2f, y + 11,
                    hover ? palette.text() : palette.textDim());
            if (hover) {
                Render2D.text(ctx, "<", right - wellW + 9, y + 11,
                        left ? palette.accent() : palette.textMuted());
                Render2D.text(ctx, ">", right - 15, y + 11,
                        rightArrow ? palette.accent() : palette.textMuted());
            }
        } else if (setting instanceof MultiSetting<?> multi) {
            float chipY = y + 22;
            float chipX = x + 16;
            float limit = x + w - 12;
            for (Object constant : multi.constants()) {
                @SuppressWarnings("unchecked")
                Enum<?> e = (Enum<?>) constant;
                String label = chipLabel(e);
                float chipW = Render2D.textWidth(label) + 16;
                if (chipX > x + 16 && chipX + chipW > limit) {
                    chipX = x + 16;
                    chipY += 15;
                }
                boolean active = multi.get().contains(e);
                boolean chipHover = Render2D.hovered(mouseX, mouseY, chipX, chipY, chipW, 13);
                Render2D.rounded(ctx, chipX, chipY, chipW, 13, 4,
                        palette.alpha(active ? palette.accent() : 0xFFFFFF,
                                active ? 56 : chipHover ? 16 : 8));
                if (active) {
                    Render2D.roundedStroke(ctx, chipX, chipY, chipW, 13, 4,
                            palette.alpha(palette.accent(), 130));
                }
                Render2D.text(ctx, label, chipX + 8, chipY + 2,
                        active ? palette.accent() : palette.textMuted());
                chips.add(new Chip(multi, e, chipX, chipY, chipW, 13));
                chipX += chipW + 5;
            }
        } else if (setting instanceof KeySetting key) {
            String label = key.displayValue();
            float pillW = Render2D.textWidth(label) + 18;
            Render2D.rounded(ctx, right - pillW, y + 7, pillW, 16, 5,
                    palette.alpha(key.listening() ? palette.accent() : 0xFFFFFF,
                            key.listening() ? 46 : 10));
            Render2D.textCentered(ctx, label, right - pillW / 2f, y + 11,
                    key.listening() ? palette.accent() : palette.textDim());
        } else if (setting instanceof ColorSetting color) {
            boolean activePicker = pickerOpen() && pickerSetting == color;
            if (activePicker) {
                Render2D.glow(ctx, right - 24, y + 6, 26, 14, 4, color.argb(), 0.45f);
            }
            Render2D.rounded(ctx, right - 24, y + 7, 26, 12, 3, color.argb() | 0xFF000000);
            Render2D.roundedStroke(ctx, right - 24, y + 7, 26, 12, 3,
                    activePicker ? palette.accent() : palette.alpha(0xFFFFFF, hover ? 120 : 55));
        } else if (setting instanceof StringSetting text) {
            float fieldX = x + 16;
            float fieldW = w - 32;
            float fieldY = y + 23;
            boolean editing = editingString == text;
            Render2D.rounded(ctx, fieldX, fieldY, fieldW, 15, 4,
                    palette.alpha(0x000000, editing ? 110 : 70));
            Render2D.roundedStroke(ctx, fieldX, fieldY, fieldW, 15, 4,
                    editing ? palette.alpha(palette.accent(), 150)
                            : palette.alpha(0xFFFFFF, hover ? 22 : 10));
            String value = text.get();
            boolean empty = value == null || value.isEmpty();
            String shown = empty ? "click to edit" : trimText(value, (int) (fieldW - 12));
            Render2D.text(ctx, shown, fieldX + 6, fieldY + 4,
                    empty ? palette.textMuted() : editing ? palette.accent() : palette.textDim());
            if (editing && (System.currentTimeMillis() / 500) % 2 == 0) {
                Render2D.rect(ctx, fieldX + 6 + Render2D.textWidth(empty ? "" : shown),
                        fieldY + 4, 1, 8, palette.accent());
            }
        }
    }

    // ------------------------------------------------------------------ themes

    private void drawThemes(DrawContext ctx, Palette palette, int mouseX, int mouseY) {
        float x = contentX() + 14;
        float top = contentY() + 12;
        float available = contentH() - 40;

        pageScroll += (pageTargetScroll - pageScroll) * 0.28f;

        Render2D.scissor(ctx, contentX() + 1, contentY(), contentW() - 2, available + 26);

        float y = top - pageScroll;
        Render2D.label(ctx, "palettes", x, y, palette.textMuted());
        Render2D.textRight(ctx, LetoWare.get().themes().presets().size() + " themes",
                contentX() + contentW() - 16, y, palette.textMuted());
        y += 18;

        int columns = 4;
        float gap = 6;
        float cardW = (contentW() - 28 - gap * (columns - 1)) / columns;
        float cardH = 36;

        int index = 0;
        for (Palette preset : LetoWare.get().themes().presets()) {
            int col = index % columns;
            int row = index / columns;
            float cx = x + col * (cardW + gap);
            float cy = y + row * (cardH + gap);
            boolean active = LetoWare.get().themes().current().name().equals(preset.name());
            boolean hover = Render2D.hovered(mouseX, mouseY, cx, cy, cardW, cardH);

            if (active) {
                Render2D.glow(ctx, cx, cy, cardW, cardH, 8, preset.accent(), 0.26f);
            }
            Render2D.rounded(ctx, cx, cy, cardW, cardH, 8,
                    palette.alpha(palette.card(), hover ? 168 : active ? 140 : 110));
            Render2D.roundedStroke(ctx, cx, cy, cardW, cardH, 8,
                    active ? palette.alpha(preset.accent(), 150)
                            : palette.alpha(0xFFFFFF, hover ? 24 : 9));

            Render2D.rounded(ctx, cx + 7, cy + 7, 10, 10, 3, preset.accent());
            Render2D.text(ctx, preset.name(), cx + 21, cy + 8,
                    active ? palette.text() : palette.textDim());

            float barX = cx + 7;
            float barW = cardW - 14;
            Render2D.rounded(ctx, barX, cy + 24, barW, 4, 2, palette.alpha(0x000000, 110));
            if (barW > 6) {
                Render2D.gradientH(ctx, barX, cy + 24, barW * 0.6f, 4,
                        preset.alpha(preset.accent(), 110), preset.accent());
            }

            themeHits.add(new ThemeHit(preset, new Hit(cx, cy, cardW, cardH)));
            index++;
        }
        int rows = (index + columns - 1) / columns;
        y += rows * (cardH + gap) + 4;

        Render2D.label(ctx, "custom accent", x, y, palette.textMuted());
        y += 16;

        for (int i = 0; i < ACCENTS.length; i++) {
            float sx = x + i * 26;
            boolean hover = Render2D.hovered(mouseX, mouseY, sx, y, 20, 20);
            int accent = ACCENTS[i] | 0xFF000000;
            if (hover) {
                Render2D.glow(ctx, sx, y, 20, 20, 6, accent, 0.55f);
            }
            Render2D.rounded(ctx, sx, y, 20, 20, 6, accent);
            Render2D.roundedStroke(ctx, sx, y, 20, 20, 6, palette.alpha(0xFFFFFF, hover ? 150 : 45));
            boolean picked = LetoWare.get().themes().customAccent()
                    && LetoWare.get().themes().accentOverride() == accent;
            if (picked) {
                Render2D.rounded(ctx, sx + 7, y + 7, 6, 6, 3, palette.alpha(0x000000, 220));
            }
            accentHits.add(new AccentHit(accent, new Hit(sx, y, 20, 20)));
        }

        // Full RGB picker entry point next to the fixed accent chips.
        float pickX = x + ACCENTS.length * 26;
        boolean pickHover = Render2D.hovered(mouseX, mouseY, pickX, y, 20, 20);
        if (pickHover) {
            Render2D.glow(ctx, pickX, y, 20, 20, 6, palette.accent(), 0.55f);
        }
        Render2D.rounded(ctx, pickX, y, 20, 20, 6, palette.alpha(palette.card(), 220));
        Render2D.gradientH(ctx, pickX + 3, y + 3, 14, 6, 0xFFFF3030, 0xFFFFFF);
        Render2D.gradientH(ctx, pickX + 3, y + 9, 14, 6, 0xFF3030FF, 0xFF30FFB0);
        Render2D.roundedStroke(ctx, pickX, y, 20, 20, 6,
                pickHover ? palette.alpha(palette.accent(), 220) : palette.alpha(0xFFFFFF, 60));
        Render2D.textCentered(ctx, "+", pickX + 10, y + 6, 0xFFFFFFFF);
        customAccentHit = new Hit(pickX, y, 20, 20);

        y += 28;
        boolean resetHover = Render2D.hovered(mouseX, mouseY, x, y, 100, 20);
        Render2D.rounded(ctx, x, y, 100, 20, 6,
                palette.alpha(0xFFFFFF, resetHover ? 16 : 8));
        Render2D.roundedStroke(ctx, x, y, 100, 20, 6,
                palette.alpha(resetHover ? palette.danger() : 0xFFFFFF, resetHover ? 120 : 12));
        Render2D.textCentered(ctx, "reset accent", x + 50, y + 6,
                resetHover ? palette.danger() : palette.textDim());
        resetAccentHit = new Hit(x, y, 100, 20);

        Render2D.unscissor(ctx);

        float total = (y + 20 + pageScroll) - top;
        pageMaxScroll = Math.max(0, total - available);
        pageTargetScroll = Math.max(0, Math.min(pageMaxScroll, pageTargetScroll));
        pageScroll = Math.max(0, Math.min(pageMaxScroll, pageScroll));
    }

    // ------------------------------------------------------------------ configs

    private void drawConfigs(DrawContext ctx, Palette palette, int mouseX, int mouseY) {
        float x = contentX() + 14;
        float y = contentY() + 12;
        Render2D.label(ctx, "configs", x, y, palette.textMuted());
        y += 18;

        float fieldW = contentW() - 160;
        Render2D.rounded(ctx, x, y, fieldW, 24, 7,
                palette.alpha(0x000000, configFieldFocused ? 100 : 70));
        Render2D.roundedStroke(ctx, x, y, fieldW, 24, 7,
                configFieldFocused ? palette.alpha(palette.accent(), 140)
                        : palette.alpha(0xFFFFFF, 12));
        String shown = newConfig.isEmpty() && !configFieldFocused ? "new config name" : newConfig;
        Render2D.text(ctx, shown, x + 10, y + 8,
                newConfig.isEmpty() ? palette.textMuted() : palette.text());
        if (configFieldFocused && (System.currentTimeMillis() / 500) % 2 == 0) {
            Render2D.rect(ctx, x + 10 + Render2D.textWidth(newConfig), y + 8, 1, 9, palette.accent());
        }
        configFieldHit = new Hit(x, y, fieldW, 24);

        boolean createHover = Render2D.hovered(mouseX, mouseY, x + contentW() - 138, y, 76, 24);
        Render2D.rounded(ctx, x + contentW() - 138, y, 76, 24, 7,
                palette.alpha(palette.accent(), createHover ? 240 : 200));
        Render2D.textCentered(ctx, "create", x + contentW() - 100, y + 8,
                palette.alpha(palette.background(), 255));
        configCreateHit = new Hit(x + contentW() - 138, y, 76, 24);

        boolean saveHover = Render2D.hovered(mouseX, mouseY, x + contentW() - 56, y, 42, 24);
        Render2D.rounded(ctx, x + contentW() - 56, y, 42, 24, 7,
                palette.alpha(0xFFFFFF, saveHover ? 18 : 8));
        Render2D.textCentered(ctx, "save", x + contentW() - 35, y + 8, palette.textDim());
        configSaveHit = new Hit(x + contentW() - 56, y, 42, 24);
        y += 32;

        for (String name : new ArrayList<>(LetoWare.get().config().names())) {
            boolean active = name.equals(LetoWare.get().config().active());
            boolean hover = Render2D.hovered(mouseX, mouseY, x, y, contentW() - 28, 26);
            Render2D.rounded(ctx, x, y, contentW() - 28, 26, 7,
                    palette.alpha(palette.card(), hover ? 160 : active ? 140 : 104));
            Render2D.roundedStroke(ctx, x, y, contentW() - 28, 26, 7,
                    palette.alpha(active ? palette.accent() : 0xFFFFFF, active ? 80 : 8));
            Render2D.rounded(ctx, x + 10, y + 10, 6, 6, 2,
                    active ? palette.accent() : palette.alpha(0xFFFFFF, 40));
            Render2D.text(ctx, name, x + 24, y + 9, palette.text());
            Render2D.textRight(ctx, active ? "active" : "load", x + contentW() - 74, y + 9,
                    active ? palette.accent() : palette.textMuted());
            Render2D.textRight(ctx, "delete", x + contentW() - 40, y + 9, palette.danger());
            configHits.add(new ConfigHit(name, new Hit(x, y, contentW() - 28, 26)));
            y += 30;
        }
    }

    // ------------------------------------------------------------------ radio

    private static final int RADIO_PER_COLUMN = 11;
    private static final float RADIO_ROW = 21f;
    private static final float RADIO_GAP = 2f;

    private com.leto.ware.modules.misc.Radio radioModule() {
        Module module = LetoWare.get().modules().byName("Radio");
        return module instanceof com.leto.ware.modules.misc.Radio radio ? radio : null;
    }

    private float radioListTop() {
        return contentY() + 62;
    }

    private float radioColumnWidth() {
        return (contentW() - 44) / 2f;
    }

    private void drawRadio(DrawContext ctx, Palette palette, int mouseX, int mouseY) {
        RadioManager radio = RadioManager.get();
        float cx = contentX() + 14;
        float top = contentY() + 12;

        Render2D.rounded(ctx, cx, top, contentW() - 28, 42, 8, palette.alpha(palette.card(), 120));
        Render2D.roundedStroke(ctx, cx, top, contentW() - 28, 42, 8, palette.alpha(0xFFFFFF, 9));
        Render2D.rounded(ctx, cx + 1, top + 10, 2, 22, 1, palette.accent());
        Render2D.label(ctx, "now playing", cx + 12, top + 7, palette.textMuted());
        Render2D.text(ctx, radio.station().name(), cx + 12, top + 17, palette.text());
        String line = radio.track().isEmpty() ? radio.station().genre() : radio.track();
        Render2D.text(ctx, trimText(line, contentW() - 160), cx + 12, top + 28, palette.textDim());

        String state = radio.paused() ? "paused" : radio.playing() ? "live" : "off";
        int stateColor = radio.paused() ? palette.textMuted()
                : radio.playing() ? palette.accent() : palette.danger();
        Render2D.textRight(ctx, state, contentX() + contentW() - 28, top + 7, stateColor);

        List<RadioManager.Station> stations = radio.stations();
        float colW = radioColumnWidth();
        for (int i = 0; i < stations.size(); i++) {
            int column = i / RADIO_PER_COLUMN;
            int row = i % RADIO_PER_COLUMN;
            float x = cx + column * (colW + 16);
            float y = radioListTop() + row * (RADIO_ROW + RADIO_GAP);
            boolean active = i == radio.stationIndex();
            boolean hover = Render2D.hovered(mouseX, mouseY, x, y, colW, RADIO_ROW);
            if (active) {
                Render2D.rounded(ctx, x, y, colW, RADIO_ROW, 6, palette.alpha(palette.accent(), 26));
                Render2D.rounded(ctx, x + 5, y + 6, 2, 9, 1, palette.accent());
            } else if (hover) {
                Render2D.rounded(ctx, x, y, colW, RADIO_ROW, 6, palette.alpha(0xFFFFFF, 9));
            }

            RadioManager.Station station = stations.get(i);
            Render2D.text(ctx, trimText(station.name(), colW - 60), x + 12, y + 3,
                    active ? palette.text() : palette.textDim());
            Render2D.label(ctx, trimText(station.genre(), colW - 26), x + 12, y + 12,
                    palette.textMuted());
            if (radio.playing() && active && !radio.paused()) {
                Render2D.textRight(ctx, ">", x + colW - 10, y + 6, palette.accent());
            }
        }

        float base = contentY() + contentH() - 46;
        radioVolumeX = cx + 56;
        radioVolumeY = base + 9;
        radioVolumeW = 118;
        radioPauseY = base - 1;

        Render2D.label(ctx, "volume", cx, base + 4, palette.textMuted());
        Render2D.rounded(ctx, radioVolumeX, radioVolumeY, radioVolumeW, 4, 2,
                palette.alpha(0xFFFFFF, 16));
        Render2D.rounded(ctx, radioVolumeX, radioVolumeY, radioVolumeW * radio.volume(), 4, 2,
                palette.accent());
        Render2D.rounded(ctx, radioVolumeX + radioVolumeW * radio.volume() - 2, radioVolumeY - 3,
                4, 10, 2, palette.text());
        Render2D.text(ctx, Math.round(radio.volume() * 100) + "%",
                radioVolumeX + radioVolumeW + 10, base + 4, palette.textDim());

        boolean pauseHover = Render2D.hovered(mouseX, mouseY, cx, radioPauseY, 92, 20);
        Render2D.rounded(ctx, cx, radioPauseY, 92, 20, 6,
                palette.alpha(0xFFFFFF, pauseHover ? 16 : 8));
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
        List<RadioManager.Station> stations = RadioManager.get().stations();
        for (int i = 0; i < stations.size(); i++) {
            int column = i / RADIO_PER_COLUMN;
            int row = i % RADIO_PER_COLUMN;
            float x = cx + column * (colW + 16);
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
        float y = panelY + panelH - 18;
        float x = contentX() + 16;
        Render2D.rect(ctx, contentX() + 1, y - 7, contentW() - 2, 1, palette.alpha(0xFFFFFF, 7));

        Render2D.text(ctx, "bypass " + com.leto.ware.bypass.Bypass.detected(), x, y, palette.textMuted());

        int enabled = 0;
        for (Module module : LetoWare.get().modules().all()) {
            if (module.enabled()) {
                enabled++;
            }
        }
        Render2D.textRight(ctx, enabled + " live  /  " + LetoWare.get().modules().all().size() + " total",
                panelX + panelW - 18, y, palette.textDim());
    }

    // ------------------------------------------------------------------ skins

    private void drawSkins(DrawContext ctx, Palette palette, int mouseX, int mouseY) {
        float x = contentX() + 14;
        float y = contentY() + 12;

        pageScroll += (pageTargetScroll - pageScroll) * 0.28f;

        float cursor = x;
        for (String page : SKIN_PAGES) {
            float w = Render2D.textWidth(page) + 18;
            boolean active = skinPage.equals(page);
            boolean hover = Render2D.hovered(mouseX, mouseY, cursor, y, w, 22);
            Render2D.rounded(ctx, cursor, y, w, 22, 6,
                    palette.alpha(active ? palette.accent() : 0xFFFFFF, active ? 36 : hover ? 12 : 6));
            if (active) {
                Render2D.roundedStroke(ctx, cursor, y, w, 22, 6, palette.alpha(palette.accent(), 130));
            }
            Render2D.text(ctx, page, cursor + 9, y + 7,
                    active ? palette.accent() : palette.textDim());
            skinTabs.add(new TabHit(page, new Hit(cursor, y, w, 22)));
            cursor += w + 6;
        }
        Render2D.textRight(ctx, currentSkin().toLowerCase(Locale.ROOT),
                contentX() + contentW() - 16, y + 7, palette.textMuted());

        List<SkinOption> options = skinOptions();
        float gridTop = y + 32;
        float available = contentY() + contentH() - 24 - gridTop;

        Render2D.scissor(ctx, contentX() + 1, gridTop - 2, contentW() - 2, available + 2);

        float gap = 8;
        float cardW = (contentW() - 28 - gap * 3) / 4f;
        float cardH = 84;
        float gridY = gridTop - pageScroll;

        for (int i = 0; i < options.size(); i++) {
            SkinOption option = options.get(i);
            float cx = x + (i % 4) * (cardW + gap);
            float cy = gridY + (i / 4) * (cardH + gap);
            boolean hover = Render2D.hovered(mouseX, mouseY, cx, cy, cardW, cardH);

            if (option.selected()) {
                Render2D.glow(ctx, cx, cy, cardW, cardH, 8, palette.accent(), 0.26f);
            }
            Render2D.rounded(ctx, cx, cy, cardW, cardH, 8,
                    palette.alpha(palette.card(), option.selected() ? 140 : hover ? 150 : 104));
            Render2D.roundedStroke(ctx, cx, cy, cardW, cardH, 8,
                    option.selected() ? palette.alpha(palette.accent(), 160)
                            : palette.alpha(0xFFFFFF, hover ? 22 : 8));

            float preview = 44;
            float px = cx + (cardW - preview) / 2f;
            float py = cy + 8;
            if (option.art() != null) {
                SkinPreview.draw(ctx, option.group() + "/" + option.key(), option.art(), px, py, preview);
            } else {
                Render2D.glassWell(ctx, px, py, preview, preview, 5);
                Render2D.textCentered(ctx, option.note(), cx + cardW / 2f, py + preview / 2f - 4,
                        palette.textMuted());
            }
            Render2D.textCentered(ctx, option.label(), cx + cardW / 2f, cy + cardH - 16,
                    option.selected() ? palette.accent() : palette.textDim());

            skinCells.add(new SkinCell(i, cx, cy, cardW, cardH));
        }

        Render2D.unscissor(ctx);

        float total = (options.size() + 3) / 4 * (cardH + gap);
        pageMaxScroll = Math.max(0, total - available - 2);
        pageTargetScroll = Math.max(0, Math.min(pageMaxScroll, pageTargetScroll));
        pageScroll = Math.max(0, Math.min(pageMaxScroll, pageScroll));

        Render2D.text(ctx, "images: " + trimText(
                        com.leto.ware.config.ConfigManager.home().resolve("skins").toString(),
                        contentW() - 70),
                x, contentY() + contentH() - 16, palette.textMuted());
    }

    private List<SkinOption> skinOptions() {
        List<SkinOption> out = new ArrayList<>();
        switch (skinPage) {
            case "Spears" -> {
                SpearSkin module = LetoWare.get().modules().get(SpearSkin.class);
                for (SkinPack.Spear value : SkinPack.Spear.values()) {
                    out.add(new SkinOption("Spears", skinLabel(value), SkinPack.artKey(value),
                            SkinPack.previewSpear(value), module.setting().get() == value, "no png"));
                }
            }
            case "Axes" -> {
                AxeSkin module = LetoWare.get().modules().get(AxeSkin.class);
                for (SkinPack.Axe value : SkinPack.Axe.values()) {
                    out.add(new SkinOption("Axes", skinLabel(value), SkinPack.artKey(value),
                            SkinPack.previewAxe(value), module.setting().get() == value, "no png"));
                }
            }
            case "Maces" -> {
                com.leto.ware.modules.render.MaceSkin module = LetoWare.get().modules().get(com.leto.ware.modules.render.MaceSkin.class);
                for (SkinPack.Mace value : SkinPack.Mace.values()) {
                    out.add(new SkinOption("Maces", skinLabel(value), SkinPack.artKey(value),
                            SkinPack.previewMace(value), module.setting().get() == value, "no png"));
                }
            }
            case "Shields" -> {
                ShieldSkin module = LetoWare.get().modules().get(ShieldSkin.class);
                for (SkinPack.Shield value : SkinPack.Shield.values()) {
                    out.add(new SkinOption("Shields", skinLabel(value), SkinPack.artKey(value),
                            SkinPack.previewShield(value), module.setting().get() == value, "no png"));
                }
            }
            case "Bows" -> {
                BowSkin module = LetoWare.get().modules().get(BowSkin.class);
                for (SkinPack.Bow value : SkinPack.Bow.values()) {
                    out.add(new SkinOption("Bows", skinLabel(value), SkinPack.artKey(value),
                            SkinPack.previewBow(value), module.setting().get() == value, "no png"));
                }
            }
            case "Totems" -> {
                TotemSkin module = LetoWare.get().modules().get(TotemSkin.class);
                for (SkinPack.Totem value : SkinPack.Totem.values()) {
                    out.add(new SkinOption("Totems", skinLabel(value), SkinPack.artKey(value),
                            SkinPack.previewTotem(value), module.setting().get() == value, "no png"));
                }
            }
            case "Blocks" -> {
                BlockSkin module = LetoWare.get().modules().get(BlockSkin.class);
                for (SkinPack.Block value : SkinPack.Block.values()) {
                    out.add(new SkinOption("Blocks", skinLabel(value), SkinPack.artKey(value),
                            SkinPack.previewBlock(value), module.setting().get() == value, "no png"));
                }
            }
            default -> {
                SwordSkin module = LetoWare.get().modules().get(SwordSkin.class);
                for (SkinPack.Sword value : SkinPack.Sword.values()) {
                    out.add(new SkinOption("Knives", skinLabel(value), SkinPack.artKey(value),
                            SkinPack.previewSword(value), module.setting().get() == value, "no png"));
                }
            }
        }
        return out;
    }

    private String currentSkin() {
        return switch (skinPage) {
            case "Spears" -> LetoWare.get().modules().get(SpearSkin.class).setting().displayValue();
            case "Axes" -> LetoWare.get().modules().get(AxeSkin.class).setting().displayValue();
            case "Maces" -> LetoWare.get().modules().get(com.leto.ware.modules.render.MaceSkin.class).setting().displayValue();
            case "Shields" -> LetoWare.get().modules().get(ShieldSkin.class).setting().displayValue();
            case "Bows" -> LetoWare.get().modules().get(BowSkin.class).setting().displayValue();
            case "Totems" -> LetoWare.get().modules().get(TotemSkin.class).setting().displayValue();
            case "Blocks" -> LetoWare.get().modules().get(BlockSkin.class).setting().displayValue();
            default -> LetoWare.get().modules().get(SwordSkin.class).setting().displayValue();
        };
    }

    private void applySkin(int index) {
        switch (skinPage) {
            case "Spears" -> {
                SkinPack.Spear[] values = SkinPack.Spear.values();
                if (index >= 0 && index < values.length) {
                    LetoWare.get().modules().get(SpearSkin.class).choose(values[index]);
                }
            }
            case "Axes" -> {
                SkinPack.Axe[] values = SkinPack.Axe.values();
                if (index >= 0 && index < values.length) {
                    LetoWare.get().modules().get(AxeSkin.class).choose(values[index]);
                }
            }
            case "Maces" -> {
                SkinPack.Mace[] values = SkinPack.Mace.values();
                if (index >= 0 && index < values.length) {
                    LetoWare.get().modules().get(com.leto.ware.modules.render.MaceSkin.class).choose(values[index]);
                }
            }
            case "Shields" -> {
                SkinPack.Shield[] values = SkinPack.Shield.values();
                if (index >= 0 && index < values.length) {
                    LetoWare.get().modules().get(ShieldSkin.class).choose(values[index]);
                }
            }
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
            case "Blocks" -> {
                SkinPack.Block[] values = SkinPack.Block.values();
                if (index >= 0 && index < values.length) {
                    LetoWare.get().modules().get(BlockSkin.class).choose(values[index]);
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

    // ------------------------------------------------------------------ colour picker

    private boolean pickerOpen() {
        return pickerSetting != null || pickerAccent;
    }

    private void openColorPicker(ColorSetting setting, float anchorX, float anchorY) {
        pickerSetting = setting;
        pickerAccent = false;
        preparePicker(setting.argb() | 0xFF000000);
        placePicker(anchorX, anchorY);
    }

    private void openAccentPicker(float anchorX, float anchorY) {
        pickerSetting = null;
        pickerAccent = true;
        var themes = LetoWare.get().themes();
        int initial = themes.customAccent() ? themes.accentOverride() : themes.accent();
        preparePicker(initial | 0xFF000000);
        placePicker(anchorX, anchorY);
    }

    private void preparePicker(int color) {
        pickerColor = color;
        float[] hsv = java.awt.Color.RGBtoHSB((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, null);
        pickerHue = hsv[0];
        pickerSat = hsv[1];
        pickerVal = hsv[2];
        pickerHex = String.format(Locale.ROOT, "%06X", color & 0xFFFFFF);
        pickerHexEdit = false;
        pickerDrag = -1;
    }

    private void placePicker(float anchorX, float anchorY) {
        pickerX = Math.max(8f, Math.min(width - PICKER_W - 8f, anchorX - PICKER_W + 24f));
        pickerY = Math.max(8f, Math.min(height - PICKER_H - 8f, anchorY - 24f));
    }

    private void closeColorPicker() {
        pickerSetting = null;
        pickerAccent = false;
        pickerDrag = -1;
        pickerHexEdit = false;
    }

    private void pushPickerColor(int argb) {
        int opaque = 0xFF000000 | (argb & 0xFFFFFF);
        pickerColor = opaque;
        pickerHex = String.format(Locale.ROOT, "%06X", opaque & 0xFFFFFF);
        if (pickerSetting != null) {
            pickerSetting.set(opaque);
            LetoWare.get().config().markDirty();
        } else if (pickerAccent) {
            LetoWare.get().themes().setCustomAccent(opaque);
        }
    }

    private void applyPickerHsv() {
        int rgb = java.awt.Color.HSBtoRGB(pickerHue, pickerSat, pickerVal) & 0xFFFFFF;
        pushPickerColor(0xFF000000 | rgb);
    }

    private void setPickerRgb(int r, int g, int b) {
        r = Math.max(0, Math.min(255, r));
        g = Math.max(0, Math.min(255, g));
        b = Math.max(0, Math.min(255, b));
        float[] hsv = java.awt.Color.RGBtoHSB(r, g, b, null);
        pickerHue = hsv[0];
        pickerSat = hsv[1];
        pickerVal = hsv[2];
        pushPickerColor(0xFF000000 | (r << 16) | (g << 8) | b);
    }

    private void exitPickerHexEdit() {
        if (!pickerHexEdit) {
            return;
        }
        pickerHexEdit = false;
        pickerHex = String.format(Locale.ROOT, "%06X", pickerColor & 0xFFFFFF);
    }

    private static String hex6(int color) {
        return String.format(Locale.ROOT, "%06X", color & 0xFFFFFF);
    }

    private void drawColorPicker(DrawContext ctx, Palette palette, int mouseX, int mouseY) {
        if (!pickerOpen()) {
            return;
        }
        float px = pickerX;
        float py = pickerY;
        Render2D.shadow(ctx, px, py, PICKER_W, PICKER_H, 10, 140);
        Render2D.rounded(ctx, px, py, PICKER_W, PICKER_H, 10, palette.alpha(palette.panel(), 250));
        Render2D.roundedStroke(ctx, px, py, PICKER_W, PICKER_H, 10,
                palette.alpha(palette.accent(), 140));

        String title = pickerSetting != null ? pickerSetting.name() : "Custom accent";
        Render2D.text(ctx, trimText(title, PICKER_W - 44), px + 10, py + 7, palette.text());
        boolean closeHover = Render2D.hovered(mouseX, mouseY, px + PICKER_W - 24, py + 4, 18, 14);
        Render2D.textCentered(ctx, "x", px + PICKER_W - 15, py + 7,
                closeHover ? palette.danger() : palette.textMuted());

        // Saturation / value square for the active hue.
        float sx = px + 10;
        float sy = py + 24;
        float sw = PICKER_W - 20;
        float sh = 74;
        int pure = 0xFF000000 | (java.awt.Color.HSBtoRGB(pickerHue, 1f, 1f) & 0xFFFFFF);
        Render2D.gradientH(ctx, sx, sy, sw, sh, 0xFFFFFFFF, pure);
        Render2D.gradientV(ctx, sx, sy, sw, sh, 0x00000000, 0xFF000000);
        Render2D.roundedStroke(ctx, sx, sy, sw, sh, 4, palette.alpha(0xFFFFFF, 45));
        float mx = sx + pickerSat * sw;
        float my = sy + (1f - pickerVal) * sh;
        Render2D.rounded(ctx, mx - 4, my - 4, 8, 8, 4, 0xFF101010);
        Render2D.rounded(ctx, mx - 3, my - 3, 6, 6, 3, 0xFFFFFFFF);

        // Hue strip.
        float hx = px + 10;
        float hy = py + 104;
        float hw = PICKER_W - 20;
        float hh = 10;
        for (int i = 0; i < 6; i++) {
            float t0 = i / 6f;
            float t1 = (i + 1) / 6f;
            int c0 = 0xFF000000 | (java.awt.Color.HSBtoRGB(t0, 1f, 1f) & 0xFFFFFF);
            int c1 = 0xFF000000 | (java.awt.Color.HSBtoRGB(t1, 1f, 1f) & 0xFFFFFF);
            Render2D.gradientH(ctx, hx + hw * t0, hy, Math.max(1, hw / 6f), hh, c0, c1);
        }
        Render2D.roundedStroke(ctx, hx, hy, hw, hh, 3, palette.alpha(0xFFFFFF, 55));
        float hmark = hx + pickerHue * hw;
        Render2D.rect(ctx, hmark - 1.5f, hy - 2, 3, hh + 4, 0xFF101010);
        Render2D.rect(ctx, hmark - 0.5f, hy - 1, 1, hh + 2, 0xFFFFFFFF);

        // R/G/B sliders.
        int r = (pickerColor >> 16) & 0xFF;
        int g = (pickerColor >> 8) & 0xFF;
        int b = pickerColor & 0xFF;
        int[] channels = {r, g, b};
        String[] labels = {"R", "G", "B"};
        int[] channelColors = {0xFFFF3A3A, 0xFF3AFF6A, 0xFF3A8CFF};
        for (int i = 0; i < 3; i++) {
            float ry = py + 124 + i * 18;
            Render2D.text(ctx, labels[i], px + 10, ry + 2, palette.textDim());
            float bx = px + 28;
            float bw = PICKER_W - 28 - 36;
            float by = ry + 6;
            Render2D.rounded(ctx, bx, by, bw, 4, 2, palette.alpha(0x000000, 120));
            float frac = channels[i] / 255f;
            if (frac > 0.01f) {
                Render2D.gradientH(ctx, bx, by, Math.max(2f, bw * frac), 4,
                        0xFF151515, channelColors[i]);
            }
            Render2D.rounded(ctx, bx + bw * frac - 2, by - 3, 4, 10, 2, 0xFFFFFFFF);
            Render2D.textRight(ctx, String.valueOf(channels[i]), px + PICKER_W - 10, ry + 2,
                    palette.textDim());
        }

        // Hex field and live preview swatch.
        float hexY = py + 184;
        Render2D.rounded(ctx, px + 10, hexY, 38, 18, 5, pickerColor);
        Render2D.roundedStroke(ctx, px + 10, hexY, 38, 18, 5, palette.alpha(0xFFFFFF, 70));
        Render2D.rounded(ctx, px + 54, hexY, 100, 18, 5,
                palette.alpha(0x000000, pickerHexEdit ? 130 : 80));
        Render2D.roundedStroke(ctx, px + 54, hexY, 100, 18, 5,
                pickerHexEdit ? palette.alpha(palette.accent(), 170)
                        : palette.alpha(0xFFFFFF, 20));
        String shownHex = pickerHexEdit ? pickerHex : "#" + hex6(pickerColor);
        Render2D.text(ctx, pickerHexEdit ? shownHex : shownHex, px + 58, hexY + 5, palette.text());
        if (pickerHexEdit && (System.currentTimeMillis() / 500) % 2 == 0) {
            Render2D.rect(ctx, px + 58 + Render2D.textWidth(pickerHex), hexY + 5, 1, 8,
                    palette.accent());
        }
        Render2D.textRight(ctx, "hex", px + PICKER_W - 10, hexY + 5, palette.textMuted());

        // Palette quick-pick swatches.
        float swY = py + 212;
        float swW = 18f;
        float gap = (PICKER_W - 20 - PICKER_PRESETS.length * swW) / (PICKER_PRESETS.length - 1);
        for (int i = 0; i < PICKER_PRESETS.length; i++) {
            float x = px + 10 + i * (swW + gap);
            boolean hover = Render2D.hovered(mouseX, mouseY, x, swY, swW, 18);
            int swatch = PICKER_PRESETS[i];
            Render2D.rounded(ctx, x, swY, swW, 18, 4, swatch);
            Render2D.roundedStroke(ctx, x, swY, swW, 18, 4,
                    (swatch & 0xFFFFFF) == (pickerColor & 0xFFFFFF)
                            ? palette.alpha(palette.accent(), 255)
                            : palette.alpha(0xFFFFFF, hover ? 160 : 55));
        }
    }

    private boolean pickerClick(double mouseX, double mouseY, int button) {
        float px = pickerX;
        float py = pickerY;
        if (!Render2D.hovered(mouseX, mouseY, px, py, PICKER_W, PICKER_H)) {
            closeColorPicker();
            return true;
        }
        if (Render2D.hovered(mouseX, mouseY, px + PICKER_W - 24, py + 4, 18, 14)) {
            closeColorPicker();
            return true;
        }
        if (pickerHexEdit) {
            pickerHex = String.format(Locale.ROOT, "%06X", pickerColor & 0xFFFFFF);
        }
        pickerHexEdit = false;

        float sx = px + 10;
        float sy = py + 24;
        float sw = PICKER_W - 20;
        float sh = 74;
        if (Render2D.hovered(mouseX, mouseY, sx, sy, sw, sh)) {
            pickerDrag = 0;
            updatePickerDrag(mouseX, mouseY);
            return true;
        }
        float hx = px + 10;
        float hy = py + 104;
        float hw = PICKER_W - 20;
        if (Render2D.hovered(mouseX, mouseY, hx, hy - 3, hw, 16)) {
            pickerDrag = 1;
            updatePickerDrag(mouseX, mouseY);
            return true;
        }
        for (int i = 0; i < 3; i++) {
            float ry = py + 124 + i * 18;
            if (Render2D.hovered(mouseX, mouseY, px + 24, ry, PICKER_W - 60, 16)) {
                pickerDrag = 2 + i;
                updatePickerDrag(mouseX, mouseY);
                return true;
            }
        }
        if (Render2D.hovered(mouseX, mouseY, px + 54, py + 184, 100, 18)) {
            pickerHexEdit = true;
            pickerHex = "";
            return true;
        }
        float swY = py + 212;
        float swW = 18f;
        float gap = (PICKER_W - 20 - PICKER_PRESETS.length * swW) / (PICKER_PRESETS.length - 1);
        for (int i = 0; i < PICKER_PRESETS.length; i++) {
            float x = px + 10 + i * (swW + gap);
            if (Render2D.hovered(mouseX, mouseY, x, swY, swW, 18)) {
                int c = PICKER_PRESETS[i];
                setPickerRgb((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF);
                return true;
            }
        }
        return true;
    }

    private void updatePickerDrag(double mouseX, double mouseY) {
        if (!pickerOpen()) {
            return;
        }
        float px = pickerX;
        float py = pickerY;
        switch (pickerDrag) {
            case 0 -> {
                float sx = px + 10;
                float sy = py + 24;
                float sw = PICKER_W - 20;
                float sh = 74;
                pickerSat = clamp01((float) ((mouseX - sx) / sw));
                pickerVal = 1f - clamp01((float) ((mouseY - sy) / sh));
                applyPickerHsv();
            }
            case 1 -> {
                float hx = px + 10;
                float hw = PICKER_W - 20;
                pickerHue = clamp01((float) ((mouseX - hx) / hw));
                if (pickerSat < 0.001f && pickerVal < 0.001f) {
                    pickerSat = 1f;
                    pickerVal = 1f;
                }
                applyPickerHsv();
            }
            case 2, 3, 4 -> {
                int index = pickerDrag - 2;
                float bx = px + 28;
                float bw = PICKER_W - 28 - 36;
                float frac = clamp01((float) ((mouseX - bx) / bw));
                int value = Math.round(frac * 255f);
                int r = (pickerColor >> 16) & 0xFF;
                int g = (pickerColor >> 8) & 0xFF;
                int b = pickerColor & 0xFF;
                if (index == 0) {
                    r = value;
                } else if (index == 1) {
                    g = value;
                } else {
                    b = value;
                }
                setPickerRgb(r, g, b);
            }
            default -> {
            }
        }
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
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
        if (pickerOpen()) {
            return pickerClick(mouseX, mouseY, button);
        }
        // Search + close first: they sit in the header, nothing overlaps them.
        float searchY = panelY + 13;
        float closeSize = 26;
        float searchW = contentW() - 14 - 14 - closeSize - 8;
        if (Render2D.hovered(mouseX, mouseY, contentX() + 14, searchY, searchW, closeSize)) {
            searchFocused = true;
            return true;
        }
        if (Render2D.hovered(mouseX, mouseY, contentX() + 14 + searchW + 8, searchY, closeSize, closeSize)) {
            close();
            return true;
        }
        searchFocused = false;

        // Rail
        float sx = panelX + 14;
        float sy = panelY + 14 + 46 + 15;
        for (String entry : NAV) {
            if (Render2D.hovered(mouseX, mouseY, sx, sy, SIDEBAR_WIDTH - 28, 19)) {
                selected = entry;
                lastCategory = entry;
                scroll = 0;
                targetScroll = 0;
                pageScroll = 0;
                pageTargetScroll = 0;
                expanded = null;
                searchFocused = false;
                editingString = null;
                return true;
            }
            sy += 21;
        }
        float by = panelY + panelH - 66;
        if (Render2D.hovered(mouseX, mouseY, sx, by, SIDEBAR_WIDTH - 28, 22)) {
            selected = "Themes";
            return true;
        }
        if (Render2D.hovered(mouseX, mouseY, sx, by + 26, SIDEBAR_WIDTH - 28, 28)) {
            selected = "Configs";
            return true;
        }

        if (selected.equals("Themes")) {
            if (mouseY < contentY() || mouseY > contentY() + contentH() - 14) {
                return true;
            }
            if (customAccentHit != null && customAccentHit.inside(mouseX, mouseY)) {
                openAccentPicker(customAccentHit.x(), customAccentHit.y());
                return true;
            }
            for (ThemeHit hit : themeHits) {
                if (hit.hit().inside(mouseX, mouseY)) {
                    LetoWare.get().themes().select(hit.palette());
                    LetoWare.get().themes().clearCustomAccent();
                    return true;
                }
            }
            for (AccentHit hit : accentHits) {
                if (hit.hit().inside(mouseX, mouseY)) {
                    LetoWare.get().themes().setCustomAccent(hit.color());
                    return true;
                }
            }
            if (resetAccentHit != null && resetAccentHit.inside(mouseX, mouseY)) {
                LetoWare.get().themes().clearCustomAccent();
                return true;
            }
            return true;
        }

        if (selected.equals("Configs")) {
            if (configFieldHit != null && configFieldHit.inside(mouseX, mouseY)) {
                configFieldFocused = true;
                return true;
            }
            if (configCreateHit != null && configCreateHit.inside(mouseX, mouseY)) {
                commitNewConfig();
                return true;
            }
            if (configSaveHit != null && configSaveHit.inside(mouseX, mouseY)) {
                LetoWare.get().config().save();
                return true;
            }
            configFieldFocused = false;
            for (ConfigHit hit : configHits) {
                if (hit.hit().inside(mouseX, mouseY)) {
                    float loadX = hit.hit().x() + hit.hit().w() - 82;
                    float deleteX = hit.hit().x() + hit.hit().w() - 46;
                    if (mouseX >= deleteX) {
                        LetoWare.get().config().delete(hit.name());
                    } else if (mouseX >= loadX) {
                        LetoWare.get().config().load(hit.name());
                    }
                    return true;
                }
            }
            return true;
        }
        configFieldFocused = false;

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

        if (selected.equals("Skins")) {
            float gridTop = contentY() + 44;
            if (mouseY > gridTop && mouseY > contentY() + contentH() - 22) {
                return true;
            }
            for (TabHit tab : skinTabs) {
                if (tab.hit().inside(mouseX, mouseY)) {
                    skinPage = tab.page();
                    pageScroll = 0;
                    pageTargetScroll = 0;
                    return true;
                }
            }
            for (SkinCell cell : skinCells) {
                if (Render2D.hovered(mouseX, mouseY, cell.x(), cell.y(), cell.w(), cell.h())) {
                    applySkin(cell.index());
                    return true;
                }
            }
            return true;
        }

        // Module cards. Nothing is clickable outside the visible band.
        float visibleTop = gridTop() - 2;
        float visibleBottom = gridBottom() + 2;
        if (mouseY < visibleTop || mouseY > visibleBottom) {
            return false;
        }

        for (Card card : cards) {
            Module module = card.module();
            float stripY = card.y() + CARD_HEIGHT - 19;
            if (button == 0) {
                if (Render2D.hovered(mouseX, mouseY, card.x() + card.w() - 30, stripY - 1, 16, 16)) {
                    expanded = expanded == module ? null : module;
                    capturingBind = null;
                    editingString = null;
                    return true;
                }
                if (Render2D.hovered(mouseX, mouseY, card.x() + card.w() - 50, stripY - 1, 16, 16)) {
                    module.setFavourite(!module.favourite());
                    return true;
                }
                String bindLabel = "bind " + Setting.keyName(module.bind());
                float chipW = Render2D.textWidth(bindLabel) + 16;
                if (Render2D.hovered(mouseX, mouseY, card.x() + 12, stripY, chipW, 14)) {
                    capturingBind = capturingBind == module ? null : module;
                    capturing = null;
                    return true;
                }
            }
            if (Render2D.hovered(mouseX, mouseY, card.x(), card.y(), card.w(), CARD_HEIGHT)) {
                module.toggle();
                return true;
            }
        }

        for (Chip chip : chips) {
            if (Render2D.hovered(mouseX, mouseY, chip.x(), chip.y(), chip.w(), chip.h())) {
                toggleChip(chip.setting(), chip.value());
                return true;
            }
        }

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
                boolean right = mouseX > row.x() + row.w() / 2f;
                mode.cycle(right ? 1 : -1);
            } else if (setting instanceof KeySetting key) {
                key.startListening();
                capturing = key;
            } else if (setting instanceof StringSetting text) {
                editingString = editingString == text ? null : text;
                searchFocused = false;
            } else if (setting instanceof ColorSetting color) {
                openColorPicker(color, row.x() + row.w() + 16, row.y() + row.h() / 2f);
            }
            return true;
        }

        return false;
    }

    private void applySlider(NumberSetting number, SettingRow row, double mouseX) {
        float barX = row.x() + 16;
        float barW = row.w() - 32;
        double fraction = Math.max(0, Math.min(1, (mouseX - barX) / barW));
        number.set(number.min() + fraction * (number.max() - number.min()));
    }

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
        if (pickerOpen()) {
            if (pickerDrag >= 0) {
                updatePickerDrag(mouseX, mouseY);
            }
            return true;
        }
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
        if (pickerOpen()) {
            pickerDrag = -1;
            return true;
        }
        draggingRadio = false;
        draggingSlider = false;
        draggingRow = null;
        return false;
    }

    @SuppressWarnings("unchecked")
    private static void toggleChip(MultiSetting<?> multi, Enum<?> constant) {
        ((MultiSetting) multi).toggle(constant);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseX > contentX() && mouseY > contentY() && mouseY < gridBottom()) {
            if (selected.equals("Themes") || selected.equals("Skins")) {
                pageTargetScroll -= (float) verticalAmount * 30f;
                return true;
            }
            if (!selected.equals("Configs") && !selected.equals("Radio")) {
                targetScroll -= (float) verticalAmount * 28f;
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private boolean onChar(char chr, int modifiers) {
        if (pickerOpen()) {
            if (pickerHexEdit && pickerHex.length() < 6) {
                char c = Character.toUpperCase(chr);
                if ((c >= '0' && c <= '9') || (c >= 'A' && c <= 'F')) {
                    pickerHex += c;
                    if (pickerHex.length() == 6) {
                        int rgb = Integer.parseInt(pickerHex, 16);
                        setPickerRgb((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
                    }
                }
            }
            return true;
        }
        if (editingString != null) {
            // String settings are short identifiers (enchantment ids, sign
            // lines), so the gate is a length cap rather than a whitelist:
            // separators and spaces are meaningful there.
            if (chr >= ' ' && editingString.get().length() < 96) {
                editingString.set(editingString.get() + chr);
                LetoWare.get().config().markDirty();
            }
            return true;
        }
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
        if (pickerOpen()) {
            if (pickerHexEdit) {
                if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !pickerHex.isEmpty()) {
                    pickerHex = pickerHex.substring(0, pickerHex.length() - 1);
                    return true;
                }
                if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER
                        || keyCode == GLFW.GLFW_KEY_ESCAPE) {
                    exitPickerHexEdit();
                    return true;
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                closeColorPicker();
                return true;
            }
            return true;
        }
        if (editingString != null) {
            String value = editingString.get();
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (!value.isEmpty()) {
                    editingString.set(value.substring(0, value.length() - 1));
                    LetoWare.get().config().markDirty();
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER
                    || keyCode == GLFW.GLFW_KEY_ESCAPE) {
                editingString = null;
                return true;
            }
            return true;
        }
        if (capturingBind != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_BACKSPACE
                    || keyCode == GLFW.GLFW_KEY_DELETE) {
                capturingBind.setBind(GLFW.GLFW_KEY_UNKNOWN);
            } else if (keyCode != GLFW.GLFW_KEY_RIGHT_SHIFT) {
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
        if ((modifiers & GLFW.GLFW_MOD_CONTROL) != 0 && keyCode == GLFW.GLFW_KEY_F) {
            searchFocused = true;
            return true;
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

    private record Chip(MultiSetting<?> setting, Enum<?> value, float x, float y, float w, float h) {
    }

    private record SkinCell(int index, float x, float y, float w, float h) {
    }

    private record SkinOption(String group, String label, String key,
                              java.awt.image.BufferedImage art, boolean selected, String note) {
    }

    private record Hit(float x, float y, float w, float h) {
        boolean inside(double mouseX, double mouseY) {
            return Render2D.hovered(mouseX, mouseY, x, y, w, h);
        }
    }

    private record ThemeHit(Palette palette, Hit hit) {
    }

    private record AccentHit(int color, Hit hit) {
    }

    private record TabHit(String page, Hit hit) {
    }

    private record ConfigHit(String name, Hit hit) {
    }
}
