package dev.glowify.client;

import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Sweep the whole player box so even a fast diagonal move can't skip a corner. */
final class ColorCollision {
    static final double GAP = 0.025;
    private static final double EPS = 1e-8;

    // A raised ledge remains a wall unless the trailing edge can clear it before descent.
    // Never build a wall under a player already overhead: they must be able to exit.
    static AABB guard(AABB player, Vec3 move, AABB block, double takeoff) {
        if (block.maxY <= takeoff + GAP || block.minY > player.maxY
                || player.minY > block.maxY + 0.6) return block;
        double left = block.minX - GAP, right = block.maxX + GAP;
        double front = block.minZ - GAP, back = block.maxZ + GAP;
        if (player.maxX > left + EPS && player.minX < right - EPS
                && player.maxZ > front + EPS && player.minZ < back - EPS) return block;

        // Project normal Minecraft gravity from this tick's resolved displacement.
        double y = player.minY, vy = move.y, distance = 0, speed = 1;
        for (int tick = 0; tick < 20; tick++) {
            double next = y + vy;
            if (vy < 0 && next <= block.maxY + GAP) {
                distance += speed * Math.max(0, (y - block.maxY - GAP) / -vy);
                break;
            }
            distance += speed;
            speed *= .98;
            y = next;
            vy = (vy - .08) * .98;
        }
        double dx = move.x * distance, dz = move.z * distance;
        if (player.minX + dx > right || player.maxX + dx < left
                || player.minZ + dz > back || player.maxZ + dz < front) return block;
        return block.expandTowards(0, 1, 0);
    }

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
