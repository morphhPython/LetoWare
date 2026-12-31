package com.leto.ware.modules.render;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Projection;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.EntityCache;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.FurnaceBlockEntity;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.Box;

/**
 * Container highlight, drawn in the 2D pass like the rest of the ESP family.
 *
 * The old version called Render3D.box, and that pipeline was abandoned when the
 * entity boxes moved to screen space - it drew nothing at all. Projecting the
 * block box and drawing a rect works through walls and matches the label.
 */
public class StorageESP extends Module {

    private final NumberSetting range = number("Range", "Search radius.", 64.0, 8.0, 256.0, 1.0);
    private final NumberSetting fillAlpha = number("Fill alpha", "Fill opacity percent.", 16, 0, 100, 1, "%");
    private final NumberSetting thickness = number("Thickness", "Border thickness.", 1.0, 0.5, 3.0, 0.5);

    private final BoolSetting chests = bool("Chests", "Chests and barrels.", true);
    private final BoolSetting enderChests = bool("Ender chests", "Ender chests.", true);
    private final BoolSetting shulkers = bool("Shulkers", "Shulker boxes.", true);
    private final BoolSetting furnaces = bool("Furnaces", "Furnaces.", false);
    private final BoolSetting hoppers = bool("Hoppers", "Hoppers.", false);
    private final BoolSetting labels = bool("Labels", "Draw the block name.", false);

    public StorageESP() {
        super("StorageESP", "Highlights containers through walls.", Category.RENDER);
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!inGame() || mc.world == null || mc.player == null) {
            return;
        }
        double limit = range.value() * range.value();
        var playerPos = mc.player.getBlockPos();
        for (BlockEntity blockEntity : EntityCache.blockEntities()) {
            if (playerPos.getSquaredDistance(blockEntity.getPos()) > limit) {
                continue;
            }
            String name = nameFor(blockEntity);
            if (name == null) {
                continue;
            }
            int color = colorFor(blockEntity);
            Box box = new Box(blockEntity.getPos()).expand(0.002);
            Projection.Rect rect = Projection.bounds(box);
            if (!rect.valid()) {
                // A container the camera is standing on top of has corners behind
                // the near plane; fall back to a size estimate instead of
                // dropping the highlight entirely.
                rect = Projection.approx(box, 1.0f, 1.0f);
            }
            if (!rect.valid() || rect.width() < 2 || rect.height() < 2) {
                continue;
            }
            int alpha = (int) (fillAlpha.value() / 100f * 255);
            Render2D.rect(ctx, rect.x1(), rect.y1(), rect.width(), rect.height(),
                    (color & 0x00FFFFFF) | (alpha << 24));
            Render2D.border(ctx, rect.x1(), rect.y1(), rect.width(), rect.height(),
                    Math.max(1, Math.round(thickness.floatValue())), color);
            if (labels.value()) {
                Render2D.textCentered(ctx, name, rect.centerX(), rect.y1() - 9, color);
            }
        }
    }

    private String nameFor(BlockEntity blockEntity) {
        if (!colorEnabled(blockEntity)) {
            return null;
        }
        if (blockEntity instanceof EnderChestBlockEntity) {
            return "Ender chest";
        }
        if (blockEntity instanceof ShulkerBoxBlockEntity) {
            return "Shulker";
        }
        if (blockEntity instanceof ChestBlockEntity) {
            return "Chest";
        }
        if (blockEntity instanceof BarrelBlockEntity) {
            return "Barrel";
        }
        if (blockEntity instanceof FurnaceBlockEntity) {
            return "Furnace";
        }
        if (blockEntity instanceof HopperBlockEntity) {
            return "Hopper";
        }
        return null;
    }

    private boolean colorEnabled(BlockEntity blockEntity) {
        if (blockEntity instanceof EnderChestBlockEntity) {
            return enderChests.value();
        }
        if (blockEntity instanceof ShulkerBoxBlockEntity) {
            return shulkers.value();
        }
        if (blockEntity instanceof ChestBlockEntity || blockEntity instanceof BarrelBlockEntity) {
            return chests.value();
        }
        if (blockEntity instanceof FurnaceBlockEntity) {
            return furnaces.value();
        }
        if (blockEntity instanceof HopperBlockEntity) {
            return hoppers.value();
        }
        return false;
    }

    private int colorFor(BlockEntity blockEntity) {
        if (blockEntity instanceof EnderChestBlockEntity) {
            return 0xFFB25CFF;
        }
        if (blockEntity instanceof ShulkerBoxBlockEntity) {
            return 0xFFFF6BC8;
        }
        if (blockEntity instanceof ChestBlockEntity || blockEntity instanceof BarrelBlockEntity) {
            return 0xFFE8A33D;
        }
        if (blockEntity instanceof FurnaceBlockEntity) {
            return 0xFF9AA79F;
        }
        if (blockEntity instanceof HopperBlockEntity) {
            return 0xFF7FA650;
        }
        return 0xFF30FF80;
    }
}
