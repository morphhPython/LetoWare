package com.leto.ware.modules.render;

import com.leto.ware.LetoWare;
import com.leto.ware.config.ConfigManager;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render2D;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.setting.StringSetting;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Sky decoration drawn above the player's head.
 *
 * <p>This does not replace the vanilla sky shader - that lives in
 * {@code DimensionEffects} and swapping it means owning a render pass. Instead
 * the dome is geometry on top of whatever the dimension already draws, which
 * works in the nether and the end as well.
 *
 * <p>The dome is centred on the camera, not on the player: a sky object anchored
 * to the feet slides out of view the moment you fly up, and the whole point is
 * that it stays overhead.
 *
 * <p>{@code CUBE} is the only style that owns a texture. It reads a PNG from
 * {@code LetoWare/sky/<name>.png}, uploads it as a dynamic texture and maps it on
 * the six faces of a box drawn around the camera. Every face is submitted twice
 * with opposite winding, so the box is visible from inside no matter whether the
 * render layer culls back faces. The texture is loaded once and dropped on
 * {@code .sky reload}.
 */
public class CustomSky extends Module {

    public enum Style {
        AURORA("aurora"),
        VORONOI("voronoi"),
        STARS("stars"),
        NEBULA("nebula"),
        GRID("grid"),
        COMET("comet"),
        CUBE("cube");

        private final String label;

        Style(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final int MAX_CUBE_PIXELS = 8192;

    private final EnumSetting<Style> style = mode("Sky", "What to draw overhead.", Style.AURORA);
    private final ColorSetting primary = color("Primary", "First colour.", 0xFF4DFFC4);
    private final ColorSetting secondary = color("Secondary", "Second colour.", 0xFF7A5BFF);
    private final NumberSetting height = number("Height", "Dome height above the camera.", 90.0, 20.0, 200.0, 5.0);
    private final NumberSetting radius = number("Radius", "Dome radius.", 140.0, 30.0, 260.0, 5.0);
    private final NumberSetting density = number("Density", "Ribbons or points.", 6, 1, 16, 1);
    private final NumberSetting speed = number("Speed", "Drift speed.", 0.35, 0.0, 3.0, 0.05);
    private final BoolSetting overworld = bool("Overworld only", "Skip the nether and the end.", false);
    private final StringSetting image = new StringSetting("Image",
            "PNG name in LetoWare/sky (cube style only), without .png.", "sky");
    private final NumberSetting opacity = number("Opacity", "Cube texture opacity.", 0.85, 0.1, 1.0, 0.05);

    private Identifier cubeId;
    private RenderLayer cubeLayer;
    private String loadedName;

    public CustomSky() {
        super("CustomSky", "Aurora and star dome above you.", Category.RENDER);
        settings.add(primary);
        settings.add(secondary);
        settings.add(image);
    }

    private ColorSetting color(String name, String description, int argb) {
        return new ColorSetting(name, description, argb);
    }

    /** Drops the uploaded texture so the next frame reads the file again. */
    public static void reloadImage() {
        CustomSky module = LetoWare.get() == null ? null
                : (CustomSky) LetoWare.get().modules().get(CustomSky.class);
        if (module != null) {
            module.unload();
        }
    }

    private void unload() {
        if (cubeId != null) {
            mc.getTextureManager().destroyTexture(cubeId);
        }
        cubeId = null;
        cubeLayer = null;
        loadedName = null;
    }

    @Override
    public void onDisable() {
        unload();
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame() || mc.world == null) {
            return;
        }
        if (overworld.value() && mc.world.getRegistryKey() != net.minecraft.world.World.OVERWORLD) {
            return;
        }
        Vec3d centre = camera.getCameraPos().add(0, height.value(), 0);
        double seconds = (System.currentTimeMillis() % 3_600_000L) / 1000.0;
        int one = primary.argb();
        int two = secondary.argb();

        switch (style.get()) {
            case AURORA -> aurora(centre, seconds, one, two);
            case VORONOI -> voronoi(centre, seconds, one, two);
            case STARS -> stars(centre, seconds, one, two);
            case NEBULA -> nebula(centre, seconds, one, two);
            case GRID -> grid(centre, seconds, one, two);
            case COMET -> comet(centre, seconds, one, two);
            case CUBE -> cube(camera);
        }
    }

    // ------------------------------------------------------------------ shapes

    /** Horizontal ribbons that drift and change width along their length. */
    private void aurora(Vec3d centre, double seconds, int one, int two) {
        int ribbons = (int) density.value();
        int segments = 64;
        for (int ribbon = 0; ribbon < ribbons; ribbon++) {
            double phase = seconds * speed.value() + ribbon * 0.9;
            double yOffset = (ribbon - ribbons / 2.0) * 6.0;
            double thickness = 2.4 + Math.sin(phase) * 1.2;
            Vec3d previousTop = null;
            Vec3d previousBottom = null;
            for (int i = 0; i <= segments; i++) {
                double a = Math.PI * 2.0 * i / segments;
                double wave = Math.sin(a * 3.0 + phase) * 8.0;
                double r = radius.value() * (0.65 + 0.25 * Math.cos(a * 2.0 + phase));
                Vec3d base = centre.add(Math.cos(a) * r, yOffset + wave, Math.sin(a) * r);
                Vec3d top = base.add(0, thickness, 0);
                Vec3d bottom = base.add(0, -thickness, 0);
                float blend = (float) ((Math.sin(a + phase) + 1.0) * 0.5);
                int tint = Render3D.fade(Render2D.lerpColor(one, two, blend), 0.55f);
                if (previousTop != null) {
                    Render3D.line(previousTop, top, tint);
                    Render3D.line(previousBottom, bottom, tint);
                }
                previousTop = top;
                previousBottom = bottom;
            }
        }
    }

    /** Broken cells: lines between jittered lattice points, which reads as a sky grid. */
    private void voronoi(Vec3d centre, double seconds, int one, int two) {
        int cells = (int) density.value() * 3;
        int segments = 36;
        for (int i = 0; i < cells; i++) {
            double a = Math.PI * 2.0 * (i / (double) cells) + seconds * speed.value() * 0.2;
            double r = radius.value();
            Vec3d anchor = centre.add(Math.cos(a) * r, Math.sin(a * 2.0) * 18.0, Math.sin(a) * r);
            Vec3d previous = null;
            for (int s = 0; s <= segments; s++) {
                double t = s / (double) segments;
                double wobble = Math.sin(t * 12.0 + seconds * speed.value() * 2.0 + i) * 6.0;
                Vec3d point = anchor.add(Math.cos(a + t) * wobble, Math.cos(t * 9.0) * 5.0,
                        Math.sin(a + t) * wobble);
                if (previous != null) {
                    int tint = Render3D.fade(Render2D.lerpColor(one, two, (float) t), 0.40f);
                    Render3D.line(previous, point, tint);
                }
                previous = point;
            }
        }
    }

    /** Point field: short vertical ticks, the cheap way to fake a star dome. */
    private void stars(Vec3d centre, double seconds, int one, int two) {
        int count = (int) density.value() * 90;
        // A fixed pseudo-random field: multiplying by irrationals gives a stable
        // scatter without keeping a list of points between frames.
        for (int i = 0; i < count; i++) {
            double a = i * 2.399963;
            double b = i * 1.618034;
            double r = radius.value() * (0.55 + 0.45 * fract(b));
            double y = (fract(b * 2.7) - 0.5) * 2.0 * 55.0;
            double twinkle = 0.5 + 0.5 * Math.sin(seconds * 2.0 + i * 0.7);
            Vec3d point = centre.add(Math.cos(a) * r, y, Math.sin(a) * r);
            Vec3d tip = point.add(0, 0.8 + twinkle * 1.6, 0);
            int tint = Render3D.fade(i % 3 == 0 ? one : two, 0.35f + (float) twinkle * 0.5f);
            Render3D.line(point, tip, tint);
        }
    }

    /** Tilted rings around the dome axis, drifting out of phase with each other. */
    private void nebula(Vec3d centre, double seconds, int one, int two) {
        int rings = (int) density.value();
        int segments = 72;
        for (int ring = 0; ring < rings; ring++) {
            double tilt = Math.PI * (ring / (double) Math.max(1, rings)) * 0.75;
            double spin = seconds * speed.value() * (0.15 + ring * 0.02);
            double y = Math.sin(tilt) * radius.value() * 0.35;
            double r = radius.value() * Math.cos(tilt) * 0.9;
            Vec3d previous = null;
            for (int i = 0; i <= segments; i++) {
                double a = Math.PI * 2.0 * i / segments + spin;
                double wobble = Math.sin(a * 5.0 + seconds * 0.8 + ring) * 4.0;
                Vec3d point = centre.add(Math.cos(a) * (r + wobble), y + Math.sin(a * 3.0) * 2.0,
                        Math.sin(a) * (r + wobble));
                if (previous != null) {
                    float blend = (float) ((Math.sin(a + ring) + 1.0) * 0.5);
                    Render3D.line(previous, point,
                            Render3D.fade(Render2D.lerpColor(one, two, blend),
                                    0.22f + 0.18f * (ring / (float) rings)));
                }
                previous = point;
            }
        }
    }

    /** Latitude / longitude dome - the "you are inside a sphere" look. */
    private void grid(Vec3d centre, double seconds, int one, int two) {
        int meridians = Math.max(6, (int) density.value() * 2);
        int parallels = Math.max(3, (int) density.value());
        int segments = 48;
        int tint = Render3D.fade(one, 0.30f);
        int tintTwo = Render3D.fade(two, 0.30f);
        for (int m = 0; m < meridians; m++) {
            double longitude = Math.PI * 2.0 * m / meridians + seconds * speed.value() * 0.1;
            Vec3d previous = null;
            for (int s = 0; s <= segments; s++) {
                double latitude = -Math.PI / 2.0 + Math.PI * s / segments;
                double cos = Math.cos(latitude);
                Vec3d point = centre.add(Math.cos(longitude) * cos * radius.value(),
                        Math.sin(latitude) * radius.value() * 0.55,
                        Math.sin(longitude) * cos * radius.value());
                if (previous != null) {
                    Render3D.line(previous, point, m % 2 == 0 ? tint : tintTwo);
                }
                previous = point;
            }
        }
        for (int p = 1; p < parallels; p++) {
            double latitude = -Math.PI / 2.0 + Math.PI * p / parallels;
            double cos = Math.cos(latitude);
            double y = Math.sin(latitude) * radius.value() * 0.55;
            Vec3d previous = null;
            for (int s = 0; s <= segments; s++) {
                double longitude = Math.PI * 2.0 * s / segments;
                Vec3d point = centre.add(Math.cos(longitude) * cos * radius.value(), y,
                        Math.sin(longitude) * cos * radius.value());
                if (previous != null) {
                    Render3D.line(previous, point, p % 2 == 0 ? tint : tintTwo);
                }
                previous = point;
            }
        }
    }

    /** Streaks with tails, the cheap motion cue that reads as a meteor shower. */
    private void comet(Vec3d centre, double seconds, int one, int two) {
        int count = (int) density.value() * 4;
        for (int i = 0; i < count; i++) {
            double a = i * 2.399963;
            double b = fract(i * 0.618034);
            double travel = fract(seconds * speed.value() * 0.12 + b);
            double r = radius.value() * (0.35 + 0.55 * fract(b * 3.7));
            double y = (travel - 0.5) * 90.0;
            Vec3d head = centre.add(Math.cos(a) * r, y, Math.sin(a) * r);
            double tail = 4.0 + 10.0 * (1.0 - travel);
            Vec3d back = head.add(Math.cos(a + 0.4) * tail, -tail * 0.35,
                    Math.sin(a + 0.4) * tail);
            float strength = (float) (0.25 + 0.75 * (1.0 - travel));
            Render3D.line(back, head, Render3D.fade(i % 2 == 0 ? one : two, strength));
        }
    }

    // -------------------------------------------------------------------- cube

    private void cube(Camera camera) {
        if (!ensureCube()) {
            // Missing texture is visible, not silent: a wire box in the accent
            // colour says "pick a file" without a chat error every frame.
            Vec3d centre = camera.getCameraPos();
            double s = radius.value() * 0.2;
            int color = Render3D.fade(primary.argb(), 0.5f);
            for (int i = 0; i < 2; i++) {
                double y = centre.y + (i == 0 ? -s : s);
                lineBox(centre.x, y, centre.z, s, color);
            }
            Render3D.line(centre.add(-s, -s, -s), centre.add(-s, s, -s), color);
            Render3D.line(centre.add(s, -s, s), centre.add(s, s, s), color);
            Render3D.line(centre.add(-s, -s, s), centre.add(-s, s, s), color);
            Render3D.line(centre.add(s, -s, -s), centre.add(s, s, -s), color);
            return;
        }

        Vec3d cameraPos = camera.getCameraPos();
        double s = radius.value() * 1.4;
        int alpha = (int) (opacity.value() * 255.0);
        int argb = (255 << 24) | 0xFFFFFF;

        VertexConsumerProvider.Immediate consumers = mc.getBufferBuilders().getEntityVertexConsumers();
        VertexConsumer vc = consumers.getBuffer(cubeLayer);

        // Six faces, wound outward and inward. Drawing both directions costs
        // twelve quads and removes the culling question entirely: inside the
        // box every face is visible, outside every face is visible too.
        face(vc, cameraPos, new Vec3d(s, 0, 0), new Vec3d(0, s, 0), argb, alpha);
        face(vc, cameraPos, new Vec3d(-s, 0, 0), new Vec3d(0, s, 0), argb, alpha);
        face(vc, cameraPos, new Vec3d(s, 0, 0), new Vec3d(0, 0, s), argb, alpha);
        face(vc, cameraPos, new Vec3d(s, 0, 0), new Vec3d(0, 0, -s), argb, alpha);
        face(vc, cameraPos, new Vec3d(0, 0, s), new Vec3d(0, s, 0), argb, alpha);
        face(vc, cameraPos, new Vec3d(-s, 0, 0), new Vec3d(0, s, 0), argb, alpha);
        consumers.draw(cubeLayer);
    }

    /**
     * One textured quad spanning {@code centre +- u +- v}.
     *
     * <p>Winding rule: the cross product of the two half-axes decides which way
     * the quad faces. Each face is emitted twice with the axes swapped so one
     * of the two passes always faces the camera.
     */
    private void face(VertexConsumer vc, Vec3d centre, Vec3d u, Vec3d v, int argb, int alpha) {
        Vec3d p0 = centre.subtract(u).subtract(v);
        Vec3d p1 = centre.add(u).subtract(v);
        Vec3d p2 = centre.add(u).add(v);
        Vec3d p3 = centre.subtract(u).add(v);
        quad(vc, p0, p1, p2, p3, argb, alpha);
        // Reversed winding: same corners, opposite order.
        quad(vc, p1, p0, p3, p2, argb, alpha);
    }

    private void quad(VertexConsumer vc, Vec3d a, Vec3d b, Vec3d c, Vec3d d, int argb, int alpha) {
        // The world render matrix is camera-local, same convention as Render3D:
        // subtract the camera position from every vertex.
        Vec3d eye = mc.gameRenderer.getCamera().getCameraPos();
        int red = (argb >> 16) & 0xFF;
        int green = (argb >> 8) & 0xFF;
        int blue = argb & 0xFF;
        vertex(vc, a, eye, 0, 1, red, green, blue, alpha);
        vertex(vc, b, eye, 1, 1, red, green, blue, alpha);
        vertex(vc, c, eye, 1, 0, red, green, blue, alpha);
        vertex(vc, d, eye, 0, 0, red, green, blue, alpha);
    }

    private void vertex(VertexConsumer vc, Vec3d point, Vec3d eye, float u, float v,
                        int red, int green, int blue, int alpha) {
        vc.vertex((float) (point.x - eye.x), (float) (point.y - eye.y), (float) (point.z - eye.z))
                .color(red, green, blue, alpha)
                .texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(LightmapTextureManager.MAX_LIGHT_COORDINATE)
                .normal(0.0f, 1.0f, 0.0f);
    }

    private void lineBox(double x, double y, double z, double s, int color) {
        Render3D.line(new Vec3d(x - s, y, z - s), new Vec3d(x + s, y, z - s), color);
        Render3D.line(new Vec3d(x + s, y, z - s), new Vec3d(x + s, y, z + s), color);
        Render3D.line(new Vec3d(x + s, y, z + s), new Vec3d(x - s, y, z + s), color);
        Render3D.line(new Vec3d(x - s, y, z + s), new Vec3d(x - s, y, z - s), color);
    }

    private boolean ensureCube() {
        String name = image.get() == null ? "sky" : image.get().trim();
        if (name.isEmpty()) {
            name = "sky";
        }
        if (cubeLayer != null && name.equals(loadedName)) {
            return true;
        }
        if (cubeLayer != null) {
            unload();
        }
        Path file = resolve(name);
        if (file == null) {
            return false;
        }
        try (InputStream stream = Files.newInputStream(file)) {
            NativeImage pixels = NativeImage.read(stream);
            if (pixels.getWidth() > MAX_CUBE_PIXELS || pixels.getHeight() > MAX_CUBE_PIXELS) {
                LetoWare.LOG.warn("sky image {} is {}x{}, too large", file, pixels.getWidth(), pixels.getHeight());
                pixels.close();
                return false;
            }
            String id = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
            if (id.isEmpty()) {
                id = "sky";
            }
            cubeId = Identifier.of("letoware", "sky/" + id);
            NativeImageBackedTexture texture = new NativeImageBackedTexture(() -> "letoware-sky", pixels);
            mc.getTextureManager().registerTexture(cubeId, texture);
            cubeLayer = RenderLayers.entityTranslucent(cubeId);
            loadedName = name;
            return true;
        } catch (Exception e) {
            LetoWare.LOG.error("sky image {} could not be loaded", file, e);
            return false;
        }
    }

    /**
     * Path resolution: an absolute path is used as-is, a bare name resolves to
     * {@code LetoWare/sky/<name>.png}. Both {@code .png} variants are accepted.
     */
    private static Path resolve(String name) {
        Path direct = Path.of(name);
        if (direct.isAbsolute()) {
            Path withExtension = name.toLowerCase(Locale.ROOT).endsWith(".png") ? direct
                    : direct.resolveSibling(direct.getFileName() + ".png");
            return Files.isRegularFile(withExtension) ? withExtension : null;
        }
        Path dir = ConfigManager.home().resolve("sky");
        String base = name.toLowerCase(Locale.ROOT).endsWith(".png")
                ? name.substring(0, name.length() - 4) : name;
        Path file = dir.resolve(base + ".png");
        return Files.isRegularFile(file) ? file : null;
    }

    private static double fract(double value) {
        return value - Math.floor(value);
    }

    @Override
    public String suffix() {
        if (style.get() != Style.CUBE) {
            return style.get().toString();
        }
        return cubeLayer != null ? "cube" : "no png";
    }
}
