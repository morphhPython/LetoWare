package com.leto.ware.gui;

import com.leto.ware.LetoWare;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Thumbnails for the Skins tab.
 *
 * <p>The generator paints every preset into a {@link BufferedImage}; the GUI
 * needs them on screen, so each one is uploaded once as a dynamic texture and
 * drawn as a quad. Entries are keyed by the sanitised identifier path, verified
 * against the live TextureManager before use, and destroyed when the screen
 * closes or an upload/draw fails.
 */
final class SkinPreview {

    private record Entry(Identifier id, NativeImageBackedTexture texture, int width, int height) {
    }

    private static final Map<String, Entry> CACHE = new LinkedHashMap<>();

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
        String safe = safePath(key);
        try {
            Entry entry = entry(safe, image);
            if (entry == null) {
                return;
            }
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, entry.id,
                    Math.round(x), Math.round(y), 0f, 0f,
                    Math.round(size), Math.round(size), entry.width, entry.height);
        } catch (RuntimeException e) {
            // A menu must never take the game down; a missing thumbnail is cosmetic.
            LetoWare.LOG.warn("LetoWare skins: preview draw failed for {}", key, e);
            drop(safe);
        }
    }

    /** Destroys every uploaded thumbnail. Called when the GUI closes. */
    static void clear() {
        for (String key : CACHE.keySet().toArray(new String[0])) {
            drop(key);
        }
        CACHE.clear();
    }

    private static Entry entry(String safe, BufferedImage image) {
        Entry cached = CACHE.get(safe);
        if (cached != null) {
            TextureManager manager = LetoWare.mc().getTextureManager();
            AbstractTexture current = manager == null ? null : manager.getTexture(cached.id);
            if (current == cached.texture && cached.texture.getImage() != null) {
                return cached;
            }
            // A resource reload or failed close replaced the texture behind
            // this identifier; drop the stale record and upload a fresh one.
            drop(safe);
        }
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream(8192);
            ImageIO.write(image, "png", buffer);
            NativeImage nativeImage = NativeImage.read(buffer.toByteArray());
            Identifier id = Identifier.of("letoware", "skins/" + safe);
            NativeImageBackedTexture texture = new NativeImageBackedTexture(
                    () -> "letoware skin preview", nativeImage);
            TextureManager manager = LetoWare.mc().getTextureManager();
            if (manager == null) {
                texture.close();
                return null;
            }
            manager.registerTexture(id, texture);
            Entry entry = new Entry(id, texture, image.getWidth(), image.getHeight());
            CACHE.put(safe, entry);
            return entry;
        } catch (Exception e) {
            CACHE.remove(safe);
            LetoWare.LOG.warn("LetoWare skins: preview upload failed for {}", safe, e);
            return null;
        }
    }

    private static void drop(String safe) {
        Entry entry = CACHE.remove(safe);
        if (entry == null) {
            return;
        }
        try {
            TextureManager manager = LetoWare.mc().getTextureManager();
            if (manager != null) {
                manager.destroyTexture(entry.id);
            } else {
                entry.texture.close();
            }
        } catch (RuntimeException e) {
            try {
                entry.texture.close();
            } catch (RuntimeException ignored) {
            }
        }
    }

    /** Identifier paths only accept [a-z0-9/._-]; enum names and stamps do not. */
    private static String safePath(String key) {
        StringBuilder out = new StringBuilder(key.length());
        for (char c : key.toLowerCase(Locale.ROOT).toCharArray()) {
            out.append((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '/'
                    ? c : '_');
        }
        return out.toString();
    }
}
