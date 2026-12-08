package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;

/** Flag consumed by the block-render mixin. Ore list is a multi-select. */
public class XRay extends Module {

    private static XRay instance;

    public enum Ore {DIAMOND, NETHERITE, GOLD, IRON, EMERALD, REDSTONE, LAPIS, COPPER, QUARTZ, CHEST, SPAWNER}

    private final MultiSetting<Ore> ores = multi("Ores", "Blocks to keep visible.",
            Ore.DIAMOND, Ore.NETHERITE, Ore.GOLD, Ore.EMERALD, Ore.CHEST, Ore.SPAWNER);
    private final NumberSetting opacity = number("Opacity", "Non-ore block opacity.", 0, 0, 100, 1, "%");
    private final BoolSetting caves = bool("Caves", "Leave caves visible.", true);
    private final BoolSetting hideFluids = bool("Hide fluids", "Hide water and lava.", false);
    private final BoolSetting fullbright = bool("Fullbright", "Force full brightness with xray.", true);

    public XRay() {
        super("XRay", "See ores through terrain.", Category.RENDER);
        instance = this;
    }

    public static XRay get() {
        return instance;
    }

    public static boolean active() {
        return instance != null && instance.enabled();
    }

    public static boolean visible(net.minecraft.block.Block block) {
        if (!active()) {
            return true;
        }
        String id = block.getTranslationKey().toLowerCase();
        XRay xray = instance;
        for (Ore ore : xray.ores.get()) {
            String needle = switch (ore) {
                case DIAMOND -> "diamond_ore";
                case NETHERITE -> "ancient_debris";
                case GOLD -> "gold_ore";
                case IRON -> "iron_ore";
                case EMERALD -> "emerald_ore";
                case REDSTONE -> "redstone_ore";
                case LAPIS -> "lapis_ore";
                case COPPER -> "copper_ore";
                case QUARTZ -> "quartz_ore";
                case CHEST -> "chest";
                case SPAWNER -> "spawner";
            };
            if (id.contains(needle)) {
                return true;
            }
        }
        if (xray.hideFluids.value() && (id.contains("water") || id.contains("lava"))) {
            return false;
        }
        return !id.contains("stone") && !id.contains("dirt") && !id.contains("grass")
                && !id.contains("sand") && !id.contains("gravel") && !id.contains("netherrack");
    }

    @Override
    public void onEnable() {
        if (mc.worldRenderer != null) {
            mc.worldRenderer.reload();
        }
    }

    @Override
    public void onDisable() {
        if (mc.worldRenderer != null) {
            mc.worldRenderer.reload();
        }
    }

    @Override
    public String suffix() {
        return ores.get().size() + " ores";
    }
}
