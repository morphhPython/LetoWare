package com.leto.ware.modules.combat;

import com.leto.ware.bypass.Bypass;
import com.leto.ware.bypass.Clicker;
import com.leto.ware.bypass.Reach;
import com.leto.ware.bypass.ServerProfile;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Friends;
import com.leto.ware.util.Packets;
import com.leto.ware.util.PlayerUtil;
import com.leto.ware.util.Timer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.util.hit.EntityHitResult;

/**
 * Attacks whatever the crosshair is on.
 *
 * <p>Two rulesets, because they are not the same game:
 *
 * <ul>
 *   <li>{@code 1.8} - no attack cooldown exists. Damage is flat, so the only
 *   limit is click cadence; CPS is the setting that matters and the cooldown
 *   gate is the plugin floor from the profile.</li>
 *   <li>{@code 1.9+} - the cooldown is the damage. Swinging at 0.3 charge deals
 *   nothing, so every hit waits for the configured charge before the swing goes
 *   out.</li>
 * </ul>
 *
 * <p>Cadence still comes from {@link Clicker} so the interval histogram stays
 * human, and the profile still caps CPS on servers that police it.
 *
 * <p>Everything the server measures is measured here the same way: the reach is
 * eye-to-hitbox against the <em>unexpanded</em> box (so HitBox cannot push a hit
 * out of range), the look check uses that same box, and an active use-item
 * interaction is released before the swing so the interaction order is legal.
 */
public class TriggerBot extends Module {

    /** Combat ruleset the server runs. */
    public enum Mode {
        V1_8("1.8"),
        V1_9("1.9+");

        private final String label;

        Mode(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final EnumSetting<Mode> mode = mode("Mode",
            "1.8 = no attack cooldown, CPS only. 1.9+ = wait for the sword charge.", Mode.V1_9);

    private final MultiSetting<Target> targets = multi("Targets", "What the crosshair may hit.",
            Target.PLAYERS, Target.MOBS);

    private final NumberSetting cps = number("CPS", "Clicks per second (1.8 mode).", 12, 1, 20, 0.5);
    private final NumberSetting range = number("Range", "Maximum attack range.", 4.0, 2.0, 6.0, 0.05);

    private final NumberSetting chargeMin = number("Charge", "1.9 mode: minimum attack cooldown to swing.", 0.93, 0.5, 1.0, 0.01);

    private final NumberSetting reactionMin = number("Reaction min", "Delay before the first hit, ms.", 120, 0, 500, 5, "ms");
    private final NumberSetting reactionMax = number("Reaction max", "Upper reaction delay, ms.", 220, 0, 500, 5, "ms");

    private final EnumSetting<ServerProfile> profile = mode("Profile", "Anticheat limits. Auto reads the server address.", ServerProfile.AUTO);

    private final BoolSetting onlyWeapon = bool("Weapon only", "Fire only with a weapon.", true);
    private final BoolSetting pauseOnScreen = bool("Pause in GUI", "Do nothing while a screen is open.", true);
    private final BoolSetting friends = bool("Hit friends", "Allow attacking friends.", false);
    private final BoolSetting ignoreNpcs = bool("Ignore NPC", "Skip shop and tab-list-missing players.", true);
    private final BoolSetting cooldownGate = bool("Cooldown gate", "1.8 mode: never click below the plugin floor.", true);
    private final BoolSetting crits = bool("Crits", "1.9 mode: force a critical on every swing.", true);
    private final BoolSetting sprintReset = bool("Sprint reset", "Send the stop-sprint packet servers expect.", true);
    private final BoolSetting releaseUse = bool("Release use", "Stop using an item before the swing.", true);
    private final BoolSetting swing = bool("Swing", "Client-side swing animation.", true);

    private final Clicker clicker = new Clicker();
    private final Timer reaction = new Timer();

    private Entity lastTarget;
    private boolean resprint;

    public TriggerBot() {
        super("TriggerBot", "Attacks whatever the crosshair is on.", Category.COMBAT);
        clicker.reset();
        cps.visibleIf(() -> mode.is(Mode.V1_8));
        cooldownGate.visibleIf(() -> mode.is(Mode.V1_8));
        chargeMin.visibleIf(() -> mode.is(Mode.V1_9));
        crits.visibleIf(() -> mode.is(Mode.V1_9));
    }

    private ServerProfile server() {
        ServerProfile chosen = profile.get();
        return chosen == ServerProfile.AUTO ? Bypass.profile() : chosen;
    }

    @Override
    public void onDisable() {
        clicker.reset();
        lastTarget = null;
        resprint = false;
    }

    @Override
    public String suffix() {
        return mode.get().label;
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        if (pauseOnScreen.value() && mc.currentScreen != null) {
            return;
        }
        if (onlyWeapon.value() && !PlayerUtil.isHoldingWeapon()) {
            return;
        }

        // Sprint comes back on the tick after a stop-sprint hit.
        if (resprint) {
            resprint = false;
            mc.player.setSprinting(true);
        }

        Entity entity = mc.crosshairTarget instanceof EntityHitResult result ? result.getEntity() : null;
        if (entity != lastTarget) {
            lastTarget = entity;
            reaction.reset();
            if (entity == null) {
                return;
            }
        }
        if (!(entity instanceof LivingEntity living) || !allowed(living)) {
            return;
        }

        ServerProfile server = server();
        double cap = Math.min(range.value(), server.reach());
        if (!Reach.inReach(living, cap)) {
            return;
        }
        if (!Reach.angleHits(mc.player.getEyePos(), mc.player.getYaw(), mc.player.getPitch(),
                Reach.serverBox(living))) {
            return;
        }

        double low = Math.min(reactionMin.value(), reactionMax.value());
        double high = Math.max(reactionMin.value(), reactionMax.value());
        long needed = (long) (low + Math.random() * Math.max(0, high - low));
        if (!reaction.passed(needed)) {
            return;
        }

        float charge = mc.player.getAttackCooldownProgress(0.5f);
        boolean modern = mode.is(Mode.V1_9);

        // 1.9: the swing is worthless before the bar fills, so there is nothing
        // to schedule - hold the click until the charge is there.
        if (modern && charge < chargeMin.value()) {
            return;
        }

        long now = System.currentTimeMillis();
        if (!modern) {
            if (!clicker.ready(now)) {
                return;
            }
            if (cooldownGate.value() && !clicker.cooldownAllows(charge, server)) {
                return;
            }
        }

        boolean crit = modern && crits.value();

        if (releaseUse.value() && mc.player.isUsingItem() && mc.interactionManager != null) {
            mc.interactionManager.stopUsingItem(mc.player);
        }

        if (sprintReset.value() && server.sprintReset() && mc.player.isSprinting()
                && (crit || !server.keepSprint())) {
            mc.player.setSprinting(false);
            Packets.send(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
            resprint = true;
        }

        if (crit) {
            Criticals.force(living);
        }
        CombatUtil.attack(living, swing.value());

        // One click per charge in 1.9 - the interval is the cooldown itself, and
        // scheduling another one would only be a second swing at the same charge.
        if (!modern) {
            clicker.click(now, Math.min(cps.value(), server.cpsMax()),
                    Math.min(cps.value(), server.cpsMax()), server);
        }
    }

    /**
     * Target rules before anything else touches the entity: the crosshair can
     * land on an armour stand, a shop NPC or a friend just as easily as on an
     * enemy, and every one of those swung at is a wasted packet.
     */
    private boolean allowed(LivingEntity living) {
        if (!living.isAlive() || living.getHealth() <= 0) {
            return false;
        }
        if (living.isInvisible() && !targets.has(Target.INVISIBLE)) {
            return false;
        }
        if (living instanceof PlayerEntity player) {
            if (!targets.has(Target.PLAYERS) || player.isSpectator()) {
                return false;
            }
            if (!friends.value() && Friends.isFriend(player.getName().getString())) {
                return false;
            }
            return !ignoreNpcs.value() || !CombatUtil.isNpc(living);
        }
        if (living instanceof Monster) {
            return targets.has(Target.MOBS);
        }
        if (living instanceof AnimalEntity) {
            return targets.has(Target.ANIMALS);
        }
        return targets.has(Target.MOBS);
    }
}
