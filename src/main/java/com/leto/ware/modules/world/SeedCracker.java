package com.leto.ware.modules.world;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.leto.ware.LetoWare;
import com.leto.ware.config.ConfigManager;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

/**
 * World-seed workbench.
 *
 * <p>Two halves:
 *
 * <ul>
 *   <li>Collection: biome samples at a fixed stride, the player's spawn point and
 *       any structure anchor the player marks with {@code .seed here}. These are
 *       the observations a seed solver consumes.</li>
 *   <li>Solving: a registry of {@link Solver} implementations. In singleplayer
 *       the seed is read straight off the integrated server and no solver is
 *       needed; on a server the client never receives it, so the solver contract
 *       is where a real cracker plugs in.</li>
 * </ul>
 *
 * <p>Biome is sampled from the client world, which is enough for a server-side
 * biome-lookup cracker: the biome lattice is a pure function of the seed, so a
 * few dozen samples pin it down. The samples are exported as JSON with the
 * dimension and position; the solver interface is deliberately narrow so a
 * cracker can be dropped in without touching the module.
 *
 * <p>FILL: {@link #register} is empty - a real multiplayer solver is a separate
 * program (biome lattice inversion over 64-bit seeds) and is not bundled here.
 */
public class SeedCracker extends Module {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    /** One fact about the world that constrains the seed. */
    public record Observation(String kind, String dimension, int x, int y, int z, String value) {
    }

    /**
     * Seed solver contract.
     *
     * <p>Implementations return every 64-bit seed that is consistent with the
     * observations, newest first, or an empty array when nothing matches. They
     * are called on the render thread, so a solver that blocks must hand work
     * off to its own thread and return the current best set.
     */
    public interface Solver {
        long[] candidates(List<Observation> observations);
    }

    private static final Map<String, Solver> SOLVERS = new LinkedHashMap<>();
    private static final List<Observation> OBSERVATIONS = new ArrayList<>();
    private static final int MAX_OBSERVATIONS = 4096;

    private static SeedCracker instance;

    private final NumberSetting stride = number("Stride", "Blocks between biome samples.", 48.0,
            16.0, 256.0, 8.0, "b");
    private final BoolSetting autoSample = bool("Auto sample", "Record a biome sample as you travel.", true);
    private final NumberSetting keep = number("Keep", "Maximum samples held in memory.", 256, 16, 4096, 16);
    private final BoolSetting structureMarks = bool("Structure marks",
            "Record a structure anchor when .seed here is used.", true);

    private String lastBiome = "";
    private int lastSampleX = Integer.MIN_VALUE;
    private int lastSampleZ = Integer.MIN_VALUE;

    public SeedCracker() {
        super("SeedCracker", "Collects seed observations and runs solvers.", Category.WORLD);
        instance = this;
    }

    public static SeedCracker get() {
        return instance;
    }

    /** Adds a solver under a stable id; re-registering replaces the old one. */
    public static void register(String id, Solver solver) {
        if (id != null && solver != null) {
            SOLVERS.put(id, solver);
        }
    }

    public static List<Observation> observations() {
        return OBSERVATIONS;
    }

    public static void clearObservations() {
        OBSERVATIONS.clear();
    }

    /**
     * Runs every registered solver and returns the first non-empty candidate
     * set. Empty means the supplied observations do not pin a seed yet, which is
     * the normal state until enough biomes have been sampled.
     */
    public static long[] solveRegistered() {
        for (Solver solver : SOLVERS.values()) {
            long[] found = solver.candidates(List.copyOf(OBSERVATIONS));
            if (found != null && found.length > 0) {
                return found;
            }
        }
        return new long[0];
    }

    /** True singleplayer seed, or empty when playing on a server. */
    public static OptionalLong integratedSeed() {
        if (instance == null || !instance.inGame() || mc.getServer() == null
                || !mc.isInSingleplayer()) {
            return OptionalLong.empty();
        }
        try {
            return OptionalLong.of(mc.getServer().getOverworld().getSeed());
        } catch (RuntimeException e) {
            LetoWare.LOG.warn("integrated seed unavailable: {}", e.getMessage());
            return OptionalLong.empty();
        }
    }

    /** Records the current position as a structure anchor. */
    public static Observation mark(String label) {
        if (instance == null || !instance.inGame()) {
            return null;
        }
        BlockPos pos = mc.player.getBlockPos();
        Observation observation = new Observation(
                instance.structureMarks.value() ? "structure" : "point",
                dimension(),
                pos.getX(), pos.getY(), pos.getZ(),
                label == null || label.isBlank() ? "unnamed" : label.trim());
        add(observation);
        return observation;
    }

    private static void add(Observation observation) {
        OBSERVATIONS.add(observation);
        while (OBSERVATIONS.size() > MAX_OBSERVATIONS) {
            OBSERVATIONS.remove(0);
        }
        if (instance != null) {
            instance.trim();
        }
    }

    private void trim() {
        int cap = (int) keep.value();
        while (OBSERVATIONS.size() > cap) {
            OBSERVATIONS.remove(0);
        }
    }

    @Override
    public void onDisable() {
        lastBiome = "";
        lastSampleX = Integer.MIN_VALUE;
        lastSampleZ = Integer.MIN_VALUE;
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.world == null || !autoSample.value()) {
            return;
        }
        BlockPos pos = mc.player.getBlockPos();
        int dx = pos.getX() - lastSampleX;
        int dz = pos.getZ() - lastSampleZ;
        boolean farEnough = (long) dx * dx + (long) dz * dz >= (long) (stride.value() * stride.value());
        if (!farEnough) {
            return;
        }
        lastSampleX = pos.getX();
        lastSampleZ = pos.getZ();
        String biome = biomeAt(pos);
        if (biome.isEmpty() || biome.equals(lastBiome)) {
            return;
        }
        lastBiome = biome;
        add(new Observation("biome", dimension(), pos.getX(), pos.getY(), pos.getZ(), biome));
    }

    private static String biomeAt(BlockPos pos) {
        try {
            var entry = mc.world.getBiome(pos);
            return entry.getKey().map(key -> key.getValue().toString())
                    .orElse(entry.getIdAsString());
        } catch (RuntimeException e) {
            return "";
        }
    }

    private static String dimension() {
        return mc.world == null ? "minecraft:overworld"
                : mc.world.getRegistryKey().getValue().toString();
    }

    /**
     * Writes every observation plus the integrated seed (when known) to
     * {@code LetoWare/seed/<stamp>.json}. Returns the path, or null on failure.
     */
    public static Path export() {
        JsonObject root = new JsonObject();
        root.addProperty("exported", LocalDateTime.now().toString());
        integratedSeed().ifPresent(seed -> root.addProperty("seed", seed));
        root.addProperty("source", mc.isInSingleplayer() ? "singleplayer" : "server");
        JsonArray array = new JsonArray();
        for (Observation observation : OBSERVATIONS) {
            JsonObject entry = new JsonObject();
            entry.addProperty("kind", observation.kind());
            entry.addProperty("dimension", observation.dimension());
            entry.addProperty("x", observation.x());
            entry.addProperty("y", observation.y());
            entry.addProperty("z", observation.z());
            entry.addProperty("value", observation.value());
            array.add(entry);
        }
        root.add("observations", array);
        Path dir = ConfigManager.home().resolve("seed");
        Path file = dir.resolve(LocalDateTime.now().format(STAMP) + ".json");
        try {
            Files.createDirectories(dir);
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                new GsonBuilder().setPrettyPrinting().create().toJson(root, writer);
            }
            return file;
        } catch (IOException e) {
            LetoWare.LOG.error("seed export failed", e);
            return null;
        }
    }

    @Override
    public String suffix() {
        OptionalLong seed = integratedSeed();
        if (seed.isPresent()) {
            return Long.toString(seed.getAsLong());
        }
        return OBSERVATIONS.size() + " obs";
    }
}
