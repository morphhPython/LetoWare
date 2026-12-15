package com.leto.ware.theme;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.leto.ware.LetoWare;
import com.leto.ware.config.ConfigManager;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Palettes, including user-imported ones.
 *
 * <p>Built-in palettes are one accent colour with the other twelve tones
 * derived. Export writes all thirteen fields so a shared file reproduces the
 * exact look even if the derivation changes; import accepts either a full
 * export or the short {@code {"name": "...", "accent": 305419896}} form and
 * derives what is missing.
 *
 * <p>Imported palettes are saved under {@code LetoWare/themes/<name>.json} and
 * re-read on startup, so the config file only needs to store the theme name and
 * still finds the custom palette after a restart.
 */
public final class ThemeManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final List<Palette> presets = new ArrayList<>();
    private final List<String> userThemes = new ArrayList<>();
    private Palette current;
    private int accentOverride = 0;
    private boolean customAccent;

    public void init() {
        // Twelve families, two shades each - enough that every setup finds a
        // match without the picker turning into a wall of near-identical greens.
        presets.add(Palette.of("Emerald", 0x2FD97A));
        presets.add(Palette.of("Jade", 0x35C9A0));
        presets.add(Palette.of("Forest", 0x1E8F52));
        presets.add(Palette.of("Moss", 0x7FA650));
        presets.add(Palette.of("Lime", 0xA8E05F));
        presets.add(Palette.of("Cyan", 0x35E3E3));
        presets.add(Palette.of("Ocean", 0x2FA8D9));
        presets.add(Palette.of("Ice", 0x8FD8FF));
        presets.add(Palette.of("Midnight", 0x6E7BFF));
        presets.add(Palette.of("Cobalt", 0x3D6BFF));
        presets.add(Palette.of("Violet", 0xA463F3));
        presets.add(Palette.of("Orchid", 0xD46BF0));
        presets.add(Palette.of("Magenta", 0xE546C4));
        presets.add(Palette.of("Rose", 0xF0709A));
        presets.add(Palette.of("Blood", 0xE0433F));
        presets.add(Palette.of("Rust", 0xC4562A));
        presets.add(Palette.of("Amber", 0xE8A33D));
        presets.add(Palette.of("Gold", 0xFFD166));
        presets.add(Palette.of("Sand", 0xC9B08A));
        presets.add(Palette.of("Arctic", 0xD7E3EC));
        presets.add(Palette.of("Mono", 0xBFC7C2));
        presets.add(Palette.of("Steel", 0x7C8FA6));
        presets.add(Palette.of("Void", 0x8B7BD8));
        presets.add(Palette.of("Toxic", 0xB6FF3F));
        loadUserThemes();
        current = presets.get(0);
    }

    public Palette current() {
        if (customAccent) {
            return current.withAccent(accentOverride);
        }
        return current;
    }

    public List<Palette> presets() {
        return presets;
    }

    public List<String> savedThemes() {
        return userThemes;
    }

    public Palette byName(String name) {
        for (Palette palette : presets) {
            if (palette.name().equalsIgnoreCase(name)) {
                return palette;
            }
        }
        return presets.get(0);
    }

    public void select(Palette palette) {
        this.current = palette;
        LetoWare.get().config().markDirty();
    }

    public void next() {
        int index = presets.indexOf(current);
        select(presets.get((index + 1) % presets.size()));
    }

    public int accent() {
        return current().accent();
    }

    public int accent(float alpha) {
        return current().alpha(current().accent(), (int) (alpha * 255));
    }

    public boolean customAccent() {
        return customAccent;
    }

    public int accentOverride() {
        return accentOverride;
    }

    public void setCustomAccent(int argb) {
        this.customAccent = true;
        this.accentOverride = argb;
        LetoWare.get().config().markDirty();
    }

    public void clearCustomAccent() {
        this.customAccent = false;
        LetoWare.get().config().markDirty();
    }

    // --------------------------------------------------------- import/export

    /** Pretty JSON with every palette field - the shareable file format. */
    public String exportJson() {
        return GSON.toJson(toJson(current()));
    }

    /** Single-line, URL-safe base64 of the compact JSON - what fits in chat. */
    public String exportCode() {
        String compact = GSON.toJson(toJson(current()));
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(compact.getBytes(StandardCharsets.UTF_8));
    }

    public static JsonObject toJson(Palette palette) {
        JsonObject out = new JsonObject();
        out.addProperty("name", palette.name());
        out.addProperty("accent", palette.accent());
        out.addProperty("accentSoft", palette.accentSoft());
        out.addProperty("background", palette.background());
        out.addProperty("panel", palette.panel());
        out.addProperty("card", palette.card());
        out.addProperty("cardHover", palette.cardHover());
        out.addProperty("border", palette.border());
        out.addProperty("text", palette.text());
        out.addProperty("textDim", palette.textDim());
        out.addProperty("textMuted", palette.textMuted());
        out.addProperty("success", palette.success());
        out.addProperty("danger", palette.danger());
        return out;
    }

    /**
     * Parses a palette from JSON. Throws {@link IllegalArgumentException} with
     * a readable message instead of a parser stack trace when the payload is
     * not a palette.
     */
    public static Palette fromJson(String json) {
        JsonElement element = JsonParser.parseString(json);
        if (!element.isJsonObject()) {
            throw new IllegalArgumentException("theme must be a JSON object");
        }
        JsonObject obj = element.getAsJsonObject();
        if (!obj.has("accent")) {
            throw new IllegalArgumentException("theme has no accent field");
        }
        String name = obj.has("name") ? obj.get("name").getAsString() : "Imported";
        int accent = obj.get("accent").getAsInt();
        boolean full = obj.has("panel") && obj.has("background") && obj.has("text");
        if (!full) {
            return Palette.of(name, accent);
        }
        return new Palette(
                name,
                accent,
                intOr(obj, "accentSoft", (accent & 0xFFFFFF) | 0x33000000),
                intOr(obj, "background", 0xFF050605),
                intOr(obj, "panel", 0xFF080A09),
                intOr(obj, "card", 0xFF0C0F0D),
                intOr(obj, "cardHover", 0xFF121712),
                intOr(obj, "border", 0x22FFFFFF),
                intOr(obj, "text", 0xFFE9F2EC),
                intOr(obj, "textDim", 0xFF9AA79F),
                intOr(obj, "textMuted", 0xFF5D6A63),
                intOr(obj, "success", 0xFF3BE07A),
                intOr(obj, "danger", 0xFFE5484D)
        );
    }

    private static int intOr(JsonObject obj, String key, int fallback) {
        try {
            return obj.has(key) ? obj.get(key).getAsInt() : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    /**
     * Installs a palette from JSON, saves it under themes/ and selects it.
     * Returns the selected palette.
     */
    public Palette importJson(String json) {
        Palette parsed = fromJson(json);
        Palette stored = register(parsed);
        select(stored);
        clearCustomAccent();
        writeTheme(stored);
        return stored;
    }

    /** Installs a palette from a base64 code produced by {@link #exportCode()}. */
    public Palette importCode(String code) {
        String cleaned = code.trim();
        byte[] decoded;
        try {
            decoded = Base64.getUrlDecoder().decode(cleaned);
        } catch (IllegalArgumentException e) {
            try {
                decoded = Base64.getDecoder().decode(cleaned);
            } catch (IllegalArgumentException again) {
                throw new IllegalArgumentException("not a valid theme code");
            }
        }
        return importJson(new String(decoded, StandardCharsets.UTF_8));
    }

    /** Saves the current custom accent look as a named palette file. */
    public Palette saveCurrent(String name) {
        String clean = sanitize(name);
        if (clean.isEmpty()) {
            throw new IllegalArgumentException("name is empty");
        }
        Palette copy = new Palette(clean, current().accent(), current().accentSoft(),
                current().background(), current().panel(), current().card(), current().cardHover(),
                current().border(), current().text(), current().textDim(), current().textMuted(),
                current().success(), current().danger());
        Palette stored = register(copy);
        writeTheme(stored);
        return stored;
    }

    public boolean loadSaved(String name) {
        Path file = themeDir().resolve(sanitize(name) + ".json");
        if (!Files.isRegularFile(file)) {
            return false;
        }
        try {
            String json = Files.readString(file, StandardCharsets.UTF_8);
            Palette stored = register(fromJson(json));
            select(stored);
            clearCustomAccent();
            return true;
        } catch (Exception e) {
            LetoWare.LOG.error("theme file {} could not be read", file, e);
            return false;
        }
    }

    /** Replaces an existing palette with the same name, or appends. */
    private Palette register(Palette palette) {
        String name = palette.name();
        boolean builtin = false;
        for (Palette built : presets) {
            if (built.name().equalsIgnoreCase(name)) {
                // Built-ins stay; a colliding import gets a suffix instead of
                // silently rewriting the stock palette for everyone.
                if (!userThemes.contains(built.name().toLowerCase(Locale.ROOT))) {
                    builtin = true;
                    break;
                }
                if (built.accent() == palette.accent()
                        && built.panel() == palette.panel()
                        && built.background() == palette.background()) {
                    return built;
                }
                name = name + " Custom";
                break;
            }
        }
        // Re-check after the collision rename.
        for (int i = 0; i < presets.size(); i++) {
            if (presets.get(i).name().equalsIgnoreCase(name)) {
                if (!builtin && userThemes.contains(name.toLowerCase(Locale.ROOT))) {
                    Palette replacement = new Palette(name, palette.accent(), palette.accentSoft(),
                            palette.background(), palette.panel(), palette.card(), palette.cardHover(),
                            palette.border(), palette.text(), palette.textDim(), palette.textMuted(),
                            palette.success(), palette.danger());
                    presets.set(i, replacement);
                    return replacement;
                }
            }
        }
        Palette fresh = new Palette(name, palette.accent(), palette.accentSoft(),
                palette.background(), palette.panel(), palette.card(), palette.cardHover(),
                palette.border(), palette.text(), palette.textDim(), palette.textMuted(),
                palette.success(), palette.danger());
        presets.add(fresh);
        if (!userThemes.contains(name.toLowerCase(Locale.ROOT))) {
            userThemes.add(name.toLowerCase(Locale.ROOT));
        }
        return fresh;
    }

    private void writeTheme(Palette palette) {
        Path dir = themeDir();
        try {
            Files.createDirectories(dir);
            Path file = dir.resolve(sanitize(palette.name()) + ".json");
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                GSON.toJson(toJson(palette), writer);
            }
            String lower = palette.name().toLowerCase(Locale.ROOT);
            if (!userThemes.contains(lower)) {
                userThemes.add(lower);
            }
        } catch (IOException e) {
            LetoWare.LOG.error("theme save failed", e);
        }
    }

    private void loadUserThemes() {
        Path dir = themeDir();
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> stream = Files.list(dir)) {
            List<Path> files = stream.filter(p -> p.toString().endsWith(".json"))
                    .sorted().toList();
            for (Path file : files) {
                try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    JsonElement parsed = JsonParser.parseReader(reader);
                    if (parsed.isJsonObject()) {
                        Palette palette = fromJson(GSON.toJson(parsed));
                        Palette stored = register(palette);
                        userThemes.add(stored.name().toLowerCase(Locale.ROOT));
                    }
                } catch (Exception e) {
                    LetoWare.LOG.warn("theme file {} skipped: {}", file.getFileName(), e.getMessage());
                }
            }
        } catch (IOException e) {
            LetoWare.LOG.error("theme scan failed", e);
        }
    }

    private static Path themeDir() {
        return ConfigManager.home().resolve("themes");
    }

    private static String sanitize(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9_ -]", "").replace(' ', '_');
    }
}
