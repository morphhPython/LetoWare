package com.leto.ware.modules.render;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.theme.Palette;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

/**
 * Highlights the block the crosshair is on. Uses the same world-space line
 * batch as the ESP modules, so the outline sits exactly on the block faces
 * under any FOV (the projection is captured from the real render pass).
 */
public class BlockOutline extends Module {

    public enum Style {
        Outline("outline"),
        Fill("fill"),
        Both("both");

        private final String label;

        Style(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final EnumSetting<Style> style = mode("Style", "Outline, fill or both.", Style.Both);
    private final NumberSetting expand = number("Expand", "Grow the outline off the block faces.", 0.004, 0.0, 0.05, 0.001);
    private final NumberSetting fillAlpha = number("Fill alpha", "Opacity of the face fill.", 45, 0, 160, 5, "%");
    private final BoolSetting theme = bool("Theme", "Use the theme accent colour.", true);
    private final ColorSetting color = new ColorSetting("Custom color", "Colour when Theme is off.", 0xFFFFFFFF)
            .<ColorSetting>visibleIf(() -> !theme.value());

    public BlockOutline() {
        super("BlockOutline", "Draws an outline around the block under the crosshair.", Category.RENDER);
        settings.add(color);
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame() || mc.player == null || mc.world == null) {
            return;
        }
        if (!(mc.crosshairTarget instanceof BlockHitResult hit)) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        if (mc.world.getBlockState(pos).isAir()) {
            return;
        }
        int accent = theme.value() ? LetoWare.get().themes().current().accent() : color.argb();
        Box box = new Box(pos).expand(expand.value());
        Style mode = style.get();
        if (mode == Style.Outline) {
            Render3D.box(box, accent);
        } else if (mode == Style.Fill) {
            Render3D.filledBox(box, withAlpha(accent, fillAlpha.value()));
        } else {
            Render3D.boxFilled(box, withAlpha(accent, fillAlpha.value()), accent);
        }
    }

    private static int withAlpha(int argb, double percent) {
        int alpha = (int) Math.round(Math.max(0, Math.min(255, percent * 2.55)));
        return (argb & 0x00FFFFFF) | (alpha << 24);
    }

    @Override
    public String suffix() {
        return style.displayValue();
    }
}
