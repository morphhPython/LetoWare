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
import java.util.Base64;
import java.util.List;
import java.util.Optional;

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

    /**
     * One marker.
     *
     * {@code shared} is set on points imported from another player's chat
     * token, so the list can tell your own markers from someone else's and a
     * resend does not silently adopt them as yours.
     */
    public record Waypoint(String name, Vec3d pos, String dimension, boolean shared) {
    }

    /** Chat markers carry exactly this prefix; the rest is a Base64 JSON blob. */
    public static final String TOKEN_PREFIX = "[LW-WP]";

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
                    boolean shared = obj.has("shared") && obj.get("shared").getAsBoolean();
                    POINTS.add(new Waypoint(obj.get("name").getAsString(), pos, dimension, shared));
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
        return put(name, pos, dimension, false);
    }

    public static Waypoint put(String name, Vec3d pos, String dimension, boolean shared) {
        ensureLoaded();
        POINTS.removeIf(point -> point.name().equalsIgnoreCase(name)
                && point.shared() == shared);
        Waypoint waypoint = new Waypoint(name, pos, dimension, shared);
        POINTS.add(waypoint);
        save();
        return waypoint;
    }

    /** Import of a point another player sent. Same name, marked shared. */
    public static Waypoint putShared(String name, Vec3d pos, String dimension) {
        return put(name, pos, dimension, true);
    }

    /**
     * Chat-round-trip encoding.
     *
     * <p>The JSON is compact and Base64URL encoded, so the token survives chat
     * colour codes, parentheses and server filters without spaces. Name and
     * dimension are included; the receiver only needs one line and never has to
     * walk a handshake.
     */
    public static String encode(Waypoint waypoint) {
        JsonObject obj = new JsonObject();
        obj.addProperty("n", waypoint.name());
        obj.addProperty("x", Math.round(waypoint.pos().x * 100.0) / 100.0);
        obj.addProperty("y", Math.round(waypoint.pos().y * 100.0) / 100.0);
        obj.addProperty("z", Math.round(waypoint.pos().z * 100.0) / 100.0);
        obj.addProperty("d", waypoint.dimension());
        String json = obj.toString();
        return TOKEN_PREFIX + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Decodes a token found anywhere in a chat line.
     *
     * <p>Bounds first: a 512-character cap on the blob keeps a hostile message
     * from forcing a large decode, and every field is validated before it
     * reaches the waypoint list. Y is clamped to the world build height so a
     * forged token cannot create a marker no client can draw.
     */
    public static Optional<Waypoint> decode(String message) {
        if (message == null) {
            return Optional.empty();
        }
        int at = message.indexOf(TOKEN_PREFIX);
        if (at < 0) {
            return Optional.empty();
        }
        String blob = message.substring(at + TOKEN_PREFIX.length()).trim();
        int space = blob.indexOf(' ');
        if (space > 0) {
            blob = blob.substring(0, space);
        }
        if (blob.isEmpty() || blob.length() > 512) {
            return Optional.empty();
        }
        try {
            byte[] raw = Base64.getUrlDecoder().decode(blob);
            JsonElement parsed = JsonParser.parseString(new String(raw, StandardCharsets.UTF_8));
            if (!parsed.isJsonObject()) {
                return Optional.empty();
            }
            JsonObject obj = parsed.getAsJsonObject();
            if (!obj.has("n") || !obj.has("x") || !obj.has("y") || !obj.has("z")) {
                return Optional.empty();
            }
            String name = obj.get("n").getAsString().trim();
            if (name.isEmpty() || name.length() > 32) {
                return Optional.empty();
            }
            double x = obj.get("x").getAsDouble();
            double y = obj.get("y").getAsDouble();
            double z = obj.get("z").getAsDouble();
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                    || Math.abs(x) > 30_000_000 || Math.abs(z) > 30_000_000) {
                return Optional.empty();
            }
            y = Math.max(-256.0, Math.min(512.0, y));
            String dimension = obj.has("d") ? obj.get("d").getAsString() : "minecraft:overworld";
            return Optional.of(new Waypoint(name, new Vec3d(x, y, z), dimension, true));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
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
            obj.addProperty("shared", point.shared());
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
