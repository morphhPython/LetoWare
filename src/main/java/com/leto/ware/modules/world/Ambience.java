package com.leto.ware.modules.world;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.NumberSetting;

/**
 * Client-side time, weather, sky and cloud control.
 *
 * Clouds and sky are environment attributes in 1.21.11, not fields on the world,
 * so the mixin that feeds them intercepts EnvironmentAttributeInterpolator.get and
 * swaps the value. That is why the old cloud height / sky colour settings did
 * nothing: nothing ever read them.
 */
public class Ambience extends Module {

    private static Ambience instance;

    private final NumberSetting time = number("Time", "Client world time in ticks.", 6000, 0, 24000, 100);
    private final NumberSetting cloudHeight = number("Cloud height", "Cloud layer height.", 192.0, -64.0, 320.0, 1.0);

    private final ColorSetting cloudColor = new ColorSetting("Cloud colour", "Custom cloud tint.", 0xFF2FD97A);
    private final ColorSetting skyColor = new ColorSetting("Sky colour", "Custom sky tint.", 0xFF0B2415);

    private final BoolSetting freeze = bool("Freeze time", "Hold the time value.", true);
    private final BoolSetting clearWeather = bool("Clear weather", "Force clear skies.", true);
    private final BoolSetting noClouds = bool("No clouds", "Hide clouds.", false);
    private final BoolSetting customClouds = bool("Custom clouds", "Override the cloud colour.", false);
    private final BoolSetting customSky = bool("Custom sky", "Override the sky colour.", false);
    private final BoolSetting customHeight = bool("Custom height", "Override the cloud height.", false);
    private final BoolSetting stars = bool("Stars", "Force stars in daylight.", false);

    public Ambience() {
        super("Ambience", "Client-side time, weather and sky control.", Category.WORLD);
        instance = this;
        settings.add(cloudColor);
        settings.add(skyColor);
    }

    public static Ambience get() {
        return instance;
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        if (freeze.value()) {
            mc.world.setTime(time.intValue(), time.intValue(), false);
        }
        if (clearWeather.value()) {
            mc.world.setRainGradient(0f);
            mc.world.setThunderGradient(0f);
        }
    }

    // ---------------------------------------------------------------- mixin queries

    public static boolean cloudColourSet() {
        return instance != null && instance.enabled() && instance.customClouds.value();
    }

    public static int cloudColour() {
        return instance.cloudColor.argb();
    }

    public static boolean skyColourSet() {
        return instance != null && instance.enabled() && instance.customSky.value();
    }

    public static int skyColour() {
        return instance.skyColor.argb() & 0x00FFFFFF;
    }

    public static boolean cloudHeightSet() {
        return instance != null && instance.enabled() && instance.customHeight.value();
    }

    public static float cloudHeight() {
        return (float) instance.cloudHeight.value();
    }

    public static boolean hideClouds() {
        return instance != null && instance.enabled() && instance.noClouds.value();
    }

    public static boolean forceStars() {
        return instance != null && instance.enabled() && instance.stars.value();
    }

    @Override
    public String suffix() {
        return String.format("%02d:%02d", (time.intValue() / 1000 + 6) % 24, (int) ((time.value() % 1000) / 1000 * 60));
    }
}
