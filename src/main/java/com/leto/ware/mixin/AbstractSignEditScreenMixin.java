package com.leto.ware.mixin;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Module;
import com.leto.ware.modules.misc.AutoSign;
import net.minecraft.block.entity.SignText;
import net.minecraft.client.gui.screen.ingame.AbstractSignEditScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * AutoSign hook.
 *
 * <p>{@code init} is the point where the screen has built its message array and
 * the block entity is bound, but nothing has been drawn or sent yet. Writing
 * both the array and the SignText there means the preview and the
 * {@code UpdateSignC2SPacket} sent from {@code removed()} carry the same lines.
 */
@Mixin(AbstractSignEditScreen.class)
public class AbstractSignEditScreenMixin {

    @Shadow
    @Final
    private String[] messages;

    @Shadow
    private SignText text;

    @Inject(method = "init", at = @At("TAIL"), require = 1)
    private void leto$autoSign(CallbackInfo ci) {
        if (LetoWare.get() == null) {
            return;
        }
        Module module = LetoWare.get().modules().get(AutoSign.class);
        if (!(module instanceof AutoSign autoSign) || !autoSign.enabled()) {
            return;
        }
        if (!autoSign.fill(messages)) {
            return;
        }
        for (int row = 0; row < messages.length; row++) {
            text = text.withMessage(row, Text.literal(messages[row] == null ? "" : messages[row]));
        }
    }
}
