package com.leto.ware.mixin;

import com.leto.ware.gui.LetoTitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla builds its title screen during startup; the client hands the player
 * its own menu instead. Done at the tail of init so the vanilla widgets are
 * fully constructed before the swap - no half-built screen is ever current.
 */
@Mixin(TitleScreen.class)
public class TitleScreenMixin {

    @Inject(method = "init", at = @At("TAIL"))
    private void leto$customMenu(CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return;
        }
        // setScreen during init would recurse if the target were a TitleScreen;
        // LetoTitleScreen is standalone, so the swap lands on a finished screen.
        client.setScreen(new LetoTitleScreen());
    }
}
