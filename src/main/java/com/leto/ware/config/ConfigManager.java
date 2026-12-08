package com.leto.ware.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.KeySetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.setting.Setting;
import com.leto.ware.theme.Palette;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class ConfigManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /**
     * The loader starts the game with -Dletoware.home pointing at
     * .minecraft/LetoWare, so configs, auth and the rest live in one folder the
     * user can find without digging through the instance. A jar dropped straight
     * into mods has no such property and falls back to the Fabric config dir.
     */
    public static Path home() {
        String home = System.getProperty("letoware.home");
        if (home != null && !home.isBlank()) {
            return Path.of(home);
        }
        return FabricLoader.getInstance().getConfigDir().resolve("letoware");
    }

    private final Path dir = home();
    private final List<String> names = new ArrayList<>();
    private String active = "default";
    private boolean dirty;
    private long lastSave;

    public ConfigManager() {
        try {
            Files.createDirectories(dir.resolve("configs"));
        } catch (IOException e) {
            LetoWare.LOG.error("could not create config dir", e);
        }
        scan();
    }

    public void scan() {
        names.clear();
        Path configs = dir.resolve("configs");
        if (!Files.isDirectory(configs)) {
            return;
        }
        try (var stream = Files.list(configs)) {
            stream.filter(p -> p.toString().endsWith(".json"))
                    .forEach(p -> names.add(p.getFileName().toString().replace(".json", "")));
        } catch (IOException e) {
            LetoWare.LOG.error("config scan failed", e);
        }
        if (!names.contains(active)) {
            names.add(active);
        }
    }

    public List<String> names() {
        return names;
    }

    /** Stored next to the config, never echoed into chat by any module. */
    public String authPassword() {
        Path file = dir.resolve("auth.txt");
        if (!Files.exists(file)) {
            return null;
        }
        try {
            return Files.readString(file, StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            LetoWare.LOG.error("auth read failed", e);
            return null;
        }
    }

    public void setAuthPassword(String password) {
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("auth.txt"), password, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LetoWare.LOG.error("auth write failed", e);
        }
    }

    public String active() {
        return active;
    }

    public void markDirty() {
        dirty = true;
    }

    public void tickAutoSave() {
        if (dirty && System.currentTimeMillis() - lastSave > 8000L) {
            save();
        }
    }

    public void save() {
        JsonObject root = new JsonObject();
        root.addProperty("theme", LetoWare.get().themes().current().name());
        if (LetoWare.get().themes().customAccent()) {
            root.addProperty("accent", LetoWare.get().themes().accentOverride());
        }

        JsonObject modulesJson = new JsonObject();
        for (Module module : LetoWare.get().modules().all()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("enabled", module.enabled());
            entry.addProperty("bind", module.bind());
            entry.addProperty("favourite", module.favourite());
            JsonObject settingsJson = new JsonObject();
            for (Setting<?> setting : module.settings()) {
                writeSetting(settingsJson, setting);
            }
            entry.add("settings", settingsJson);
            modulesJson.add(module.name(), entry);
        }
        root.add("modules", modulesJson);

        JsonObject hudJson = new JsonObject();
        for (HudElement element : LetoWare.get().hud().elements()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("x", element.x());
            entry.addProperty("y", element.y());
            entry.addProperty("scale", element.scaleSetting().value());
            hudJson.add(element.name(), entry);
        }
        root.add("hud", hudJson);

        try {
            Files.createDirectories(dir.resolve("configs"));
            try (Writer writer = Files.newBufferedWriter(path(active), StandardCharsets.UTF_8)) {
                GSON.toJson(root, writer);
            }
            dirty = false;
            lastSave = System.currentTimeMillis();
        } catch (IOException e) {
            LetoWare.LOG.error("config save failed", e);
        }
    }

    public void load() {
        load(active);
    }

    public void load(String name) {
        Path file = path(name);
        if (!Files.exists(file)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonElement parsed = JsonParser.parseReader(reader);
            if (!parsed.isJsonObject()) {
                return;
            }
            JsonObject root = parsed.getAsJsonObject();
            if (root.has("theme")) {
                LetoWare.get().themes().select(LetoWare.get().themes().byName(root.get("theme").getAsString()));
            }
            if (root.has("accent")) {
                LetoWare.get().themes().setCustomAccent(root.get("accent").getAsInt());
            }
            if (root.has("modules")) {
                JsonObject modulesJson = root.getAsJsonObject("modules");
                for (Module module : LetoWare.get().modules().all()) {
                    if (!modulesJson.has(module.name())) {
                        continue;
                    }
                    JsonObject entry = modulesJson.getAsJsonObject(module.name());
                    if (entry.has("bind")) {
                        module.setBind(entry.get("bind").getAsInt());
                    }
                    if (entry.has("favourite")) {
                        module.setFavourite(entry.get("favourite").getAsBoolean());
                    }
                    if (entry.has("settings")) {
                        JsonObject settingsJson = entry.getAsJsonObject("settings");
                        for (Setting<?> setting : module.settings()) {
                            if (settingsJson.has(setting.name())) {
                                readSetting(settingsJson, setting);
                            }
                        }
                    }
                    // Enable last so onEnable sees the restored settings.
                    module.setEnabled(entry.has("enabled") && entry.get("enabled").getAsBoolean());
                }
            }
            if (root.has("hud")) {
                JsonObject hudJson = root.getAsJsonObject("hud");
                for (HudElement element : LetoWare.get().hud().elements()) {
                    if (!hudJson.has(element.name())) {
                        continue;
                    }
                    JsonObject entry = hudJson.getAsJsonObject(element.name());
                    element.setX(entry.get("x").getAsFloat());
                    element.setY(entry.get("y").getAsFloat());
                    if (entry.has("scale")) {
                        element.scaleSetting().set(entry.get("scale").getAsDouble());
                    }
                }
            }
            active = name;
            dirty = false;
        } catch (Exception e) {
            LetoWare.LOG.error("config load failed for {}", name, e);
        }
        scan();
    }

    public void create(String name) {
        save();
        active = name;
        if (!names.contains(name)) {
            names.add(name);
        }
        save();
    }

    public void delete(String name) {
        try {
            Files.deleteIfExists(path(name));
        } catch (IOException e) {
            LetoWare.LOG.error("config delete failed", e);
        }
        names.remove(name);
        if (name.equals(active)) {
            active = "default";
        }
    }

    private Path path(String name) {
        return dir.resolve("configs").resolve(name + ".json");
    }

    // ------------------------------------------------------------- setting io

    private void writeSetting(JsonObject out, Setting<?> setting) {
        if (setting instanceof BoolSetting s) {
            out.addProperty(s.name(), s.get());
        } else if (setting instanceof NumberSetting s) {
            out.addProperty(s.name(), s.get());
        } else if (setting instanceof EnumSetting<?> s) {
            out.addProperty(s.name(), s.get().name());
        } else if (setting instanceof MultiSetting<?> s) {
            JsonArray array = new JsonArray();
            for (Object o : s.get()) {
                array.add(((Enum<?>) o).name());
            }
            out.add(s.name(), array);
        } else if (setting instanceof KeySetting s) {
            out.addProperty(s.name(), s.key());
        } else if (setting instanceof ColorSetting s) {
            out.addProperty(s.name(), s.argb());
        } else if (setting instanceof com.leto.ware.setting.StringSetting s) {
            out.addProperty(s.name(), s.get());
        }
    }

    /**
     * Old configs carry constant names from earlier builds, and the GUI writes
     * display names in some places. Accept either, and leave the default in
     * place when neither matches - a renamed or removed constant must not cost
     * the rest of the file.
     */
    private static Object resolveConstant(Object setting, String raw) {
        List<?> pool;
        if (setting instanceof EnumSetting<?> e) {
            pool = e.values();
        } else if (setting instanceof MultiSetting<?> m) {
            pool = Arrays.asList(m.constants());
        } else {
            return null;
        }
        String wanted = raw.trim();
        for (Object candidate : pool) {
            if (((Enum<?>) candidate).name().equalsIgnoreCase(wanted)) {
                return candidate;
            }
        }
        String normalised = wanted.toLowerCase().replace(' ', '_');
        for (Object candidate : pool) {
            if (((Enum<?>) candidate).name().toLowerCase().equals(normalised)) {
                return candidate;
            }
        }
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void readSetting(JsonObject json, Setting<?> setting) {
        try {
            JsonElement element = json.get(setting.name());
            if (setting instanceof BoolSetting s) {
                s.set(element.getAsBoolean());
            } else if (setting instanceof NumberSetting s) {
                s.set(element.getAsDouble());
            } else if (setting instanceof EnumSetting s) {
                Object resolved = resolveConstant(s, element.getAsString());
                if (resolved != null) {
                    s.set(resolved);
                }
            } else if (setting instanceof MultiSetting s) {
                Set<Enum> picked = EnumSet.noneOf((Class) s.constants()[0].getDeclaringClass());
                for (JsonElement entry : element.getAsJsonArray()) {
                    Object resolved = resolveConstant(s, entry.getAsString());
                    if (resolved != null) {
                        picked.add((Enum) resolved);
                    }
                }
                s.set(picked);
            } else if (setting instanceof KeySetting s) {
                s.set(element.getAsInt());
            } else if (setting instanceof ColorSetting s) {
                s.set(element.getAsInt());
            } else if (setting instanceof com.leto.ware.setting.StringSetting s) {
                s.set(element.getAsString());
            }
        } catch (RuntimeException e) {
            LetoWare.LOG.warn("bad value for setting {}", setting.name());
        }
    }
}
