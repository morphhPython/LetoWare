package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.util.SkinPack;

/**
 * Shield reskin. The banner texture is the entity sheet the shield model paints
 * onto, so the pack writes {@code entity/shield_base.png} and its no-pattern
 * twin instead of an item icon.
 */
public class ShieldSkin extends Module {

    private final EnumSetting<SkinPack.Shield> skin = mode("Skin",
            "Plate written over the shield entity texture.", SkinPack.Shield.ROUND);

    public ShieldSkin() {
        super("ShieldSkin", "Shield plate skins.", Category.SKINS);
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
        SkinPack.setShield(SkinPack.Shield.NONE);
    }

    private void push() {
        SkinPack.setShield(skin.get());
    }

    public EnumSetting<SkinPack.Shield> setting() {
        return skin;
    }

    public void choose(SkinPack.Shield value) {
        skin.set(value);
        if (value == SkinPack.Shield.NONE) {
            setEnabled(false);
        } else {
            setEnabled(true);
            SkinPack.setShield(value);
        }
    }
}
