package com.leto.ware.mixin;

import net.minecraft.client.input.Input;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Writes the movement vector that the movement code actually consumes.
 *
 * The vector is computed inside {@code Input.tick()} and has no setter; without
 * this accessor a module can only rewrite the key flags, and the already-built
 * vector would still be used for the tick that matters.
 */
@Mixin(Input.class)
public interface InputAccessor {

    @Accessor("movementVector")
    void leto$setMovementVector(Vec2f vector);

    @Accessor("movementVector")
    Vec2f leto$getMovementVector();
}
