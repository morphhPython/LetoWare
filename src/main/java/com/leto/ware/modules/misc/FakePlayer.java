package com.leto.ware.modules.misc;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.setting.StringSetting;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

import java.util.UUID;

/**
 * A client-side body for testing aura rotations and reach without a second
 * account.
 *
 * Two reasons the old version never appeared: the profile reused the local
 * player's UUID (the client rejects a second entity with an identity already in
 * the world), and any exception inside onEnable bubbled into Module.setEnabled,
 * which logged it and switched the module straight back off. Both are handled -
 * fresh UUID, spawn retried from the tick, failures logged instead of swallowed.
 */
public class FakePlayer extends Module {

    private static FakePlayer instance;

    private final StringSetting name = new StringSetting("Name", "Display name.", "leto");
    private final NumberSetting health = number("Health", "Starting health.", 20.0, 1.0, 20.0, 1.0);
    private final NumberSetting distance = number("Distance", "Spawn distance, in blocks.", 2.0, 1.0, 6.0, 0.5);

    private final BoolSetting copySkin = bool("Copy skin", "Use your own skin.", true);
    private final BoolSetting rotate = bool("Rotate", "Turn toward the player.", true);
    private final BoolSetting removeOnDisable = bool("Remove", "Delete the entity when disabled.", true);

    private OtherClientPlayerEntity entity;

    public FakePlayer() {
        super("FakePlayer", "Spawns a local training dummy.", Category.MISC);
        instance = this;
        settings.add(name);
    }

    public static FakePlayer get() {
        return instance;
    }

    @Override
    public void onEnable() {
        spawn();
    }

    @Override
    public void onDisable() {
        if (removeOnDisable.value()) {
            remove();
        }
    }

    private void spawn() {
        if (mc.world == null || mc.player == null) {
            return;
        }
        if (entity != null && entity.isAlive() && entity.getEntityWorld() == mc.world) {
            return;
        }
        try {
            GameProfile profile = new GameProfile(UUID.randomUUID(), name.get());
            OtherClientPlayerEntity dummy = new OtherClientPlayerEntity(mc.world, profile);
            Vec3d base = mc.player.getEntityPos();
            dummy.setPosition(base.x + distance.value(), base.y, base.z);
            dummy.setHealth((float) health.value());
            dummy.setYaw(mc.player.getYaw() + 180f);
            dummy.setHeadYaw(dummy.getYaw());
            dummy.setPose(net.minecraft.entity.EntityPose.STANDING);
            mc.world.addEntity(dummy);
            entity = dummy;
        } catch (RuntimeException e) {
            LetoWare.LOG.error("FakePlayer: spawn failed", e);
        }
    }

    private void remove() {
        if (entity != null && mc.world != null) {
            mc.world.removeEntity(entity.getId(), Entity.RemovalReason.DISCARDED);
        }
        entity = null;
    }

    @Override
    public void onTick() {
        if (!enabled() || mc.player == null || mc.world == null) {
            return;
        }
        if (entity == null || entity.isRemoved()) {
            entity = null;
            spawn();
            return;
        }
        if (rotate.value()) {
            float[] angles = com.leto.ware.util.Rotations.toVec(entity.getEyePos(), mc.player.getEyePos());
            entity.setYaw(angles[0]);
            entity.setHeadYaw(angles[0]);
            entity.setBodyYaw(angles[0]);
            entity.setPitch(angles[1]);
        }
    }

    @Override
    public String suffix() {
        return entity == null ? "none" : String.format("%.0f hp", entity.getHealth());
    }
}
