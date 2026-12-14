package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.util.SkinPack;

/** Axe reskin, same generated-pack path as the swords. */
public class AxeSkin extends Module {

    private final EnumSetting<SkinPack.Axe> skin = mode("Skin",
            "Axe head written over every axe texture.", SkinPack.Axe.BATTLE);

    public AxeSkin() {
        super("AxeSkin", "Axe skins over every axe.", Category.SKINS);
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
        SkinPack.setAxe(SkinPack.Axe.NONE);
    }

    private void push() {
        SkinPack.setAxe(skin.get());
    }

    public EnumSetting<SkinPack.Axe> setting() {
        return skin;
    }

    public void choose(SkinPack.Axe value) {
        skin.set(value);
        if (value == SkinPack.Axe.NONE) {
            setEnabled(false);
        } else {
            setEnabled(true);
            SkinPack.setAxe(value);
        }
    }
}
