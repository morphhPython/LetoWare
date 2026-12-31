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

    public enum Kind {KNIFE, BOW, RIFLE, SPEAR, MACE, AXE}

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
                float bx0 = side > 0 ? 0.008f : -0.058f;
                float bx1 = side > 0 ? 0.058f : -0.008f;
                b.box(bx0, y0, hStart, bx1, y1, -0.035f, k.handleColor);
                b.box(bx0 + 0.003f, y0 - 0.004f, -0.035f, bx1 - 0.003f, y1 + 0.004f, -0.012f,
                        k.wrapColor);
                for (int i = 0; i < 4; i++) {
                    float z = hStart + 0.055f + i * 0.055f;
                    b.boxCentered((bx0 + bx1) * 0.5f, 0f, z, 0.036f, 0.010f, 0.016f, k.accent);
                }
                b.boxCentered((bx0 + bx1) * 0.5f, 0f, hStart + 0.005f, 0.040f, (y1 - y0) + 0.008f,
                        0.020f, k.accent);
            }
            // Pivot pins.
            b.ringZ(0f, 0f, -0.02f, 0.026f, 0.008f, k.accent, 10);
        } else if (k.handleStyle == 2) {
            // Skeleton: outer rails with cut-outs and pins.
            b.box(x0, y0, hStart, x1, y0 + 0.014f, 0f, k.handleColor);
            b.box(x0, y1 - 0.014f, hStart, x1, y1, 0f, k.handleColor);
            for (int i = 0; i < 3; i++) {
                float z = hStart + 0.025f + i * 0.085f;
                b.box(x0, y0, z, x1, y1, z + 0.030f, k.handleColor);
            }
            b.boxCentered(0f, 0f, hStart + 0.075f, 0.020f, 0.050f, 0.016f, k.accent);
            b.boxCentered(0f, 0f, hStart + 0.165f, 0.020f, 0.050f, 0.016f, k.accent);
        } else {
            b.box(x0, y0, hStart, x1, y1, 0f, k.handleColor);
            // Grip wrap rings along the handle.
            int rings = Math.max(4, Math.round(k.handleLen / 0.034f));
            for (int i = 0; i < rings; i++) {
                float z = hStart + 0.022f + i * (k.handleLen - 0.034f) / rings;
                b.ringZ(0f, 0f, z, Math.max(k.handleWidth, k.handleThick) + 0.004f, 0.011f,
                        i % 2 == 0 ? k.wrapColor : k.handleColor, 8);
            }
            // Pommel.
            b.box(x0 - 0.008f, y0 - 0.008f, hStart - 0.032f, x1 + 0.008f, y1 + 0.008f, hStart,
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
            b.box(-gw * 0.38f, -gt - 0.008f, -0.026f, gw * 0.38f, gt + 0.008f, 0.024f, k.accent);
            // Quillon tips.
            b.boxCentered(-gw, 0f, 0.003f, 0.014f, gt * 1.4f, 0.030f, k.accent);
            b.boxCentered(gw, 0f, 0.003f, 0.014f, gt * 1.4f, 0.030f, k.accent);
        } else {
            b.box(-0.032f, y0 * 0.8f, -0.022f, 0.032f, y1 * 0.8f, 0.012f, k.guardColor);
        }

        // Blade profile along +Z. Width is built from a spine line and a cutting
        // edge line so single-edge blades keep a straight spine and a curved
        // belly instead of tapering symmetrically like a fence post.
        int sections = 18;
        float[][] stations = new float[sections + 1][];
        float[][] edgeStations = new float[sections + 1][];
        float[][] edgeBack = k.doubleEdge ? new float[sections + 1][] : null;
        for (int i = 0; i <= sections; i++) {
            float t = i / (float) sections;
            float z = 0.02f + t * k.bladeLen;
            float curve = k.curve * t * t;
            float cx;
            float hw;
            if (k.doubleEdge) {
                float taper = t > 0.68f
                        ? (float) Math.pow(Math.max(0f, 1f - (t - 0.68f) / 0.32f), 0.72f)
                        : 1f;
                float base = Math.min(1f, 0.55f + t * 2.4f);
                hw = Math.max(0.002f, (k.bladeWidth * base
                        + k.belly * 0.5f * (float) Math.sin(Math.PI * t)) * taper);
                cx = curve;
            } else {
                float spine = curve - k.bladeWidth;
                if (k.clipPoint && t > 0.55f) {
                    float u = Math.min(1f, (t - 0.55f) / 0.45f);
                    spine += k.bladeWidth * (1f - (1f - u) * (1f - u)) * 0.85f;
                }
                float tipStart = k.clipPoint ? 0.60f : 0.68f;
                float taper = t > tipStart
                        ? (float) Math.pow(Math.max(0f, 1f - (t - tipStart) / (1f - tipStart)), 0.70f)
                        : 1f;
                float width = k.bladeWidth * 2f * taper
                        + k.belly * (float) Math.sin(Math.PI * t) * 0.55f;
                width = Math.max(0.003f, width);
                cx = spine + width * 0.5f;
                hw = width * 0.5f;
            }
            float thickFactor = t > 0.84f ? Math.max(0.10f, 1f - (t - 0.84f) / 0.16f * 0.90f) : 1f;
            float thick = Math.max(0.0015f, k.bladeThick * thickFactor);
            stations[i] = new float[]{z, hw, thick, cx, 0f};
            float strip = Math.max(0.0012f, hw * 0.22f);
            float stripT = Math.max(0.0010f, thick * 0.55f);
            if (k.doubleEdge) {
                edgeStations[i] = new float[]{z + 0.0005f, strip, stripT, cx + hw - strip, 0f};
                edgeBack[i] = new float[]{z + 0.0005f, strip, stripT, cx - hw + strip, 0f};
            } else {
                edgeStations[i] = new float[]{z + 0.0005f, strip, stripT, cx + hw - strip, 0f};
            }
        }
        b.sweep(stations, k.bladeColor);
        b.sweep(edgeStations, k.edgeColor);
        if (k.doubleEdge && edgeBack != null) {
            b.sweep(edgeBack, k.edgeColor);
        }

        if (k.serrated) {
            int teeth = 9;
            for (int i = 0; i < teeth; i++) {
                float t = 0.10f + (i + 0.5f) / teeth * 0.48f;
                int idx = Math.max(0, Math.min(sections, Math.round(t * sections)));
                float[] s = stations[idx];
                float edgeX = s[3] + s[1];
                float z = s[0] - 0.011f;
                b.box(edgeX - 0.020f, -s[2] * 0.95f, z, edgeX + 0.006f, s[2] * 0.95f, z + 0.020f,
                        k.edgeColor);
            }
        }
        if (k.bladeColor != STEEL && k.bladeColor != GOLD) {
            b.boxCentered(0f, k.bladeThick + 0.004f, 0.10f, 0.030f, 0.008f, 0.06f, k.accent);
        }
        return b.build();
    }

    // ------------------------------------------------------------------ sniper rifles

    /**
     * CS:GO-style AWP / SSG 08 (Scout) viewmodels for the bow slot. The two
     * styles used to reuse the recurve bow mesh with a tiny scope tube added;
     * those are now dedicated rifle geometry with stock, receiver, barrel,
     * muzzle brake, magazine, bolt handle and a full scope assembly.
     */
    public static ModelMesh sniper(SkinPack.Bow style) {
        return CACHE.computeIfAbsent("sniper:" + style,
                k -> style == SkinPack.Bow.SCOUT ? buildScout() : buildAwp());
    }

    private static ModelMesh buildAwp() {
        ModelMesh.Builder b = ModelMesh.builder();
        final int body = 0xFF4C5B3A;
        final int bodyDark = 0xFF303A26;
        final int bodyLight = 0xFF6F7F52;
        final int metal = 0xFF2C3336;
        final int metalLight = 0xFF5D666B;
        final int metalDark = 0xFF121617;
        final int sc = 0xFF111513;
        final int scRing = 0xFF2C3431;
        final int lens = 0xFF6FB9DA;
        final int lensDark = 0xFF10212A;
        final int pad = 0xFF1B1E1A;
        final int mark = 0xFFC8A64E;

        // Stock: butt pad, main body, raised cheek rest and thumbhole inset.
        b.box(-0.058f, -0.150f, -0.690f, 0.058f, 0.070f, -0.625f, pad);
        b.box(-0.052f, -0.125f, -0.630f, 0.052f, 0.055f, -0.340f, body);
        b.box(-0.046f, 0.030f, -0.575f, 0.046f, 0.098f, -0.290f, bodyDark);
        b.box(-0.048f, 0.096f, -0.560f, 0.048f, 0.106f, -0.300f, bodyLight);
        b.box(-0.053f, -0.070f, -0.380f, 0.053f, 0.030f, -0.205f, metalDark);
        b.box(-0.053f, 0.020f, -0.625f, 0.053f, 0.048f, -0.380f, body);
        // Grip.
        b.box(-0.038f, -0.235f, -0.155f, 0.038f, -0.030f, -0.070f, bodyDark);
        b.box(-0.040f, -0.240f, -0.158f, 0.040f, -0.215f, -0.068f, pad);
        for (int i = 0; i < 3; i++) {
            float z = -0.135f + i * 0.024f;
            b.box(-0.040f, -0.195f, z, 0.040f, -0.175f, z + 0.010f, bodyLight);
        }
        // Trigger guard and trigger.
        b.box(-0.028f, -0.105f, -0.085f, 0.028f, -0.092f, 0.045f, metal);
        b.box(-0.024f, -0.092f, 0.035f, 0.024f, -0.050f, 0.050f, metal);
        b.box(-0.005f, -0.090f, -0.020f, 0.005f, -0.045f, -0.008f, metalLight);

        // Receiver with ejection port and rail.
        b.box(-0.047f, -0.060f, -0.250f, 0.047f, 0.072f, 0.300f, body);
        b.box(-0.050f, 0.000f, -0.060f, 0.050f, 0.052f, 0.260f, bodyDark);
        b.box(0.049f, 0.018f, 0.065f, 0.052f, 0.058f, 0.205f, metalLight);
        b.box(0.051f, 0.024f, 0.075f, 0.054f, 0.048f, 0.180f, metalDark);
        b.box(-0.021f, 0.070f, -0.235f, 0.021f, 0.090f, 0.340f, metal);
        for (int i = 0; i < 7; i++) {
            float z = -0.195f + i * 0.075f;
            b.box(-0.023f, 0.090f, z, 0.023f, 0.096f, z + 0.030f, metalLight);
        }
        // Bolt handle on the right side.
        b.segment(new Vector3f(0.050f, 0.030f, 0.145f), new Vector3f(0.110f, 0.002f, 0.100f),
                0.012f, 0.012f, metalLight);
        b.boxCentered(0.117f, -0.003f, 0.094f, 0.034f, 0.034f, 0.034f, metal);
        b.boxCentered(0.117f, -0.003f, 0.112f, 0.022f, 0.022f, 0.012f, metalLight);

        // Magazine and floor plate.
        b.box(-0.036f, -0.190f, 0.030f, 0.036f, -0.052f, 0.175f, metalDark);
        b.box(-0.040f, -0.205f, 0.040f, 0.040f, -0.180f, 0.165f, metal);
        b.box(-0.038f, -0.110f, 0.045f, 0.038f, -0.092f, 0.165f, metalLight);

        // Barrel shroud, long barrel and slotted muzzle brake.
        b.box(-0.034f, 0.006f, 0.290f, 0.034f, 0.066f, 0.455f, body);
        b.box(-0.030f, 0.012f, 0.445f, 0.030f, 0.058f, 0.505f, bodyDark);
        b.segment(new Vector3f(0f, 0.035f, 0.480f), new Vector3f(0f, 0.035f, 1.020f),
                0.021f, 0.021f, metal);
        b.segment(new Vector3f(0f, 0.058f, 0.490f), new Vector3f(0f, 0.058f, 0.985f),
                0.008f, 0.006f, metalLight);
        b.segment(new Vector3f(0f, 0.035f, 1.010f), new Vector3f(0f, 0.035f, 1.140f),
                0.032f, 0.032f, metal);
        b.box(-0.038f, 0.010f, 1.028f, 0.038f, 0.060f, 1.046f, metalDark);
        b.box(-0.038f, 0.010f, 1.064f, 0.038f, 0.060f, 1.082f, metalDark);
        b.box(-0.038f, 0.010f, 1.100f, 0.038f, 0.060f, 1.118f, metalDark);
        b.box(-0.026f, 0.016f, 1.132f, 0.026f, 0.054f, 1.146f, metalDark);

        // Folded bipod under the barrel.
        b.box(-0.020f, -0.010f, 0.815f, 0.020f, 0.020f, 0.875f, metal);
        b.segment(new Vector3f(-0.012f, -0.004f, 0.840f), new Vector3f(-0.044f, -0.032f, 0.610f),
                0.008f, 0.008f, metal);
        b.segment(new Vector3f(0.012f, -0.004f, 0.840f), new Vector3f(0.044f, -0.032f, 0.610f),
                0.008f, 0.008f, metal);
        b.boxCentered(-0.044f, -0.032f, 0.602f, 0.026f, 0.026f, 0.026f, metalLight);
        b.boxCentered(0.044f, -0.032f, 0.602f, 0.026f, 0.026f, 0.026f, metalLight);

        // Scope: tube, ocular bell, objective bell, lenses, mounts, turrets.
        final float sy = 0.158f;
        b.segment(new Vector3f(0f, sy, -0.080f), new Vector3f(0f, sy, 0.440f), 0.036f, 0.036f, sc);
        b.segment(new Vector3f(0f, sy, -0.185f), new Vector3f(0f, sy, -0.070f), 0.050f, 0.050f, sc);
        b.segment(new Vector3f(0f, sy, -0.075f), new Vector3f(0f, sy, -0.045f), 0.042f, 0.042f, scRing);
        b.segment(new Vector3f(0f, sy, 0.430f), new Vector3f(0f, sy, 0.485f), 0.046f, 0.046f, scRing);
        b.segment(new Vector3f(0f, sy, 0.480f), new Vector3f(0f, sy, 0.590f), 0.055f, 0.055f, sc);
        b.segment(new Vector3f(0f, sy, 0.585f), new Vector3f(0f, sy, 0.610f), 0.058f, 0.058f, scRing);
        // Front and rear lenses.
        b.box(-0.048f, sy - 0.048f, 0.612f, 0.048f, sy + 0.048f, 0.620f, lens);
        b.box(-0.036f, sy - 0.036f, 0.620f, 0.036f, sy + 0.036f, 0.624f, lensDark);
        b.box(-0.040f, sy - 0.040f, -0.194f, 0.040f, sy + 0.040f, -0.186f, lens);
        b.box(-0.030f, sy - 0.030f, -0.198f, 0.030f, sy + 0.030f, -0.194f, lensDark);
        // Mount rings and bases.
        for (float z : new float[]{0.020f, 0.320f}) {
            b.box(-0.044f, sy - 0.045f, z - 0.022f, 0.044f, sy + 0.045f, z + 0.022f, scRing);
            b.box(-0.026f, 0.076f, z - 0.018f, 0.026f, sy - 0.020f, z + 0.018f, metal);
            b.box(-0.014f, 0.090f, z - 0.026f, 0.014f, 0.100f, z + 0.026f, metalLight);
        }
        // Elevation and windage turrets.
        b.boxCentered(0f, sy + 0.055f, 0.215f, 0.038f, 0.034f, 0.038f, scRing);
        b.boxCentered(0f, sy + 0.074f, 0.215f, 0.022f, 0.012f, 0.022f, metalLight);
        b.boxCentered(0.055f, sy, 0.215f, 0.034f, 0.038f, 0.038f, scRing);
        b.boxCentered(0.074f, sy, 0.215f, 0.012f, 0.022f, 0.022f, metalLight);

        // Tiny markings on the receiver to break up the side face.
        b.box(-0.0505f, 0.004f, -0.190f, -0.049f, 0.016f, -0.090f, mark);
        b.box(-0.0505f, 0.032f, -0.170f, -0.049f, 0.040f, -0.110f, metalLight);
        return b.build();
    }

    private static ModelMesh buildScout() {
        ModelMesh.Builder b = ModelMesh.builder();
        final int body = 0xFFA88E63;
        final int bodyDark = 0xFF79623E;
        final int bodyLight = 0xFFCDB88D;
        final int metal = 0xFF2B3033;
        final int metalLight = 0xFF60696E;
        final int metalDark = 0xFF111415;
        final int sc = 0xFF111513;
        final int scRing = 0xFF2C3431;
        final int lens = 0xFF79C1E2;
        final int lensDark = 0xFF10212A;
        final int pad = 0xFF26221C;

        // Stock: slim synthetic body with lightening cut-outs and cheek pad.
        b.box(-0.050f, -0.135f, -0.575f, 0.050f, 0.045f, -0.525f, pad);
        b.box(-0.045f, -0.110f, -0.530f, 0.045f, 0.045f, -0.230f, body);
        b.box(-0.040f, 0.030f, -0.500f, 0.040f, 0.085f, -0.255f, bodyDark);
        b.box(-0.042f, 0.083f, -0.490f, 0.042f, 0.092f, -0.265f, bodyLight);
        // Receiver starts at -0.23.
        b.box(-0.046f, -0.052f, -0.235f, 0.046f, 0.064f, 0.265f, body);
        b.box(-0.049f, 0.006f, -0.070f, 0.049f, 0.046f, 0.230f, bodyDark);
        // Side cut-out panels (dark recesses read as the Scout's thumbhole).
        b.box(-0.047f, -0.075f, -0.410f, 0.047f, 0.015f, -0.300f, metalDark);
        b.box(-0.046f, -0.070f, -0.520f, 0.046f, -0.020f, -0.445f, metalDark);
        b.box(-0.047f, 0.010f, -0.410f, 0.047f, 0.060f, -0.300f, bodyLight);
        // Grip.
        b.box(-0.034f, -0.210f, -0.150f, 0.034f, -0.030f, -0.075f, bodyDark);
        b.box(-0.036f, -0.215f, -0.152f, 0.036f, -0.192f, -0.072f, pad);
        for (int i = 0; i < 3; i++) {
            float z = -0.132f + i * 0.022f;
            b.box(-0.037f, -0.170f, z, 0.037f, -0.152f, z + 0.010f, bodyLight);
        }
        // Trigger guard and trigger.
        b.box(-0.026f, -0.100f, -0.090f, 0.026f, -0.088f, 0.040f, metal);
        b.box(-0.022f, -0.088f, 0.030f, 0.022f, -0.048f, 0.044f, metal);
        b.box(-0.005f, -0.086f, -0.022f, 0.005f, -0.042f, -0.010f, metalLight);

        // Straight magazine ahead of the trigger guard.
        b.box(-0.030f, -0.175f, 0.040f, 0.030f, -0.048f, 0.120f, metalDark);
        b.box(-0.034f, -0.188f, 0.046f, 0.034f, -0.168f, 0.114f, metal);
        b.box(-0.032f, -0.120f, 0.048f, 0.032f, -0.104f, 0.112f, metalLight);

        // Bolt handle and rail.
        b.box(0.048f, 0.018f, 0.075f, 0.052f, 0.052f, 0.185f, metalLight);
        b.segment(new Vector3f(0.050f, 0.028f, 0.130f), new Vector3f(0.100f, 0.002f, 0.092f),
                0.011f, 0.011f, metalLight);
        b.boxCentered(0.107f, -0.003f, 0.086f, 0.030f, 0.030f, 0.030f, metal);
        b.box(-0.020f, 0.064f, -0.220f, 0.020f, 0.082f, 0.300f, metal);
        for (int i = 0; i < 6; i++) {
            float z = -0.185f + i * 0.078f;
            b.box(-0.022f, 0.082f, z, 0.022f, 0.088f, z + 0.030f, metalLight);
        }

        // Long slim fluted barrel with muzzle brake.
        b.box(-0.030f, 0.008f, 0.255f, 0.030f, 0.058f, 0.380f, body);
        b.segment(new Vector3f(0f, 0.030f, 0.360f), new Vector3f(0f, 0.030f, 0.845f),
                0.017f, 0.017f, metal);
        // Fluting highlights along top/left/right of the barrel.
        b.segment(new Vector3f(0f, 0.049f, 0.380f), new Vector3f(0f, 0.049f, 0.820f),
                0.005f, 0.004f, metalLight);
        b.segment(new Vector3f(-0.017f, 0.030f, 0.380f), new Vector3f(-0.017f, 0.030f, 0.820f),
                0.004f, 0.005f, metalLight);
        b.segment(new Vector3f(0.017f, 0.030f, 0.380f), new Vector3f(0.017f, 0.030f, 0.820f),
                0.004f, 0.005f, metalLight);
        // Muzzle brake.
        b.segment(new Vector3f(0f, 0.030f, 0.835f), new Vector3f(0f, 0.030f, 0.935f),
                0.027f, 0.027f, metal);
        b.box(-0.032f, 0.006f, 0.850f, 0.032f, 0.054f, 0.864f, metalDark);
        b.box(-0.032f, 0.006f, 0.882f, 0.032f, 0.054f, 0.896f, metalDark);
        b.box(-0.022f, 0.014f, 0.928f, 0.022f, 0.046f, 0.940f, metalDark);

        // Integrated folded bipod.
        b.box(-0.018f, -0.008f, 0.690f, 0.018f, 0.018f, 0.742f, metal);
        b.segment(new Vector3f(-0.010f, -0.002f, 0.715f), new Vector3f(-0.040f, -0.028f, 0.515f),
                0.007f, 0.007f, metal);
        b.segment(new Vector3f(0.010f, -0.002f, 0.715f), new Vector3f(0.040f, -0.028f, 0.515f),
                0.007f, 0.007f, metal);

        // Short scope assembly.
        final float sy = 0.140f;
        b.segment(new Vector3f(0f, sy, -0.020f), new Vector3f(0f, sy, 0.400f), 0.030f, 0.030f, sc);
        b.segment(new Vector3f(0f, sy, -0.105f), new Vector3f(0f, sy, -0.010f), 0.042f, 0.042f, sc);
        b.segment(new Vector3f(0f, sy, -0.015f), new Vector3f(0f, sy, 0.010f), 0.035f, 0.035f, scRing);
        b.segment(new Vector3f(0f, sy, 0.390f), new Vector3f(0f, sy, 0.435f), 0.038f, 0.038f, scRing);
        b.segment(new Vector3f(0f, sy, 0.430f), new Vector3f(0f, sy, 0.510f), 0.048f, 0.048f, sc);
        b.segment(new Vector3f(0f, sy, 0.505f), new Vector3f(0f, sy, 0.528f), 0.051f, 0.051f, scRing);
        b.box(-0.041f, sy - 0.041f, 0.530f, 0.041f, sy + 0.041f, 0.537f, lens);
        b.box(-0.030f, sy - 0.030f, 0.537f, 0.030f, sy + 0.030f, 0.541f, lensDark);
        b.box(-0.034f, sy - 0.034f, -0.113f, 0.034f, sy + 0.034f, -0.106f, lens);
        b.box(-0.026f, sy - 0.026f, -0.116f, 0.026f, sy + 0.026f, -0.113f, lensDark);
        for (float z : new float[]{0.080f, 0.290f}) {
            b.box(-0.038f, sy - 0.037f, z - 0.019f, 0.038f, sy + 0.037f, z + 0.019f, scRing);
            b.box(-0.022f, 0.070f, z - 0.016f, 0.022f, sy - 0.015f, z + 0.016f, metal);
        }
        b.boxCentered(0f, sy + 0.048f, 0.185f, 0.032f, 0.030f, 0.032f, scRing);
        b.boxCentered(0f, sy + 0.064f, 0.185f, 0.018f, 0.010f, 0.018f, metalLight);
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
