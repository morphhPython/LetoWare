package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.util.SkinPack;

/** 3D mace viewmodel and inventory icon presets. */
public class MaceSkin extends Module {

    private final EnumSetting<SkinPack.Mace> skin = mode("Skin",
            "Mace material preset.", SkinPack.Mace.IRON);

    public MaceSkin() {
        super("MaceSkin", "3D mace skins.", Category.SKINS);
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
        SkinPack.setMace(SkinPack.Mace.NONE);
    }

    private void push() {
        SkinPack.setMace(skin.get());
    }

    public EnumSetting<SkinPack.Mace> setting() {
        return skin;
    }

    public void choose(SkinPack.Mace value) {
        skin.set(value);
        if (value == SkinPack.Mace.NONE) {
            setEnabled(false);
        } else {
            setEnabled(true);
            SkinPack.setMace(value);
        }
    }
}
