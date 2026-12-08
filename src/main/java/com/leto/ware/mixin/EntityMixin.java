package com.leto.ware.mixin;

import com.leto.ware.modules.combat.HitBox;
import com.leto.ware.modules.misc.NameProtect;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityMixin {

    @Inject(method = "getBoundingBox", at = @At("RETURN"), cancellable = true, require = 1)
    private void leto$hitbox(CallbackInfoReturnable<Box> cir) {
        Entity entity = (Entity) (Object) this;
        Box box = cir.getReturnValue();
        if (box == null) {
            return;
        }
        cir.setReturnValue(HitBox.expand(entity, box));
    }

    /**
     * The label itself, not the box. Nametags, the tab list entry and the death
     * message all read getDisplayName, so rewriting it here covers the places
     * NameProtect used to advertise and never touch.
     */
    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true, require = 1)
    private void leto$displayName(CallbackInfoReturnable<Text> cir) {
        Entity entity = (Entity) (Object) this;
        Text original = cir.getReturnValue();
        if (original == null) {
            return;
        }
        Text replaced = NameProtect.replaceLabel(original, entity.getName().getString());
        if (replaced != original) {
            cir.setReturnValue(replaced);
        }
    }
}
