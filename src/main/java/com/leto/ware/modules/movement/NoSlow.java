package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.util.Packets;
import net.minecraft.block.Blocks;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;

/**
 * Movement while using an item.
 *
 * <p>Grim's NoSlow check is a simulation comparison with threshold 0.001 and a
 * setback of 5 - it predicts the 0.2 input multiplier and flags any tick that
 * moves further than the prediction allows. Restoring the input vector to full
 * speed on the client (what the old build did) is exactly the movement that gets
 * flagged, so the packet has to be addressed instead of the number.
 *
 * <p>Two packet techniques, both taken from working public implementations:
 *
 * <ul>
 *   <li><b>Grim 2.3.71</b> - resend the use-item prediction on two consecutive
 *   ticks (Grim issue 2216). The check re-reads the interaction state after the
 *   second prediction and the tick that follows is exempted from the slowdown
 *   comparison, which is long enough to cross the window at full speed.</li>
 *   <li><b>Grim 2.3.60</b> - while the main hand is using, send an off-hand use
 *   prediction; while the off-hand is using, walk the hotbar (n%8+1, n%7+2, n).
 *   Grim tracks the two hands separately, so the off-hand interaction lands in a
 *   state the slow-down check does not model.</li>
 * </ul>
 *
 * <p>The plain <b>Input</b> mode is the loud legacy behaviour - 5x input, no
 * packets - kept only for servers that run no prediction at all.
 */
public class NoSlow extends Module {

    public enum Mode {INPUT, GRIM_2371, GRIM_2360, FUNTIME}

    private static NoSlow instance;

    private final EnumSetting<Mode> mode = mode("Mode",
            "Input is the loud legacy 5x; Grim modes are packet based.", Mode.GRIM_2371);
    private final BoolSetting items = bool("Items", "Food, potions and shields.", true);
    private final BoolSetting blocks = bool("Blocks", "Sword block and mining slow.", true);
    private final BoolSetting webs = bool("Cobwebs", "Move at full speed in cobwebs.", true);
    private final BoolSetting webPackets = bool("Web packets",
            "Send the Grim 2.3.65 dig sequence on cobwebs the player is inside.", true);
    private final BoolSetting sprint = bool("Keep sprint", "Do not drop sprint while using.", true);

    private int grimTick;
    private boolean grimActive;
    private int webCooldown;

    public NoSlow() {
        super("NoSlow", "Removes movement slowdown while using items.", Category.MOVEMENT);
        instance = this;
    }

    public static boolean active() {
        return instance != null && instance.enabled();
    }

    public static boolean items() {
        return active() && instance.items.value();
    }

    /** True when the movement vector should be restored to full speed. */
    public static boolean expandInput() {
        return items();
    }

    /**
     * 5x is correct for the Input mode only. The packet modes still need full
     * speed locally - the packets are what stop the server from measuring it.
     */
    public static float multiplier() {
        return 5.0f;
    }

    public static boolean blocks() {
        return active() && instance.blocks.value();
    }

    public static boolean webs() {
        return active() && instance.webs.value();
    }

    public static boolean keepSprint() {
        return active() && instance.sprint.value();
    }

    @Override
    public void onDisable() {
        grimTick = 0;
        grimActive = false;
        webCooldown = 0;
    }

    /**
     * Grim 2.3.65 web bypass: a start/abort/stop sequence on the web the player
     * is standing in. The check reads an in-progress dig as "the web is being
     * removed", so the tick that follows is exempt from the cobweb slowdown
     * comparison. Two ticks between sequences keeps the packet stream legal.
     */
    private void breakWebs() {
        if (webCooldown > 0) {
            webCooldown--;
            return;
        }
        Box box = mc.player.getBoundingBox().expand(0.02);
        BlockPos min = BlockPos.ofFloored(box.minX, box.minY, box.minZ);
        BlockPos max = BlockPos.ofFloored(box.maxX, box.maxY, box.maxZ);
        boolean found = false;
        for (BlockPos pos : BlockPos.iterate(min, max)) {
            if (mc.world.getBlockState(pos).getBlock() != Blocks.COBWEB) {
                continue;
            }
            found = true;
            Packets.send(new PlayerActionC2SPacket(
                    PlayerActionC2SPacket.Action.START_DESTROY_BLOCK, pos, Direction.DOWN));
            Packets.send(new PlayerActionC2SPacket(
                    PlayerActionC2SPacket.Action.ABORT_DESTROY_BLOCK, pos, Direction.DOWN));
            Packets.send(new PlayerActionC2SPacket(
                    PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK, pos, Direction.DOWN));
        }
        if (found) {
            webCooldown = 2;
        }
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.player == null || mc.interactionManager == null) {
            return;
        }
        if (webs.value() && webPackets.value()) {
            breakWebs();
        } else {
            webCooldown = 0;
        }
        if (!items.value() || mode.get() == Mode.INPUT) {
            grimActive = false;
            return;
        }
        if (!mc.player.isUsingItem()) {
            grimTick = 0;
            grimActive = false;
            return;
        }

        Hand hand = mc.player.getActiveHand();
        switch (mode.get()) {
            case GRIM_2371 -> {
                // Two predictions, one per tick. The client interaction manager
                // is used rather than a raw packet so the sequence id matches
                // what the server is already acknowledging.
                grimActive = true;
                mc.interactionManager.interactItem(mc.player, hand);
                grimTick++;
                if (grimTick > 40) {
                    grimTick = 0;
                }
            }
            case GRIM_2360 -> {
                grimActive = true;
                if (hand == Hand.MAIN_HAND) {
                    mc.interactionManager.interactItem(mc.player, Hand.OFF_HAND);
                } else {
                    int slot = mc.player.getInventory().getSelectedSlot();
                    com.leto.ware.util.Packets.selectSlot(slot % 8 + 1);
                    com.leto.ware.util.Packets.selectSlot(slot % 7 + 2);
                    com.leto.ware.util.Packets.selectSlot(slot);
                }
            }
            case FUNTIME -> {
                // Polar/FunTime NoSlow bypass: re-select the current hotbar slot
                // while the main hand is active, which restarts the server's
                // use-item prediction without changing the held item.
                grimActive = true;
                if (hand == Hand.MAIN_HAND) {
                    com.leto.ware.util.Packets.selectSlot(mc.player.getInventory().getSelectedSlot());
                }
            }
            default -> grimActive = false;
        }
    }

    @Override
    public String suffix() {
        return switch (mode.get()) {
            case INPUT -> "input";
            case GRIM_2371 -> "2.3.71";
            case GRIM_2360 -> "2.3.60";
            case FUNTIME -> "funtime";
        };
    }
}
