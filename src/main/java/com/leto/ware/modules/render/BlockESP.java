package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.setting.StringSetting;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.TntEntity;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * mcgui BlockESP: scans the loaded world for ores, containers or a custom block
 * list on a fixed per-tick budget (12000 lookups), then renders Box, Corners or
 * Fill with optional tracers.
 */
public class BlockESP extends Module {

    public enum Mode {Box, Corners, Fill}
    public enum BlockList {Ores, Containers, Custom}

    private static final int SCAN_BUDGET_PER_TICK = 12000;
    private static final int MAX_RESULTS = 4096;

    private final EnumSetting<Mode> drawMode = mode("Mode", "How each block is drawn.", Mode.Box);
    private final NumberSetting cornerSize = number("Corner size", "Corner length in blocks.", 0.3, 0.1, 1.0, 0.1);
    private final BoolSetting unlimitedRange = bool("Unlimited range", "Ignore the range slider (caps at 128 blocks).", false);
    private final NumberSetting range = number("Range", "Scan radius in blocks.", 32.0, 16.0, 912.0, 8.0);
    private final NumberSetting fillOpacity = number("Fill opacity", "Fill alpha.", 0.3, 0.1, 1.0, 0.1);
    private final BoolSetting rotatedOnly = bool("Rotated only", "Only blocks with rotation/axis state.", false);
    private final BoolSetting tracers = bool("Tracers", "Line from the crosshair to each block.", false);
    private final BoolSetting tntDebris = bool("TNT debris", "Also mark primed TNT.", false);
    private final EnumSetting<BlockList> blockList = mode("Block list", "Which blocks to highlight.", BlockList.Ores);
    private final StringSetting customBlocks = string("Custom blocks", "Comma-separated block ids for Custom.", "ancient_debris,end_portal_frame");

    private final List<BlockPos> found = new ArrayList<>();
    private final Set<BlockPos> foundSet = new HashSet<>();
    private final Set<Block> customSet = new HashSet<>();
    private String cachedCustom;

    private BlockPos center;
    private int side;
    private int scanIndex;
    private int resultVersion;

    public BlockESP() {
        super("BlockESP", "Highlights ores, containers and custom blocks.", Category.RENDER);
        customBlocks.visibleIf(() -> blockList.is(BlockList.Custom));
    }

    @Override
    public void onDisable() {
        found.clear();
        foundSet.clear();
        center = null;
        scanIndex = 0;
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.player == null || mc.world == null) {
            found.clear();
            foundSet.clear();
            return;
        }
        int radius = (int) Math.round(unlimitedRange.value() ? Math.min(128.0, range.value()) : range.value());
        side = radius * 2 + 1;
        BlockPos playerPos = mc.player.getBlockPos();
        if (center == null || center.getManhattanDistance(playerPos) > 8) {
            center = playerPos;
            scanIndex = 0;
            found.clear();
            foundSet.clear();
            resultVersion++;
        }

        if (blockList.is(BlockList.Custom)) {
            refreshCustom();
        }

        int total = side * side * side;
        int budget = Math.min(SCAN_BUDGET_PER_TICK, total);
        int minX = center.getX() - radius;
        int minY = center.getY() - radius;
        int minZ = center.getZ() - radius;
        for (int i = 0; i < budget && scanIndex < total; i++, scanIndex++) {
            int x = scanIndex % side;
            int y = (scanIndex / side) % side;
            int z = scanIndex / (side * side);
            BlockPos pos = new BlockPos(minX + x, minY + y, minZ + z);
            if (!mc.world.isChunkLoaded(pos)) {
                continue;
            }
            BlockState state = mc.world.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            if (!matches(state, pos)) {
                continue;
            }
            if (blockList.is(BlockList.Custom) && rotatedOnly.value() && !isRotated(state)) {
                continue;
            }
            if (foundSet.add(pos)) {
                found.add(pos);
                resultVersion++;
                if (found.size() > MAX_RESULTS) {
                    BlockPos drop = found.remove(0);
                    foundSet.remove(drop);
                    resultVersion++;
                }
            }
        }
        if (scanIndex >= total) {
            scanIndex = 0;
        }
    }

    private void refreshCustom() {
        String raw = customBlocks.get();
        if (raw.equals(cachedCustom)) {
            return;
        }
        cachedCustom = raw;
        customSet.clear();
        if (raw == null) {
            return;
        }
        for (String part : raw.split(",")) {
            String id = part.trim().toLowerCase();
            if (id.isEmpty()) {
                continue;
            }
            if (!id.contains(":")) {
                id = "minecraft:" + id;
            }
            Identifier key = Identifier.tryParse(id);
            if (key != null && Registries.BLOCK.containsId(key)) {
                customSet.add(Registries.BLOCK.get(key));
            }
        }
    }

    private boolean matches(BlockState state, BlockPos pos) {
        return switch (blockList.get()) {
            case Ores -> isOre(state);
            case Containers -> isContainer(state, pos);
            case Custom -> customSet.contains(state.getBlock());
        };
    }

    private static boolean isOre(BlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.ANCIENT_DEBRIS) {
            return true;
        }
        Identifier id = Registries.BLOCK.getId(block);
        return id.getPath().endsWith("_ore");
    }

    private static boolean isContainer(BlockState state, BlockPos pos) {
        Block block = state.getBlock();
        if (block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST || block == Blocks.ENDER_CHEST
                || block == Blocks.BARREL || block == Blocks.HOPPER || block == Blocks.DISPENSER
                || block == Blocks.DROPPER || block == Blocks.FURNACE || block == Blocks.BLAST_FURNACE
                || block == Blocks.SMOKER || block == Blocks.BREWING_STAND || block == Blocks.SHULKER_BOX
                || block == Blocks.CRAFTING_TABLE || block == Blocks.ENCHANTING_TABLE
                || block == Blocks.ANVIL || block == Blocks.CHIPPED_ANVIL || block == Blocks.DAMAGED_ANVIL) {
            return true;
        }
        String path = Registries.BLOCK.getId(block).getPath();
        if (path.endsWith("_shulker_box")) {
            return true;
        }
        if (mc.world == null) {
            return false;
        }
        BlockEntity be = mc.world.getBlockEntity(pos);
        return be instanceof net.minecraft.inventory.Inventory;
    }

    private static boolean isRotated(BlockState state) {
        return state.contains(Properties.AXIS) || state.contains(Properties.HORIZONTAL_AXIS)
                || state.contains(Properties.FACING) || state.contains(Properties.HORIZONTAL_FACING)
                || state.contains(Properties.ROTATION);
    }

    private int colorFor(BlockState state) {
        return switch (blockList.get()) {
            case Ores -> isOre(state) && state.getBlock() == Blocks.ANCIENT_DEBRIS ? 0xFFFFB04A : 0xFF4AE3FF;
            case Containers -> 0xFFFFA63D;
            case Custom -> 0xFFB06BFF;
        };
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame() || found.isEmpty() && !tntDebris.value()) {
            return;
        }
        int radius = (int) Math.round(unlimitedRange.value() ? Math.min(128.0, range.value()) : range.value());
        double maxDistSq = (double) radius * radius + 16.0;
        Vec3dHolder eye = new Vec3dHolder(mc.player);
        for (BlockPos pos : found) {
            double dx = pos.getX() + 0.5 - eye.x;
            double dy = pos.getY() + 0.5 - eye.y;
            double dz = pos.getZ() + 0.5 - eye.z;
            if (dx * dx + dy * dy + dz * dz > maxDistSq) {
                continue;
            }
            BlockState state = mc.world.getBlockState(pos);
            int color = colorFor(state);
            drawBlock(new Box(pos.getX(), pos.getY(), pos.getZ(),
                    pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1), color);
            if (tracers.value()) {
                renderTracer(new net.minecraft.util.math.Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5), color);
            }
        }
        if (tntDebris.value()) {
            for (Entity entity : com.leto.ware.util.EntityCache.entities()) {
                if (entity instanceof TntEntity tnt) {
                    Box box = tnt.getBoundingBox().expand(0.05);
                    drawBlock(box, 0xFFFF5A2A);
                }
            }
        }
    }

    private static final class Vec3dHolder {
        final double x, y, z;

        Vec3dHolder(net.minecraft.entity.player.PlayerEntity player) {
            net.minecraft.util.math.Vec3d eye = player.getEyePos();
            this.x = eye.x;
            this.y = eye.y;
            this.z = eye.z;
        }
    }

    private void drawBlock(Box box, int color) {
        switch (drawMode.get()) {
            case Box -> Render3D.box(box, color);
            case Corners -> drawCorners(box, color);
            case Fill -> {
                int a = (int) (fillOpacity.value() * 255);
                Render3D.filledBox(box, (color & 0x00FFFFFF) | (a << 24));
                Render3D.box(box, color);
            }
        }
    }

    private void drawCorners(Box box, int color) {
        float size = cornerSize.floatValue();
        double minX = box.minX, minY = box.minY, minZ = box.minZ;
        double maxX = box.maxX, maxY = box.maxY, maxZ = box.maxZ;
        double sx = Math.min(size, maxX - minX);
        double sy = Math.min(size, maxY - minY);
        double sz = Math.min(size, maxZ - minZ);
        for (int x = 0; x < 2; x++) {
            for (int y = 0; y < 2; y++) {
                for (int z = 0; z < 2; z++) {
                    double px = x == 0 ? minX : maxX;
                    double py = y == 0 ? minY : maxY;
                    double pz = z == 0 ? minZ : maxZ;
                    double dx = x == 0 ? sx : -sx;
                    double dy = y == 0 ? sy : -sy;
                    double dz = z == 0 ? sz : -sz;
                    net.minecraft.util.math.Vec3d v = new net.minecraft.util.math.Vec3d(px, py, pz);
                    Render3D.line(v, new net.minecraft.util.math.Vec3d(px + dx, py, pz), color);
                    Render3D.line(v, new net.minecraft.util.math.Vec3d(px, py + dy, pz), color);
                    Render3D.line(v, new net.minecraft.util.math.Vec3d(px, py, pz + dz), color);
                }
            }
        }
    }

    private void renderTracer(net.minecraft.util.math.Vec3d to, int color) {
        net.minecraft.util.math.Vec3d eye = mc.player.getEyePos();
        net.minecraft.util.math.Vec3d dir = com.leto.ware.bypass.Reach.direction(mc.player.getYaw(), mc.player.getPitch());
        net.minecraft.util.math.Vec3d start = eye.add(dir.multiply(1.2));
        Render3D.line(start, to, color);
    }
}
