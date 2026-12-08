package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.item.BowItem;
import net.minecraft.item.ItemStack;

public class BowAimbot extends Module {

    private final com.leto.ware.setting.MultiSetting<Target> targets =
            multi("Targets", "Projectile targets.", Target.PLAYERS);
    private final NumberSetting range = number("Range", "Maximum target distance.", 40.0, 5.0, 128.0, 1.0);
    private final NumberSetting fov = number("FOV", "Search cone.", 60, 10, 180, 5);
    private final NumberSetting power = number("Power", "Predicted charge level.", 1.0, 0.2, 1.0, 0.05);
    private final NumberSetting gravity = number("Gravity", "Arrow gravity constant.", 0.05, 0.01, 0.1, 0.001);
    private final BoolSetting lead = bool("Lead", "Predict target movement.", true);
    private final BoolSetting silent = bool("Silent", "Send rotations as packets.", true);
    private final BoolSetting onlyFullPull = bool("Full pull", "Aim only at full draw.", false);

    public BowAimbot() {
        super("BowAimbot", "Projectile prediction and release.", Category.COMBAT);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            return;
        }
        ItemStack stack = mc.player.getMainHandStack();
        if (!(stack.getItem() instanceof BowItem)) {
            return;
        }
        boolean using = mc.player.isUsingItem();
        if (onlyFullPull.value() && (!using || mc.player.getItemUseTime() < 20)) {
            return;
        }
        LivingEntity target = CombatUtil.best(targets, range.value(), fov.floatValue(), false);
        if (target == null) {
            return;
        }

        double distance = mc.player.distanceTo(target);
        Vec3d from = mc.player.getEyePos();
        Vec3d point = target.getBoundingBox().getCenter();

        if (lead.value() && target.getVelocity().lengthSquared() > 0.0001) {
            // One prediction, refined twice against the shifted distance. The
            // old loop added the velocity on every pass, so a running target was
            // led three times over and the arrow sailed past him.
            Vec3d velocity = target.getVelocity();
            double time = distance / Math.max(0.1, 60.0 * power.value());
            for (int i = 0; i < 3; i++) {
                Vec3d shifted = point.add(velocity.multiply(time));
                time = from.distanceTo(shifted) / Math.max(0.1, 60.0 * power.value());
            }
            point = point.add(velocity.multiply(time));
        }
        point = point.add(0, distance * gravity.value() * 1.6, 0);

        float[] angles = com.leto.ware.util.Rotations.toVec(from, point);
        if (silent.value()) {
            com.leto.ware.util.Packets.sendLook(angles[0], angles[1], mc.player.isOnGround());
        } else {
            mc.player.setYaw(angles[0]);
            mc.player.setPitch(angles[1]);
        }
        if (using && mc.player.getItemUseTime() >= 20) {
            mc.options.useKey.setPressed(false);
        }
    }
}
