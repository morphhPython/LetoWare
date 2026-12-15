package com.leto.ware.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.leto.ware.LetoWare;
import com.leto.ware.config.ConfigManager;
import net.minecraft.util.math.Vec3d;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Named world positions, persisted next to the configs.
 *
 * <p>Waypoints carry their dimension: a point saved in the nether must not be
 * walked to from the overworld, because the same coordinates are a different
 * place. The active waypoint is what AutoWalk steers at; it is a name, not an
 * index, so editing the list never retargets a running walker.
 */
public final class WaypointManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final List<Waypoint> POINTS = new ArrayList<>();

    private static boolean loaded;
    private static String active;

    private WaypointManager() {
    }

    public record Waypoint(String name, Vec3d pos, String dimension) {
    }

    public static void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path file = file();
        if (!Files.isRegularFile(file)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonElement parsed = JsonParser.parseReader(reader);
            if (!parsed.isJsonObject()) {
                return;
            }
            JsonObject root = parsed.getAsJsonObject();
            if (root.has("active")) {
                active = root.get("active").getAsString();
            }
            if (!root.has("points")) {
                return;
            }
            JsonArray array = root.getAsJsonArray("points");
            for (JsonElement element : array) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject obj = element.getAsJsonObject();
                try {
                    Vec3d pos = new Vec3d(obj.get("x").getAsDouble(), obj.get("y").getAsDouble(),
                            obj.get("z").getAsDouble());
                    String dimension = obj.has("dimension") ? obj.get("dimension").getAsString()
                            : "minecraft:overworld";
                    POINTS.add(new Waypoint(obj.get("name").getAsString(), pos, dimension));
                } catch (RuntimeException skipped) {
                    LetoWare.LOG.warn("waypoint entry skipped: {}", skipped.getMessage());
                }
            }
        } catch (Exception e) {
            LetoWare.LOG.error("waypoints could not be read", e);
        }
    }

    public static List<Waypoint> all() {
        ensureLoaded();
        return POINTS;
    }

    public static Waypoint byName(String name) {
        ensureLoaded();
        for (Waypoint point : POINTS) {
            if (point.name().equalsIgnoreCase(name)) {
                return point;
            }
        }
        return null;
    }

    /** Adds or replaces a point with the same name. */
    public static Waypoint put(String name, Vec3d pos, String dimension) {
        ensureLoaded();
        POINTS.removeIf(point -> point.name().equalsIgnoreCase(name));
        Waypoint waypoint = new Waypoint(name, pos, dimension);
        POINTS.add(waypoint);
        save();
        return waypoint;
    }

    public static boolean remove(String name) {
        ensureLoaded();
        boolean removed = POINTS.removeIf(point -> point.name().equalsIgnoreCase(name));
        if (removed) {
            if (name.equalsIgnoreCase(active)) {
                active = null;
            }
            save();
        }
        return removed;
    }

    public static void clear() {
        ensureLoaded();
        POINTS.clear();
        active = null;
        save();
    }

    public static Waypoint activeWaypoint() {
        ensureLoaded();
        return active == null ? null : byName(active);
    }

    public static String activeName() {
        ensureLoaded();
        return active;
    }

    public static void setActive(String name) {
        ensureLoaded();
        active = name == null ? null : byName(name) == null ? null : name;
        save();
    }

    public static void save() {
        JsonObject root = new JsonObject();
        if (active != null) {
            root.addProperty("active", active);
        }
        JsonArray array = new JsonArray();
        for (Waypoint point : POINTS) {
            JsonObject obj = new JsonObject();
            obj.addProperty("name", point.name());
            obj.addProperty("x", point.pos().x);
            obj.addProperty("y", point.pos().y);
            obj.addProperty("z", point.pos().z);
            obj.addProperty("dimension", point.dimension());
            array.add(obj);
        }
        root.add("points", array);
        try {
            Files.createDirectories(file().getParent());
            try (Writer writer = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
                GSON.toJson(root, writer);
            }
        } catch (IOException e) {
            LetoWare.LOG.error("waypoints could not be saved", e);
        }
    }

    private static Path file() {
        return ConfigManager.home().resolve("waypoints.json");
    }
}
