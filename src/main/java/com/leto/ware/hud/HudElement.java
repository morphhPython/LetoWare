package com.leto.ware.hud;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;

/**
 * A HUD widget is a module: same bind system, same settings list, but its
 * onRender2D runs every frame and HudEditor drives its position.
 */
public abstract class HudElement extends Module {

    private float x;
    private float y;
    private final NumberSetting scale = number("Scale", "Widget scale.", 1.0, 0.5, 2.0, 0.05, "x");

    protected HudElement(String name, String description, float x, float y) {
        super(name, description, Category.HUD);
        this.x = x;
        this.y = y;
    }

    public float x() {
        return x;
    }

    public float y() {
        return y;
    }

    public void setX(float x) {
        this.x = Math.max(0f, Math.min(1f, x));
    }

    public void setY(float y) {
        this.y = Math.max(0f, Math.min(1f, y));
    }

    public NumberSetting scaleSetting() {
        return scale;
    }

    public float scale() {
        return scale.floatValue();
    }

    /** Unscaled size in GUI pixels; the editor uses it for the drag box. */
    public abstract float width(DrawContext ctx);

    public abstract float height(DrawContext ctx);

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!enabled()) {
            return;
        }
        float screenW = ctx.getScaledWindowWidth();
        float screenH = ctx.getScaledWindowHeight();
        float px = x * screenW;
        float py = y * screenH;

        var matrices = ctx.getMatrices();
        matrices.pushMatrix();
        matrices.translate(px, py);
        matrices.scale(scale(), scale());
        draw(ctx, tickDelta);
        matrices.popMatrix();
    }

    public abstract void draw(DrawContext ctx, float tickDelta);
}
