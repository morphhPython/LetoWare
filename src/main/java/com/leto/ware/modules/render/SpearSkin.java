package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.util.SkinPack;

/**
 * Spear reskin. Spears carry two textures in 1.21.11 - the inventory icon and a
 * separate long in-hand model - so the pack writes both from the same sheet.
 */
public class SpearSkin extends Module {

    private final EnumSetting<SkinPack.Spear> skin = mode("Skin",
            "Polearm written over every spear texture.", SkinPack.Spear.HALBERD);

    public SpearSkin() {
        super("SpearSkin", "Polearm skins over every spear.", Category.SKINS);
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
        SkinPack.setSpear(SkinPack.Spear.NONE);
    }

    private void push() {
        SkinPack.setSpear(skin.get());
    }

    public EnumSetting<SkinPack.Spear> setting() {
        return skin;
    }

    public void choose(SkinPack.Spear value) {
        skin.set(value);
        if (value == SkinPack.Spear.NONE) {
            setEnabled(false);
        } else {
            setEnabled(true);
            SkinPack.setSpear(value);
        }
    }
}
