package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.util.SkinPack;

/** AWP / Scout textures on the bow, including the three draw frames. */
public class BowSkin extends Module {

    private final EnumSetting<SkinPack.Bow> skin = mode("Skin",
            "Bow texture preset. Custom reads skins/bow.png.", SkinPack.Bow.AWP);

    public BowSkin() {
        super("BowSkin", "AWP and Scout textures on bows.", Category.SKINS);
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
        SkinPack.setBow(SkinPack.Bow.NONE);
    }

    private void push() {
        SkinPack.setBow(skin.get());
    }

    public EnumSetting<SkinPack.Bow> setting() {
        return skin;
    }

    /** Called by the Skins tab: one click selects and switches the skin on. */
    public void choose(SkinPack.Bow value) {
        skin.set(value);
        if (value == SkinPack.Bow.NONE) {
            setEnabled(false);
        } else {
            setEnabled(true);
            SkinPack.setBow(value);
        }
    }
}
