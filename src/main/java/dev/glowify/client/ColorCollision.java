package dev.glowify.client;

import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Sweep the whole player box so even a fast diagonal move can't skip a corner. */
final class ColorCollision {
    static final double GAP = 0.025;
    private static final double EPS = 1e-8;

    static Vec3 clip(AABB player, Vec3 move, List<AABB> hazards) {
        if (hazards.isEmpty()) return move;
        double[] lo = {player.minX, player.minY, player.minZ};
        double[] hi = {player.maxX, player.maxY, player.maxZ};
        double[] delta = {move.x, move.y, move.z};
        // Each pass shortens one component. Resweep because sliding changes the path.
        for (int pass = 0; pass < 6; pass++) {
            double first = 1 - EPS;
            int axis = -1;
            for (AABB h : hazards) {
                double entry = Double.NEGATIVE_INFINITY, exit = Double.POSITIVE_INFINITY;
                int normal = -1;
                for (int i = 0; i < 3; i++) {
                    double near = (i == 0 ? h.minX : i == 1 ? h.minY : h.minZ) - GAP - hi[i];
                    double far = (i == 0 ? h.maxX : i == 1 ? h.maxY : h.maxZ) + GAP - lo[i];
                    if (Math.abs(delta[i]) < EPS) {
                        if (near >= -EPS || far <= EPS) { exit = -1; break; }
                        continue;
                    }
                    double distance = delta[i] > 0 ? near : far;
                    // If enabled within the gap, stop inward motion but let the player retreat.
                    double start = distance / delta[i];
                    if (Math.abs(distance) <= EPS || (start < 0 && Math.abs(distance) <= GAP + EPS)) start = 0;
                    double end = (delta[i] > 0 ? far : near) / delta[i];
                    if (start > entry) { entry = start; normal = i; }
                    exit = Math.min(exit, end);
                }
                // Allow escape if the color was enabled while already inside the margin.
                if (normal >= 0 && entry >= -EPS && entry < first && exit > Math.max(0, entry)) {
                    first = Math.max(0, entry);
                    axis = normal;
                }
            }
            if (axis < 0) return new Vec3(delta[0], delta[1], delta[2]);
            delta[axis] *= first;
            if (Math.abs(delta[axis]) < EPS) delta[axis] = 0;
        }
        return Vec3.ZERO;
    }
}
