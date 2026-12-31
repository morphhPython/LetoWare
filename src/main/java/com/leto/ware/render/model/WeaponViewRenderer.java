package com.leto.ware.render.model;

import com.leto.ware.LetoWare;
import com.leto.ware.modules.render.AxeSkin;
import com.leto.ware.modules.render.BowSkin;
import com.leto.ware.modules.render.MaceSkin;
import com.leto.ware.modules.render.SpearSkin;
import com.leto.ware.modules.render.SwordSkin;
import com.leto.ware.util.SkinPack;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Vector3f;

/**
 * Draws the 3D first-person weapon viewmodels in place of vanilla flat item
 * sprites. HeldItemRendererMixin calls this at renderItem HEAD and cancels the
 * vanilla path when this returns true.
 *
 * <p>Animations are driven by the live player state: idle breathing/sway,
 * sprint cant, swing arc, bow draw bend and spear charge.
 */
public final class WeaponViewRenderer {

    private static final Identifier TEXTURE_ID = Identifier.of("letoware", "models/weapon_surface");
    private static boolean textureReady;

    private WeaponViewRenderer() {
    }

    /** Returns true when a 3D model was submitted and vanilla rendering should be skipped. */
    public static boolean render(LivingEntity entity, ItemStack stack, ItemDisplayContext context,
                                 MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
        if (stack == null || stack.isEmpty() || entity == null || matrices == null || queue == null) {
            return false;
        }
        if (context != ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                && context != ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
            return false;
        }
        LetoWare leto = LetoWare.get();
        if (leto == null) {
            return false;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        Identifier id = Registries.ITEM.getId(stack.getItem());
        String path = id.getPath();
        ModelMesh mesh = null;
        WeaponModels.Kind kind = null;
        boolean using = entity.isUsingItem();

        if (path.endsWith("_sword")) {
            SwordSkin module = leto.modules().get(SwordSkin.class);
            if (module != null && module.enabled() && module.setting().get() != SkinPack.Sword.NONE) {
                mesh = WeaponModels.knife(module.setting().get());
                kind = WeaponModels.Kind.KNIFE;
            }
        } else if (path.equals("bow")) {
            BowSkin module = leto.modules().get(BowSkin.class);
            if (module != null && module.enabled() && module.setting().get() != SkinPack.Bow.NONE) {
                float draw = 0f;
                if (using && entity.getActiveHand() != null && entity.getActiveHand().ordinal() >= 0
                        && entity.getMainHandStack() == stack) {
                    int max = Math.max(1, stack.getMaxUseTime(entity));
                    int left = entity.getItemUseTimeLeft();
                    draw = Math.max(0f, Math.min(1f, 1f - left / (float) max));
                }
                SkinPack.Bow style = module.setting().get();
                if (style == SkinPack.Bow.AWP || style == SkinPack.Bow.SCOUT) {
                    // AWP and SSG 08 are dedicated sniper rifle meshes, not
                    // recurve bows with a scope tube bolted on.
                    mesh = WeaponModels.sniper(style);
                    kind = WeaponModels.Kind.RIFLE;
                } else {
                    mesh = WeaponModels.bow(style, draw);
                    kind = WeaponModels.Kind.BOW;
                }
            }
        } else if (path.endsWith("_spear")) {
            SpearSkin module = leto.modules().get(SpearSkin.class);
            if (module != null && module.enabled() && module.setting().get() != SkinPack.Spear.NONE) {
                mesh = WeaponModels.spear(module.setting().get());
                kind = WeaponModels.Kind.SPEAR;
            }
        } else if (path.endsWith("_mace") || path.equals("mace")) {
            MaceSkin module = leto.modules().get(MaceSkin.class);
            if (module != null && module.enabled() && module.setting().get() != SkinPack.Mace.NONE) {
                mesh = WeaponModels.mace(module.setting().get());
                kind = WeaponModels.Kind.MACE;
            }
        } else if (path.endsWith("_axe")) {
            AxeSkin module = leto.modules().get(AxeSkin.class);
            if (module != null && module.enabled() && module.setting().get() != SkinPack.Axe.NONE) {
                mesh = WeaponModels.axe(module.setting().get());
                kind = WeaponModels.Kind.AXE;
            }
        }
        if (mesh == null || mesh.quadCount() == 0 || kind == null) {
            return false;
        }
        if (!ensureTexture(mc)) {
            return false;
        }

        float tickDelta = mc.getRenderTickCounter().getTickProgress(false);
        float swing = entity.getHandSwingProgress(tickDelta);
        float age = entity.age + tickDelta;
        float vx = (float) entity.getVelocity().x;
        float vz = (float) entity.getVelocity().z;
        float speed = (float) Math.min(1.0, Math.hypot(vx, vz) * 4.0);
        float draw = 0f;
        if (using && entity.isUsingItem()) {
            int max = Math.max(1, stack.getMaxUseTime(entity));
            int left = entity.getItemUseTimeLeft();
            draw = Math.max(0f, Math.min(1f, 1f - left / (float) max));
        }
        boolean off = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        float side = off ? -1f : 1f;

        matrices.push();
        // Idle bob/sway. Breathing is tiny; walking adds a broader figure-eight.
        float bob = (float) Math.sin(age * 0.55f) * 0.010f * (0.5f + speed * 0.8f);
        float sway = (float) Math.sin(age * 0.32f) * 0.012f;
        matrices.translate(sway * side, bob, 0f);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(
                (float) Math.sin(age * 0.28f) * 1.2f * speed * side));
        if (entity instanceof PlayerEntity player && player.isSprinting()) {
            matrices.translate(0.02f * side, -0.025f, 0f);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-10f * side));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(4f));
        }

        switch (kind) {
            case KNIFE -> {
                matrices.translate(-0.02f * side, 0.015f, -0.04f);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-12f * side));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((30f - swing * 55f) * side));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-92f - swing * 55f));
                float scale = 0.62f;
                matrices.scale(scale, scale, scale);
                // Swing drives a short slash arc across the screen.
                matrices.translate(-swing * 0.25f * side, swing * 0.10f, -swing * 0.35f);
            }
            case MACE, AXE -> {
                matrices.translate(-0.04f * side, 0.02f, -0.05f);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-15f * side));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((28f - swing * 50f) * side));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-88f - swing * 60f));
                float scale = kind == WeaponModels.Kind.MACE ? 0.58f : 0.60f;
                matrices.scale(scale, scale, scale);
                matrices.translate(-swing * 0.20f * side, swing * 0.06f, -swing * 0.30f);
            }
            case BOW -> {
                matrices.translate(-0.13f * side, -0.02f, -0.18f);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-14f * side));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((-8f + draw * 18f) * side));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-8f - draw * 6f));
                float scale = 0.72f;
                matrices.scale(scale, scale, scale);
                // The whole bow settles back as the string is drawn.
                matrices.translate(0f, 0.02f, draw * 0.10f);
            }
            case RIFLE -> {
                // Long axis is +Z (stock at -Z, muzzle at +Z). Turn it around
                // and sit it low-right so the player looks over the receiver
                // with the scope silhouette reading clearly on screen.
                matrices.translate(-0.28f * side, -0.19f, -0.40f);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((180f + 4f) * side));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((-8f + swing * 6f) * side));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-2f - swing * 12f
                        - (using ? draw * 4f : 0f)));
                float scale = 0.52f;
                matrices.scale(scale, scale, scale);
                // Swing kicks the rifle butt back and muzzle up briefly.
                matrices.translate(swing * 0.07f * side, swing * 0.05f, swing * 0.12f);
            }
            case SPEAR -> {
                matrices.translate(-0.10f * side, -0.04f, 0.02f);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(((float) Math.toDegrees(Math.PI) + 8f) * side));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((-22f + swing * 10f) * side));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(14f - draw * 12f + swing * 12f));
                float scale = 0.52f;
                matrices.scale(scale, scale, scale);
                matrices.translate(0f, 0f, -draw * 0.16f - swing * 0.18f);
            }
        }

        RenderLayer layer = RenderLayers.entityCutoutNoCull(TEXTURE_ID);
        ModelMesh finalMesh = mesh;
        queue.submitCustom(matrices, layer, (entry, vc) -> {
            for (ModelMesh.Quad q : finalMesh.quads()) {
                vertex(vc, entry, q.a, q.color, q.normal, light);
                vertex(vc, entry, q.b, q.color, q.normal, light);
                vertex(vc, entry, q.c, q.color, q.normal, light);
                vertex(vc, entry, q.d, q.color, q.normal, light);
            }
        });
        matrices.pop();
        return true;
    }

    private static void vertex(VertexConsumer vc, MatrixStack.Entry entry, Vector3f p,
                               int color, Vector3f normal, int light) {
        vc.vertex(entry, p.x, p.y, p.z)
                .color(color)
                .texture(0.5f, 0.5f)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(light)
                .normal(entry, normal.x, normal.y, normal.z);
    }

    private static boolean ensureTexture(MinecraftClient mc) {
        if (textureReady) {
            return true;
        }
        if (mc == null || mc.getTextureManager() == null) {
            return false;
        }
        try {
            NativeImage image = new NativeImage(16, 16, true);
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int streak = ((x * 7 + y * 13) & 15) < 4 ? 242 : 255;
                    int argb = 0xFF000000 | (streak << 16) | (streak << 8) | streak;
                    image.setColorArgb(x, y, argb);
                }
            }
            NativeImageBackedTexture texture = new NativeImageBackedTexture(
                    () -> "letoware weapon surface", image);
            // The NativeImageBackedTexture constructor already uploads; a second
            // upload() just re-sends the same pixels.
            mc.getTextureManager().registerTexture(TEXTURE_ID, texture);
            textureReady = true;
            return true;
        } catch (RuntimeException e) {
            LetoWare.LOG.warn("LetoWare 3D weapon texture failed", e);
            return false;
        }
    }
}
