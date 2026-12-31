package com.leto.ware.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Cached line-of-sight test.
 *
 * <p>Chams used to cast one world raycast per entity per rendered frame, which
 * is the single most expensive thing a render module can do: each ray walks
 * chunk sections and tests block shapes. Line of sight does not change at
 * 60 Hz for a mob walking at 4 m/s, so results are kept for 120 ms and
 * invalidated early when either the camera or the entity moved more than a
 * quarter block. A hard cap on entries keeps the map bounded in a lobby.
 */
public final class Visibility {

    private static final long TTL_MS = 120L;
    private static final double MOVE_SQ = 0.25 * 0.25;
    private static final int MAX_ENTRIES = 512;

    private static final class Entry {
        double camX, camY, camZ;
        double entX, entY, entZ;
        long expires;
        boolean visible;
    }

    private static final Map<Integer, Entry> CACHE = new HashMap<>();

    private Visibility() {
    }

    public static void clear() {
        CACHE.clear();
    }

    /** True when the eye can see the centre of the entity's box. */
    public static boolean visible(Entity entity) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null || mc.world == null || entity == null) {
            return false;
        }
        if (entity == mc.player) {
            return true;
        }
        Vec3d eye = mc.player.getEyePos();
        Vec3d target = entity.getEntityPos().add(0, entity.getHeight() * 0.55, 0);
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        double distSq = dx * dx + dy * dy + dz * dz;
        if (distSq < 2.25) {
            return true;
        }
        if (distSq > 192.0 * 192.0) {
            return false;
        }
        long now = System.currentTimeMillis();
        Entry entry = CACHE.get(entity.getId());
        if (entry != null && now < entry.expires) {
            double cdx = eye.x - entry.camX;
            double cdy = eye.y - entry.camY;
            double cdz = eye.z - entry.camZ;
            double edx = target.x - entry.entX;
            double edy = target.y - entry.entY;
            double edz = target.z - entry.entZ;
            if (cdx * cdx + cdy * cdy + cdz * cdz <= MOVE_SQ
                    && edx * edx + edy * edy + edz * edz <= MOVE_SQ) {
                return entry.visible;
            }
        }
        boolean hit = mc.world.raycast(new RaycastContext(eye, target,
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE,
                mc.player)).getType() == HitResult.Type.MISS;
        if (CACHE.size() >= MAX_ENTRIES) {
            prune(now);
        }
        if (entry == null) {
            entry = new Entry();
            CACHE.put(entity.getId(), entry);
        }
        entry.camX = eye.x;
        entry.camY = eye.y;
        entry.camZ = eye.z;
        entry.entX = target.x;
        entry.entY = target.y;
        entry.entZ = target.z;
        entry.expires = now + TTL_MS;
        entry.visible = hit;
        return hit;
    }

    private static void prune(long now) {
        Iterator<Map.Entry<Integer, Entry>> it = CACHE.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue().expires < now) {
                it.remove();
            }
        }
        if (CACHE.size() >= MAX_ENTRIES) {
            CACHE.clear();
        }
    }
}
