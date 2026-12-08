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
        commands.add(new Command("theme", ".theme <name|list|next>", "Switch theme"));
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
            case "theme" -> {
                if (parts.length >= 2 && !parts[1].equalsIgnoreCase("next") && !parts[1].equalsIgnoreCase("list")) {
                    LetoWare.get().themes().select(LetoWare.get().themes().byName(parts[1]));
                } else {
                    LetoWare.get().themes().next();
                }
                info("theme: " + LetoWare.get().themes().current().name());
            }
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
