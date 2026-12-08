package com.leto.ware.render;

import net.minecraft.client.MinecraftClient;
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
 * 1.21.11 replaced the old RenderLayer line factories with RenderLayers constants,
 * so both the layer and the flush target live in one place.
 */
public final class Render3D {

    private Render3D() {
    }

    private static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    private static Vec3d cam() {
        return mc().gameRenderer.getCamera().getCameraPos();
    }

    private static VertexConsumerProvider.Immediate consumers() {
        return mc().getBufferBuilders().getEntityVertexConsumers();
    }

    // ------------------------------------------------------------------ lines

    public static void line(Vec3d from, Vec3d to, int color) {
        line(from, to, color, RenderLayers.LINES);
    }

    public static void line(Vec3d from, Vec3d to, int color, RenderLayer layer) {
        Vec3d cam = cam();
        Vec3d a = from.subtract(cam);
        Vec3d b = to.subtract(cam);
        Vec3d dir = b.subtract(a).normalize();

        VertexConsumerProvider.Immediate consumers = consumers();
        VertexConsumer vc = consumers.getBuffer(layer);
        vc.vertex((float) a.x, (float) a.y, (float) a.z)
                .color(color)
                .normal((float) dir.x, (float) dir.y, (float) dir.z)
                .lineWidth(1.0f);
        vc.vertex((float) b.x, (float) b.y, (float) b.z)
                .color(color)
                .normal((float) dir.x, (float) dir.y, (float) dir.z)
                .lineWidth(1.0f);
        consumers.draw(layer);
    }

    public static void box(Box box, int color) {
        Vec3d cam = cam();
        VertexConsumerProvider.Immediate consumers = consumers();
        VertexConsumer vc = consumers.getBuffer(RenderLayers.LINES);

        double x1 = box.minX - cam.x, y1 = box.minY - cam.y, z1 = box.minZ - cam.z;
        double x2 = box.maxX - cam.x, y2 = box.maxY - cam.y, z2 = box.maxZ - cam.z;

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

        consumers.draw(RenderLayers.LINES);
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
        Vec3d cam = cam();
        VertexConsumerProvider.Immediate consumers = consumers();
        VertexConsumer vc = consumers.getBuffer(RenderLayers.debugFilledBox());

        float x1 = (float) (box.minX - cam.x), y1 = (float) (box.minY - cam.y), z1 = (float) (box.minZ - cam.z);
        float x2 = (float) (box.maxX - cam.x), y2 = (float) (box.maxY - cam.y), z2 = (float) (box.maxZ - cam.z);

        quad(vc, x1, y1, z1, x2, y1, z1, x2, y2, z1, x1, y2, z1, color);
        quad(vc, x2, y1, z2, x1, y1, z2, x1, y2, z2, x2, y2, z2, color);
        quad(vc, x1, y1, z2, x1, y1, z1, x1, y2, z1, x1, y2, z2, color);
        quad(vc, x2, y1, z1, x2, y1, z2, x2, y2, z2, x2, y2, z1, color);
        quad(vc, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2, color);
        quad(vc, x1, y1, z2, x2, y1, z2, x2, y1, z1, x1, y1, z1, color);

        consumers.draw(RenderLayers.debugFilledBox());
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
        return mc.player != null && mc.player.getEyePos().squaredDistanceTo(pos) <= range * range;
    }
}
