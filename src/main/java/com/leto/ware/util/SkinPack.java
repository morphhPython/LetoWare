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

    public enum Sword {
        NONE, KARAMBIT, M9, BUTTERFLY, TALON, FLIP, BOWIE, KATANA, CLEAVER,
        DAGGER, KUKRI, SCYTHE, CLAYMORE, HUNTSMAN, GUT, FALCHION, STILETTO,
        SKELETON, CLASSIC, URSUS, NOMAD, PARACORD, SURVIVAL, CUSTOM
    }

    public enum Bow { NONE, AWP, SCOUT, LONGBOW, RECURVE, SHORTBOW, CUSTOM }

    public enum Totem { NONE, GOLD, AMETHYST, EMERALD, RUBY, CRYSTAL, OBSIDIAN, CUSTOM }

    /** Block recolours: one generated 16x16 sheet covers the whole set. */
    public enum Block { NONE, VOID, AMETHYST, EMERALD, CRIMSON, GOLD, ICE, SCULK, CUSTOM }

    /** 1.21.11 spears - the kinetic weapons the charge module runs on. */
    public enum Spear { NONE, HALBERD, PIKE, GLAIVE, GOLDEN, CUSTOM }

    public enum Axe { NONE, BATTLE, BEARDED, BROAD, CRYSTAL, CUSTOM }

    public enum Shield { NONE, ROUND, TOWER, KITE, CREST, CUSTOM }

    public enum Mace { NONE, IRON, GOLD, DIAMOND, NETHERITE, CRYSTAL, VOID }

    private static final String FOLDER = "LetoWareSkins";
    private static final String PACK_ID = "file/" + FOLDER;
    private static final String STATE_FILE = ".leto-state";
    /** Bumped when the generated art changes, so old packs rebuild on update. */
    private static final String ART_VERSION = "4";

    private static final String[] SWORD_ITEMS = {
            "wooden_sword", "stone_sword", "iron_sword", "golden_sword",
            "diamond_sword", "netherite_sword", "copper_sword"
    };

    private static final String[] BOW_ITEMS = {
            "bow", "bow_pulling_0", "bow_pulling_1", "bow_pulling_2"
    };

    /** Every spear writes the inventory icon and the long in-hand model texture. */
    private static final String[] SPEAR_ITEMS = {
            "wooden_spear", "stone_spear", "copper_spear", "iron_spear",
            "golden_spear", "diamond_spear", "netherite_spear"
    };

    private static final String[] AXE_ITEMS = {
            "wooden_axe", "stone_axe", "copper_axe", "iron_axe",
            "golden_axe", "diamond_axe", "netherite_axe"
    };

    /** Shield art is the entity texture the banner is painted onto. */
    private static final String[] SHIELD_FILES = {
            "entity/shield_base.png", "entity/shield_base_nopattern.png"
    };

    private static final String TOTEM_ITEM = "totem_of_undying";
    private static final String MACE_ITEM = "mace";

    /** Block files the Block page rewrites - the ones people actually stare at. */
    private static final String[] BLOCK_ITEMS = {
            "obsidian", "crying_obsidian", "netherite_block", "ancient_debris", "end_stone"
    };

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

            Weapon presets are full 3D viewmodels rendered by the client:
            CS:GO-style knives, recurve bows with draw bend, spears, maces and
            axes. Pick one in the Skins tab; no texture pack is needed for the
            first-person model.

            PNG files in this folder are still used as inventory icons and for
            the remaining 2D presets (CUSTOM entries):

              sword.png   sword/knife icon, when SwordSkin is set to Custom
              spear.png   spear icon, when SpearSkin is set to Custom
              axe.png     axe icon, when AxeSkin is set to Custom
              shield.png  shield texture, when ShieldSkin is set to Custom
              bow.png     bow icon, when BowSkin is set to Custom
              totem.png   totem icon, when TotemSkin is set to Custom
              block.png   obsidian and friends, when BlockSkin is set to Custom

            Transparent background works best. Non-square images are cropped to
            the centre square. The icon pack rebuilds itself on selection
            change and whenever one of these files is modified.
            """;

    private static volatile Sword sword = Sword.NONE;
    private static volatile Bow bow = Bow.NONE;
    private static volatile Totem totem = Totem.NONE;
    private static volatile Block block = Block.NONE;
    private static volatile Spear spear = Spear.NONE;
    private static volatile Axe axe = Axe.NONE;
    private static volatile Shield shield = Shield.NONE;
    private static volatile Mace mace = Mace.NONE;

    /** State last written to disk and confirmed enabled. */
    private static String appliedKey = "";
    private static String failedKey = "";
    private static long failedAt;
    private static boolean foldersReady;
    private static int settleTicks;
    private static long verifyAt;
    /** Selection debounce: rapid clicks/ticks coalesce into one rebuild + reload. */
    private static String pendingKey = "";
    private static int pendingTicks;
    private static final int DEBOUNCE_TICKS = 6;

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

    public static void setBlock(Block value) {
        if (value != null) {
            block = value;
        }
    }

    public static void setSpear(Spear value) {
        if (value != null) {
            spear = value;
        }
    }

    public static void setAxe(Axe value) {
        if (value != null) {
            axe = value;
        }
    }

    public static void setShield(Shield value) {
        if (value != null) {
            shield = value;
        }
    }

    public static void setMace(Mace value) {
        if (value != null) {
            mace = value;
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
            pendingKey = "";
            pendingTicks = 0;
            return;
        }
        if (key.equals(failedKey) && System.currentTimeMillis() - failedAt < 4000L) {
            return;
        }
        // Wait a few ticks after the last selection change so switching through
        // presets does not launch a resource reload per click.
        if (!key.equals(pendingKey)) {
            pendingKey = key;
            pendingTicks = DEBOUNCE_TICKS;
            return;
        }
        if (pendingTicks > 0) {
            pendingTicks--;
            return;
        }
        pendingKey = "";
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
        key.append('|').append(sword).append('|').append(bow).append('|').append(totem)
                .append('|').append(block).append('|').append(spear).append('|')
                .append(axe).append('|').append(shield).append('|').append(mace);
        if (sword == Sword.CUSTOM) {
            key.append("@sword:").append(stamp("sword.png"));
        }
        if (bow == Bow.CUSTOM) {
            key.append("@bow:").append(stamp("bow.png"));
        }
        if (totem == Totem.CUSTOM) {
            key.append("@totem:").append(stamp("totem.png"));
        }
        if (block == Block.CUSTOM) {
            key.append("@block:").append(stamp("block.png"));
        }
        if (spear == Spear.CUSTOM) {
            key.append("@spear:").append(stamp("spear.png"));
        }
        if (axe == Axe.CUSTOM) {
            key.append("@axe:").append(stamp("axe.png"));
        }
        if (shield == Shield.CUSTOM) {
            key.append("@shield:").append(stamp("shield.png"));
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
        boolean wanted = sword != Sword.NONE || bow != Bow.NONE || totem != Totem.NONE
                || block != Block.NONE || spear != Spear.NONE || axe != Axe.NONE
                || shield != Shield.NONE || mace != Mace.NONE;

        try {
            if (!wanted) {
                boolean changed = disable(client);
                deleteTree(dir);
                // disable() only edits state now; one reload here restores vanilla.
                if (changed) {
                    client.reloadResources();
                }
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

        if (block != Block.NONE) {
            BufferedImage image = blockImage(block);
            if (image == null) {
                missing("block.png");
            } else {
                Path blocks = dir.resolve("assets/minecraft/textures/block");
                Files.createDirectories(blocks);
                for (String name : BLOCK_ITEMS) {
                    writePng(blocks.resolve(name + ".png"), image);
                    written++;
                }
            }
        }

        if (spear != Spear.NONE) {
            BufferedImage image = spearImage(spear);
            if (image == null) {
                missing("spear.png");
            } else {
                for (String item : SPEAR_ITEMS) {
                    writePng(items.resolve(item + ".png"), image);
                    writePng(items.resolve(item + "_in_hand.png"), image);
                    written++;
                }
            }
        }

        if (axe != Axe.NONE) {
            BufferedImage image = axeImage(axe);
            if (image == null) {
                missing("axe.png");
            } else {
                for (String item : AXE_ITEMS) {
                    writePng(items.resolve(item + ".png"), image);
                    written++;
                }
            }
        }

        if (shield != Shield.NONE) {
            BufferedImage image = shieldImage(shield);
            if (image == null) {
                missing("shield.png");
            } else {
                Path entity = dir.resolve("assets/minecraft/textures/entity");
                Files.createDirectories(entity);
                for (String name : SHIELD_FILES) {
                    writePng(dir.resolve("assets/minecraft/textures").resolve(name), image);
                    written++;
                }
            }
        }

        if (mace != Mace.NONE) {
            writePng(items.resolve(MACE_ITEM + ".png"), maceImage(mace));
            written++;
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

    /**
     * Tritone block sheet: 16x16, three shades plus a speckle pattern. Written
     * over obsidian, netherite and end stone, so one palette reads everywhere
     * instead of each block keeping its own noise.
     */
    public static BufferedImage blockImage(Block style) {
        if (style == Block.CUSTOM) {
            return custom("block.png", 16);
        }

        int base;
        int light;
        int shade;
        int spec;
        switch (style) {
            case VOID -> {
                base = 0xFF14121F;
                light = 0xFF342C4E;
                shade = 0xFF07060C;
                spec = 0xFF7A5CFF;
            }
            case AMETHYST -> {
                base = 0xFF6B4A9C;
                light = 0xFFA87DE0;
                shade = 0xFF3B2757;
                spec = 0xFFF0D8FF;
            }
            case EMERALD -> {
                base = 0xFF1F7A4D;
                light = 0xFF4FBF87;
                shade = 0xFF0E3F27;
                spec = 0xFFB8FFDA;
            }
            case CRIMSON -> {
                base = 0xFF6B1E24;
                light = 0xFFB94A4F;
                shade = 0xFF360D11;
                spec = 0xFFFF9AA0;
            }
            case GOLD -> {
                base = 0xFF9C7A18;
                light = 0xFFE8C24A;
                shade = 0xFF5C4609;
                spec = 0xFFFFF0B0;
            }
            case ICE -> {
                base = 0xFF6F9DBF;
                light = 0xFFB6DFFF;
                shade = 0xFF3A5D77;
                spec = 0xFFF0FBFF;
            }
            case SCULK -> {
                base = 0xFF0E2A2A;
                light = 0xFF1D5350;
                shade = 0xFF041414;
                spec = 0xFF3DE0D0;
            }
            default -> {
                base = 0xFF2B2B2B;
                light = 0xFF4A4A4A;
                shade = 0xFF141414;
                spec = 0xFF9A9A9A;
            }
        }

        Canvas canvas = new Canvas();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                // Deterministic speckle: every block copy looks identical, which
                // is what stops the texture from swimming when it tiles.
                int hash = (x * 31 + y * 17 + x * y * 7) & 15;
                int color = hash < 3 ? light : hash < 5 ? shade : base;
                canvas.set(x, y, color);
            }
        }
        // Two thin veins of the spec colour so the block has a light source.
        for (int i = 3; i < 12; i += 3) {
            canvas.set(i, (i * 5) % 16, spec);
            canvas.set((i + 1) % 16, (i * 7) % 16, spec);
        }
        return canvas.image;
    }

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

    public static BufferedImage previewBlock(Block style) {
        return style == Block.NONE ? null : blockImage(style);
    }

    public static BufferedImage previewSpear(Spear style) {
        return style == Spear.NONE ? null : spearImage(style);
    }

    public static BufferedImage previewAxe(Axe style) {
        return style == Axe.NONE ? null : axeImage(style);
    }

    public static BufferedImage previewShield(Shield style) {
        return style == Shield.NONE ? null : shieldImage(style);
    }

    public static BufferedImage previewMace(Mace style) {
        return style == Mace.NONE ? null : maceImage(style);
    }

    /** 16x16 inventory icon for the 3D mace presets. */
    public static BufferedImage maceImage(Mace style) {
        int metal;
        int light;
        int dark;
        int wrap;
        switch (style) {
            case GOLD -> {
                metal = 0xFFC99A28;
                light = 0xFFFFE28A;
                dark = 0xFF6E4F0E;
                wrap = 0xFF3A2A12;
            }
            case DIAMOND -> {
                metal = 0xFF39B7C9;
                light = 0xFFB8F6FF;
                dark = 0xFF17606C;
                wrap = 0xFF15343A;
            }
            case NETHERITE -> {
                metal = 0xFF3A3038;
                light = 0xFF6E5F69;
                dark = 0xFF141014;
                wrap = 0xFF241018;
            }
            case CRYSTAL -> {
                metal = 0xFF8A5CFF;
                light = 0xFFD8C2FF;
                dark = 0xFF3B1E80;
                wrap = 0xFF1B1030;
            }
            case VOID -> {
                metal = 0xFF1A1424;
                light = 0xFF6E4BFF;
                dark = 0xFF05030A;
                wrap = 0xFF0E0818;
            }
            default -> {
                metal = 0xFF8E98A3;
                light = 0xFFE4EBF2;
                dark = 0xFF454D55;
                wrap = 0xFF2B2420;
            }
        }
        Canvas canvas = new Canvas();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                canvas.set(x, y, 0);
            }
        }
        // Handle: diagonal from bottom-left to centre.
        for (int i = 0; i < 10; i++) {
            int x = 3 + i / 2;
            int y = 14 - i;
            canvas.set(x, y, wrap);
            canvas.set(x + 1, y, metal);
            canvas.set(x, y - 1, dark);
        }
        // Head: 6x6 block with bright face and spikes.
        for (int y = 3; y <= 9; y++) {
            for (int x = 8; x <= 14; x++) {
                if (x < 16 && y < 16) {
                    int shade = ((x + y) & 1) == 0 ? metal : light;
                    canvas.set(x - 1, y - 1, shade);
                }
            }
        }
        for (int i = 0; i < 3; i++) {
            canvas.set(6 + i, 1, light);
            canvas.set(14, 4 + i, light);
            canvas.set(6 + i, 10, dark);
            canvas.set(5, 4 + i, dark);
        }
        canvas.set(11, 5, light);
        canvas.set(12, 6, light);
        canvas.set(11, 6, metal);
        return canvas.image;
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
        if (style == Block.CUSTOM) {
            return "CUSTOM:" + stamp("block.png");
        }
        if (style == Spear.CUSTOM) {
            return "CUSTOM:" + stamp("spear.png");
        }
        if (style == Axe.CUSTOM) {
            return "CUSTOM:" + stamp("axe.png");
        }
        if (style == Shield.CUSTOM) {
            return "CUSTOM:" + stamp("shield.png");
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

    public static BufferedImage swordImage(Sword style) {
        if (style == Sword.CUSTOM) {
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
            case KATANA -> {
                edge = 0xFFFFFFFF;
                body = 0xFFE4EAF2;
                shade = 0xFFA7B0BB;
                grip = 0xFF1B1E22;
                wrap = 0xFF0C0E10;
                guard = 0xFF7FA0C8;
            }
            case CLEAVER -> {
                edge = 0xFFF0F4F8;
                body = 0xFFB9C2CC;
                shade = 0xFF70787F;
                grip = 0xFF5B3A20;
                wrap = 0xFF2E1C0E;
                guard = 0xFF8C6238;
            }
            case DAGGER -> {
                edge = 0xFFF7FAFF;
                body = 0xFFC2CBD6;
                shade = 0xFF7B838D;
                grip = 0xFF33202A;
                wrap = 0xFF171016;
                guard = 0xFF9A5C86;
            }
            case KUKRI -> {
                edge = 0xFFFFF6E2;
                body = 0xFFD8C9A8;
                shade = 0xFF8E7F60;
                grip = 0xFF3F2E1C;
                wrap = 0xFF20170D;
                guard = 0xFFB79A62;
            }
            case SCYTHE -> {
                edge = 0xFFE9D8FF;
                body = 0xFF9B7BD6;
                shade = 0xFF5B4189;
                grip = 0xFF1B1424;
                wrap = 0xFF0B0810;
                guard = 0xFFCA9CFF;
            }
            case CLAYMORE -> {
                edge = 0xFFFFFFFF;
                body = 0xFFD6DFEA;
                shade = 0xFF8A93A0;
                grip = 0xFF2A3240;
                wrap = 0xFF121821;
                guard = 0xFFB4C0D0;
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
                if (style == Sword.KATANA) {
                    // The straight blade gets a highlight pixel on the spine so
                    // it reads as a single long edge rather than a staircase.
                    canvas.set(x, y, edge);
                    canvas.set(x + 1, y + 1, body);
                    if (t > 5) {
                        canvas.set(x + 2, y + 1, shade);
                    }
                }
                if (style == Sword.CLEAVER && t < 12) {
                    // Cleaver: the blade is a block, not a blade - fill a band.
                    canvas.set(x + 1, y, body);
                    canvas.set(x + 2, y + 1, shade);
                    canvas.set(x + 1, y - 1, body);
                }
                if (style == Sword.CLAYMORE) {
                    // Two-pixel spine plus a crossguard wide enough to read at
                    // inventory size - the difference between a sword and a stick.
                    canvas.set(x + 1, y, body);
                    canvas.set(x + 2, y + 1, shade);
                    canvas.set(x + 2, y, shade);
                }
                if (style == Sword.SCYTHE && t < 13) {
                    // Blade hooks away from the shaft near the tip.
                    canvas.set(x + 2, y - 1, body);
                    canvas.set(x + 3, y - 2, shade);
                }
                if (style == Sword.KUKRI && t >= 8) {
                    // Forward-bent belly: the kukri curve.
                    canvas.set(x, y - 1, body);
                    canvas.set(x + 1, y, shade);
                }
                if (style == Sword.DAGGER && t >= 11) {
                    // Short blade: clear the long tail so it reads as a dagger.
                    canvas.set(x, y, 0x00000000);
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
            case LONGBOW -> {
                wood = 0xFF3E2A18;
                light = 0xFF6E4C2C;
                string = 0xFFF0EAD6;
                wrap = 0xFF1A120A;
            }
            case RECURVE -> {
                wood = 0xFF26323A;
                light = 0xFF4E6572;
                string = 0xFFDDF2FF;
                wrap = 0xFF11181D;
            }
            case SHORTBOW -> {
                wood = 0xFF5B3F22;
                light = 0xFF8F6A3C;
                string = 0xFFF6E9C8;
                wrap = 0xFF2C1F11;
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
        int first = style == Bow.SHORTBOW ? 3 : 1;
        int last = style == Bow.SHORTBOW ? 13 : 15;
        double centre = (first + last) / 2.0;
        double span = (last - first) / 2.0;
        for (int y = first; y < last; y++) {
            double t = (y - centre) / span;
            int x = 7 - (int) Math.round(5.5 * (1.0 - t * t));
            if (style == Bow.RECURVE && (y <= first + 2 || y >= last - 3)) {
                // Recurve tips bend away from the archer; that flare is the whole
                // silhouette difference between this and the vanilla bow.
                x += 1;
            }
            canvas.set(x, y, wood);
            canvas.set(x + 1, y, light);
        }
        // Grip and nocks.
        for (int y = 7; y <= 8; y++) {
            canvas.set(1, y, wrap);
            canvas.set(2, y, wrap);
        }
        canvas.set(7, first, wrap);
        canvas.set(7, last - 1, wrap);

        // The string is pulled toward the limbs as the bow is drawn, and the
        // arrow only exists in the pulling frames.
        int stringX = 8 - frame;
        for (int y = first + 1; y < last - 1; y++) {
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

        switch (style) {
            case AMETHYST -> {
                gold = 0xFFC9A6F5;
                dark = 0xFF7C4FB8;
                light = 0xFFEAD9FF;
                gem = 0xFFB06BFF;
            }
            case EMERALD -> {
                gold = 0xFF6FE3A4;
                dark = 0xFF2E8F5E;
                light = 0xFFD4FFE6;
                gem = 0xFFFFFFFF;
            }
            case RUBY -> {
                gold = 0xFFE86A7A;
                dark = 0xFF8F2434;
                light = 0xFFFFD2D8;
                gem = 0xFFFFF0F2;
            }
            case CRYSTAL -> {
                gold = 0xFF9FE8FF;
                dark = 0xFF3F7D99;
                light = 0xFFE6FAFF;
                gem = 0xFFFFFFFF;
            }
            case OBSIDIAN -> {
                gold = 0xFF6B4FA8;
                dark = 0xFF2A1B4A;
                light = 0xFFC1A8FF;
                gem = 0xFFE9DCFF;
            }
            default -> {
                // GOLD keeps the vanilla palette.
            }
        }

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

    // ---------------------------------------------------------------- new classes

    /**
     * Spear sheet. The long shaft runs the full diagonal so the in-hand model
     * (which stretches the texture along the pole) reads as one piece; the head
     * is what changes between presets.
     */
    public static BufferedImage spearImage(Spear style) {
        if (style == Spear.CUSTOM) {
            return custom("spear.png", 16);
        }

        int shaft;
        int shaftLight;
        int head;
        int headLight;
        int headShade;
        int tie;
        switch (style) {
            case HALBERD -> {
                shaft = 0xFF4A3520;
                shaftLight = 0xFF7A5A33;
                head = 0xFFB9C3CE;
                headLight = 0xFFF2F7FC;
                headShade = 0xFF6E7781;
                tie = 0xFF9C7A2C;
            }
            case PIKE -> {
                shaft = 0xFF3D2E1D;
                shaftLight = 0xFF67513A;
                head = 0xFFAEB9C6;
                headLight = 0xFFEAF0F7;
                headShade = 0xFF5F6771;
                tie = 0xFF7A6A50;
            }
            case GLAIVE -> {
                shaft = 0xFF2B2320;
                shaftLight = 0xFF4E423C;
                head = 0xFFD6A94A;
                headLight = 0xFFFFE29A;
                headShade = 0xFF8C6A1E;
                tie = 0xFF6B4A12;
            }
            case GOLDEN -> {
                shaft = 0xFF6B4E1C;
                shaftLight = 0xFFB08A3E;
                head = 0xFFE8C24A;
                headLight = 0xFFFFF0B4;
                headShade = 0xFF9C7A18;
                tie = 0xFF5C4609;
            }
            default -> {
                shaft = 0xFF4A3520;
                shaftLight = 0xFF7A5A33;
                head = 0xFFC2CBD6;
                headLight = 0xFFFAFCFF;
                headShade = 0xFF7B838D;
                tie = 0xFF8C6238;
            }
        }

        Canvas canvas = new Canvas();
        for (int t = 0; t < 14; t++) {
            int x = 1 + t;
            int y = 14 - t;
            canvas.set(x, y, shaft);
            canvas.set(x + 1, y, shaftLight);
        }
        // Ferrule where the head meets the shaft.
        canvas.set(11, 4, tie);
        canvas.set(11, 5, tie);
        canvas.set(12, 4, tie);

        switch (style) {
            case HALBERD -> {
                // Broad axe blade on one side, spike on the other.
                canvas.rect(10, 0, 4, 5, head);
                canvas.rect(10, 0, 4, 1, headLight);
                canvas.set(14, 1, headShade);
                canvas.set(14, 2, headShade);
                canvas.rect(13, 1, 1, 3, headLight);
                canvas.set(9, 2, headShade);
            }
            case PIKE -> {
                canvas.rect(13, 0, 2, 3, head);
                canvas.set(14, 0, headLight);
                canvas.set(13, 2, headShade);
                canvas.set(15, 1, headShade);
            }
            case GLAIVE -> {
                // Curved single-edge blade: the belly sits away from the shaft.
                for (int i = 0; i < 6; i++) {
                    canvas.set(12 - i / 2, i, head);
                    canvas.set(13 - i / 2, i, headLight);
                    if (i > 1) {
                        canvas.set(14 - i / 2, i, headShade);
                    }
                }
            }
            case GOLDEN -> {
                canvas.rect(12, 0, 3, 4, head);
                canvas.rect(12, 0, 3, 1, headLight);
                canvas.set(14, 3, headShade);
                canvas.set(15, 2, headLight);
            }
            default -> {
                canvas.rect(12, 0, 3, 4, head);
                canvas.set(14, 0, headLight);
                canvas.set(13, 3, headShade);
            }
        }

        if (style == Spear.GLAIVE) {
            canvas.set(15, 0, 0x00000000);
        }
        return canvas.image;
    }

    /** Axe sheet: handle on the diagonal, head a solid block with a beard. */
    public static BufferedImage axeImage(Axe style) {
        if (style == Axe.CUSTOM) {
            return custom("axe.png", 16);
        }

        int handle;
        int handleLight;
        int blade;
        int bladeLight;
        int bladeShade;
        switch (style) {
            case BATTLE -> {
                handle = 0xFF3C2A18;
                handleLight = 0xFF6A4C2C;
                blade = 0xFFB9C3CE;
                bladeLight = 0xFFF4F8FC;
                bladeShade = 0xFF6E7781;
            }
            case BEARDED -> {
                handle = 0xFF5A3A1E;
                handleLight = 0xFF8C5F32;
                blade = 0xFFC9B48A;
                bladeLight = 0xFFFFF0CC;
                bladeShade = 0xFF7A6540;
            }
            case BROAD -> {
                handle = 0xFF2A2622;
                handleLight = 0xFF4E4842;
                blade = 0xFF9AA6B4;
                bladeLight = 0xFFE3ECF5;
                bladeShade = 0xFF565E68;
            }
            case CRYSTAL -> {
                handle = 0xFF22303A;
                handleLight = 0xFF3F5568;
                blade = 0xFF7FE0FF;
                bladeLight = 0xFFDFFAFF;
                bladeShade = 0xFF2F7C99;
            }
            default -> {
                handle = 0xFF3C2A18;
                handleLight = 0xFF6A4C2C;
                blade = 0xFFB9C3CE;
                bladeLight = 0xFFF4F8FC;
                bladeShade = 0xFF6E7781;
            }
        }

        Canvas canvas = new Canvas();
        for (int t = 0; t < 12; t++) {
            canvas.set(2 + t, 14 - t, handle);
            canvas.set(3 + t, 14 - t, handleLight);
        }
        int width = style == Axe.BROAD ? 7 : style == Axe.BEARDED ? 5 : 6;
        int height = style == Axe.BATTLE ? 5 : 4;
        canvas.rect(9, 2, width, height, blade);
        canvas.rect(9, 2, width, 1, bladeLight);
        canvas.set(9, 2 + height - 1, bladeShade);
        if (style == Axe.BEARDED) {
            // The beard is the hook under the head - it distinguishes this from
            // a plain hatchet at 16 pixels.
            canvas.set(9, 2 + height, bladeShade);
            canvas.set(9, 3 + height, bladeShade);
        }
        if (style == Axe.BROAD) {
            canvas.rect(8, 3, 1, height - 1, bladeLight);
        }
        if (style == Axe.CRYSTAL) {
            canvas.set(13, 2, 0xFFFFFFFF);
            canvas.set(14, 4, 0xFFDFFAFF);
        }
        return canvas.image;
    }

    /**
     * Shield sheet at the entity texture size. The banner texture is stretched
     * across the shield model by UV, so a 64x64 plate with a border and a boss
     * lands exactly where the vanilla art does.
     */
    public static BufferedImage shieldImage(Shield style) {
        if (style == Shield.CUSTOM) {
            return custom("shield.png", 64);
        }

        int field;
        int border;
        int light;
        int boss;
        int accent;
        switch (style) {
            case ROUND -> {
                field = 0xFF6B2B2B;
                border = 0xFF3A1414;
                light = 0xFFB25454;
                boss = 0xFFE8C24A;
                accent = 0xFFFFF0B4;
            }
            case TOWER -> {
                field = 0xFF2B3A55;
                border = 0xFF131C2B;
                light = 0xFF51698F;
                boss = 0xFF9FB4D8;
                accent = 0xFFE6EEFB;
            }
            case KITE -> {
                field = 0xFF255436;
                border = 0xFF0F2618;
                light = 0xFF4C8C63;
                boss = 0xFFD8C070;
                accent = 0xFFFFF3C8;
            }
            case CREST -> {
                field = 0xFF2A2140;
                border = 0xFF120D1E;
                light = 0xFF564480;
                boss = 0xFFC9A6F5;
                accent = 0xFFF0E4FF;
            }
            default -> {
                field = 0xFF6B2B2B;
                border = 0xFF3A1414;
                light = 0xFFB25454;
                boss = 0xFFE8C24A;
                accent = 0xFFFFF0B4;
            }
        }

        Sheet sheet = new Sheet(64, 64);
        // Plate silhouette differs per style: round, tower (square) and kite.
        if (style == Shield.KITE) {
            for (int y = 0; y < 64; y++) {
                double half = y < 40 ? 26 : 26 - (y - 40) * 0.9;
                for (int x = 0; x < 64; x++) {
                    if (Math.abs(x - 32) <= half) {
                        sheet.set(x, y, field);
                    }
                }
            }
        } else if (style == Shield.ROUND) {
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) {
                    double dx = (x - 32) / 30.0;
                    double dy = (y - 32) / 30.0;
                    if (dx * dx + dy * dy <= 1.0) {
                        sheet.set(x, y, field);
                    }
                }
            }
        } else {
            sheet.rect(4, 4, 56, 56, field);
        }

        // Border: one pass along the edge of whatever shape the field made.
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                if (sheet.alpha(x, y) == 0) {
                    continue;
                }
                if (sheet.alpha(x - 1, y) == 0 || sheet.alpha(x + 1, y) == 0
                        || sheet.alpha(x, y - 1) == 0 || sheet.alpha(x, y + 1) == 0) {
                    sheet.set(x, y, border);
                }
            }
        }
        // Vertical stripe and boss.
        sheet.rect(30, 8, 4, 48, light);
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                double dx = (x - 32) / 8.0;
                double dy = (y - 32) / 8.0;
                if (dx * dx + dy * dy <= 1.0) {
                    sheet.set(x, y, boss);
                }
            }
        }
        sheet.rect(31, 30, 2, 4, accent);
        return sheet.image;
    }

    private static final class Sheet {

        private final BufferedImage image;
        private final int width;
        private final int height;

        private Sheet(int width, int height) {
            this.width = width;
            this.height = height;
            this.image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        }

        private void set(int x, int y, int argb) {
            if (x < 0 || y < 0 || x >= width || y >= height) {
                return;
            }
            image.setRGB(x, y, argb);
        }

        private int alpha(int x, int y) {
            if (x < 0 || y < 0 || x >= width || y >= height) {
                return 0;
            }
            return (image.getRGB(x, y) >>> 24) & 0xFF;
        }

        private void rect(int x, int y, int w, int h, int argb) {
            for (int i = 0; i < w; i++) {
                for (int j = 0; j < h; j++) {
                    set(x + i, y + j, argb);
                }
            }
        }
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
