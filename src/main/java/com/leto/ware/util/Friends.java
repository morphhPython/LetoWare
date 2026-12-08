package com.leto.ware.util;

import com.leto.ware.LetoWare;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

public final class Friends {

    private static final Set<String> NAMES = new HashSet<>();
    private static boolean loaded;
    private static final Path FILE = file();

    /** Same rule as ConfigManager: the loader's home wins, Fabric config is the fallback. */
    private static Path file() {
        String home = System.getProperty("letoware.home");
        if (home != null && !home.isBlank()) {
            return Path.of(home).resolve("friends.txt");
        }
        return net.fabricmc.loader.api.FabricLoader.getInstance()
                .getConfigDir().resolve("letoware").resolve("friends.txt");
    }

    private Friends() {
    }

    public static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        if (!Files.exists(FILE)) {
            return;
        }
        try {
            NAMES.addAll(Files.readAllLines(FILE, StandardCharsets.UTF_8));
            NAMES.removeIf(String::isBlank);
        } catch (IOException e) {
            LetoWare.LOG.error("friends load failed", e);
        }
    }

    public static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.write(FILE, NAMES, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LetoWare.LOG.error("friends save failed", e);
        }
    }

    public static boolean isFriend(String name) {
        load();
        return NAMES.contains(name);
    }

    public static void add(String name) {
        load();
        NAMES.add(name);
        save();
    }

    public static void remove(String name) {
        load();
        NAMES.remove(name);
        save();
    }

    public static Set<String> all() {
        load();
        return NAMES;
    }
}
