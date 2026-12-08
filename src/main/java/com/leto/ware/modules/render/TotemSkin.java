package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.util.SkinPack;

/**
 * Replaces the totem texture. Custom reads skins/totem.png - any square-ish
 * image works, it is centre-cropped and scaled.
 */
public class TotemSkin extends Module {

    private final EnumSetting<SkinPack.Totem> skin = mode("Totem",
            "Gold preset or your own image from skins/totem.png.", SkinPack.Totem.GOLD);

    public TotemSkin() {
        super("TotemSkin", "Custom texture instead of the totem.", Category.SKINS);
    }

    @Override
    public void onEnable() {
        push();
    }

    @Override
    public void onTick() {
        push();
    }

    @Override
    public void onDisable() {
        SkinPack.setTotem(SkinPack.Totem.NONE);
    }

    private void push() {
        SkinPack.setTotem(skin.get());
    }

    public EnumSetting<SkinPack.Totem> setting() {
        return skin;
    }

    /** Called by the Skins tab: one click selects and switches the skin on. */
    public void choose(SkinPack.Totem value) {
        skin.set(value);
        if (value == SkinPack.Totem.NONE) {
            setEnabled(false);
        } else {
            setEnabled(true);
            SkinPack.setTotem(value);
        }
    }
}
