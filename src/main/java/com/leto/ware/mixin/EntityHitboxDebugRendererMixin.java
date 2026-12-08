package com.leto.ware.mixin;

import com.leto.ware.modules.combat.HitBox;
import net.minecraft.client.render.debug.EntityHitboxDebugRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * F3+B draws from {@code EntityHitboxDebugRenderer.drawHitbox}, which reads the
 * bounding box through a call - not through the cursor of the box that the
 * reach code uses. Redirecting that one call is what makes the scale setting
 * visible on screen; without it the debug renderer kept drawing the vanilla box
 * even when the entity's real client-side box had been expanded.
 *
 * The box is rebuilt from the entity dimensions instead of the current box so
 * that it cannot be scaled twice when both hooks are active.
 */
@Mixin(EntityHitboxDebugRenderer.class)
public class EntityHitboxDebugRendererMixin {

    @Redirect(
            method = "drawHitbox",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/entity/Entity;getBoundingBox()Lnet/minecraft/util/math/Box;"),
            require = 1)
    private Box leto$scaledHitbox(Entity entity) {
        return HitBox.debugBox(entity);
    }
}
