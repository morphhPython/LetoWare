package com.leto.ware.modules.render;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.util.SkinPack;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.util.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.function.Supplier;

/**
 * Custom player skin/model override. Replaces the body texture of the
 * PlayerEntityRenderState through PlayerEntityRendererMixin with a runtime
 * NativeImageBackedTexture loaded from <home>/skins/custom_skin.png or one of
 * the built-in 64x64 presets.
 */
public class CustomSkin extends Module {

    public enum Preset {LETO, VOID, NEON, LARP, GOLD, CRIMSON}
    public enum Model {WIDE, SLIM}

    private static final Identifier TEXTURE_ID = Identifier.of("letoware", "custom_skin");
    private static CustomSkin instance;

    private final EnumSetting<Preset> preset = mode("Preset", "Built-in skin style when no file is used.", Preset.LETO);
    private final EnumSetting<Model> model = mode("Model", "Arm model used by the override.", Model.WIDE);
    private final BoolSetting selfOnly = bool("Self only", "Apply the skin only to your own player.", false);
    private final BoolSetting useFile = bool("Use file", "Load skins/custom_skin.png when present.", true);

    private NativeImageBackedTexture texture;
    private long fileStamp = -1L;
    private Preset appliedPreset;
    private Model appliedModel;
    private int checkTimer;
    private boolean built;

    public CustomSkin() {
        super("CustomSkin", "Custom player skin and model override.", Category.RENDER);
        instance = this;
    }

    public static CustomSkin get() {
        return instance;
    }

    public PlayerSkinType skinModel() {
        return model.is(Model.SLIM) ? PlayerSkinType.SLIM : PlayerSkinType.WIDE;
    }

    /** Returns the override texture for the given entity id, or null to keep vanilla. */
    public Identifier textureFor(int entityId) {
        if (!enabled() || !built || mc.player == null) {
            return null;
        }
        if (selfOnly.value() && entityId != mc.player.getId()) {
            return null;
        }
        return TEXTURE_ID;
    }

    @Override
    public void onEnable() {
        built = false;
        fileStamp = -1L;
        checkTimer = 0;
    }

    @Override
    public void onDisable() {
        built = false;
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        if (checkTimer++ % 20 != 0 && built) {
            return;
        }
        Path file = SkinPack.skinDir().resolve("custom_skin.png");
        long stamp = -1L;
        if (useFile.value() && Files.isRegularFile(file)) {
            try {
                FileTime time = Files.getLastModifiedTime(file);
                stamp = time.toMillis();
            } catch (IOException ignored) {
                stamp = -1L;
            }
        }
        boolean changed = !built || appliedPreset != preset.get() || appliedModel != model.get()
                || stamp != fileStamp || (texture != null && texture.getImage() == null);
        if (!changed) {
            return;
        }
        rebuild(file, stamp);
    }

    private void rebuild(Path file, long stamp) {
        try {
            NativeImage image = null;
            if (stamp >= 0L && Files.isRegularFile(file)) {
                image = loadFile(file);
            }
            if (image == null) {
                image = generatePreset(preset.get());
            }
            NativeImageBackedTexture next = new NativeImageBackedTexture(
                    (Supplier<String>) () -> "letoware-custom-skin", image);
            next.upload();
            if (mc.getTextureManager() != null) {
                mc.getTextureManager().registerTexture(TEXTURE_ID, next);
            }
            texture = next;
            appliedPreset = preset.get();
            appliedModel = model.get();
            fileStamp = stamp;
            built = true;
        } catch (RuntimeException e) {
            LetoWare.LOG.error("CustomSkin rebuild failed", e);
            built = false;
        }
    }

    private NativeImage loadFile(Path file) {
        try {
            BufferedImage source = ImageIO.read(file.toFile());
            if (source == null) {
                return null;
            }
            int size = 64;
            NativeImage image = new NativeImage(size, size, true);
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int srcX = Math.min(source.getWidth() - 1, x * source.getWidth() / size);
                    int srcY = Math.min(source.getHeight() - 1, y * source.getHeight() / size);
                    int argb = source.getRGB(srcX, srcY);
                    if ((argb >>> 24) == 0) {
                        continue;
                    }
                    image.setColorArgb(x, y, argb);
                }
            }
            return image;
        } catch (IOException e) {
            return null;
        }
    }

    private NativeImage generatePreset(Preset style) {
        int base;
        int accent;
        int dark;
        int hair;
        switch (style) {
            case VOID -> {
                base = 0xFF1B0F2B;
                accent = 0xFF9B5CFF;
                dark = 0xFF090510;
                hair = 0xFF2B1845;
            }
            case NEON -> {
                base = 0xFF101820;
                accent = 0xFF39FF88;
                dark = 0xFF05080B;
                hair = 0xFFFF3DA6;
            }
            case LARP -> {
                base = 0xFF2A1010;
                accent = 0xFFE0B040;
                dark = 0xFF120606;
                hair = 0xFFC93030;
            }
            case GOLD -> {
                base = 0xFF3A2A0A;
                accent = 0xFFFFD24A;
                dark = 0xFF1A1200;
                hair = 0xFFF2C14E;
            }
            case CRIMSON -> {
                base = 0xFF200808;
                accent = 0xFFFF3048;
                dark = 0xFF0D0303;
                hair = 0xFF6E1018;
            }
            default -> {
                base = 0xFF0E1B2A;
                accent = 0xFF36A7FF;
                dark = 0xFF060D16;
                hair = 0xFF7CE8FF;
            }
        }
        NativeImage image = new NativeImage(64, 64, true);
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                int color = base;
                // Subtle cloth noise so the skin is not a flat colour.
                if (((x * 3 + y * 5) & 7) == 0) {
                    color = shade(base, -10);
                }
                image.setColorArgb(x, y, color);
            }
        }
        // Head front: hair cap, eyes, mouth.
        fill(image, 8, 8, 8, 2, hair);
        fill(image, 8, 8, 2, 8, hair);
        fill(image, 14, 8, 2, 8, hair);
        fill(image, 9, 11, 2, 2, accent);
        fill(image, 13, 11, 2, 2, accent);
        fill(image, 10, 14, 4, 1, dark);
        fill(image, 8, 10, 8, 1, shade(hair, 20));
        // Torso front: accent emblem and belt.
        fill(image, 20, 20, 8, 2, accent);
        fill(image, 23, 22, 2, 8, accent);
        fill(image, 20, 30, 8, 2, dark);
        // Back stripe.
        fill(image, 32, 20, 8, 2, accent);
        fill(image, 35, 22, 2, 8, dark);
        // Arms.
        fill(image, 44, 20, 2, 10, accent);
        fill(image, 54, 20, 2, 10, accent);
        // Legs.
        fill(image, 4, 20, 2, 10, dark);
        fill(image, 12, 20, 2, 10, dark);
        return image;
    }

    private static void fill(NativeImage image, int x, int y, int w, int h, int argb) {
        for (int yy = y; yy < y + h && yy < image.getHeight(); yy++) {
            for (int xx = x; xx < x + w && xx < image.getWidth(); xx++) {
                image.setColorArgb(xx, yy, argb);
            }
        }
    }

    private static int shade(int argb, int delta) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.max(0, Math.min(255, ((argb >> 16) & 0xFF) + delta));
        int g = Math.max(0, Math.min(255, ((argb >> 8) & 0xFF) + delta));
        int b = Math.max(0, Math.min(255, (argb & 0xFF) + delta));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
