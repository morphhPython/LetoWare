package com.leto.ware.mixin;

import com.leto.ware.modules.misc.NameProtect;
import com.leto.ware.util.WaypointManager;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.Text;

import java.util.Optional;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Chat post-processing.
 *
 * <p>Two jobs: the player's own name is masked for NameProtect, and a shared
 * waypoint token is imported. The token message itself is replaced with a short
 * confirmation, so a busy chat is not filled with the raw Base64 blob and the
 * sender's own line does not look like a corrupted message on a shared screen.
 */
@Mixin(ChatHud.class)
public class ChatHudMixin {

    @ModifyVariable(method = "addMessage(Lnet/minecraft/text/Text;)V", at = @At("HEAD"), argsOnly = true, require = 1)
    private Text leto$nameProtect(Text message) {
        return leto$import(message);
    }

    @ModifyVariable(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
            at = @At("HEAD"), argsOnly = true, require = 1)
    private Text leto$nameProtectSigned(Text message) {
        return leto$import(message);
    }

    /**
     * Imports a waypoint token and returns a readable line.
     *
     * Import is idempotent: the same token pasted twice just replaces the same
     * shared point, so the double call through both addMessage overloads is
     * harmless.
     */
    private static Text leto$import(Text message) {
        Text protectedText = NameProtect.replaceText(message);
        if (protectedText == null) {
            return message;
        }
        Optional<WaypointManager.Waypoint> decoded = WaypointManager.decode(protectedText.getString());
        if (decoded.isEmpty()) {
            return protectedText;
        }
        WaypointManager.Waypoint point = decoded.get();
        WaypointManager.putShared(point.name(), point.pos(), point.dimension());
        return Text.literal("LetoWare ")
                .formatted(net.minecraft.util.Formatting.GREEN)
                .append(Text.literal("| ").formatted(net.minecraft.util.Formatting.DARK_GRAY))
                .append(Text.literal(String.format("waypoint %s imported  %.0f %.0f %.0f",
                        point.name(), point.pos().x, point.pos().y, point.pos().z))
                        .formatted(net.minecraft.util.Formatting.GRAY));
    }
}
