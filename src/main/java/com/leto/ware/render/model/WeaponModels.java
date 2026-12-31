package com.leto.ware.render.model;

import com.leto.ware.util.SkinPack;
import org.joml.Vector3f;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hand-built 3D item models: CS:GO-style knives, recurve bows with a live
 * draw pose, polearms/spears, maces and axes. Meshes are built once and
 * cached; animated variants (bow draw) are keyed by a quantised pull stage.
 */
public final class WeaponModels {

    public enum Kind {KNIFE, BOW, SPEAR, MACE, AXE}

    // Metals and materials.
    private static final int STEEL = 0xFFCBD4DE;
    private static final int EDGE = 0xFFF4F8FC;
    private static final int DARK_STEEL = 0xFF3B424C;
    private static final int GOLD = 0xFFD9AE45;
    private static final int GOLD_LIGHT = 0xFFF6D97C;
    private static final int RUBY = 0xFFC9303F;
    private static final int AMETHYST = 0xFF9A65F0;
    private static final int OBSIDIAN = 0xFF1D1828;
    private static final int RUBBER = 0xFF1B1E24;
    private static final int LEATHER = 0xFF5B3B22;
    private static final int WOOD = 0xFF8A5A2E;
    private static final int WOOD_LIGHT = 0xFFB07D45;
    private static final int OLIVE = 0xFF4B5D3A;
    private static final int STRING = 0xFFCFC7B4;
    private static final int CYAN = 0xFF57D7EA;
    private static final int VIOLET = 0xFF7B4BD6;
    private static final int CRYSTAL = 0xFF8FD4FF;

    private static final Map<String, ModelMesh> CACHE = new ConcurrentHashMap<>();

    private WeaponModels() {
    }

    public static ModelMesh knife(SkinPack.Sword style) {
        return CACHE.computeIfAbsent("knife:" + style, k -> buildKnife(style));
    }

    public static ModelMesh bow(SkinPack.Bow style, float draw) {
        int stage = Math.max(0, Math.min(8, Math.round(draw * 8f)));
        return CACHE.computeIfAbsent("bow:" + style + ":" + stage, k -> buildBow(style, stage / 8f));
    }

    public static ModelMesh spear(SkinPack.Spear style) {
        return CACHE.computeIfAbsent("spear:" + style, k -> buildSpear(style));
    }

    public static ModelMesh mace(SkinPack.Mace style) {
        return CACHE.computeIfAbsent("mace:" + style, k -> buildMace(style));
    }

    public static ModelMesh axe(SkinPack.Axe style) {
        return CACHE.computeIfAbsent("axe:" + style, k -> buildAxe(style));
    }

    // ------------------------------------------------------------------ knives

    private static final class KnifeSpec {
        float bladeLen = 0.86f;
        float bladeWidth = 0.052f;
        float bladeThick = 0.018f;
        float curve = 0f;
        float belly = 0f;
        float handleLen = 0.30f;
        float handleWidth = 0.044f;
        float handleThick = 0.036f;
        float guardWidth = 0.150f;
        float guardThick = 0.046f;
        int bladeColor = STEEL;
        int edgeColor = EDGE;
        int handleColor = RUBBER;
        int wrapColor = DARK_STEEL;
        int guardColor = DARK_STEEL;
        int accent = GOLD;
        int handleStyle = 0; // 0 wrapped, 1 butterfly twin, 2 skeleton, 3 bare, 4 ring pommel
        boolean serrated = false;
        boolean clipPoint = false;
        boolean doubleEdge = false;
        boolean ring = false;
        float tipDrop = 0f;
    }

    private static ModelMesh buildKnife(SkinPack.Sword style) {
        KnifeSpec k = new KnifeSpec();
        switch (style) {
            case KARAMBIT -> {
                k.bladeLen = 0.56f; k.bladeWidth = 0.048f; k.curve = 0.26f; k.belly = 0.12f;
                k.handleLen = 0.28f; k.guardWidth = 0.10f; k.handleStyle = 4; k.ring = true;
                k.bladeColor = 0xFFC7D0D9; k.accent = GOLD; k.handleColor = GOLD; k.wrapColor = 0xFF6B5120;
            }
            case M9 -> {
                k.bladeLen = 1.16f; k.bladeWidth = 0.070f; k.handleLen = 0.34f;
                k.serrated = true; k.guardWidth = 0.19f; k.accent = 0xFF7C838C;
            }
            case BUTTERFLY -> {
                k.bladeLen = 0.78f; k.bladeWidth = 0.056f; k.handleLen = 0.32f;
                k.handleStyle = 1; k.guardWidth = 0.07f; k.guardThick = 0.03f;
                k.handleColor = 0xFF6E3FA8; k.wrapColor = 0xFF3A1E5C; k.accent = 0xFFB98CFF;
            }
            case TALON -> {
                k.bladeLen = 0.72f; k.bladeWidth = 0.052f; k.curve = 0.30f; k.belly = 0.16f;
                k.handleLen = 0.30f; k.handleStyle = 4; k.ring = true;
                k.bladeColor = 0xFFD9523C; k.edgeColor = 0xFFFFB39E; k.accent = 0xFFFF7A5C;
                k.handleColor = 0xFF241A19; k.guardColor = 0xFF7A3A2E;
            }
            case FLIP -> {
                k.bladeLen = 0.60f; k.bladeWidth = 0.065f; k.handleLen = 0.26f;
                k.bladeColor = 0xFF6FA8D9; k.edgeColor = 0xFFD6ECFF; k.accent = 0xFF9EC6E4;
            }
            case BOWIE -> {
                k.bladeLen = 1.02f; k.bladeWidth = 0.085f; k.clipPoint = true; k.handleLen = 0.34f;
                k.handleColor = 0xFF7A4A22; k.wrapColor = 0xFF4A2B12; k.guardColor = 0xFFA86A32;
            }
            case KATANA -> {
                k.bladeLen = 1.72f; k.bladeWidth = 0.040f; k.bladeThick = 0.014f; k.handleLen = 0.46f;
                k.guardWidth = 0.17f; k.guardThick = 0.025f; k.handleColor = 0xFF1B1E22;
                k.wrapColor = 0xFF0C0E10; k.accent = 0xFF7FA0C8;
            }
            case CLEAVER -> {
                k.bladeLen = 0.72f; k.bladeWidth = 0.125f; k.bladeThick = 0.016f; k.handleLen = 0.30f;
                k.guardWidth = 0.09f; k.handleColor = 0xFF5B3A20; k.accent = 0xFF8C6238;
            }
            case DAGGER -> {
                k.bladeLen = 0.50f; k.bladeWidth = 0.042f; k.doubleEdge = true; k.handleLen = 0.24f;
                k.handleColor = 0xFF33202A; k.wrapColor = 0xFF171016; k.accent = 0xFF9A5C86;
            }
            case KUKRI -> {
                k.bladeLen = 0.78f; k.bladeWidth = 0.085f; k.belly = 0.18f; k.curve = 0.10f;
                k.handleLen = 0.30f; k.bladeColor = 0xFFD8C9A8; k.edgeColor = 0xFFFFF6E2;
                k.handleColor = 0xFF3F2E1C; k.accent = 0xFFB79A62;
            }
            case SCYTHE -> {
                k.bladeLen = 1.55f; k.bladeWidth = 0.045f; k.curve = 0.75f; k.belly = 0.40f;
                k.handleLen = 0.70f; k.handleWidth = 0.035f; k.handleThick = 0.032f;
                k.bladeColor = 0xFF9B7BD6; k.edgeColor = 0xFFE9D8FF; k.guardColor = 0xFFCA9CFF;
                k.handleColor = 0xFF1B1424; k.accent = 0xFFCA9CFF;
            }
            case CLAYMORE -> {
                k.bladeLen = 1.38f; k.bladeWidth = 0.070f; k.doubleEdge = true; k.handleLen = 0.42f;
                k.guardWidth = 0.26f; k.guardColor = 0xFFB4C0D0; k.handleColor = 0xFF2A3240;
            }
            case HUNTSMAN -> {
                k.bladeLen = 0.86f; k.bladeWidth = 0.070f; k.clipPoint = true; k.serrated = true;
                k.handleLen = 0.32f; k.handleColor = 0xFF3C342C; k.accent = 0xFFB8A68E;
            }
            case GUT -> {
                k.bladeLen = 0.78f; k.bladeWidth = 0.095f; k.belly = 0.14f; k.clipPoint = true;
                k.handleLen = 0.30f; k.handleColor = 0xFF1F2A22; k.accent = 0xFF88A890;
            }
            case FALCHION -> {
                k.bladeLen = 0.92f; k.bladeWidth = 0.082f; k.belly = 0.22f; k.curve = 0.12f;
                k.clipPoint = true; k.handleLen = 0.34f; k.handleColor = 0xFF3A2F24;
            }
            case STILETTO -> {
                k.bladeLen = 0.82f; k.bladeWidth = 0.024f; k.bladeThick = 0.012f; k.doubleEdge = true;
                k.handleLen = 0.30f; k.handleWidth = 0.030f; k.handleThick = 0.030f;
                k.handleColor = 0xFF23262B; k.accent = 0xFF8A94A0;
            }
            case SKELETON -> {
                k.bladeLen = 0.70f; k.bladeWidth = 0.050f; k.handleLen = 0.30f;
                k.handleStyle = 2; k.handleColor = 0xFF2B2E33; k.accent = 0xFFA4AFBC;
            }
            case CLASSIC -> {
                k.bladeLen = 0.80f; k.bladeWidth = 0.055f; k.handleLen = 0.28f;
                k.handleColor = 0xFF3D3A36; k.accent = 0xFFC9C0B2;
            }
            case URSUS -> {
                k.bladeLen = 0.78f; k.bladeWidth = 0.088f; k.belly = 0.16f; k.clipPoint = true;
                k.handleLen = 0.32f; k.handleWidth = 0.052f; k.handleColor = 0xFF3B2B20;
                k.accent = 0xFFD0B080;
            }
            case NOMAD -> {
                k.bladeLen = 0.84f; k.bladeWidth = 0.070f; k.belly = 0.12f; k.clipPoint = true;
                k.handleLen = 0.32f; k.handleColor = 0xFF2D3A33; k.accent = 0xFFA7B8A0;
            }
            case PARACORD -> {
                k.bladeLen = 0.76f; k.bladeWidth = 0.054f; k.handleLen = 0.30f;
                k.handleColor = 0xFF4F5A3A; k.wrapColor = 0xFF2A301E; k.accent = 0xFFB6C48A;
            }
            case SURVIVAL -> {
                k.bladeLen = 0.74f; k.bladeWidth = 0.070f; k.doubleEdge = true; k.serrated = true;
                k.handleLen = 0.28f; k.handleColor = 0xFF3A3128; k.accent = 0xFFD6C29E;
            }
            default -> {
                // NONE/CUSTOM still get the default solid model rather than nothing.
            }
        }
        return assembleKnife(k);
    }

    private static ModelMesh assembleKnife(KnifeSpec k) {
        ModelMesh.Builder b = ModelMesh.builder();
        float x0 = -k.handleWidth, x1 = k.handleWidth;
        float y0 = -k.handleThick, y1 = k.handleThick;
        float hStart = -k.handleLen;

        // Handle core.
        if (k.handleStyle == 1) {
            // Butterfly: two split handles, slightly splayed.
            for (int side = -1; side <= 1; side += 2) {
                b.box(side > 0 ? 0.008f : -0.052f, y0, hStart, side > 0 ? 0.052f : -0.008f, y1, -0.04f,
                        k.handleColor);
                b.box(side > 0 ? 0.010f : -0.050f, y0 - 0.004f, -0.04f, side > 0 ? 0.050f : -0.010f,
                        y1 + 0.004f, -0.015f, k.wrapColor);
                for (int i = 0; i < 4; i++) {
                    float z = hStart + 0.06f + i * 0.06f;
                    b.boxCentered(side * 0.028f, 0f, z, 0.036f, 0.010f, 0.018f, k.accent);
                }
            }
            // Pivot pins.
            b.ringZ(0f, 0f, -0.02f, 0.024f, 0.010f, k.accent, 8);
        } else if (k.handleStyle == 2) {
            // Skeleton: outer rails with cut-out holes and pins.
            b.box(x0, y0, hStart, x1, y0 + 0.014f, 0f, k.handleColor);
            b.box(x0, y1 - 0.014f, hStart, x1, y1, 0f, k.handleColor);
            for (int i = 0; i < 3; i++) {
                float z = hStart + 0.03f + i * 0.085f;
                b.box(x0, y0, z, x1, y1, z + 0.032f, k.handleColor);
            }
            b.boxCentered(0f, 0f, hStart + 0.08f, 0.020f, 0.050f, 0.016f, k.accent);
            b.boxCentered(0f, 0f, hStart + 0.17f, 0.020f, 0.050f, 0.016f, k.accent);
        } else {
            b.box(x0, y0, hStart, x1, y1, 0f, k.handleColor);
            // Grip wrap rings along the handle.
            int rings = Math.max(4, Math.round(k.handleLen / 0.032f));
            for (int i = 0; i < rings; i++) {
                float z = hStart + 0.02f + i * (k.handleLen - 0.03f) / rings;
                b.ringZ(0f, 0f, z, Math.max(k.handleWidth, k.handleThick) + 0.006f, 0.012f,
                        i % 2 == 0 ? k.wrapColor : k.handleColor, 8);
            }
            // Pommel.
            b.box(x0 - 0.008f, y0 - 0.008f, hStart - 0.035f, x1 + 0.008f, y1 + 0.008f, hStart,
                    k.accent);
        }

        if (k.handleStyle == 4 || k.ring) {
            // Finger ring at the pommel, in the XY plane.
            b.ringZ(0f, 0f, hStart - 0.065f, 0.052f, 0.014f, k.accent, 12);
        }

        // Guard.
        float gw = k.guardWidth * 0.5f;
        float gt = k.guardThick * 0.5f;
        if (k.guardWidth > 0.08f) {
            b.box(-gw, -gt, -0.012f, gw, gt, 0.018f, k.guardColor);
            b.box(-gw * 0.35f, -gt - 0.008f, -0.028f, gw * 0.35f, gt + 0.008f, 0.026f, k.accent);
        } else {
            b.box(-0.032f, y0 * 0.8f, -0.024f, 0.032f, y1 * 0.8f, 0.012f, k.guardColor);
        }

        // Blade profile along +Z. Width tapers toward the tip, with optional
        // belly (recurve width in the middle) and curve (swept point).
        int sections = 12;
        float[][] stations = new float[sections + 1][];
        for (int i = 0; i <= sections; i++) {
            float t = i / (float) sections;
            float z = 0.02f + t * k.bladeLen;
            float w;
            if (k.doubleEdge) {
                w = k.bladeWidth * (t < 0.72f ? 1.0f : Math.max(0.02f, 1.0f - (t - 0.72f) / 0.28f));
            } else {
                // Single edge: spine stays straight, belly pushes the cutting edge.
                float base = k.bladeWidth;
                if (t > 0.66f) {
                    base *= Math.max(0.015f, 1.0f - (t - 0.66f) / 0.34f);
                }
                if (k.clipPoint && t > 0.55f) {
                    base *= Math.max(0.15f, 1.0f - (t - 0.55f) * 0.9f);
                }
                w = base;
            }
            if (k.belly > 0f) {
                w += k.belly * (float) Math.sin(Math.PI * Math.min(1.0, t * 1.15f)) * 0.30f;
            }
            float thick = k.bladeThick * (t > 0.82f ? Math.max(0.12f, 1.0f - (t - 0.82f) / 0.18f * 0.9f) : 1.0f);
            float cx = k.curve * t * t;
            float cy = k.tipDrop * t * t;
            stations[i] = new float[]{z, Math.max(0.002f, w), Math.max(0.002f, thick), cx, cy};
        }
        b.sweep(stations, k.bladeColor);

        // Bright cutting edge strip (thin, along the lower edge) gives the metal
        // read that a single flat colour loses at arm's length.
        float[][] edgeStations = new float[sections + 1][];
        for (int i = 0; i <= sections; i++) {
            float[] s = stations[i];
            float t = i / (float) sections;
            float w = s[1];
            edgeStations[i] = new float[]{s[0] + 0.001f, Math.max(0.0015f, w * 0.24f),
                    Math.max(0.0012f, s[2] * 0.55f), s[3], s[4] - w * 0.80f};
        }
        b.sweep(edgeStations, k.edgeColor);

        if (k.serrated) {
            int teeth = 7;
            for (int i = 0; i < teeth; i++) {
                float z = 0.10f + i * k.bladeLen * 0.065f;
                b.box(-k.bladeWidth - 0.010f, -k.bladeThick * 0.35f, z,
                        -k.bladeWidth + 0.010f, k.bladeThick * 0.35f, z + 0.028f, k.edgeColor);
            }
        }
        if (k.bladeColor != STEEL && k.bladeColor != GOLD) {
            b.boxCentered(0f, k.bladeThick + 0.004f, 0.10f, 0.030f, 0.008f, 0.06f, k.accent);
        }
        return b.build();
    }

    // ------------------------------------------------------------------ bows

    private static int bowWood(SkinPack.Bow style) {
        return switch (style) {
            case AWP -> OLIVE;
            case SCOUT -> 0xFF9C7B4F;
            case LONGBOW -> 0xFF7A5A30;
            case RECURVE -> 0xFF3A3E46;
            case SHORTBOW -> 0xFF8A5A2E;
            default -> WOOD;
        };
    }

    private static ModelMesh buildBow(SkinPack.Bow style, float draw) {
        ModelMesh.Builder b = ModelMesh.builder();
        int wood = bowWood(style);
        int light = ModelMesh.Builder.shade(wood, 1.25f);
        int grip = switch (style) {
            case AWP -> 0xFF2A3020;
            case SCOUT -> 0xFF5C4527;
            case RECURVE -> 0xFF1B1E22;
            default -> 0xFF3E2A18;
        };
        boolean longbow = style == SkinPack.Bow.LONGBOW;
        boolean shortbow = style == SkinPack.Bow.SHORTBOW;
        float span = longbow ? 0.86f : shortbow ? 0.52f : 0.70f;
        float bend = longbow ? 0.10f : shortbow ? 0.16f : 0.20f;
        int limbs = longbow ? 14 : 10;
        int limbColor = style == SkinPack.Bow.RECURVE ? 0xFF262A30 : wood;

        // Riser / grip: vertical along Y at z = 0.
        float riserH = longbow ? 0.32f : 0.26f;
        b.box(-0.045f, -riserH * 0.5f, -0.035f, 0.045f, riserH * 0.5f, 0.060f, grip);
        b.box(-0.050f, -0.035f, -0.010f, 0.050f, 0.035f, 0.085f, light);
        // Arrow shelf.
        b.box(0.030f, -0.020f, 0.0f, 0.075f, 0.020f, 0.095f, limbColor);

        Vector3f prev = null;
        float[] tip = new float[3];
        for (int sign = -1; sign <= 1; sign += 2) {
            for (int i = 0; i <= limbs; i++) {
                float t = i / (float) limbs;
                float y = sign * (riserH * 0.5f + t * span);
                // Recurve: the limb bows forward then the tip sweeps back.
                double curve = Math.sin(t * Math.PI * 0.85) * bend * (longbow ? 0.8f : 1.0f);
                float z = (float) curve - t * t * 0.055f;
                Vector3f p = new Vector3f(0f, y, z);
                if (prev != null) {
                    float thick = 0.022f - t * 0.010f;
                    b.segment(prev, p, thick * 1.25f, thick, i % 3 == 0 ? light : limbColor);
                }
                prev = p;
                if (i == limbs) {
                    tip[0] = p.x; tip[1] = p.y; tip[2] = p.z;
                    b.boxCentered(p.x, p.y, p.z, 0.050f, 0.028f, 0.028f, style == SkinPack.Bow.RECURVE ? CYAN : light);
                }
            }
            prev = null;
        }
        // Recompute both tips analytically for the string.
        float tipY = riserH * 0.5f + span;
        float tipZ = (float) (Math.sin(Math.PI * 0.85) * bend * (longbow ? 0.8f : 1.0f)) - 0.055f;
        Vector3f topTip = new Vector3f(0f, tipY, tipZ);
        Vector3f bottomTip = new Vector3f(0f, -tipY, tipZ);

        // Draw pose: nock point sits pulled back toward -Z.
        float pull = draw * 0.40f;
        Vector3f nock = new Vector3f(0f, 0f, tipZ - pull);
        // String from tips to nock as three segments, so the V is visible.
        b.segment(topTip, nock, 0.007f, 0.007f, STRING);
        b.segment(nock, bottomTip, 0.007f, 0.007f, STRING);

        if (draw > 0.02f) {
            // Nocked arrow pointing forward through the shelf.
            Vector3f arrowStart = nock;
            Vector3f arrowEnd = new Vector3f(0.0f, 0.0f, 0.78f);
            b.segment(arrowStart, arrowEnd, 0.011f, 0.011f, 0xFFB89468);
            Vector3f headBase = new Vector3f(0f, 0f, 0.74f);
            Vector3f arrowTip = new Vector3f(0f, 0f, 0.84f);
            b.segment(headBase, arrowTip, 0.030f, 0.012f, EDGE);
            b.segment(new Vector3f(0f, 0.012f, 0.10f), new Vector3f(0f, 0.042f, 0.06f), 0.004f, 0.014f, 0xFFE6E1D0);
            b.segment(new Vector3f(0f, -0.012f, 0.10f), new Vector3f(0f, -0.042f, 0.06f), 0.004f, 0.014f, 0xFFE6E1D0);
        }
        if (style == SkinPack.Bow.AWP) {
            // Scout scope tube sitting above the riser.
            b.segment(new Vector3f(0f, 0.03f, 0.11f), new Vector3f(0f, 0.03f, 0.36f), 0.035f, 0.035f, 0xFF20251C);
            b.segment(new Vector3f(0f, 0.03f, 0.36f), new Vector3f(0f, 0.03f, 0.40f), 0.045f, 0.045f, 0xFF323A2A);
            b.box(-0.012f, -0.03f, 0.14f, 0.012f, 0.03f, 0.17f, 0xFF4A5440);
            b.box(-0.012f, -0.03f, 0.30f, 0.012f, 0.03f, 0.33f, 0xFF4A5440);
        }
        return b.build();
    }

    // ------------------------------------------------------------------ spears

    private static ModelMesh buildSpear(SkinPack.Spear style) {
        ModelMesh.Builder b = ModelMesh.builder();
        boolean golden = style == SkinPack.Spear.GOLDEN;
        int shaft = switch (style) {
            case HALBERD -> 0xFF4A3624;
            case PIKE -> 0xFF6B5232;
            case GLAIVE -> 0xFF2B2E35;
            case GOLDEN -> 0xFFB8922E;
            default -> WOOD;
        };
        int metal = golden ? GOLD : style == SkinPack.Spear.GLAIVE ? DARK_STEEL : STEEL;
        int edge = golden ? GOLD_LIGHT : EDGE;
        int wrap = golden ? 0xFF3A2A0A : 0xFF2A1D12;

        // Shaft along +Z, held around z = -0.2.
        float zStart = -0.65f;
        float zEnd = style == SkinPack.Spear.PIKE ? 1.25f : 1.02f;
        b.segment(new Vector3f(0f, 0f, zStart), new Vector3f(0f, 0f, zEnd), 0.026f, 0.026f, shaft);
        // Grip wrap.
        for (int i = 0; i < 6; i++) {
            float z = -0.40f + i * 0.055f;
            b.segment(new Vector3f(0f, 0f, z), new Vector3f(0f, 0f, z + 0.03f), 0.033f, 0.033f, wrap);
        }
        // Butt cap.
        b.boxCentered(0f, 0f, zStart - 0.03f, 0.05f, 0.05f, 0.07f, metal);
        // Socket.
        b.segment(new Vector3f(0f, 0f, zEnd - 0.02f), new Vector3f(0f, 0f, zEnd + 0.10f), 0.038f, 0.038f, metal);

        float headBase = zEnd + 0.08f;
        if (style == SkinPack.Spear.HALBERD) {
            // Forward spike plus an axe blade on the side.
            b.sweep(new float[][]{
                    {headBase, 0.040f, 0.022f, 0f, 0f},
                    {headBase + 0.30f, 0.026f, 0.016f, 0f, 0f},
                    {headBase + 0.44f, 0.003f, 0.003f, 0f, 0f}
            }, metal);
            b.sweep(new float[][]{
                    {headBase - 0.02f, 0.045f, 0.020f, 0.10f, 0f},
                    {headBase + 0.10f, 0.095f, 0.018f, 0.14f, 0f},
                    {headBase + 0.22f, 0.100f, 0.016f, 0.15f, 0f},
                    {headBase + 0.32f, 0.070f, 0.014f, 0.13f, 0f},
                    {headBase + 0.40f, 0.025f, 0.010f, 0.11f, 0f}
            }, edge);
            // Hook spike on the back.
            b.segment(new Vector3f(0f, 0f, headBase + 0.06f), new Vector3f(0f, 0f, headBase + 0.02f), 0.03f, 0.03f, metal);
            b.segment(new Vector3f(-0.03f, 0f, headBase + 0.06f), new Vector3f(-0.14f, 0f, headBase + 0.12f), 0.018f, 0.018f, metal);
        } else if (style == SkinPack.Spear.GLAIVE) {
            // Broad curved glaive blade sweeping to one side.
            b.sweep(new float[][]{
                    {headBase, 0.030f, 0.018f, 0f, 0f},
                    {headBase + 0.16f, 0.075f, 0.016f, 0.05f, 0f},
                    {headBase + 0.34f, 0.090f, 0.014f, 0.11f, 0f},
                    {headBase + 0.50f, 0.070f, 0.012f, 0.18f, 0f},
                    {headBase + 0.64f, 0.035f, 0.009f, 0.25f, 0f},
                    {headBase + 0.74f, 0.002f, 0.003f, 0.30f, 0f}
            }, edge);
            b.segment(new Vector3f(0.03f, 0f, headBase + 0.14f), new Vector3f(0.06f, 0f, headBase + 0.50f),
                    0.022f, 0.020f, metal);
        } else {
            // Leaf blade, longer for a pike.
            float len = style == SkinPack.Spear.PIKE ? 0.52f : 0.40f;
            float width = style == SkinPack.Spear.PIKE ? 0.050f : 0.075f;
            b.sweep(new float[][]{
                    {headBase, width * 0.55f, 0.020f, 0f, 0f},
                    {headBase + len * 0.22f, width, 0.022f, 0f, 0f},
                    {headBase + len * 0.55f, width * 0.80f, 0.018f, 0f, 0f},
                    {headBase + len * 0.82f, width * 0.34f, 0.012f, 0f, 0f},
                    {headBase + len, 0.003f, 0.003f, 0f, 0f}
            }, metal);
            // Bright edge ridge.
            b.sweep(new float[][]{
                    {headBase + len * 0.12f, width * 0.25f, 0.023f, 0f, 0f},
                    {headBase + len * 0.55f, width * 0.18f, 0.019f, 0f, 0f},
                    {headBase + len * 0.95f, 0.003f, 0.004f, 0f, 0f}
            }, edge);
        }
        if (golden) {
            b.ringZ(0f, 0f, zEnd - 0.01f, 0.048f, 0.014f, RUBY, 10);
        }
        // Small tassel below the head.
        b.segment(new Vector3f(0f, 0f, zEnd - 0.06f), new Vector3f(0.05f, -0.05f, zEnd - 0.24f),
                0.022f, 0.022f, switch (style) {
                    case GOLDEN -> RUBY;
                    case GLAIVE -> VIOLET;
                    default -> 0xFFA83232;
                });
        return b.build();
    }

    // ------------------------------------------------------------------ maces

    private static ModelMesh buildMace(SkinPack.Mace style) {
        ModelMesh.Builder b = ModelMesh.builder();
        int metal;
        int light;
        int dark;
        int handle;
        int accent;
        switch (style) {
            case GOLD -> { metal = GOLD; light = GOLD_LIGHT; dark = 0xFF5A3D08; handle = 0xFF4A3112; accent = RUBY; }
            case DIAMOND -> { metal = 0xFF39B7C9; light = 0xFFC2F8FF; dark = 0xFF0F4A54; handle = 0xFF243A3E; accent = 0xFF9BF0FF; }
            case NETHERITE -> { metal = 0xFF3A3038; light = 0xFF796872; dark = 0xFF120D13; handle = 0xFF2A1018; accent = 0xFFB26AFF; }
            case CRYSTAL -> { metal = 0xFF7B4BD6; light = 0xFFD6C0FF; dark = 0xFF2E1666; handle = 0xFF1B1030; accent = 0xFFB48CFF; }
            case VOID -> { metal = 0xFF181220; light = 0xFF6E4BFF; dark = 0xFF05030A; handle = 0xFF0E0818; accent = 0xFF9A7BFF; }
            default -> { metal = STEEL; light = EDGE; dark = DARK_STEEL; handle = 0xFF2B2420; accent = 0xFFB87333; }
        }

        // Handle along +Z.
        b.segment(new Vector3f(0f, 0f, -0.34f), new Vector3f(0f, 0f, 0.30f), 0.028f, 0.028f, handle);
        for (int i = 0; i < 6; i++) {
            float z = -0.30f + i * 0.07f;
            b.segment(new Vector3f(0f, 0f, z), new Vector3f(0f, 0f, z + 0.04f), 0.034f, 0.034f, accent);
        }
        b.boxCentered(0f, 0f, -0.37f, 0.065f, 0.065f, 0.075f, metal);
        b.ringZ(0f, 0f, -0.38f, 0.028f, 0.012f, accent, 8);

        float headZ = 0.42f;
        float core = 0.15f;
        Vector3f center = new Vector3f(0f, 0f, headZ);
        b.boxCentered(center.x, center.y, center.z, core, core, core, metal);
        // Raised bands on the core.
        b.boxCentered(0f, 0f, headZ, core + 0.025f, 0.055f, 0.055f, light);
        b.boxCentered(0f, 0f, headZ, 0.055f, core + 0.025f, 0.055f, light);
        // Six axis spikes + eight corner spikes.
        float spikeLen = 0.17f;
        Vector3f[] dirs = {
                new Vector3f(1, 0, 0), new Vector3f(-1, 0, 0),
                new Vector3f(0, 1, 0), new Vector3f(0, -1, 0),
                new Vector3f(0, 0, 1), new Vector3f(0, 0, -1)
        };
        for (Vector3f d : dirs) {
            Vector3f start = new Vector3f(center).add(new Vector3f(d).mul(core * 0.48f));
            Vector3f end = new Vector3f(center).add(new Vector3f(d).mul(core * 0.48f + spikeLen));
            b.segment(start, new Vector3f(center).add(new Vector3f(d).mul(core * 0.48f + spikeLen * 0.55f)),
                    0.038f, 0.038f, metal);
            b.segment(new Vector3f(center).add(new Vector3f(d).mul(core * 0.48f + spikeLen * 0.52f)), end,
                    0.020f, 0.020f, light);
        }
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    Vector3f d = new Vector3f(sx, sy, sz).normalize();
                    Vector3f start = new Vector3f(center).add(new Vector3f(d).mul(core * 0.55f));
                    Vector3f end = new Vector3f(center).add(new Vector3f(d).mul(core * 0.55f + spikeLen * 0.55f));
                    b.segment(start, end, 0.026f, 0.026f, style == SkinPack.Mace.VOID ? accent : metal);
                }
            }
        }
        if (style == SkinPack.Mace.CRYSTAL || style == SkinPack.Mace.VOID) {
            b.segment(new Vector3f(center).add(0f, 0f, core * 0.48f),
                    new Vector3f(center).add(0f, 0f, core * 0.48f + spikeLen * 1.25f), 0.010f, 0.010f, accent);
        }
        return b.build();
    }

    // ------------------------------------------------------------------ axes

    private static ModelMesh buildAxe(SkinPack.Axe style) {
        ModelMesh.Builder b = ModelMesh.builder();
        int head;
        int light;
        int shaft;
        switch (style) {
            case CRYSTAL -> { head = 0xFF8A5CFF; light = 0xFFE0CCFF; shaft = 0xFF241A34; }
            case BROAD -> { head = 0xFFB9C3CE; light = 0xFFF2F7FC; shaft = 0xFF5B3A20; }
            case BEARDED -> { head = 0xFF9BA6B2; light = 0xFFE2EAF2; shaft = 0xFF4A3624; }
            case BATTLE -> { head = 0xFFAEB8C4; light = 0xFFEAF0F7; shaft = 0xFF2B2520; }
            default -> { head = STEEL; light = EDGE; shaft = WOOD; }
        }
        // Shaft along +Z.
        b.segment(new Vector3f(0f, 0f, -0.62f), new Vector3f(0f, 0f, 0.86f), 0.030f, 0.030f, shaft);
        for (int i = 0; i < 5; i++) {
            float z = -0.28f + i * 0.07f;
            b.segment(new Vector3f(0f, 0f, z), new Vector3f(0f, 0f, z + 0.035f), 0.037f, 0.037f, LEATHER);
        }
        b.boxCentered(0f, 0f, -0.65f, 0.065f, 0.065f, 0.08f, head);
        float hz = 0.68f;
        // Head socket.
        b.boxCentered(0f, 0f, hz, 0.085f, 0.085f, 0.16f, head);
        // Bit: a wedge sweeping out along +X with the cutting edge at x = 0.34.
        float[][] stations;
        if (style == SkinPack.Axe.BEARDED) {
            stations = new float[][]{
                    {hz - 0.11f, 0.085f, 0.034f, 0.09f, 0f},
                    {hz - 0.04f, 0.16f, 0.040f, 0.16f, 0f},
                    {hz + 0.08f, 0.22f, 0.042f, 0.20f, 0f},
                    {hz + 0.20f, 0.19f, 0.038f, 0.17f, 0f},
                    {hz + 0.30f, 0.12f, 0.032f, 0.12f, 0f}
            };
        } else if (style == SkinPack.Axe.BROAD) {
            stations = new float[][]{
                    {hz - 0.14f, 0.09f, 0.036f, 0.10f, 0f},
                    {hz - 0.02f, 0.19f, 0.044f, 0.20f, 0f},
                    {hz + 0.14f, 0.22f, 0.044f, 0.23f, 0f},
                    {hz + 0.28f, 0.16f, 0.036f, 0.17f, 0f}
            };
        } else {
            stations = new float[][]{
                    {hz - 0.10f, 0.080f, 0.034f, 0.08f, 0f},
                    {hz - 0.01f, 0.16f, 0.040f, 0.16f, 0f},
                    {hz + 0.12f, 0.20f, 0.042f, 0.20f, 0f},
                    {hz + 0.24f, 0.15f, 0.035f, 0.16f, 0f}
            };
        }
        // The sweep builder maps stations along Z, so rotate the axe head:
        // instead of sweeping, build it from oriented segments stacked along X.
        // Use the station list as cross-sections in the X direction via thin plates.
        float minZ = Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        for (float[] st : stations) {
            minZ = Math.min(minZ, st[0]);
            maxZ = Math.max(maxZ, st[0]);
        }
        // Axe blade plate: several segments from socket to edge, widening.
        Vector3f edgeTop = new Vector3f(0.33f, 0f, hz + 0.24f);
        Vector3f edgeBottom = new Vector3f(0.33f, 0f, hz - 0.20f);
        Vector3f socketTop = new Vector3f(0.03f, 0f, hz + 0.10f);
        Vector3f socketBottom = new Vector3f(0.03f, 0f, hz - 0.10f);
        float thickness = 0.038f;
        // Plate faces (two big quads with thickness):
        b.quad(new Vector3f(socketBottom.x, -thickness, socketBottom.z),
                new Vector3f(edgeBottom.x, -thickness * 0.35f, edgeBottom.z),
                new Vector3f(edgeTop.x, -thickness * 0.35f, edgeTop.z),
                new Vector3f(socketTop.x, -thickness, socketTop.z), ModelMesh.Builder.shade(head, 0.85f));
        b.quad(new Vector3f(edgeBottom.x, thickness * 0.35f, edgeBottom.z),
                new Vector3f(socketBottom.x, thickness, socketBottom.z),
                new Vector3f(socketTop.x, thickness, socketTop.z),
                new Vector3f(edgeTop.x, thickness * 0.35f, edgeTop.z), ModelMesh.Builder.shade(head, 1.0f));
        // Top and bottom rim.
        b.quad(new Vector3f(socketTop.x, -thickness, socketTop.z), new Vector3f(edgeTop.x, -thickness * 0.35f, edgeTop.z),
                new Vector3f(edgeTop.x, thickness * 0.35f, edgeTop.z), new Vector3f(socketTop.x, thickness, socketTop.z),
                ModelMesh.Builder.shade(light, 1.05f));
        b.quad(new Vector3f(edgeBottom.x, -thickness * 0.35f, edgeBottom.z),
                new Vector3f(socketBottom.x, -thickness, socketBottom.z),
                new Vector3f(socketBottom.x, thickness, socketBottom.z),
                new Vector3f(edgeBottom.x, thickness * 0.35f, edgeBottom.z), ModelMesh.Builder.shade(head, 0.65f));
        // Cutting edge highlight strip.
        b.segment(new Vector3f(0.335f, 0f, edgeBottom.z), new Vector3f(0.335f, 0f, edgeTop.z), 0.020f, 0.028f, light);
        // Back spike.
        b.segment(new Vector3f(-0.03f, 0f, hz), new Vector3f(-0.18f, 0f, hz + 0.05f), 0.030f, 0.030f, head);
        return b.build();
    }
}
