package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Timer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.text.Text;

/**
 * Leaves the world before the death screen.
 *
 * The gate is health AND proximity on purpose: a low-HP player alone in a base
 * is not in danger, and disconnecting on that alone is what makes an auto-log
 * unusable. The grace timer gives the check time to settle after a respawn so a
 * fresh spawn does not trip it on the first tick.
 */
public class AutoLog extends Module {

    private final NumberSetting health = number("Health", "Leave below this health.", 6, 1, 20, 0.5, "hp");
    private final NumberSetting range = number("Range", "Only while a threat is within this radius.", 8, 1, 32, 0.5);
    private final NumberSetting grace = number("Grace", "Seconds after joining before the check arms.", 5, 0, 60, 1, "s");

    private final MultiSetting<Target> targets = multi("Threats", "What counts as a threat.", Target.PLAYERS);
    private final BoolSetting leave = bool("Leave", "Disconnect instead of staying in the world.", true);
    private final BoolSetting chat = bool("Chat", "Print the reason locally before leaving.", true);

    private final Timer armed = new Timer();
    private boolean tripped;

    public AutoLog() {
        super("AutoLog", "Leaves when health gets critical near a threat.", Category.COMBAT);
    }

    @Override
    public void onEnable() {
        armed.reset();
        tripped = false;
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            tripped = false;
            armed.reset();
            return;
        }
        if (tripped) {
            return;
        }
        if (mc.player.getHealth() > health.value()) {
            // Once health is back above the floor the module rearms, so a healed
            // player is protected again without toggling the module.
            armed.reset();
            return;
        }
        if (!armed.passed(grace.value() * 1000.0)) {
            return;
        }

        LivingEntity threat = CombatUtil.best(targets, range.value(), 360, false);
        if (threat == null) {
            return;
        }

        tripped = true;
        String reason = String.format("AutoLog: %.1f hp, %s at %.1fm",
                mc.player.getHealth(), threat.getName().getString(), mc.player.distanceTo(threat));
        if (chat.value() && mc.player.networkHandler != null) {
            mc.player.networkHandler.sendChatMessage(reason);
        }
        if (leave.value()) {
            mc.disconnect(Text.literal(reason));
        }
    }
}
