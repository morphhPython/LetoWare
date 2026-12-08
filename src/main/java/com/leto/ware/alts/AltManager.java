package com.leto.ware.alts;

import com.leto.ware.LetoWare;
import com.leto.ware.config.ConfigManager;
import com.leto.ware.mixin.MinecraftClientAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.session.Session;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Offline account list. Names live in one text file next to the configs; the
 * UUID is derived the same way the vanilla server derives it for offline mode,
 * so a nick picked here lands on the same player data every time.
 */
public final class AltManager {

    private static final Path FILE = ConfigManager.home().resolve("alts.txt");
    private static final List<String> NAMES = new ArrayList<>();
    private static boolean loaded;

    private AltManager() {
    }

    public static List<String> names() {
        load();
        return NAMES;
    }

    public static String current() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client == null ? "" : client.getSession().getUsername();
    }

    public static void add(String name) {
        load();
        String clean = name == null ? "" : name.trim();
        if (clean.isEmpty() || clean.length() > 16 || clean.contains(" ")) {
            return;
        }
        for (String existing : NAMES) {
            if (existing.equalsIgnoreCase(clean)) {
                return;
            }
        }
        NAMES.add(clean);
        save();
    }

    public static void remove(String name) {
        load();
        NAMES.remove(name);
        save();
    }

    /** Offline login: empty token, UUID from the name. */
    public static boolean login(String name) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || name == null || name.isBlank()) {
            return false;
        }
        Session session = new Session(name, offlineUuid(name), "", Optional.empty(), Optional.empty());
        ((MinecraftClientAccessor) client).leto$setSession(session);
        return true;
    }

    public static UUID offlineUuid(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        try {
            if (Files.exists(FILE)) {
                for (String line : Files.readAllLines(FILE, StandardCharsets.UTF_8)) {
                    String clean = line.trim();
                    if (!clean.isEmpty()) {
                        NAMES.add(clean);
                    }
                }
            }
        } catch (IOException e) {
            LetoWare.LOG.error("could not read alts", e);
        }
        String active = current();
        if (!active.isEmpty() && NAMES.stream().noneMatch(n -> n.equalsIgnoreCase(active))) {
            NAMES.add(active);
            save();
        }
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.write(FILE, NAMES, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LetoWare.LOG.error("could not write alts", e);
        }
    }
}
