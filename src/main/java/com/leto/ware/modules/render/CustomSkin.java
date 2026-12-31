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
 *
 * <p>The dynamic texture is registered under the same identifier that the
 * render state asset points at ({@code letoware:custom_skin}); the renderer uses
 * {@code AssetInfo.TextureAsset.texturePath()} verbatim, so an identifier that
 * has {@code textures/...png} derived from it resolves to a non-existent asset
 * and the player turns into the purple-black error texture.
 */
public class CustomSkin extends Module {

    public enum Preset {LETO, VOID, NEON, LARP, GOLD, CRIMSON}
    public enum Model {WIDE, SLIM}

    private static final Identifier TEXTURE_ID = Identifier.of("letoware", "custom_skin");
    private static final int SKIN_SIZE = 64;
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
    private long lastFileWarn;

    public CustomSkin() {
        super("CustomSkin", "Custom player skin and model override.", Category.RENDER);
        instance = this;
    }

    public static CustomSkin get() {
        return instance;
    }

    public static Identifier textureId() {
        return TEXTURE_ID;
    }

    public PlayerSkinType skinModel() {
        return model.is(Model.SLIM) ? PlayerSkinType.SLIM : PlayerSkinType.WIDE;
    }

    /** Returns the override texture for the given entity id, or null to keep vanilla. */
    public Identifier textureFor(int entityId) {
        if (!enabled() || !built || texture == null || mc.player == null) {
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
        if (built && checkTimer++ % 20 != 0) {
            return;
        }
        checkTimer = 1;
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
                || stamp != fileStamp || texture == null || texture.getImage() == null;
        if (!changed) {
            return;
        }
        rebuild(file, stamp);
    }

    private void rebuild(Path file, long stamp) {
        NativeImage image = null;
        if (stamp >= 0L && Files.isRegularFile(file)) {
            image = loadFile(file);
        }
        if (image == null) {
            image = generatePreset(preset.get());
        }
        if (image == null) {
            return;
        }
        try {
            // The NativeImageBackedTexture constructor creates the GPU texture and
            // uploads the image; a second upload() only re-sends the same pixels.
            NativeImageBackedTexture next = new NativeImageBackedTexture(
                    (Supplier<String>) () -> "letoware-custom-skin", image);
            if (mc.getTextureManager() != null) {
                // TextureManager.registerTexture closes the previous texture bound
                // to this id, so swapping skins does not leak GPU textures.
                mc.getTextureManager().registerTexture(TEXTURE_ID, next);
            }
            texture = next;
            appliedPreset = preset.get();
            appliedModel = model.get();
            fileStamp = stamp;
            built = true;
        } catch (RuntimeException e) {
            try {
                image.close();
            } catch (RuntimeException ignored) {
            }
            LetoWare.LOG.error("CustomSkin rebuild failed", e);
            built = texture != null && texture.getImage() != null;
        }
    }

    private NativeImage loadFile(Path file) {
        try {
            BufferedImage source = ImageIO.read(file.toFile());
            if (source == null || source.getWidth() <= 0 || source.getHeight() <= 0) {
                return null;
            }
            NativeImage image = new NativeImage(SKIN_SIZE, SKIN_SIZE, true);
            int sw = source.getWidth();
            int sh = source.getHeight();
            if (sw == SKIN_SIZE && sh == SKIN_SIZE) {
                for (int y = 0; y < SKIN_SIZE; y++) {
                    for (int x = 0; x < SKIN_SIZE; x++) {
                        image.setColorArgb(x, y, source.getRGB(x, y));
                    }
                }
            } else if (sw == SKIN_SIZE && sh == 32) {
                // Legacy 64x32 sheet: copy the old layout, then mirror the right
                // limbs into the left limb slots of the modern 64x64 layout.
                for (int y = 0; y < 32; y++) {
                    for (int x = 0; x < SKIN_SIZE; x++) {
                        image.setColorArgb(x, y, source.getRGB(x, y));
                    }
                }
                copyRegion(source, image, 40, 16, 16, 16, 32, 48);
                copyRegion(source, image, 0, 16, 16, 16, 16, 48);
            } else {
                // Any other square/rectangular image is nearest-neighbour scaled
                // onto the full sheet, alpha preserved.
                for (int y = 0; y < SKIN_SIZE; y++) {
                    int sy = Math.min(sh - 1, y * sh / SKIN_SIZE);
                    for (int x = 0; x < SKIN_SIZE; x++) {
                        int sx = Math.min(sw - 1, x * sw / SKIN_SIZE);
                        image.setColorArgb(x, y, source.getRGB(sx, sy));
                    }
                }
            }
            return image;
        } catch (IOException | RuntimeException e) {
            long now = System.currentTimeMillis();
            if (now - lastFileWarn > 5000L) {
                lastFileWarn = now;
                LetoWare.LOG.warn("CustomSkin: could not read {} - using preset", file, e);
            }
            return null;
        }
    }

    private static void copyRegion(BufferedImage src, NativeImage dst,
                                   int sx, int sy, int w, int h, int dx, int dy) {
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                dst.setColorArgb(dx + x, dy + y, src.getRGB(sx + x, sy + y));
            }
        }
    }

    // ---------------------------------------------------------------- presets

    /**
     * Builds a valid 64x64 skin sheet: every one of the six faces for head,
     * body, both arms and both legs is painted in the standard UV layout and the
     * rest of the sheet stays transparent. Earlier presets flooded the whole
     * sheet with rectangles, which put opaque colour on UV pixels that the
     * renderer never samples and left the actual faces flat or misplaced.
     */
    private NativeImage generatePreset(Preset style) {
        int suit;
        int suitDark;
        int accent;
        int hair;
        int skin;
        int boots;
        switch (style) {
            case VOID -> {
                suit = 0xFF231633; suitDark = 0xFF140C1F; accent = 0xFF9B5CFF;
                hair = 0xFF3A2360; skin = 0xFFD8C4E8; boots = 0xFF0D0714;
            }
            case NEON -> {
                suit = 0xFF10202A; suitDark = 0xFF081118; accent = 0xFF39FF88;
                hair = 0xFFFF3DA6; skin = 0xFFF2C7A8; boots = 0xFF060B0E;
            }
            case LARP -> {
                suit = 0xFF3A1A12; suitDark = 0xFF1E0C08; accent = 0xFFE0B040;
                hair = 0xFF8C2020; skin = 0xFFE4B58C; boots = 0xFF140806;
            }
            case GOLD -> {
                suit = 0xFF4A360E; suitDark = 0xFF2A1D05; accent = 0xFFFFD24A;
                hair = 0xFFF2C14E; skin = 0xFFE9C29A; boots = 0xFF1A1200;
            }
            case CRIMSON -> {
                suit = 0xFF2A0C10; suitDark = 0xFF160507; accent = 0xFFFF3048;
                hair = 0xFF6E1018; skin = 0xFFE2B79C; boots = 0xFF0D0303;
            }
            default -> {
                suit = 0xFF14263D; suitDark = 0xFF0B1626; accent = 0xFF36A7FF;
                hair = 0xFF7CE8FF; skin = 0xFFE8B98F; boots = 0xFF090E16;
            }
        }

        NativeImage image = new NativeImage(SKIN_SIZE, SKIN_SIZE, true);

        // Head: hair on top, back and crown; face on front; jaw on bottom.
        paint(image, 8, 0, 8, 8, hair, 8);                 // top
        paint(image, 16, 0, 8, 8, shade(hair, 0.78f), 6); // bottom
        paintHeadSide(image, 0, 8, hair, skin, false);
        paintHeadSide(image, 16, 8, hair, skin, true);
        paintFace(image, 8, 8, hair, skin, accent, suitDark);
        paint(image, 24, 8, 8, 8, hair, 8);               // back

        // Body: suit with chest emblem, belt and back stripe.
        paint(image, 20, 16, 8, 4, suit, 5);              // top
        paint(image, 28, 16, 8, 4, suitDark, 4);          // bottom
        paintBodySide(image, 16, 20, suit, suitDark, accent);   // right
        paintBodySide(image, 28, 20, suit, suitDark, accent);   // left
        paintBodyFront(image, 20, 20, suit, suitDark, accent, skin);
        paintBodyBack(image, 32, 20, suit, suitDark, accent);

        // Right arm (44,20 front block) and left arm (36,52 front block).
        paintLimbSet(image, 44, 16, 40, 20, suit, suitDark, accent, skin, false);
        paintLimbSet(image, 36, 48, 32, 52, suit, suitDark, accent, skin, false);

        // Right leg (4,20 front block) and left leg (20,52 front block).
        paintLimbSet(image, 4, 16, 0, 20, suitDark, suitDark, accent, boots, true);
        paintLimbSet(image, 20, 48, 16, 52, suitDark, suitDark, accent, boots, true);

        return image;
    }

    private static void paintFace(NativeImage image, int x, int y, int hair, int skin, int accent, int dark) {
        paint(image, x, y, 8, 8, skin, 4);
        // Hairline across the top and short sideburns.
        paint(image, x, y, 8, 2, hair, 6);
        paint(image, x, y + 2, 1, 3, hair, 4);
        paint(image, x + 7, y + 2, 1, 3, hair, 4);
        // Eyes and mouth.
        set(image, x + 1, y + 4, dark);
        set(image, x + 2, y + 4, accent);
        set(image, x + 5, y + 4, accent);
        set(image, x + 6, y + 4, dark);
        set(image, x + 3, y + 6, shade(skin, 0.72f));
        set(image, x + 4, y + 6, shade(skin, 0.72f));
    }

    private static void paintHeadSide(NativeImage image, int x, int y, int hair, int skin, boolean left) {
        paint(image, x, y, 8, 8, skin, 4);
        paint(image, x, y, 8, 3, hair, 6);
        // Hair drops down the back edge of the side face.
        if (left) {
            paint(image, x + 5, y + 3, 3, 4, hair, 4);
        } else {
            paint(image, x, y + 3, 3, 4, hair, 4);
        }
    }

    private static void paintBodyFront(NativeImage image, int x, int y, int suit, int suitDark, int accent, int skin) {
        paint(image, x, y, 8, 12, suit, 5);
        paint(image, x + 2, y, 4, 1, skin, 0);          // collar opening
        // Chest emblem: a bright four-pixel diamond.
        set(image, x + 3, y + 2, accent);
        set(image, x + 4, y + 2, accent);
        set(image, x + 2, y + 3, accent);
        set(image, x + 5, y + 3, accent);
        set(image, x + 3, y + 4, accent);
        set(image, x + 4, y + 4, accent);
        // Side panels.
        paint(image, x, y + 1, 1, 9, suitDark, 0);
        paint(image, x + 7, y + 1, 1, 9, suitDark, 0);
        // Belt and buckle.
        paint(image, x, y + 10, 8, 1, suitDark, 0);
        set(image, x + 3, y + 10, accent);
        set(image, x + 4, y + 10, accent);
        paint(image, x, y + 11, 8, 1, suitDark, 0);
    }

    private static void paintBodyBack(NativeImage image, int x, int y, int suit, int suitDark, int accent) {
        paint(image, x, y, 8, 12, suit, 5);
        paint(image, x, y, 1, 12, suitDark, 0);
        paint(image, x + 7, y, 1, 12, suitDark, 0);
        // Spine stripe with a bright node.
        paint(image, x + 3, y + 1, 2, 9, suitDark, 0);
        set(image, x + 3, y + 4, accent);
        set(image, x + 4, y + 5, accent);
        paint(image, x, y + 10, 8, 2, suitDark, 0);
    }

    private static void paintBodySide(NativeImage image, int x, int y, int suit, int suitDark, int accent) {
        paint(image, x, y, 4, 12, suit, 5);
        paint(image, x, y + 2, 4, 1, accent, 0);
        paint(image, x, y + 10, 4, 2, suitDark, 0);
    }

    /**
     * Paints a four-sided limb block: top/bottom tiles at {@code topX,topY},
     * then right/front/left/back faces side by side starting at {@code sideX}.
     */
    private static void paintLimbSet(NativeImage image, int topX, int topY, int sideX, int sideY,
                                     int cloth, int clothDark, int accent, int tipColor, boolean leg) {
        paint(image, topX, topY, 4, 4, leg ? clothDark : cloth, 4);        // top
        paint(image, topX + 4, topY, 4, 4, clothDark, 4);                // bottom
        int[] widths = {4, 4, 4, 4};
        for (int face = 0; face < 4; face++) {
            int fx = sideX + face * 4;
            paint(image, fx, sideY, widths[face], 12, cloth, 4);
            if (leg) {
                // Knee accent band, then boots.
                paint(image, fx, sideY + 6, 4, 1, accent, 0);
                paint(image, fx, sideY + 9, 4, 3, tipColor, 4);
            } else {
                // Sleeve cuff then bare hand.
                paint(image, fx, sideY + 8, 4, 1, accent, 0);
                paint(image, fx, sideY + 10, 4, 2, tipColor, 4);
            }
            paint(image, fx, sideY, 1, 12, clothDark, 0);
        }
    }

    private static void paint(NativeImage image, int x, int y, int w, int h, int argb, int noise) {
        int base = argb | 0xFF000000;
        for (int yy = y; yy < y + h && yy < image.getHeight(); yy++) {
            for (int xx = x; xx < x + w && xx < image.getWidth(); xx++) {
                int color = base;
                if (noise > 0) {
                    int hash = ((xx * 31 + yy * 17) ^ (xx * yy * 7)) & 7;
                    if (hash < 2) {
                        color = shade(base, 0.94f);
                    } else if (hash > 5) {
                        color = shade(base, 1.05f);
                    }
                }
                image.setColorArgb(xx, yy, color);
            }
        }
    }

    private static void set(NativeImage image, int x, int y, int argb) {
        if (x >= 0 && y >= 0 && x < image.getWidth() && y < image.getHeight()) {
            image.setColorArgb(x, y, argb | 0xFF000000);
        }
    }

    private static int shade(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.max(0, Math.min(255, Math.round(((argb >> 16) & 0xFF) * factor)));
        int g = Math.max(0, Math.min(255, Math.round(((argb >> 8) & 0xFF) * factor)));
        int b = Math.max(0, Math.min(255, Math.round((argb & 0xFF) * factor)));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
