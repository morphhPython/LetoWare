package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Blocks;
import com.leto.ware.util.Packets;
import com.leto.ware.util.Timer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

public class Scaffold extends Module {

    private final NumberSetting delay = number("Delay", "Ticks between placements.", 1, 0, 10, 1, "t");
    private final NumberSetting range = number("Range", "Placement reach.", 4.5, 2.0, 6.0, 0.05);
    private final NumberSetting towerBoost = number("Tower boost", "Vertical boost while jumping.", 0.0, 0.0, 0.5, 0.01);

    private final BoolSetting tower = bool("Tower", "Place blocks upward while holding jump.", true);
    private final BoolSetting rotate = bool("Rotate", "Send rotations.", true);
    private final BoolSetting keepY = bool("Keep Y", "Snap the Y position while towering.", true);
    private final BoolSetting swing = bool("Swing", "Swing on placement.", true);
    private final BoolSetting digBypass = bool("Bridge packet",
            "Send the FunTime/Grim START_DESTROY_BLOCK packet on the feet block while bridging.", true);

    private final Timer timer = new Timer();

    public Scaffold() {
        super("Scaffold", "Places blocks under your feet automatically.", Category.MOVEMENT);
    }

    @Override
    public void onEnable() {
        timer.reset();
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            return;
        }
        int slot = Blocks.findBlockSlot();
        if (slot == -1) {
            return;
        }
        if (!timer.passed(Timer.ticks(delay.value()))) {
            return;
        }

        BlockPos below = mc.player.getBlockPos().down();
        if (Blocks.isReplaceable(below)) {
            Blocks.swapTo(slot);
            Vec3d hit = Vec3d.ofCenter(below.down()).add(0, 0.5, 0);
            if (mc.player.getEyePos().squaredDistanceTo(hit) <= range.value() * range.value()) {
                if (rotate.value()) {
                    float[] angles = com.leto.ware.util.Rotations.toVec(mc.player.getEyePos(), hit);
                    Packets.sendLook(angles[0], angles[1], mc.player.isOnGround());
                }
                Blocks.place(below.down(), Direction.UP, hit, false);
                if (swing.value()) {
                    mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
                }
                if (digBypass.value() && mc.player.isOnGround()
                        && mc.player.input.playerInput.forward()) {
                    Packets.send(new net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket(
                            net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action.START_DESTROY_BLOCK,
                            mc.player.getBlockPos(), Direction.UP));
                }
                timer.reset();
            }
        }

        if (tower.value() && mc.options.jumpKey.isPressed() && !mc.player.isTouchingWater()) {
            if (keepY.value() && mc.player.getVelocity().y > 0) {
                mc.player.setVelocity(mc.player.getVelocity().x, towerBoost.value(), mc.player.getVelocity().z);
            }
        }
    }
}
