package com.leto.ware.modules.world;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.WaypointManager;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

/**
 * Draws saved waypoints in the world: a diamond at the point and a beacon beam
 * so it can be found from a distance or through terrain edges.
 *
 * <p>Only points from the current dimension are drawn. The active waypoint (the
 * one AutoWalk follows) is tinted with the theme accent and pulses, so it is
 * distinguishable from passive markers without opening the list.
 */
public class Waypoints extends Module {

    private final ColorSetting color = new ColorSetting("Colour", "Marker colour.", 0xFF4DFFC4);
    private final NumberSetting beam = number("Beam", "Beacon beam height.", 48.0, 0.0, 160.0, 2.0);
    private final NumberSetting size = number("Size", "Diamond radius.", 0.35, 0.1, 1.5, 0.05);
    private final BoolSetting activeOnly = bool("Active only", "Draw only the waypoint AutoWalk targets.", false);
    private final BoolSetting pulse = bool("Pulse", "Breathe the active marker.", true);
    private final BoolSetting shared = bool("Shared", "Draw waypoints imported from chat.", true);

    public Waypoints() {
        super("Waypoints", "Saved world markers with beacon beams.", Category.WORLD);
        settings.add(color);
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame() || mc.world == null) {
            return;
        }
        String dimension = mc.world.getRegistryKey().getValue().toString();
        Vec3d active = WaypointManager.activeWaypoint() == null ? null
                : WaypointManager.activeWaypoint().pos();
        double seconds = (System.currentTimeMillis() % 60_000L) / 1000.0;
        float pulseFactor = pulse.value()
                ? 0.75f + 0.25f * (float) Math.sin(seconds * 3.0) : 1.0f;

        for (WaypointManager.Waypoint point : WaypointManager.all()) {
            if (!point.dimension().equals(dimension)) {
                continue;
            }
            boolean isActive = active != null && point.pos().squaredDistanceTo(active) < 1.0E-6;
            if (activeOnly.value() && !isActive) {
                continue;
            }
            if (point.shared() && !shared.value()) {
                continue;
            }
            int tint = isActive ? com.leto.ware.LetoWare.get().themes().current().accent()
                    : color.argb();
            if (isActive) {
                tint = Render3D.fade(tint, pulseFactor);
            } else {
                tint = Render3D.fade(tint, 0.75f);
            }
            diamond(point.pos(), size.value(), tint);
            if (beam.value() > 0.5) {
                int fade = Render3D.fade(tint, 0.35f);
                Render3D.line(point.pos().add(0, size.value(), 0),
                        point.pos().add(0, beam.value(), 0), fade);
            }
        }
    }

    /** Octahedron drawn as three square hoops - cheaper and clearer than 12 edges. */
    private void diamond(Vec3d centre, double r, int color) {
        Vec3d[] around = {
                centre.add(r, 0, 0), centre.add(0, 0, r),
                centre.add(-r, 0, 0), centre.add(0, 0, -r)
        };
        Vec3d top = centre.add(0, r * 1.4, 0);
        Vec3d bottom = centre.add(0, -r * 1.4, 0);
        for (int i = 0; i < 4; i++) {
            Vec3d a = around[i];
            Vec3d b = around[(i + 1) % 4];
            Render3D.line(a, b, color);
            Render3D.line(a, top, color);
            Render3D.line(a, bottom, color);
        }
    }

    @Override
    public String suffix() {
        return String.valueOf(WaypointManager.all().size());
    }
}
