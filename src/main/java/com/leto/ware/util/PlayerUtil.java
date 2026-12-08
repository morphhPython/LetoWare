package com.leto.ware.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class PlayerUtil {

    /** Helmet, chest, legs, boots - index matches the HUD draw order. */
    public static final net.minecraft.entity.EquipmentSlot[] ARMOR_SLOTS = {
            net.minecraft.entity.EquipmentSlot.HEAD,
            net.minecraft.entity.EquipmentSlot.CHEST,
            net.minecraft.entity.EquipmentSlot.LEGS,
            net.minecraft.entity.EquipmentSlot.FEET
    };


    private PlayerUtil() {
    }

    public static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    public static boolean isMoving() {
        ClientPlayerEntity player = mc().player;
        if (player == null) {
            return false;
        }
        return player.input.getMovementInput().lengthSquared() > 0;
    }

    public static double bps() {
        ClientPlayerEntity player = mc().player;
        if (player == null) {
            return 0;
        }
        double dx = player.getX() - player.getLastRenderPos().x;
        double dz = player.getZ() - player.getLastRenderPos().z;
        return Math.sqrt(dx * dx + dz * dz) * 20.0;
    }

    public static List<LivingEntity> targets(double range, boolean players, boolean mobs, boolean invisibles, float fov) {
        List<LivingEntity> found = new ArrayList<>();
        ClientPlayerEntity self = mc().player;
        if (self == null || mc().world == null) {
            return found;
        }
        Box box = self.getBoundingBox().expand(range);
        for (Entity entity : mc().world.getEntitiesByClass(LivingEntity.class, box, e -> true)) {
            if (entity == self || !entity.isAlive()) {
                continue;
            }
            if (entity instanceof net.minecraft.entity.player.PlayerEntity && !players) {
                continue;
            }
            if (!(entity instanceof net.minecraft.entity.player.PlayerEntity) && !mobs) {
                continue;
            }
            if (entity.isInvisible() && !invisibles) {
                continue;
            }
            if (self.distanceTo(entity) > range) {
                continue;
            }
            if (fov < 360f && !Rotations.inFov(entity, fov)) {
                continue;
            }
            found.add((LivingEntity) entity);
        }
        found.sort(Comparator.comparingDouble(self::distanceTo));
        return found;
    }

    public static int findItemInHotbar(net.minecraft.item.Item... items) {
        ClientPlayerEntity player = mc().player;
        if (player == null) {
            return -1;
        }
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = player.getInventory().getStack(slot);
            for (net.minecraft.item.Item item : items) {
                if (stack.isOf(item)) {
                    return slot;
                }
            }
        }
        return -1;
    }

    public static int findItemInInventory(net.minecraft.item.Item item) {
        ClientPlayerEntity player = mc().player;
        if (player == null) {
            return -1;
        }
        for (int slot = 0; slot < 36; slot++) {
            if (player.getInventory().getStack(slot).isOf(item)) {
                return slot;
            }
        }
        return -1;
    }

    public static int countItem(net.minecraft.item.Item item) {
        ClientPlayerEntity player = mc().player;
        if (player == null) {
            return 0;
        }
        int count = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = player.getInventory().getStack(slot);
            if (stack.isOf(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    public static boolean isSpectator(Entity entity) {
        if (!(entity instanceof net.minecraft.entity.player.PlayerEntity p)) {
            return false;
        }
        return p.getGameProfile() != null && p.isSpectator();
    }

    public static boolean hasTotem() {
        ClientPlayerEntity player = mc().player;
        if (player == null) {
            return false;
        }
        return player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
    }

    public static float healthRatio(LivingEntity entity) {
        float max = entity.getMaxHealth();
        return max <= 0 ? 0 : entity.getHealth() / max;
    }

    public static boolean hasEffect(LivingEntity entity, net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect> effect) {
        return entity.hasStatusEffect(effect);
    }

    public static boolean isInLiquid() {
        ClientPlayerEntity player = mc().player;
        return player != null && (player.isTouchingWater() || player.isInLava());
    }

    public static boolean isOnGround() {
        ClientPlayerEntity player = mc().player;
        return player != null && player.isOnGround();
    }

    public static float fallDistance() {
        ClientPlayerEntity player = mc().player;
        return player == null ? 0f : (float) player.fallDistance;
    }

    public static void swapToHotbar(int slot) {
        ClientPlayerEntity player = mc().player;
        if (player == null || mc().interactionManager == null) {
            return;
        }
        if (player.getInventory().getSelectedSlot() != slot) {
            player.getInventory().setSelectedSlot(slot);
            mc().getNetworkHandler().sendPacket(
                    new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(slot));
        }
    }

    public static void swapInventorySlot(int slot, int hotbar) {
        ClientPlayerEntity player = mc().player;
        if (player == null || mc().interactionManager == null) {
            return;
        }
        mc().interactionManager.clickSlot(player.playerScreenHandler.syncId, slot, hotbar,
                net.minecraft.screen.slot.SlotActionType.SWAP, player);
    }

    public static double distanceToGround() {
        ClientPlayerEntity player = mc().player;
        if (player == null || mc().world == null) {
            return 0;
        }
        Vec3d pos = player.getEntityPos();
        Box box = player.getBoundingBox();
        for (int i = 0; i < 256; i++) {
            if (!mc().world.isSpaceEmpty(player, box.offset(0, -i, 0))) {
                return i;
            }
        }
        return 256;
    }

    public static boolean isHoldingWeapon() {
        ClientPlayerEntity player = mc().player;
        if (player == null) {
            return false;
        }
        ItemStack stack = player.getMainHandStack();
        return stack.contains(net.minecraft.component.DataComponentTypes.WEAPON)
                || stack.getItem() instanceof net.minecraft.item.AxeItem
                || stack.isOf(Items.TRIDENT)
                || stack.isOf(Items.MACE);
    }

    public static Vec3d motion() {
        ClientPlayerEntity player = mc().player;
        return player == null ? Vec3d.ZERO : player.getVelocity();
    }

    public static GameMode gameMode() {
        return mc().interactionManager == null ? null : mc().interactionManager.getCurrentGameMode();
    }

    public static boolean isMovingForward() {
        ClientPlayerEntity player = mc().player;
        return player != null && player.input.playerInput.forward();
    }

    public static boolean isCritPossible() {
        ClientPlayerEntity player = mc().player;
        if (player == null) {
            return false;
        }
        return player.fallDistance > 0 && !player.isOnGround() && !player.isClimbing()
                && !player.isTouchingWater() && !player.hasStatusEffect(StatusEffects.BLINDNESS);
    }
}
