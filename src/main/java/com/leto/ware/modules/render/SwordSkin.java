package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.util.SkinPack;

/**
 * Knife texture over every sword. Geometry stays vanilla - only the item
 * texture is replaced, which is why this works on servers without any packet.
 */
public class SwordSkin extends Module {

    private final EnumSetting<SkinPack.Sword> skin = mode("Skin",
            "Knife written over every sword texture.", SkinPack.Sword.KARAMBIT);

    public SwordSkin() {
        super("SwordSkin", "CS:GO style sword skins.", Category.SKINS);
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
        SkinPack.setSword(SkinPack.Sword.NONE);
    }

    private void push() {
        SkinPack.setSword(skin.get());
    }

    public EnumSetting<SkinPack.Sword> setting() {
        return skin;
    }

    /** Called by the Skins tab: one click selects and switches the skin on. */
    public void choose(SkinPack.Sword value) {
        skin.set(value);
        if (value == SkinPack.Sword.NONE) {
            setEnabled(false);
        } else {
            setEnabled(true);
            SkinPack.setSword(value);
        }
    }
}
