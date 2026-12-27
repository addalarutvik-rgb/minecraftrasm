package dev.glowify.client;

import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ColorCollisionTest {
    private static final AABB player = new AABB(.2, 0, .2, .8, 1.8, .8);
    private static final AABB floor = new AABB(1, -1, 0, 2, 0, 1);
    private static final AABB web = new AABB(1, 0, 0, 2, 1, 1);
    private static Vec3 clip(AABB box, Vec3 delta, AABB... blocks) {
        return ColorCollision.clip(box, delta, List.of(blocks));
    }

    @Test void stopsBeforeFeetCrossEdgeInBothDirections() {
        assertEquals(.175, clip(player, new Vec3(4,0,0), floor).x, 1e-7);
        assertEquals(-.175, clip(player.move(2,0,0), new Vec3(-4,0,0), floor).x, 1e-7);
        assertEquals(0, clip(player.move(.175,0,0), new Vec3(.2,0,0), floor).x, 1e-7);
    }

    @Test void canBackAwayWhenEnabledCloseToEdge() {
        var near = player.move(.19,0,0);
        assertEquals(0,clip(near,new Vec3(.3,0,0),floor).x,1e-8);
        assertEquals(-.3,clip(near,new Vec3(-.3,0,0),floor).x,1e-8);
    }

    @Test void slidesAlongMazeWallWithoutCuttingCorner() {
        AABB left = new AABB(-1,0,-2,0,3,4);
        AABB right = new AABB(1,0,-2,2,3,4);
        Vec3 step = clip(player, new Vec3(.4,0,2), left, right);
        assertEquals(.175, step.x, 1e-7);
        assertEquals(2, step.z);
        assertEquals(1, clip(player.move(step), new Vec3(.1,0,1), left,right).z);
        Vec3 diagonal = clip(player, new Vec3(3,0,3), web.move(0,0,1));
        assertTrue(Math.min(diagonal.x,diagonal.z) < .2);
    }

    @Test void allowsClearJumpButStopsLowApproachAndLanding() {
        assertEquals(1.8, clip(player.move(0,.4,0), new Vec3(1.8,0,0),floor).x);
        assertEquals(.175, clip(player, new Vec3(.6,.42,0),web).x, 1e-7);
        assertEquals(-.475, clip(player.move(1,.5,0), new Vec3(0,-1,0),floor).y, 1e-7);
        assertEquals(.175, clip(player,new Vec3(0,.42,0),web.move(-1,2,0)).y, 1e-7);
    }

    @Test void sprintJumpClearsFullWebWithoutChangingVelocity() {
        AABB box = player.move(-1.35,0,0);
        double vx = .48, vy = .42;
        for (int tick = 0; tick < 11; tick++) {
            var desired = new Vec3(vx,vy,0);
            assertEquals(desired,clip(box,desired,web), "tick " + tick);
            box = box.move(desired);
            vx = vx * .91 + .026;
            vy = (vy - .08) * .98;
        }
        assertTrue(box.minX > web.maxX);
    }
}
