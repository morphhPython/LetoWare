package com.leto.ware.modules.render;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Projection;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.theme.Palette;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Marks obsidian and bedrock holes.
 *
 * A hole is one block of standing room whose floor and all four sides are blast
 * resistant - that is the thing a crystal player drops into. The old test called
 * isHole on neighbouring cells to detect double holes, which required those cells
 * to already be holes and could never be true, so the module drew nothing useful.
 * Scanning is now a straight neighbourhood walk with explicit mono/double checks.
 */
public class HoleESP extends Module {

    private final NumberSetting range = number("Range", "Search radius.", 12.0, 2.0, 32.0, 0.5);
    private final NumberSetting fillAlpha = number("Fill alpha", "Fill opacity percent.", 28, 0, 100, 1, "%");

    private final BoolSetting obsidian = bool("Obsidian", "Obsidian holes.", true);
    private final BoolSetting bedrock = bool("Bedrock", "Bedrock holes.", true);
    private final BoolSetting doubleHoles = bool("Double holes", "Two-block holes.", true);
    private final BoolSetting outline = bool("Outline", "Draw the border.", true);

    public HoleESP() {
        super("HoleESP", "Highlights safe holes nearby.", Category.RENDER);
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!inGame()) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        for (BlockPos pos : holes()) {
            Box box = new Box(pos).expand(0.002);
            Projection.Rect rect = Projection.bounds(box);
            if (!rect.valid()) {
                rect = Projection.bounds(new Box(pos.getX(), pos.getY(), pos.getZ(),
                        pos.getX() + 1, pos.getY() + 0.05, pos.getZ() + 1));
            }
            if (!rect.valid()) {
                continue;
            }
            boolean bedrockHole = isBedrockHole(pos);
            int color = bedrockHole ? 0xFF4FA3FF : palette.accent();
            int a = (int) (fillAlpha.value() / 100f * 255);
            Render2D.rect(ctx, rect.x1(), rect.y1(), rect.width(), rect.height(), (color & 0x00FFFFFF) | (a << 24));
            if (outline.value()) {
                Render2D.border(ctx, rect.x1(), rect.y1(), rect.width(), rect.height(), 2, color);
            }
        }
    }

    private List<BlockPos> holes() {
        List<BlockPos> out = new ArrayList<>();
        if (mc.world == null || mc.player == null) {
            return out;
        }
        BlockPos origin = mc.player.getBlockPos();
        int r = (int) Math.ceil(range.value());
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -2; dy <= 1; dy++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (origin.getSquaredDistance(pos) > range.value() * range.value()) {
                        continue;
                    }
                    if (mono(pos) || (doubleHoles.value() && doubleHole(pos))) {
                        out.add(pos);
                    }
                }
            }
        }
        out.sort(Comparator.comparingDouble(p -> origin.getSquaredDistance(p)));
        return out;
    }

    private boolean mono(BlockPos pos) {
        return free(pos)
                && resist(pos.down())
                && resist(pos.north()) && resist(pos.south())
                && resist(pos.east()) && resist(pos.west());
    }

    /** Two cells side by side: shared middle is open, the outer ring is solid. */
    private boolean doubleHole(BlockPos pos) {
        for (Direction dir : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            BlockPos other = pos.offset(dir);
            if (!free(pos) || !free(other) || !resist(other.down())) {
                continue;
            }
            if (!resist(pos.offset(dir.getOpposite())) || !resist(other.offset(dir))) {
                continue;
            }
            Direction side = dir.getAxis() == Direction.Axis.X ? Direction.NORTH : Direction.EAST;
            if (resist(pos.offset(side)) && resist(pos.offset(side.getOpposite()))
                    && resist(other.offset(side)) && resist(other.offset(side.getOpposite()))) {
                return true;
            }
        }
        return false;
    }

    private boolean free(BlockPos pos) {
        return mc.world.getBlockState(pos).isAir() && mc.world.getBlockState(pos.up()).isAir();
    }

    private boolean resist(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        Block block = state.getBlock();
        boolean blast = block == Blocks.OBSIDIAN || block == Blocks.BEDROCK
                || block == Blocks.NETHERITE_BLOCK || block == Blocks.CRYING_OBSIDIAN
                || block == Blocks.ANCIENT_DEBRIS;
        if (!blast) {
            return false;
        }
        if (block == Blocks.BEDROCK) {
            return bedrock.value();
        }
        return obsidian.value();
    }

    private boolean isBedrockHole(BlockPos pos) {
        return mc.world.getBlockState(pos.down()).isOf(Blocks.BEDROCK)
                || mc.world.getBlockState(pos.north()).isOf(Blocks.BEDROCK)
                || mc.world.getBlockState(pos.south()).isOf(Blocks.BEDROCK)
                || mc.world.getBlockState(pos.east()).isOf(Blocks.BEDROCK)
                || mc.world.getBlockState(pos.west()).isOf(Blocks.BEDROCK);
    }

    @Override
    public String suffix() {
        return holes().isEmpty() ? "" : String.valueOf(holes().size());
    }
}
