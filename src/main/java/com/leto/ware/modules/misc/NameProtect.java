package com.leto.ware.modules.misc;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.StringSetting;
import net.minecraft.text.Text;

/**
 * Own-name replacement for screenshots and stream overlays.
 *
 * replace() existed but nothing called it, so the module did nothing. It is now
 * wired into three places: chat (ChatHudMixin), entity labels (EntityMixin on
 * getDisplayName) and any HUD text that passes through replaceText().
 */
public class NameProtect extends Module {

    private static NameProtect instance;

    private final StringSetting alias = new StringSetting("Alias", "Replacement name.", "leto");
    private final BoolSetting inChat = bool("Chat", "Rewrite chat mentions.", true);
    private final BoolSetting inNametags = bool("Nametags", "Rewrite nametags.", true);
    private final BoolSetting inHud = bool("HUD", "Rewrite HUD elements.", true);

    public NameProtect() {
        super("NameProtect", "Hides your name in the UI.", Category.MISC);
        settings.add(alias);
        instance = this;
    }

    public static String replace(String input) {
        if (instance == null || !instance.enabled() || input == null) {
            return input;
        }
        String own = net.minecraft.client.MinecraftClient.getInstance().getSession().getUsername();
        if (own == null || own.isEmpty()) {
            return input;
        }
        return input.replace(own, instance.alias.get());
    }

    /** Chat path. Returns the original component unless it contains the own name. */
    public static Text replaceText(Text input) {
        if (instance == null || !instance.enabled() || !instance.inChat.value() || input == null) {
            return input;
        }
        String own = net.minecraft.client.MinecraftClient.getInstance().getSession().getUsername();
        if (own == null || own.isEmpty()) {
            return input;
        }
        String raw = input.getString();
        if (!raw.contains(own)) {
            return input;
        }
        return Text.literal(raw.replace(own, instance.alias.get()));
    }

    /** Nametag path. Only the own player is rewritten. */
    public static Text replaceLabel(Text input, String owner) {
        if (instance == null || !instance.enabled() || !instance.inNametags.value() || input == null) {
            return input;
        }
        String own = net.minecraft.client.MinecraftClient.getInstance().getSession().getUsername();
        if (own == null || own.isEmpty() || owner == null || !owner.equals(own)) {
            return input;
        }
        return Text.literal(input.getString().replace(own, instance.alias.get()));
    }

    /** HUD path, used by the info widgets. */
    public static String replaceHud(String input) {
        if (instance == null || !instance.enabled() || !instance.inHud.value()) {
            return input;
        }
        return replace(input);
    }

    @Override
    public String suffix() {
        return alias.get();
    }
}
