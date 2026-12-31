package com.leto.ware.util;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * One world scan per tick instead of one per module per frame.
 *
 * <p>Every render module used to call {@code world.getEntities()} on its own and
 * copy the result into a fresh list, sort it, and drop it - ten modules meant
 * ten scans, ten list allocations and ten sorts every frame. The client tick
 * builds the snapshot once; modules iterate it read-only. The list is ordered
 * farthest-first so overlapping screen boxes are still painted nearest-last
 * without each module sorting again.
 *
 * <p>Client thread only. Refreshed from {@code LetoWare} before module ticks and
 * invalidated when the world instance changes.
 */
public final class EntityCache {

    private static final List<Entity> ENTITIES = new ArrayList<>();
    private static final List<BlockEntity> BLOCK_ENTITIES = new ArrayList<>();
    private static World lastWorld;
    private static long version;

    private EntityCache() {
    }

    /** Rebuilds the snapshot. Called once per client tick and on world join. */
    public static void refresh(MinecraftClient mc) {
        if (mc == null || mc.world == null || mc.player == null) {
            if (!ENTITIES.isEmpty()) {
                ENTITIES.clear();
            }
            if (!BLOCK_ENTITIES.isEmpty()) {
                BLOCK_ENTITIES.clear();
            }
            lastWorld = null;
            version++;
            return;
        }
        if (mc.world != lastWorld) {
            lastWorld = mc.world;
            ENTITIES.clear();
            BLOCK_ENTITIES.clear();
        } else {
            ENTITIES.clear();
            BLOCK_ENTITIES.clear();
        }
        Entity self = mc.player;
        for (Entity entity : mc.world.getEntities()) {
            if (entity == null || entity == self || entity.isRemoved()) {
                continue;
            }
            if (entity.getEntityWorld() != mc.world) {
                continue;
            }
            ENTITIES.add(entity);
        }
        ENTITIES.sort(Comparator.comparingDouble((Entity e) -> self.squaredDistanceTo(e)).reversed());
        for (BlockEntity blockEntity : mc.world.getBlockEntities()) {
            if (blockEntity != null && !blockEntity.isRemoved()) {
                BLOCK_ENTITIES.add(blockEntity);
            }
        }
        version++;
    }

    /** Clears on disconnect / world switch so a stale entity never renders. */
    public static void clear() {
        ENTITIES.clear();
        BLOCK_ENTITIES.clear();
        lastWorld = null;
        version++;
    }

    public static List<Entity> entities() {
        return ENTITIES;
    }

    public static List<BlockEntity> blockEntities() {
        return BLOCK_ENTITIES;
    }

    public static long version() {
        return version;
    }

    public static Entity byId(int id) {
        for (Entity entity : ENTITIES) {
            if (entity.getId() == id) {
                return entity;
            }
        }
        return null;
    }
}
