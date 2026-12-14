package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.util.SkinPack;

/**
 * Recolours the block textures people stare at during a fight: obsidian,
 * crying obsidian, netherite, ancient debris and end stone.
 *
 * <p>Same mechanism as the item skins - a generated folder pack overrides the
 * vanilla texture - so the server sees the block it always saw.
 */
public class BlockSkin extends Module {

    private final EnumSetting<SkinPack.Block> skin = mode("Blocks",
            "Recolour obsidian, netherite and end stone.", SkinPack.Block.VOID);

    public BlockSkin() {
        super("BlockSkin", "Custom block palette.", Category.SKINS);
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
        SkinPack.setBlock(SkinPack.Block.NONE);
    }

    private void push() {
        SkinPack.setBlock(skin.get());
    }

    public EnumSetting<SkinPack.Block> setting() {
        return skin;
    }

    /** Called by the Skins tab: one click selects and switches the skin on. */
    public void choose(SkinPack.Block value) {
        skin.set(value);
        if (value == SkinPack.Block.NONE) {
            setEnabled(false);
        } else {
            setEnabled(true);
            SkinPack.setBlock(value);
        }
    }
}
