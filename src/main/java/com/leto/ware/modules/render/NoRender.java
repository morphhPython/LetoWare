package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;

/**
 * Flags consumed by render mixins. Every toggle is a bindable boolean.
 *
 * The flags are public so the mixins can read them without a getter chain; the
 * get() accessor is for the ones that are null-checked during startup.
 */
public class NoRender extends Module {

    private static NoRender instance;

    public final BoolSetting fire = bool("Fire", "Hide the fire overlay.", true);
    public final BoolSetting hurtCam = bool("Hurt cam", "Hide the damage tilt.", true);
    public final BoolSetting totem = bool("Totem", "Hide the totem pop animation.", false);
    public final BoolSetting nausea = bool("Nausea", "Hide the nether portal overlay.", true);
    // Pumpkins have no screen overlay in 1.21.11. A toggle with no hook is a
    // dead switch, so the flag is gone until the overlay exists again.
    public final BoolSetting water = bool("Water", "Hide the underwater overlay.", true);
    public final BoolSetting weather = bool("Weather", "Hide rain and snow.", true);
    public final BoolSetting particles = bool("Particles", "Hide all particles.", false);
    public final BoolSetting scoreboard = bool("Scoreboard", "Hide the vanilla sidebar.", false);
    public final BoolSetting vignette = bool("Vignette", "Hide the vignette.", true);
    public final BoolSetting fog = bool("Fog", "Disable distance fog.", true);
    public final BoolSetting bossBar = bool("Boss bar", "Hide boss bars.", false);
    public final BoolSetting hotbar = bool("Hotbar", "Hide the hotbar and hand.", false);
    public final BoolSetting crosshair = bool("Crosshair", "Hide the crosshair.", false);
    public final BoolSetting potions = bool("Potion icons", "Hide status effect icons.", false);
    public final BoolSetting chat = bool("Chat", "Hide the chat overlay.", false);
    public final BoolSetting armor = bool("Armour bar", "Hide the armour bar.", false);
    public final BoolSetting hunger = bool("Hunger bar", "Hide the hunger bar.", false);
    public final BoolSetting health = bool("Health bar", "Hide the health bar.", false);

    public NoRender() {
        super("NoRender", "Removes unwanted overlays and effects.", Category.RENDER);
        instance = this;
    }

    public static NoRender get() {
        return instance;
    }

    /** Single check used by every mixin: module on and the named flag set. */
    public static boolean hide(java.util.function.Function<NoRender, BoolSetting> pick) {
        NoRender module = instance;
        if (module == null || !module.enabled()) {
            return false;
        }
        BoolSetting setting = pick.apply(module);
        return setting != null && setting.value();
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        // Weather is a world gradient, not an overlay: clearing it here is what
        // makes the toggle do anything on a server that keeps it raining.
        if (weather.value()) {
            mc.world.setRainGradient(0f);
            mc.world.setThunderGradient(0f);
        }
    }
}
