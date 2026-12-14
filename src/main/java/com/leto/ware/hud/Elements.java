package com.leto.ware.hud;

import com.leto.ware.hud.widgets.*;

/** Single registration point so HudManager never imports the widget package. */
final class Elements {

    private Elements() {
    }

    static void register(HudManager manager) {
        manager.add(new Watermark());
        manager.add(new ModuleList());
        manager.add(new KeybindList());
        manager.add(new EffectList());
        manager.add(new CooldownList());
        manager.add(new StaffList());
        manager.add(new InventoryHUD());
        manager.add(new TargetHUD());
        manager.add(new InfoHUD());
        manager.add(new ArmorHUD());
        manager.add(new ScoreboardHUD());
        manager.add(new RadioHUD());
        manager.add(new PopCounterHUD());
        manager.add(new Keystrokes());
    }
}
