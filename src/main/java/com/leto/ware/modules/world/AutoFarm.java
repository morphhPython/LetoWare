package com.leto.ware.modules.world;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Blocks;
import com.leto.ware.util.Timer;
import net.minecraft.item.HoeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;

public class AutoFarm extends Module {

    private final NumberSetting range = number("Range", "Farm radius.", 4.0, 1.0, 8.0, 0.5);
    private final NumberSetting delay = number("Delay", "Ticks between actions.", 3, 0, 20, 1, "t");
    private final NumberSetting replantDelay = number("Replant delay", "Ticks before replanting.", 10, 1, 100, 1, "t");

    private final BoolSetting harvest = bool("Harvest", "Break mature crops.", true);
    private final BoolSetting replant = bool("Replant", "Replant with seeds.", true);
    private final BoolSetting till = bool("Till", "Hoe grass into farmland.", true);
    private final BoolSetting bones = bool("Bone meal", "Bonemeal crops.", false);

    private final Timer timer = new Timer();

    public AutoFarm() {
        super("AutoFarm", "Harvests and replants crops.", Category.WORLD);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null || !timer.passed(Timer.ticks(delay.value()))) {
            return;
        }
        int radius = (int) Math.ceil(range.value());
        BlockPos origin = mc.player.getBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    var state = mc.world.getBlockState(pos);
                    boolean crop = state.getBlock() instanceof net.minecraft.block.CropBlock
                            || state.isOf(net.minecraft.block.Blocks.NETHER_WART)
                            || state.isOf(net.minecraft.block.Blocks.CARROTS)
                            || state.isOf(net.minecraft.block.Blocks.POTATOES)
                            || state.isOf(net.minecraft.block.Blocks.BEETROOTS);
                    if (!crop) {
                        continue;
                    }
                    if (mc.player.squaredDistanceTo(net.minecraft.util.math.Vec3d.ofCenter(pos))
                            > range.value() * range.value()) {
                        continue;
                    }
                    boolean mature = state.getBlock() instanceof net.minecraft.block.CropBlock cropBlock
                            ? cropBlock.isMature(state) : true;
                    if (harvest.value() && mature) {
                        Blocks.breakBlock(pos, net.minecraft.util.math.Direction.UP);
                        timer.reset();
                        return;
                    }
                }
            }
        }
        if (till.value()) {
            ItemStack stack = mc.player.getMainHandStack();
            if (stack.getItem() instanceof HoeItem) {
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        BlockPos pos = origin.add(dx, 0, dz);
                        if (mc.world.getBlockState(pos).isOf(net.minecraft.block.Blocks.GRASS_BLOCK)
                                && mc.world.getBlockState(pos.up()).isAir()) {
                            mc.interactionManager.interactBlock(mc.player, net.minecraft.util.Hand.MAIN_HAND,
                                    new net.minecraft.util.hit.BlockHitResult(
                                            net.minecraft.util.math.Vec3d.ofCenter(pos).add(0, 0.5, 0),
                                            net.minecraft.util.math.Direction.UP, pos, false));
                            timer.reset();
                            return;
                        }
                    }
                }
            }
        }
    }
}
