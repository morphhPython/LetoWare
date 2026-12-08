package com.leto.ware.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * World -> screen projection used by every 2D ESP label, box and tracer.
 *
 * The previous version mixed the yaw/pitch rotation order and dropped the sign
 * on the pitch term, which put entities behind the camera in front of it - that
 * is why nametags flew across the screen and boxes did not line up. This version
 * builds the three camera basis vectors explicitly from the camera's own yaw and
 * pitch and dots the offset against them, so "behind" is unambiguous.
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

    /**
     * FOV the renderer is actually using this frame.
     *
     * {@code options.getFov()} is only the slider value: sprinting, speed
     * potions, flying, drawing a bow and water all multiply it. Projecting with
     * the slider value made every off-centre box drift outward, worst while
     * sprinting, and only lined up when the crosshair sat on the entity. The
     * value is captured from the projection matrix build, which is the number
     * the frame is actually rendered with.
     */
    private static float frameFov = -1f;

    private Projection() {
    }

    public static void setFrameFov(float fov) {
        frameFov = fov;
    }

    private static double fovDegrees() {
        if (frameFov > 1f) {
            return frameFov;
        }
        return MinecraftClient.getInstance().options.getFov().getValue();
    }

    /** Camera-space box moved to the interpolated render position. */
    public static net.minecraft.util.math.Box lerpedBox(net.minecraft.entity.Entity entity, float tickDelta) {
        net.minecraft.util.math.Box box = entity.getBoundingBox();
        net.minecraft.util.math.Vec3d lerp = entity.getLerpedPos(tickDelta).subtract(entity.getEntityPos());
        return box.offset(lerp.x, lerp.y, lerp.z);
    }

    public static Screen of(Vec3d world) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null) {
            return new Screen(0, 0, false, 0);
        }
        Vec3d cam = camera.getCameraPos();

        double dx = world.x - cam.x;
        double dy = world.y - cam.y;
        double dz = world.z - cam.z;

        float yaw = (float) Math.toRadians(camera.getYaw());
        float pitch = (float) Math.toRadians(camera.getPitch());
        float cosYaw = MathHelper.cos(yaw);
        float sinYaw = MathHelper.sin(yaw);
        float cosPitch = MathHelper.cos(pitch);
        float sinPitch = MathHelper.sin(pitch);

        // Vanilla axes: yaw 0 looks toward +Z, positive pitch looks down.
        double fx = -sinYaw * cosPitch;
        double fy = -sinPitch;
        double fz = cosYaw * cosPitch;

        double rx = -cosYaw;
        double rz = -sinYaw;

        double ux = -sinYaw * sinPitch;
        double uy = cosPitch;
        double uz = cosYaw * sinPitch;

        double forward = dx * fx + dy * fy + dz * fz;
        if (forward <= NEAR) {
            return new Screen(0, 0, false, (float) forward);
        }
        double right = dx * rx + dz * rz;
        double up = dx * ux + dy * uy + dz * uz;

        double fov = Math.toRadians(fovDegrees());
        double halfHeight = Math.tan(fov / 2.0);
        double aspect = (double) mc.getWindow().getFramebufferWidth() / Math.max(1, mc.getWindow().getFramebufferHeight());

        double ndcX = right / (forward * halfHeight * aspect);
        double ndcY = up / (forward * halfHeight);
        // Matches the projection stretch: without it the boxes would drift off
        // their entities as soon as a non-native aspect is selected.
        ndcX *= com.leto.ware.modules.render.AspectRatio.xScale();

        float width = mc.getWindow().getScaledWidth();
        float height = mc.getWindow().getScaledHeight();

        float screenX = (float) ((ndcX * 0.5 + 0.5) * width);
        float screenY = (float) ((0.5 - ndcY * 0.5) * height);

        return new Screen(screenX, screenY, true, (float) forward);
    }

    /**
     * Projects all eight corners of a box and returns the screen-space hull.
     *
     * Corners behind the near plane are dropped rather than clamped: clamping
     * stretches the rectangle to infinity. When every corner is behind, the box
     * is reported invalid and the caller simply skips it.
     */
    public static Rect bounds(net.minecraft.util.math.Box box) {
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
            Screen s = of(new Vec3d(x, y, z));
            if (!s.visible()) {
                continue;
            }
            any = true;
            minX = Math.min(minX, s.x());
            maxX = Math.max(maxX, s.x());
            minY = Math.min(minY, s.y());
            maxY = Math.max(maxY, s.y());
            nearest = Math.min(nearest, s.depth());
        }

        if (!any || maxX - minX > 6000 || maxY - minY > 6000) {
            return new Rect(0, 0, 0, 0, false, 0);
        }
        return new Rect(minX, minY, maxX, maxY, true, nearest);
    }

    /**
     * Fallback rectangle for a box the camera is standing in (some corners
     * behind the near plane). Size is derived from distance instead of the
     * corners so the overlay stays sane when the player is inside the box.
     */
    public static Rect approx(net.minecraft.util.math.Box box, float worldHeight, float worldWidth) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Vec3d center = box.getCenter();
        Screen s = of(center);
        if (!s.visible()) {
            return new Rect(0, 0, 0, 0, false, 0);
        }
        double fov = Math.toRadians(mc.options.getFov().getValue());
        double halfHeight = Math.tan(fov / 2.0);
        double pxPerBlock = mc.getWindow().getScaledHeight() / (2.0 * halfHeight * Math.max(NEAR, s.depth()));

        float halfW = (float) (worldWidth * 0.5 * pxPerBlock
                * com.leto.ware.modules.render.AspectRatio.xScale());
        float h = (float) (worldHeight * pxPerBlock);
        float cy = s.y() + (float) (worldHeight * 0.5 * pxPerBlock);
        return new Rect(s.x() - halfW, cy - h, s.x() + halfW, cy, true, s.depth());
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
