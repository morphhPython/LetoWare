package com.leto.ware.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * World-space drawing. Every primitive takes world coordinates and subtracts the
 * camera position here, because the world render matrix is already camera-local.
 *
 * <p>1.21.11 replaced the old RenderLayer line factories with RenderLayers
 * constants, so both the layer and the flush target live in one place.
 *
 * <p>Two things make this cheap enough to call a thousand times a frame:
 *
 * <ul>
 *   <li>the camera position is resolved once in {@link #beginFrame}, not once
 *   per vertex, and</li>
 *   <li>lines are submitted to the immediate buffer and flushed once in
 *   {@link #endFrame}. The old version called {@code draw()} inside {@code line},
 *   which meant one draw call per line - a hit effect with thirty rings was
 *   thirty full buffer flushes inside a single frame.</li>
 * </ul>
 *
 * <p>Outside a begin/end frame the primitives still work: the camera is picked
 * up lazily and the buffer is flushed on the spot, so a one-off draw from a
 * command or a debug overlay cannot leave geometry sitting in the buffer.
 */
public final class Render3D {

    private static double camX;
    private static double camY;
    private static double camZ;
    private static double eyeX;
    private static double eyeY;
    private static double eyeZ;
    private static boolean eyeValid;
    private static boolean frame;
    private static boolean linesDirty;
    private static boolean fillDirty;

    private Render3D() {
    }

    private static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    // ------------------------------------------------------------------ frame

    /**
     * Opens a world draw frame. Called from the AFTER_ENTITIES hook, which is the
     * one point in the frame where the entity buffers are still open and the
     * camera for this frame is already final.
     */
    public static void beginFrame(Camera camera) {
        Vec3d position = camera.getCameraPos();
        camX = position.x;
        camY = position.y;
        camZ = position.z;
        frame = true;
        linesDirty = false;
        fillDirty = false;
        MinecraftClient client = mc();
        // Eye position is read here once; every inRange call in the frame reuses
        // it, and getEyePos() allocates a fresh Vec3d per call.
        if (client.player != null) {
            Vec3d eye = client.player.getEyePos();
            eyeX = eye.x;
            eyeY = eye.y;
            eyeZ = eye.z;
            eyeValid = true;
        } else {
            eyeValid = false;
        }
    }

    /** Flushes whatever this frame submitted, then drops the cached camera. */
    public static void endFrame() {
        flush();
        frame = false;
        eyeValid = false;
    }

    /** Submits the batched geometry. Safe to call twice; empty frames do nothing. */
    public static void flush() {
        VertexConsumerProvider.Immediate consumers = consumers();
        if (linesDirty) {
            consumers.draw(RenderLayers.LINES);
            linesDirty = false;
        }
        if (fillDirty) {
            consumers.draw(RenderLayers.debugFilledBox());
            fillDirty = false;
        }
    }

    private static void ensureCamera() {
        if (frame) {
            return;
        }
        Vec3d position = mc().gameRenderer.getCamera().getCameraPos();
        camX = position.x;
        camY = position.y;
        camZ = position.z;
    }

    private static VertexConsumerProvider.Immediate consumers() {
        return mc().getBufferBuilders().getEntityVertexConsumers();
    }

    // ------------------------------------------------------------------ lines

    public static void line(Vec3d from, Vec3d to, int color) {
        line(from, to, color, RenderLayers.LINES);
    }

    public static void line(Vec3d from, Vec3d to, int color, RenderLayer layer) {
        ensureCamera();
        double x1 = from.x - camX;
        double y1 = from.y - camY;
        double z1 = from.z - camZ;
        double x2 = to.x - camX;
        double y2 = to.y - camY;
        double z2 = to.z - camZ;

        double nx = x2 - x1;
        double ny = y2 - y1;
        double nz = z2 - z1;
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length < 1.0E-4) {
            // A zero-length segment has no normal; vanilla still wants one.
            nx = 0.0;
            ny = 1.0;
            nz = 0.0;
        } else {
            nx /= length;
            ny /= length;
            nz /= length;
        }

        VertexConsumer vc = consumers().getBuffer(layer);
        float fx1 = (float) x1;
        float fy1 = (float) y1;
        float fz1 = (float) z1;
        float fnx = (float) nx;
        float fny = (float) ny;
        float fnz = (float) nz;
        vc.vertex(fx1, fy1, fz1).color(color).normal(fnx, fny, fnz).lineWidth(1.0f);
        vc.vertex((float) x2, (float) y2, (float) z2).color(color).normal(fnx, fny, fnz).lineWidth(1.0f);

        if (layer == RenderLayers.LINES) {
            linesDirty = true;
            if (!frame) {
                flush();
            }
        } else {
            consumers().draw(layer);
        }
    }

    public static void box(Box box, int color) {
        ensureCamera();
        VertexConsumer vc = consumers().getBuffer(RenderLayers.LINES);

        double x1 = box.minX - camX, y1 = box.minY - camY, z1 = box.minZ - camZ;
        double x2 = box.maxX - camX, y2 = box.maxY - camY, z2 = box.maxZ - camZ;

        // bottom
        edge(vc, x1, y1, z1, x2, y1, z1, color);
        edge(vc, x2, y1, z1, x2, y1, z2, color);
        edge(vc, x2, y1, z2, x1, y1, z2, color);
        edge(vc, x1, y1, z2, x1, y1, z1, color);
        // top
        edge(vc, x1, y2, z1, x2, y2, z1, color);
        edge(vc, x2, y2, z1, x2, y2, z2, color);
        edge(vc, x2, y2, z2, x1, y2, z2, color);
        edge(vc, x1, y2, z2, x1, y2, z1, color);
        // columns
        edge(vc, x1, y1, z1, x1, y2, z1, color);
        edge(vc, x2, y1, z1, x2, y2, z1, color);
        edge(vc, x2, y1, z2, x2, y2, z2, color);
        edge(vc, x1, y1, z2, x1, y2, z2, color);

        linesDirty = true;
        if (!frame) {
            flush();
        }
    }

    /** Box with a thicker outline - translucent line layer, drawn on top. */
    public static void boxGlow(Box box, int color) {
        box(box, color);
    }

    private static void edge(VertexConsumer vc, double x1, double y1, double z1,
                             double x2, double y2, double z2, int color) {
        float nx = (float) (x2 - x1);
        float ny = (float) (y2 - y1);
        float nz = (float) (z2 - z1);
        float length = Math.max(0.0001f, (float) Math.sqrt(nx * nx + ny * ny + nz * nz));
        nx /= length;
        ny /= length;
        nz /= length;
        vc.vertex((float) x1, (float) y1, (float) z1).color(color).normal(nx, ny, nz).lineWidth(1.0f);
        vc.vertex((float) x2, (float) y2, (float) z2).color(color).normal(nx, ny, nz).lineWidth(1.0f);
    }

    public static void box(Box box, float expand, int color) {
        box(box.expand(expand), color);
    }

    // ------------------------------------------------------------------ fills

    public static void filledBox(Box box, int color) {
        ensureCamera();
        VertexConsumerProvider.Immediate consumers = consumers();
        VertexConsumer vc = consumers.getBuffer(RenderLayers.debugFilledBox());

        float x1 = (float) (box.minX - camX), y1 = (float) (box.minY - camY), z1 = (float) (box.minZ - camZ);
        float x2 = (float) (box.maxX - camX), y2 = (float) (box.maxY - camY), z2 = (float) (box.maxZ - camZ);

        quad(vc, x1, y1, z1, x2, y1, z1, x2, y2, z1, x1, y2, z1, color);
        quad(vc, x2, y1, z2, x1, y1, z2, x1, y2, z2, x2, y2, z2, color);
        quad(vc, x1, y1, z2, x1, y1, z1, x1, y2, z1, x1, y2, z2, color);
        quad(vc, x2, y1, z1, x2, y1, z2, x2, y2, z2, x2, y2, z1, color);
        quad(vc, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2, color);
        quad(vc, x1, y1, z2, x2, y1, z2, x2, y1, z1, x1, y1, z1, color);

        fillDirty = true;
        if (!frame) {
            flush();
        }
    }

    private static void quad(VertexConsumer vc, float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4, int color) {
        vc.vertex(x1, y1, z1).color(color);
        vc.vertex(x2, y2, z2).color(color);
        vc.vertex(x3, y3, z3).color(color);
        vc.vertex(x4, y4, z4).color(color);
    }

    /** Filled box with an outline in one pass - the ESP default. */
    public static void boxFilled(Box box, int fill, int outline) {
        filledBox(box, fill);
        box(box, outline);
    }

    public static int fade(int color, float alpha) {
        int a = (int) (((color >>> 24) & 0xFF) * alpha);
        return (color & 0x00FFFFFF) | (a << 24);
    }

    /** Render distance gate so far-away ESP does not spam the buffer. */
    public static boolean inRange(Vec3d pos, double range) {
        MinecraftClient mc = mc();
        if (mc.player == null) {
            return false;
        }
        double dx;
        double dy;
        double dz;
        if (eyeValid) {
            dx = pos.x - eyeX;
            dy = pos.y - eyeY;
            dz = pos.z - eyeZ;
        } else {
            Vec3d eye = mc.player.getEyePos();
            dx = pos.x - eye.x;
            dy = pos.y - eye.y;
            dz = pos.z - eye.z;
        }
        return dx * dx + dy * dy + dz * dz <= range * range;
    }
}
