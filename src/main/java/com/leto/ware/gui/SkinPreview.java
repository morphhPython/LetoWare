package com.leto.ware.gui;

import com.leto.ware.LetoWare;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Thumbnails for the Skins tab.
 *
 * <p>The generator paints every preset into a {@link BufferedImage}; the GUI
 * needs them on screen, so each one is uploaded once as a dynamic texture and
 * drawn as a quad. Rebuilding the grid out of per-pixel fills would cost a few
 * thousand quads a frame, which is exactly the kind of thing that turns a menu
 * into a stutter.
 */
final class SkinPreview {

    private static final Map<String, Identifier> IDS = new HashMap<>();
    private static final Map<String, int[]> SIZES = new HashMap<>();

    private SkinPreview() {
    }

    /**
     * Draws the image at the given square size. A null image or a failed upload
     * draws nothing and the caller keeps its placeholder.
     */
    static void draw(DrawContext ctx, String key, BufferedImage image, float x, float y, float size) {
        if (image == null) {
            return;
        }
        try {
            Identifier id = texture(key, image);
            int[] dims = SIZES.get(key);
            if (id == null || dims == null) {
                return;
            }
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id,
                    Math.round(x), Math.round(y), 0f, 0f,
                    Math.round(size), Math.round(size), dims[0], dims[1]);
        } catch (RuntimeException e) {
            // A menu must never take the game down; a missing thumbnail is cosmetic.
            LetoWare.LOG.warn("LetoWare skins: preview draw failed for {}", key, e);
            IDS.remove(key);
        }
    }

    private static Identifier texture(String key, BufferedImage image) {
        Identifier cached = IDS.get(key);
        if (cached != null) {
            return cached;
        }
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream(8192);
            ImageIO.write(image, "png", buffer);
            NativeImage nativeImage = NativeImage.read(buffer.toByteArray());
            Identifier id = Identifier.of("letoware", "skins/" + safePath(key));
            LetoWare.mc().getTextureManager().registerTexture(id,
                    new NativeImageBackedTexture(() -> "letoware skin preview", nativeImage));
            IDS.put(key, id);
            SIZES.put(key, new int[]{image.getWidth(), image.getHeight()});
            return id;
        } catch (Exception e) {
            LetoWare.LOG.warn("LetoWare skins: preview upload failed for {}", key, e);
            return null;
        }
    }

    /** Identifier paths only accept [a-z0-9/._-]; enum names and stamps do not. */
    private static String safePath(String key) {
        StringBuilder out = new StringBuilder(key.length());
        for (char c : key.toLowerCase(java.util.Locale.ROOT).toCharArray()) {
            out.append((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-'
                    ? c : '_');
        }
        return out.toString();
    }
}
