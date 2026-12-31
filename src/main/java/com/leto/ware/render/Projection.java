package com.leto.ware.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * World -> screen projection used by every 2D ESP label, box and tracer.
 *
 * <p>Camera basis vectors, FOV and viewport are resolved once per frame in
 * {@link #beginFrame(Camera)} instead of per projected point. {@link #bounds}
 * walks the eight corners through primitive locals and never allocates a Vec3d
 * or Screen per corner - the old version built nine objects per entity box per
 * frame, which showed up as GC churn with a crowded render list.
 */
public final class Projection {

    public record Screen(float x, float y, boolean visible, float depth) {
    }

    /** Axis-aligned screen rectangle built from a world box. */
    public record Rect(float x1, float y1, float x2, float y2, boolean valid, float depth) {

        public float width() {
            return x2 - x1;
        }

        public float height() {
            return y2 - y1;
        }

        public float centerX() {
            return (x1 + x2) * 0.5f;
        }

        public float centerY() {
            return (y1 + y2) * 0.5f;
        }
    }

    private static final float NEAR = 0.08f;
    private static final Rect INVALID = new Rect(0, 0, 0, 0, false, 0);

    private static float frameFov = -1f;

    // Frame-local basis, rebuilt once per frame.
    private static boolean ready;
    private static double camX, camY, camZ;
    private static double fx, fy, fz;
    private static double rx, rz;
    private static double ux, uy, uz;
    private static double scaleX, scaleY;
    private static float screenW, screenH;
    private static double fovHalfTan;

    // Scratch outputs of project(); avoids a Screen allocation per corner.
    private static float lastX, lastY, lastDepth;
    private static boolean lastVisible;

    private Projection() {
    }

    public static void setFrameFov(float fov) {
        frameFov = fov;
    }

    /** Rebuilds the camera basis for one frame. Cheap - called once per pass. */
    public static void beginFrame(Camera camera) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || camera == null) {
            ready = false;
            return;
        }
        Vec3d cam = camera.getCameraPos();
        camX = cam.x;
        camY = cam.y;
        camZ = cam.z;

        float yaw = (float) Math.toRadians(camera.getYaw());
        float pitch = (float) Math.toRadians(camera.getPitch());
        float cosYaw = MathHelper.cos(yaw);
        float sinYaw = MathHelper.sin(yaw);
        float cosPitch = MathHelper.cos(pitch);
        float sinPitch = MathHelper.sin(pitch);

        // Vanilla axes: yaw 0 looks toward +Z, positive pitch looks down.
        fx = -sinYaw * cosPitch;
        fy = -sinPitch;
        fz = cosYaw * cosPitch;
        rx = -cosYaw;
        rz = -sinYaw;
        ux = -sinYaw * sinPitch;
        uy = cosPitch;
        uz = cosYaw * sinPitch;

        double fov = Math.toRadians(fovDegrees());
        fovHalfTan = Math.tan(fov / 2.0);
        int fbW = Math.max(1, mc.getWindow().getFramebufferWidth());
        int fbH = Math.max(1, mc.getWindow().getFramebufferHeight());
        double aspect = (double) fbW / fbH;
        screenW = mc.getWindow().getScaledWidth();
        screenH = mc.getWindow().getScaledHeight();
        double xStretch = com.leto.ware.modules.render.AspectRatio.xScale();
        // screen = center + (component / (forward * halfTan * aspect)) * (screenW/2)
        scaleX = (0.5 * screenW / (fovHalfTan * aspect)) * xStretch;
        scaleY = 0.5 * screenH / fovHalfTan;
        ready = true;
    }

    /** HUD pass entry point: resolves the current camera once. */
    public static void beginHudFrame() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.gameRenderer != null && mc.gameRenderer.getCamera() != null) {
            beginFrame(mc.gameRenderer.getCamera());
        }
    }

    private static float fovDegrees() {
        if (frameFov > 1f) {
            return frameFov;
        }
        return MinecraftClient.getInstance().options.getFov().getValue();
    }

    private static void ensure() {
        if (!ready) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null && mc.gameRenderer != null && mc.gameRenderer.getCamera() != null) {
                beginFrame(mc.gameRenderer.getCamera());
            }
        }
    }

    /** Projects one world point into {@link #lastX}/{@link #lastY}. */
    private static void projectRaw(double x, double y, double z) {
        double dx = x - camX;
        double dy = y - camY;
        double dz = z - camZ;
        double forward = dx * fx + dy * fy + dz * fz;
        lastDepth = (float) forward;
        if (forward <= NEAR) {
            lastVisible = false;
            return;
        }
        double right = dx * rx + dz * rz;
        double up = dx * ux + dy * uy + dz * uz;
        lastX = (float) (screenW * 0.5 + right / forward * scaleX);
        lastY = (float) (screenH * 0.5 - up / forward * scaleY);
        lastVisible = true;
    }

    /** Camera-space box moved to the interpolated render position. */
    public static Box lerpedBox(Entity entity, float tickDelta) {
        Box box = entity.getBoundingBox();
        Vec3d lerp = entity.getLerpedPos(tickDelta).subtract(entity.getEntityPos());
        return box.offset(lerp.x, lerp.y, lerp.z);
    }

    public static Screen of(Vec3d world) {
        ensure();
        if (!ready) {
            return new Screen(0, 0, false, 0);
        }
        projectRaw(world.x, world.y, world.z);
        return new Screen(lastX, lastY, lastVisible, lastDepth);
    }

    public static Screen of(double x, double y, double z) {
        ensure();
        if (!ready) {
            return new Screen(0, 0, false, 0);
        }
        projectRaw(x, y, z);
        return new Screen(lastX, lastY, lastVisible, lastDepth);
    }

    /**
     * Projects all eight corners of a box and returns the screen-space hull.
     * Corners behind the near plane are dropped: clamping stretches the
     * rectangle to infinity. No per-corner allocations.
     */
    public static Rect bounds(Box box) {
        ensure();
        if (!ready) {
            return INVALID;
        }
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        boolean any = false;
        float nearest = Float.MAX_VALUE;

        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? box.minX : box.maxX;
            double y = (i & 2) == 0 ? box.minY : box.maxY;
            double z = (i & 4) == 0 ? box.minZ : box.maxZ;
            projectRaw(x, y, z);
            if (!lastVisible) {
                continue;
            }
            any = true;
            if (lastX < minX) {
                minX = lastX;
            }
            if (lastX > maxX) {
                maxX = lastX;
            }
            if (lastY < minY) {
                minY = lastY;
            }
            if (lastY > maxY) {
                maxY = lastY;
            }
            if (lastDepth < nearest) {
                nearest = lastDepth;
            }
        }

        if (!any || maxX - minX > 6000 || maxY - minY > 6000) {
            return INVALID;
        }
        return new Rect(minX, minY, maxX, maxY, true, nearest);
    }

    /**
     * Fallback rectangle for a box the camera is standing in (some corners
     * behind the near plane).
     */
    public static Rect approx(Box box, float worldHeight, float worldWidth) {
        ensure();
        if (!ready) {
            return INVALID;
        }
        double cx = (box.minX + box.maxX) * 0.5;
        double cy = (box.minY + box.maxY) * 0.5;
        double cz = (box.minZ + box.maxZ) * 0.5;
        projectRaw(cx, cy, cz);
        if (!lastVisible) {
            return INVALID;
        }
        double pxPerBlock = screenH / (2.0 * fovHalfTan * Math.max(NEAR, lastDepth));
        float halfW = (float) (worldWidth * 0.5 * pxPerBlock
                * com.leto.ware.modules.render.AspectRatio.xScale());
        float h = (float) (worldHeight * pxPerBlock);
        float cyScreen = lastY + (float) (worldHeight * 0.5 * pxPerBlock);
        return new Rect(lastX - halfW, cyScreen - h, lastX + halfW, cyScreen, true, lastDepth);
    }

    /** Manual matrix variant kept for sky/entity-space overlays. */
    public static Vector4f clip(Matrix4f viewProjection, Vec3d world) {
        Vector4f out = new Vector4f((float) world.x, (float) world.y, (float) world.z, 1f);
        viewProjection.transform(out);
        return out;
    }

    public static float clampPitch(float pitch) {
        return MathHelper.clamp(pitch, -90f, 90f);
    }
}
