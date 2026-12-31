package com.leto.ware.render.model;

import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Immutable-axis quad soup for custom 3D item models. Every face carries its
 * own baked directional shading, so no runtime lighting is needed beyond the
 * vertex colour modulation in the entity render layer.
 */
public final class ModelMesh {

    public static final class Quad {
        public final Vector3f a, b, c, d, normal;
        public final int color;

        Quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int color, Vector3f normal) {
            this.a = a;
            this.b = b;
            this.c = c;
            this.d = d;
            this.color = color;
            this.normal = normal;
        }
    }

    private final List<Quad> quads;

    private ModelMesh(List<Quad> quads) {
        this.quads = quads;
    }

    public List<Quad> quads() {
        return quads;
    }

    public int quadCount() {
        return quads.size();
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private final List<Quad> quads = new ArrayList<>(128);

        public Builder quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int color) {
            Vector3f normal = new Vector3f();
            Vector3f e1 = new Vector3f(b).sub(a);
            Vector3f e2 = new Vector3f(d).sub(a);
            e1.cross(e2, normal);
            float len = normal.length();
            if (len > 1.0E-5f) {
                normal.div(len);
            } else {
                normal.set(0f, 1f, 0f);
            }
            quads.add(new Quad(new Vector3f(a), new Vector3f(b), new Vector3f(c), new Vector3f(d), color, normal));
            return this;
        }

        public Builder box(float x0, float y0, float z0, float x1, float y1, float z1, int color) {
            Vector3f p000 = new Vector3f(x0, y0, z0);
            Vector3f p100 = new Vector3f(x1, y0, z0);
            Vector3f p110 = new Vector3f(x1, y1, z0);
            Vector3f p010 = new Vector3f(x0, y1, z0);
            Vector3f p001 = new Vector3f(x0, y0, z1);
            Vector3f p101 = new Vector3f(x1, y0, z1);
            Vector3f p111 = new Vector3f(x1, y1, z1);
            Vector3f p011 = new Vector3f(x0, y1, z1);
            quad(p001, p101, p111, p011, shade(color, 1.0f)); // +Z
            quad(p100, p000, p010, p110, shade(color, 0.72f)); // -Z
            quad(p101, p100, p110, p111, shade(color, 0.86f)); // +X
            quad(p000, p001, p011, p010, shade(color, 0.72f)); // -X
            quad(p011, p111, p110, p010, shade(color, 1.12f)); // +Y
            quad(p000, p100, p101, p001, shade(color, 0.55f)); // -Y
            return this;
        }

        public Builder boxCentered(float cx, float cy, float cz, float sx, float sy, float sz, int color) {
            return box(cx - sx * 0.5f, cy - sy * 0.5f, cz - sz * 0.5f,
                    cx + sx * 0.5f, cy + sy * 0.5f, cz + sz * 0.5f, color);
        }

        /**
         * Sweep a rectangular cross-section along a polyline of stations.
         * Each station is {z, halfWidthX, halfThicknessY, centerX, centerY}.
         * Winding is closed at both ends with flat caps.
         */
        public Builder sweep(float[][] stations, int color) {
            if (stations == null || stations.length < 2) {
                return this;
            }
            for (int i = 0; i < stations.length - 1; i++) {
                float[] s0 = stations[i];
                float[] s1 = stations[i + 1];
                float z0 = s0[0], w0 = s0[1], t0 = s0[2], x0 = s0[3], y0 = s0[4];
                float z1 = s1[0], w1 = s1[1], t1 = s1[2], x1 = s1[3], y1 = s1[4];
                Vector3f a = new Vector3f(x0 - w0, y0 - t0, z0);
                Vector3f b = new Vector3f(x0 + w0, y0 - t0, z0);
                Vector3f c = new Vector3f(x0 + w0, y0 + t0, z0);
                Vector3f d = new Vector3f(x0 - w0, y0 + t0, z0);
                Vector3f e = new Vector3f(x1 - w1, y1 - t1, z1);
                Vector3f f = new Vector3f(x1 + w1, y1 - t1, z1);
                Vector3f g = new Vector3f(x1 + w1, y1 + t1, z1);
                Vector3f h = new Vector3f(x1 - w1, y1 + t1, z1);
                // +Y and -Y faces
                quad(d, c, g, h, shade(color, 1.12f));
                quad(a, e, f, b, shade(color, 0.60f));
                // +X and -X faces
                quad(b, f, g, c, shade(color, 0.88f));
                quad(a, d, h, e, shade(color, 0.72f));
                // cap only the start and end
                if (i == 0) {
                    quad(a, b, c, d, shade(color, 0.72f));
                }
                if (i == stations.length - 2) {
                    quad(e, h, g, f, shade(color, 1.0f));
                }
            }
            return this;
        }

        /** Torus-like ring around the Z axis, built as segmented boxes. */
        public Builder ringZ(float cx, float cy, float cz, float radius, float tube, int color, int segments) {
            for (int i = 0; i < segments; i++) {
                double a = i * Math.PI * 2.0 / segments;
                float x = cx + (float) Math.cos(a) * radius;
                float y = cy + (float) Math.sin(a) * radius;
                float size = (float) (2.0 * Math.PI * radius / segments) + tube;
                // A small box at each station; boxes overlap slightly so the ring closes.
                boxCentered(x, y, cz, tube * 2f, size, tube * 2f, color);
            }
            return this;
        }

        /** Torus-like ring around the Y axis. */
        public Builder ringY(float cx, float cy, float cz, float radius, float tube, int color, int segments) {
            for (int i = 0; i < segments; i++) {
                double a = i * Math.PI * 2.0 / segments;
                float x = cx + (float) Math.cos(a) * radius;
                float z = cz + (float) Math.sin(a) * radius;
                float size = (float) (2.0 * Math.PI * radius / segments) + tube;
                boxCentered(x, cy, z, size, tube * 2f, tube * 2f, color);
            }
            return this;
        }

        /** Cylindrical coil around an X-axis shaft (handle wrap). */
        public Builder wrapZ(float x, float y, float z0, float z1, float radius, float tube, int color, int segments) {
            for (float z = z0; z <= z1; z += tube * 3.2f) {
                ringZ(x, y, z, radius, tube, color, segments);
            }
            return this;
        }

        /** Oriented rectangular prism between two points. */
        public Builder segment(Vector3f a, Vector3f b, float halfWidth, float halfThickness, int color) {
            Vector3f dir = new Vector3f(b).sub(a);
            if (dir.lengthSquared() < 1.0E-8f) {
                return this;
            }
            dir.normalize();
            Vector3f ref = Math.abs(dir.y) > 0.95f ? new Vector3f(1f, 0f, 0f) : new Vector3f(0f, 1f, 0f);
            Vector3f side = new Vector3f(dir).cross(ref).normalize();
            Vector3f up = new Vector3f(side).cross(dir).normalize();
            Vector3f[] corners = new Vector3f[8];
            int idx = 0;
            for (int end = 0; end < 2; end++) {
                Vector3f base = end == 0 ? a : b;
                for (int sy = -1; sy <= 1; sy += 2) {
                    for (int sx = -1; sx <= 1; sx += 2) {
                        corners[idx++] = new Vector3f(base)
                                .add(new Vector3f(side).mul(sx * halfWidth))
                                .add(new Vector3f(up).mul(sy * halfThickness));
                    }
                }
            }
            // 0..3 at a, 4..7 at b, ordering (-w,-t),(+w,-t),(-w,+t),(+w,+t)
            Vector3f a00 = corners[2], a10 = corners[3], a01 = corners[0], a11 = corners[1];
            Vector3f b00 = corners[6], b10 = corners[7], b01 = corners[4], b11 = corners[5];
            quad(a01, a11, b11, b01, shade(color, 1.12f));
            quad(a00, b00, b10, a10, shade(color, 0.58f));
            quad(a10, b10, b11, a11, shade(color, 0.88f));
            quad(a00, a01, b01, b00, shade(color, 0.72f));
            quad(a00, a10, a11, a01, shade(color, 0.72f));
            quad(b00, b01, b11, b10, shade(color, 0.98f));
            return this;
        }

        /** Oriented box centered at pos with size along its local axes. */
        public Builder boxAt(Vector3f pos, float sx, float sy, float sz, Vector3f axisX, Vector3f axisY, Vector3f axisZ, int color) {
            Vector3f hx = new Vector3f(axisX).mul(sx * 0.5f);
            Vector3f hy = new Vector3f(axisY).mul(sy * 0.5f);
            Vector3f hz = new Vector3f(axisZ).mul(sz * 0.5f);
            Vector3f p000 = new Vector3f(pos).sub(hx).sub(hy).sub(hz);
            Vector3f p100 = new Vector3f(pos).add(hx).sub(hy).sub(hz);
            Vector3f p110 = new Vector3f(pos).add(hx).add(hy).sub(hz);
            Vector3f p010 = new Vector3f(pos).sub(hx).add(hy).sub(hz);
            Vector3f p001 = new Vector3f(pos).sub(hx).sub(hy).add(hz);
            Vector3f p101 = new Vector3f(pos).add(hx).sub(hy).add(hz);
            Vector3f p111 = new Vector3f(pos).add(hx).add(hy).add(hz);
            Vector3f p011 = new Vector3f(pos).sub(hx).add(hy).add(hz);
            quad(p001, p101, p111, p011, shade(color, 1.0f));
            quad(p100, p000, p010, p110, shade(color, 0.72f));
            quad(p101, p100, p110, p111, shade(color, 0.86f));
            quad(p000, p001, p011, p010, shade(color, 0.72f));
            quad(p011, p111, p110, p010, shade(color, 1.12f));
            quad(p000, p100, p101, p001, shade(color, 0.55f));
            return this;
        }

        public ModelMesh build() {
            return new ModelMesh(quads);
        }

        public static int shade(int argb, float factor) {
            int a = (argb >>> 24) & 0xFF;
            int r = (argb >> 16) & 0xFF;
            int g = (argb >> 8) & 0xFF;
            int b = argb & 0xFF;
            r = Math.max(0, Math.min(255, Math.round(r * factor)));
            g = Math.max(0, Math.min(255, Math.round(g * factor)));
            b = Math.max(0, Math.min(255, Math.round(b * factor)));
            return (a << 24) | (r << 16) | (g << 8) | b;
        }
    }

    public static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        int r = (int) (ar + (br - ar) * t);
        int g = (int) (ag + (bg - ag) * t);
        int bl = (int) (ab + (bb - ab) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
