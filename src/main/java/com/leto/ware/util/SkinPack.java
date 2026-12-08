package com.leto.ware.util;

import com.leto.ware.LetoWare;
import com.leto.ware.config.ConfigManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourcePackManager;
import net.minecraft.util.Identifier;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Skin overrides shipped as a generated resource pack.
 *
 * <p>The client cannot draw custom item models without touching vanilla
 * rendering, so every skin is a 16x16 (or user-sized) texture written over
 * {@code assets/minecraft/textures/item/<item>.png} inside a folder pack. The
 * pack is enabled once, kept first in the resource list so it beats vanilla and
 * mod packs, and reloaded only when the selection or a custom image changes.
 *
 * <p>Custom images come from {@code <letoware.home>/skins}: {@code sword.png},
 * {@code bow.png} and {@code totem.png}. A missing file leaves that slot on the
 * vanilla texture instead of failing the whole pack.
 */
public final class SkinPack {

    public enum Sword { NONE, KARAMBIT, M9, BUTTERFLY, TALON, FLIP, BOWIE, CUSTOM }

    public enum Bow { NONE, AWP, SCOUT, CUSTOM }

    public enum Totem { NONE, GOLD, CUSTOM }

    private static final String FOLDER = "LetoWareSkins";
    private static final String PACK_ID = "file/" + FOLDER;
    private static final String STATE_FILE = ".leto-state";
    /** Bumped when the generated art changes, so old packs rebuild on update. */
    private static final String ART_VERSION = "2";

    private static final String[] SWORD_ITEMS = {
            "wooden_sword", "stone_sword", "iron_sword", "golden_sword",
            "diamond_sword", "netherite_sword", "copper_sword"
    };

    private static final String[] BOW_ITEMS = {
            "bow", "bow_pulling_0", "bow_pulling_1", "bow_pulling_2"
    };

    private static final String TOTEM_ITEM = "totem_of_undying";

    /**
     * Resource format 75 is what 1.21.11 ships. Since 1.21.9 a pack above the
     * legacy 64 cutoff must declare its range with min_format/max_format in
     * addition to "formats" - pack_format alone is rejected as incomplete.
     */
    private static final String MC_META = """
            {
              "pack": {
                "pack_format": 75,
                "min_format": [75, 0],
                "max_format": [99, 0],
                "formats": {"min_inclusive": 75, "max_inclusive": 99},
                "description": "LetoWare skins"
              }
            }
            """;

    private static final String README = """
            LetoWare skins
            ==============

            Drop PNG images in this folder and pick CUSTOM in the Skins tab.

              sword.png   all swords, when SwordSkin is set to Custom
              bow.png     bows, when BowSkin is set to Custom
              totem.png   the totem, when TotemSkin is set to Custom

            Transparent background works best. Non-square images are cropped to
            the centre square. The resource pack rebuilds itself on selection
            change and whenever one of these files is modified.
            """;

    private static volatile Sword sword = Sword.NONE;
    private static volatile Bow bow = Bow.NONE;
    private static volatile Totem totem = Totem.NONE;

    /** State last written to disk and confirmed enabled. */
    private static String appliedKey = "";
    private static String failedKey = "";
    private static long failedAt;
    private static boolean foldersReady;
    private static int settleTicks;
    private static long verifyAt;

    private SkinPack() {
    }

    // ---------------------------------------------------------------- selection

    public static void setSword(Sword value) {
        if (value != null) {
            sword = value;
        }
    }

    public static void setBow(Bow value) {
        if (value != null) {
            bow = value;
        }
    }

    public static void setTotem(Totem value) {
        if (value != null) {
            totem = value;
        }
    }

    public static Path skinDir() {
        return ConfigManager.home().resolve("skins");
    }

    // ---------------------------------------------------------------- tick

    /**
     * Called every client tick. Rebuilds only when the effective selection or a
     * custom image timestamp changed; a failed build backs off for a few seconds
     * so a broken PNG cannot spin the disk.
     */
    public static void tick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) {
            settleTicks = 0;
            return;
        }
        // Joining a world already rebuilds atlases and generates spawn chunks;
        // forcing a resource reload on top of that is what made the client look
        // frozen, so the first apply waits two seconds for the world to settle.
        if (settleTicks < 40) {
            settleTicks++;
            return;
        }
        if (verifyAt != 0 && System.currentTimeMillis() >= verifyAt) {
            verifyAt = 0;
            verify(client);
        }
        ensureFolders();
        String key = stateKey();
        if (key.equals(appliedKey)) {
            return;
        }
        if (key.equals(failedKey) && System.currentTimeMillis() - failedAt < 4000L) {
            return;
        }
        if (apply(client, key)) {
            appliedKey = key;
            failedKey = "";
            // Give the async reload a moment, then log which pack actually serves
            // a sword texture - the one line that says whether skins are live.
            verifyAt = System.currentTimeMillis() + 1500L;
        } else {
            failedKey = key;
            failedAt = System.currentTimeMillis();
        }
    }

    private static void verify(MinecraftClient client) {
        try {
            List<Resource> chain = client.getResourceManager()
                    .getAllResources(Identifier.ofVanilla("textures/item/iron_sword.png"));
            StringBuilder packs = new StringBuilder();
            for (Resource resource : chain) {
                if (packs.length() > 0) {
                    packs.append(", ");
                }
                packs.append(resource.getPackId());
            }
            LetoWare.LOG.info("LetoWare skins: iron_sword texture chain [{}]", packs);
        } catch (RuntimeException e) {
            LetoWare.LOG.warn("LetoWare skins: texture probe failed", e);
        }
    }

    private static void ensureFolders() {
        if (foldersReady) {
            return;
        }
        try {
            Path dir = skinDir();
            Files.createDirectories(dir);
            Path readme = dir.resolve("README.txt");
            if (!Files.exists(readme)) {
                Files.writeString(readme, README, StandardCharsets.UTF_8);
            }
            foldersReady = true;
        } catch (IOException e) {
            LetoWare.LOG.warn("LetoWare skins: could not prepare {}", skinDir(), e);
        }
    }

    private static String stateKey() {
        StringBuilder key = new StringBuilder(ART_VERSION);
        key.append('|').append(sword).append('|').append(bow).append('|').append(totem);
        if (sword == Sword.CUSTOM) {
            key.append("@sword:").append(stamp("sword.png"));
        }
        if (bow == Bow.CUSTOM) {
            key.append("@bow:").append(stamp("bow.png"));
        }
        if (totem == Totem.CUSTOM) {
            key.append("@totem:").append(stamp("totem.png"));
        }
        return key.toString();
    }

    private static long stamp(String file) {
        Path path = skinDir().resolve(file);
        try {
            return Files.isRegularFile(path) ? Files.getLastModifiedTime(path).toMillis() : 0L;
        } catch (IOException e) {
            return -1L;
        }
    }

    // ---------------------------------------------------------------- apply

    private static boolean apply(MinecraftClient client, String key) {
        Path dir = client.getResourcePackDir().resolve(FOLDER);
        boolean wanted = sword != Sword.NONE || bow != Bow.NONE || totem != Totem.NONE;

        try {
            if (!wanted) {
                disable(client);
                deleteTree(dir);
                return true;
            }

            boolean current = Files.isRegularFile(dir.resolve(STATE_FILE))
                    && key.equals(Files.readString(dir.resolve(STATE_FILE), StandardCharsets.UTF_8).trim());

            boolean rebuilt = false;
            if (!current) {
                deleteTree(dir.resolve("assets"));
                if (build(dir) == 0) {
                    // Every requested slot is a missing custom image: stay on
                    // vanilla rather than enabling an empty override pack.
                    disable(client);
                    deleteTree(dir);
                    LetoWare.LOG.warn("LetoWare skins: no image to write, expected in {}", skinDir());
                    return true;
                }
                Files.writeString(dir.resolve(STATE_FILE), key, StandardCharsets.UTF_8);
                rebuilt = true;
            }

            boolean enabled = enable(client);
            if (rebuilt || enabled) {
                client.reloadResources();
            }
            return true;
        } catch (IOException | RuntimeException e) {
            LetoWare.LOG.error("LetoWare skins: pack build failed", e);
            return false;
        }
    }

    /**
     * Puts the pack at the end of the enabled list. Namespace lookup walks that
     * list backwards and the last pack wins, so appending is what beats vanilla;
     * inserting at the head (the first version did) left the pack underneath it.
     */
    private static boolean enable(MinecraftClient client) {
        ResourcePackManager manager = client.getResourcePackManager();
        GameOptions options = client.options;
        manager.scanPacks();
        if (!manager.hasProfile(PACK_ID)) {
            LetoWare.LOG.warn("LetoWare skins: pack not found at {}", client.getResourcePackDir().resolve(FOLDER));
            return false;
        }

        List<String> wanted = new ArrayList<>(options.resourcePacks);
        wanted.remove(PACK_ID);
        wanted.add(PACK_ID);

        boolean sameList = options.resourcePacks.equals(wanted);
        boolean sameManager = manager.getEnabledIds().contains(PACK_ID);
        if (sameList && sameManager) {
            return false;
        }

        options.resourcePacks.clear();
        options.resourcePacks.addAll(wanted);
        manager.setEnabledProfiles(wanted);
        options.write();
        return true;
    }

    private static boolean disable(MinecraftClient client) {
        ResourcePackManager manager = client.getResourcePackManager();
        GameOptions options = client.options;

        boolean changed = false;
        if (manager.getEnabledIds().contains(PACK_ID)) {
            manager.disable(PACK_ID);
            changed = true;
        }
        if (options.resourcePacks.remove(PACK_ID)) {
            changed = true;
        }
        if (changed) {
            options.write();
            client.reloadResources();
            LetoWare.LOG.info("LetoWare skins: pack disabled");
        }
        return changed;
    }

    // ---------------------------------------------------------------- build

    private static int build(Path dir) throws IOException {
        Path items = dir.resolve("assets/minecraft/textures/item");
        Files.createDirectories(items);
        int written = 0;

        if (sword != Sword.NONE) {
            BufferedImage image = swordImage(sword);
            if (image == null) {
                missing("sword.png");
            } else {
                for (String item : SWORD_ITEMS) {
                    writePng(items.resolve(item + ".png"), image);
                    written++;
                }
            }
        }

        if (bow != Bow.NONE) {
            BufferedImage base = bowImage(bow, 0);
            if (base == null) {
                missing("bow.png");
            } else {
                for (int frame = 0; frame < BOW_ITEMS.length; frame++) {
                    BufferedImage frameImage = bowImage(bow, frame);
                    writePng(items.resolve(BOW_ITEMS[frame] + ".png"),
                            frameImage == null ? base : frameImage);
                    written++;
                }
            }
        }

        if (totem != Totem.NONE) {
            BufferedImage image = totemImage(totem);
            if (image == null) {
                missing("totem.png");
            } else {
                writePng(items.resolve(TOTEM_ITEM + ".png"), image);
                written++;
            }
        }

        if (written > 0) {
            Files.writeString(dir.resolve("pack.mcmeta"), MC_META, StandardCharsets.UTF_8);
        }
        return written;
    }

    private static void missing(String file) {
        LetoWare.LOG.warn("LetoWare skins: {} not found in {}", file, skinDir());
    }

    private static void writePng(Path path, BufferedImage image) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream(4096);
        ImageIO.write(image, "png", buffer);
        Files.createDirectories(path.getParent());
        Files.write(path, buffer.toByteArray());
    }

    private static void deleteTree(Path dir) {
        if (!Files.exists(dir)) {
            return;
        }
        try (var walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException e) {
                    LetoWare.LOG.warn("LetoWare skins: could not delete {}", path);
                }
            });
        } catch (IOException e) {
            LetoWare.LOG.warn("LetoWare skins: could not clear {}", dir);
        }
    }

    // ---------------------------------------------------------------- preview

    /** Art for the GUI grid; null when there is nothing to draw. */
    public static BufferedImage previewSword(Sword style) {
        return style == Sword.NONE ? null : swordImage(style);
    }

    public static BufferedImage previewBow(Bow style) {
        return style == Bow.NONE ? null : bowImage(style, 0);
    }

    public static BufferedImage previewTotem(Totem style) {
        return style == Totem.NONE ? null : totemImage(style);
    }

    /** Cache key that changes with a custom image, so previews refresh. */
    public static String artKey(Object style) {
        if (style == Sword.CUSTOM) {
            return "CUSTOM:" + stamp("sword.png");
        }
        if (style == Bow.CUSTOM) {
            return "CUSTOM:" + stamp("bow.png");
        }
        if (style == Totem.CUSTOM) {
            return "CUSTOM:" + stamp("totem.png");
        }
        return String.valueOf(style);
    }

    // ---------------------------------------------------------------- custom art

    /**
     * Reads one user image, centre-crops it to a square and scales it with
     * nearest-neighbour so pixel art stays sharp at 64x64 instead of blurring.
     */
    private static BufferedImage custom(String file, int size) {
        Path path = skinDir().resolve(file);
        if (!Files.isRegularFile(path)) {
            return null;
        }
        try {
            BufferedImage source = ImageIO.read(path.toFile());
            if (source == null) {
                LetoWare.LOG.warn("LetoWare skins: not a readable image: {}", path);
                return null;
            }
            BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = out.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            int side = Math.min(source.getWidth(), source.getHeight());
            int sx = (source.getWidth() - side) / 2;
            int sy = (source.getHeight() - side) / 2;
            g.drawImage(source, 0, 0, size, size, sx, sy, sx + side, sy + side, null);
            g.dispose();
            return out;
        } catch (IOException | RuntimeException e) {
            LetoWare.LOG.warn("LetoWare skins: could not read {}", path, e);
            return null;
        }
    }

    // ---------------------------------------------------------------- presets

    public static BufferedImage swordImage(Sword style) {        if (style == Sword.CUSTOM) {
            return custom("sword.png", 64);
        }

        int edge;
        int body;
        int shade;
        int grip;
        int wrap;
        int guard;
        switch (style) {
            case KARAMBIT -> {
                edge = 0xFFF2F6FA;
                body = 0xFFC7D0D9;
                shade = 0xFF8B949E;
                grip = 0xFFC79A3A;
                wrap = 0xFF6B5120;
                guard = 0xFFE8C667;
            }
            case M9 -> {
                edge = 0xFFE6EDF5;
                body = 0xFFAEB9C6;
                shade = 0xFF6E7681;
                grip = 0xFF2B2F36;
                wrap = 0xFF15181C;
                guard = 0xFF7C838C;
            }
            case BUTTERFLY -> {
                edge = 0xFFFFFFFF;
                body = 0xFFD5DEEA;
                shade = 0xFF8E97A3;
                grip = 0xFF6E3FA8;
                wrap = 0xFF3A1E5C;
                guard = 0xFFB98CFF;
            }
            case TALON -> {
                edge = 0xFFFF9C84;
                body = 0xFFD9523C;
                shade = 0xFF8A2A1D;
                grip = 0xFF241A19;
                wrap = 0xFF110C0B;
                guard = 0xFF7A3A2E;
            }
            case FLIP -> {
                edge = 0xFFB9DCF7;
                body = 0xFF6FA8D9;
                shade = 0xFF3C6485;
                grip = 0xFF1F2A33;
                wrap = 0xFF0E1419;
                guard = 0xFF9EC6E4;
            }
            case BOWIE -> {
                edge = 0xFFFFFFFF;
                body = 0xFFD0D8E1;
                shade = 0xFF8F97A0;
                grip = 0xFF7A4A22;
                wrap = 0xFF4A2B12;
                guard = 0xFFA86A32;
            }
            default -> {
                edge = 0xFFFFFFFF;
                body = 0xFFC7D0D9;
                shade = 0xFF8B949E;
                grip = 0xFF2B2F36;
                wrap = 0xFF15181C;
                guard = 0xFF7C838C;
            }
        }

        Canvas canvas = new Canvas();
        for (int t = 0; t < 16; t++) {
            int x = t;
            int y = 15 - t;

            // Silhouette: the curve is what separates a claw from a bayonet.
            if (style == Sword.KARAMBIT && t >= 11) {
                y += t - 10;
            }
            if (style == Sword.TALON && t >= 13) {
                x += 1;
                y += 3;
            }

            if (t < 4) {
                canvas.set(x, y, wrap);
                canvas.set(x + 1, y + 1, grip);
                if (t == 0) {
                    canvas.set(x + 1, y, grip);
                }
            } else if (t == 4) {
                canvas.set(x, y, guard);
                canvas.set(x, y - 1, guard);
                canvas.set(x - 1, y + 1, guard);
                canvas.set(x + 1, y, guard);
            } else {
                boolean shortBlade = style == Sword.FLIP && t > 13;
                canvas.set(x, y, shortBlade ? shade : edge);
                canvas.set(x + 1, y + 1, shortBlade ? shade : body);
                if (style == Sword.BOWIE && t >= 6 && t < 13) {
                    canvas.set(x + 1, y, body);
                    canvas.set(x + 2, y + 1, shade);
                }
                if (style == Sword.BUTTERFLY && t == 9) {
                    canvas.set(x + 1, y + 1, 0x00000000);
                }
            }
        }
        canvas.set(0, 15, guard);
        canvas.set(1, 15, guard);
        return canvas.image;
    }

    public static BufferedImage bowImage(Bow style, int frame) {
        if (style == Bow.CUSTOM) {
            // One user image covers the base bow and all three draw frames; the
            // string is not redrawn, the picture is exactly what was dropped in.
            return custom("bow.png", 64);
        }

        int wood;
        int light;
        int string;
        int wrap;
        switch (style) {
            case AWP -> {
                wood = 0xFF4B5D3A;
                light = 0xFF7C8F62;
                string = 0xFF2A2F24;
                wrap = 0xFF232A1C;
            }
            case SCOUT -> {
                wood = 0xFF9C7B4F;
                light = 0xFFC7A276;
                string = 0xFFE0D6BE;
                wrap = 0xFF5C4527;
            }
            default -> {
                wood = 0xFF8A5A2B;
                light = 0xFFB9854A;
                string = 0xFFE8E8E8;
                wrap = 0xFF4A2B12;
            }
        }

        Canvas canvas = new Canvas();
        // Limb: a real arc, tips near the string, belly away from it. Two pixels
        // thick so the bow still reads at inventory size.
        for (int y = 1; y < 15; y++) {
            double t = (y - 7.5) / 7.0;
            int x = 7 - (int) Math.round(5.5 * (1.0 - t * t));
            canvas.set(x, y, wood);
            canvas.set(x + 1, y, light);
        }
        // Grip and nocks.
        for (int y = 7; y <= 8; y++) {
            canvas.set(1, y, wrap);
            canvas.set(2, y, wrap);
        }
        canvas.set(7, 1, wrap);
        canvas.set(7, 14, wrap);

        // The string is pulled toward the limbs as the bow is drawn, and the
        // arrow only exists in the pulling frames.
        int stringX = 8 - frame;
        for (int y = 2; y < 14; y++) {
            canvas.set(stringX, y, string);
        }
        if (frame > 0) {
            int arrowY = 7 + (frame % 2);
            for (int x = stringX; x < 15; x++) {
                canvas.set(x, arrowY, string);
            }
            canvas.set(15, arrowY, light);
        }
        return canvas.image;
    }

    public static BufferedImage totemImage(Totem style) {
        if (style == Totem.CUSTOM) {
            return custom("totem.png", 64);
        }

        int gold = 0xFFE8C24A;
        int dark = 0xFFA87B1E;
        int light = 0xFFFFE79A;
        int gem = 0xFF57E08A;

        Canvas canvas = new Canvas();
        canvas.rect(5, 1, 6, 6, gold);
        canvas.rect(6, 2, 4, 1, light);
        canvas.set(6, 4, gem);
        canvas.set(9, 4, gem);
        canvas.rect(6, 7, 4, 6, gold);
        canvas.rect(6, 7, 4, 1, light);
        canvas.rect(3, 7, 3, 2, gold);
        canvas.rect(10, 7, 3, 2, gold);
        canvas.set(5, 7, dark);
        canvas.set(10, 7, dark);
        canvas.rect(6, 13, 2, 2, dark);
        canvas.rect(9, 13, 2, 2, dark);
        return canvas.image;
    }

    private static final class Canvas {

        private final BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);

        private void set(int x, int y, int argb) {
            if (x < 0 || y < 0 || x >= 16 || y >= 16) {
                return;
            }
            image.setRGB(x, y, argb);
        }

        private void rect(int x, int y, int width, int height, int argb) {
            for (int i = 0; i < width; i++) {
                for (int j = 0; j < height; j++) {
                    set(x + i, y + j, argb);
                }
            }
        }
    }
}
