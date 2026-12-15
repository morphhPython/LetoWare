package com.leto.ware.command;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;

public final class CommandManager {

    private static final String PREFIX = ".";

    public static final class Command {
        public final String name;
        public final String usage;
        public final String description;

        public Command(String name, String usage, String description) {
            this.name = name;
            this.usage = usage;
            this.description = description;
        }
    }

    private final List<Command> commands = new ArrayList<>();

    public CommandManager() {
        commands.add(new Command("toggle", ".toggle <module>", "Enable or disable a module"));
        commands.add(new Command("bind", ".bind <module> <key>", "Bind a module to a key"));
        commands.add(new Command("config", ".config <name|list|save|load>", "Manage configs"));
        commands.add(new Command("theme",
                ".theme <name|list|next|export|code|import|save|load>",
                "Switch, share or import a theme"));
        commands.add(new Command("sky", ".sky reload", "Reload the CustomSky PNG cube"));
        commands.add(new Command("wp",
                ".wp <add|remove|list|goto|share|off|clear> [name]",
                "Manage waypoints; share copies a chat token"));
        commands.add(new Command("seed",
                ".seed <info|here [label]|export|solve|clear>",
                "Seed observations and export"));
        commands.add(new Command("hud", ".hud", "Open the HUD editor"));
        commands.add(new Command("help", ".help", "List commands"));
        commands.add(new Command("panic", ".panic", "Disable every module"));
        commands.add(new Command("vclip", ".vclip <blocks>", "Teleport vertically"));
        commands.add(new Command("friend", ".friend <add|remove> <name>", "Manage friends"));
        commands.add(new Command("reload", ".reload", "Reload the active config"));
    }

    public List<Command> commands() {
        return commands;
    }

    /** Returns true when the message was a command and must not hit chat. */
    public boolean dispatch(String raw) {
        if (!raw.startsWith(PREFIX)) {
            return false;
        }
        String[] parts = raw.substring(PREFIX.length()).trim().split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) {
            return false;
        }
        String name = parts[0].toLowerCase();
        switch (name) {
            case "toggle" -> {
                if (parts.length < 2) {
                    info("usage: .toggle <module>");
                    return true;
                }
                Module module = LetoWare.get().modules().byName(parts[1]);
                if (module == null) {
                    info("no such module: " + parts[1]);
                } else {
                    module.toggle();
                    info(module.name() + " -> " + (module.enabled() ? "on" : "off"));
                }
            }
            case "bind" -> {
                if (parts.length < 3) {
                    info("usage: .bind <module> <key>");
                    return true;
                }
                Module module = LetoWare.get().modules().byName(parts[1]);
                if (module == null) {
                    info("no such module: " + parts[1]);
                    return true;
                }
                int key = keyFromName(parts[2]);
                module.setBind(key);
                info(module.name() + " bound to " + key);
            }
            case "config" -> {
                if (parts.length < 2) {
                    info("usage: .config <name|list|save|load>");
                    return true;
                }
                String sub = parts[1];
                if (sub.equalsIgnoreCase("list")) {
                    info("configs: " + String.join(", ", LetoWare.get().config().names()));
                } else if (sub.equalsIgnoreCase("save")) {
                    LetoWare.get().config().save();
                    info("saved");
                } else if (sub.equalsIgnoreCase("load")) {
                    LetoWare.get().config().load();
                    info("loaded");
                } else {
                    LetoWare.get().config().create(sub);
                    info("created config " + sub);
                }
            }
            case "theme" -> theme(parts);
            case "sky" -> {
                if (parts.length >= 2 && parts[1].equalsIgnoreCase("reload")) {
                    com.leto.ware.modules.render.CustomSky.reloadImage();
                    info("sky texture reloaded");
                } else {
                    info("usage: .sky reload");
                }
            }
            case "wp" -> waypoint(parts);
            case "seed" -> seed(parts);
            case "hud" -> MinecraftClient.getInstance().setScreen(LetoWare.get().modules().hudEditor);
            case "panic" -> {
                LetoWare.get().modules().all().forEach(m -> m.setEnabled(false));
                info("all modules disabled");
            }
            case "vclip" -> {
                try {
                    double blocks = parts.length > 1 ? Double.parseDouble(parts[1]) : 4;
                    if (MinecraftClient.getInstance().player != null) {
                        MinecraftClient.getInstance().player.setPosition(
                                MinecraftClient.getInstance().player.getX(),
                                MinecraftClient.getInstance().player.getY() + blocks,
                                MinecraftClient.getInstance().player.getZ());
                    }
                } catch (NumberFormatException e) {
                    info("not a number: " + parts[1]);
                }
            }
            case "reload" -> {
                LetoWare.get().config().load();
                info("config reloaded");
            }
            case "help" -> {
                for (Command command : commands) {
                    info(command.usage + " - " + command.description);
                }
            }
            default -> info("unknown command: " + name);
        }
        return true;
    }

    // ------------------------------------------------------------- subcommands

    private void theme(String[] parts) {
        var themes = LetoWare.get().themes();
        if (parts.length < 2) {
            themes.next();
            info("theme: " + themes.current().name());
            return;
        }
        String sub = parts[1].toLowerCase();
        switch (sub) {
            case "next" -> {
                themes.next();
                info("theme: " + themes.current().name());
            }
            case "list" -> {
                StringBuilder names = new StringBuilder();
                for (var palette : themes.presets()) {
                    if (names.length() > 0) {
                        names.append(", ");
                    }
                    names.append(palette.name());
                }
                info("themes: " + names);
            }
            case "export" -> {
                clipboard(themes.exportJson());
                info("theme JSON copied: " + themes.current().name());
            }
            case "code" -> {
                String code = themes.exportCode();
                clipboard(code);
                info("theme code copied (" + code.length() + " chars)");
            }
            case "import" -> {
                if (parts.length < 3) {
                    info("usage: .theme import <code>");
                    return;
                }
                try {
                    var palette = themes.importCode(parts[2]);
                    info("theme imported: " + palette.name());
                } catch (RuntimeException e) {
                    info("import failed: " + e.getMessage());
                }
            }
            case "save" -> {
                String name = parts.length >= 3 ? String.join(" ", java.util.Arrays.copyOfRange(parts, 2, parts.length))
                        : themes.current().name();
                try {
                    var palette = themes.saveCurrent(name);
                    info("theme saved: " + palette.name());
                } catch (RuntimeException e) {
                    info("save failed: " + e.getMessage());
                }
            }
            case "load" -> {
                if (parts.length < 3) {
                    info("usage: .theme load <name>");
                    return;
                }
                if (themes.loadSaved(parts[2])) {
                    info("theme loaded: " + themes.current().name());
                } else {
                    info("no saved theme: " + parts[2]);
                }
            }
            default -> {
                themes.select(themes.byName(parts[1]));
                info("theme: " + themes.current().name());
            }
        }
    }

    private void waypoint(String[] parts) {
        if (parts.length < 2) {
            info("usage: .wp <add|remove|list|goto|share|off|clear> [name]");
            return;
        }
        String sub = parts[1].toLowerCase();
        switch (sub) {
            case "add" -> {
                if (parts.length < 3) {
                    info("usage: .wp add <name>");
                    return;
                }
                MinecraftClient client = MinecraftClient.getInstance();
                if (client.player == null || client.world == null) {
                    info("not in game");
                    return;
                }
                String name = String.join(" ", java.util.Arrays.copyOfRange(parts, 2, parts.length));
                String dimension = client.world.getRegistryKey().getValue().toString();
                var point = com.leto.ware.util.WaypointManager.put(name,
                        client.player.getEntityPos(), dimension);
                info(String.format("waypoint %s at %.1f %.1f %.1f", point.name(),
                        point.pos().x, point.pos().y, point.pos().z));
            }
            case "remove", "del" -> {
                if (parts.length < 3) {
                    info("usage: .wp remove <name>");
                    return;
                }
                info(com.leto.ware.util.WaypointManager.remove(parts[2])
                        ? "removed " + parts[2] : "no waypoint " + parts[2]);
            }
            case "list" -> {
                var all = com.leto.ware.util.WaypointManager.all();
                if (all.isEmpty()) {
                    info("no waypoints");
                    return;
                }
                for (var point : all) {
                    info(String.format("%s  %.0f %.0f %.0f  %s%s", point.name(),
                            point.pos().x, point.pos().y, point.pos().z,
                            point.dimension(), point.shared() ? "  [shared]" : ""));
                }
            }
            case "goto" -> {
                if (parts.length < 3) {
                    info("usage: .wp goto <name>");
                    return;
                }
                if (com.leto.ware.util.WaypointManager.byName(parts[2]) == null) {
                    info("no waypoint " + parts[2]);
                    return;
                }
                com.leto.ware.util.WaypointManager.setActive(parts[2]);
                MinecraftClient client = MinecraftClient.getInstance();
                if (client.player != null && LetoWare.get().modules().isEnabled(
                        com.leto.ware.modules.movement.AutoWalk.class)) {
                    info("target: " + parts[2]);
                } else {
                    info("target: " + parts[2] + " - enable AutoWalk to start");
                }
            }
            case "share", "send" -> {
                if (parts.length < 3) {
                    info("usage: .wp share <name>");
                    return;
                }
                var point = com.leto.ware.util.WaypointManager.byName(parts[2]);
                if (point == null) {
                    info("no waypoint " + parts[2]);
                    return;
                }
                String token = com.leto.ware.util.WaypointManager.encode(point);
                MinecraftClient client = MinecraftClient.getInstance();
                client.keyboard.setClipboard(token);
                info("token copied for " + point.name() + " - paste it in chat");
            }
            case "off" -> {
                com.leto.ware.util.WaypointManager.setActive(null);
                info("waypoint target cleared");
            }
            case "clear" -> {
                com.leto.ware.util.WaypointManager.clear();
                info("waypoints cleared");
            }
            default -> info("usage: .wp <add|remove|list|goto|share|off|clear> [name]");
        }
    }

    private void seed(String[] parts) {
        String sub = parts.length < 2 ? "info" : parts[1].toLowerCase();
        switch (sub) {
            case "info" -> {
                var seed = com.leto.ware.modules.world.SeedCracker.integratedSeed();
                if (seed.isPresent()) {
                    info("seed: " + seed.getAsLong());
                } else {
                    info("seed: hidden on servers; observations: "
                            + com.leto.ware.modules.world.SeedCracker.observations().size());
                }
            }
            case "here" -> {
                String label = parts.length >= 3
                        ? String.join(" ", java.util.Arrays.copyOfRange(parts, 2, parts.length)) : "point";
                var point = com.leto.ware.modules.world.SeedCracker.mark(label);
                if (point == null) {
                    info("not in game");
                } else {
                    info(String.format("recorded %s at %d %d %d", point.kind(),
                            point.x(), point.y(), point.z()));
                }
            }
            case "export" -> {
                var file = com.leto.ware.modules.world.SeedCracker.export();
                info(file == null ? "export failed" : "saved " + file.getFileName());
            }
            case "solve" -> {
                long[] found = com.leto.ware.modules.world.SeedCracker.solveRegistered();
                info(found.length == 0 ? "no solver matched (no multiplayer solver registered)"
                        : "candidates: " + found.length + ", first " + found[0]);
            }
            case "clear" -> {
                com.leto.ware.modules.world.SeedCracker.clearObservations();
                info("seed observations cleared");
            }
            default -> info("usage: .seed <info|here [label]|export|solve|clear>");
        }
    }

    private void clipboard(String text) {
        MinecraftClient.getInstance().keyboard.setClipboard(text);
    }

    private int keyFromName(String token) {
        return switch (token.toLowerCase()) {
            case "none" -> org.lwjgl.glfw.GLFW.GLFW_KEY_UNKNOWN;
            case "space" -> org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE;
            case "shift" -> org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT;
            case "ctrl" -> org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_CONTROL;
            case "tab" -> org.lwjgl.glfw.GLFW.GLFW_KEY_TAB;
            case "rshift" -> org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT;
            default -> {
                if (token.length() == 1) {
                    char c = Character.toUpperCase(token.charAt(0));
                    yield org.lwjgl.glfw.GLFW.GLFW_KEY_A + (c - 'A');
                }
                try {
                    yield Integer.parseInt(token);
                } catch (NumberFormatException e) {
                    yield org.lwjgl.glfw.GLFW.GLFW_KEY_UNKNOWN;
                }
            }
        };
    }

    private void info(String message) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.inGameHud != null) {
            client.inGameHud.getChatHud().addMessage(
                    net.minecraft.text.Text.literal("LetoWare ").formatted(Formatting.GREEN)
                            .append(net.minecraft.text.Text.literal("| ").formatted(Formatting.DARK_GRAY))
                            .append(net.minecraft.text.Text.literal(message).formatted(Formatting.GRAY)));
        }
    }
}
