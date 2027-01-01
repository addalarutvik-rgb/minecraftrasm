package dev.glowify.client;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class GhostHudTest {
    @Test void precisionAndDirection() {
        assertEquals("X -94.123   Y 64.000   Z 15.560", GhostHud.xyz(-94.1234,64,15.5599));
        assertEquals("Yaw -94.2°   Pitch 15.5°", GhostHud.angles(265.8f,15.49f));
        assertEquals("Yaw 15.5°   Pitch -90.0°", GhostHud.angles(-344.5f,-90));
    }

    @Test void dragClampsAndScalesWithScreen() {
        assertEquals(0, GhostHud.fraction(-100, 320, 160));
        assertEquals(1, GhostHud.fraction(320, 320, 160));
        assertEquals(.5, GhostHud.fraction(160, 320, 160));
        var h = new GhostHud(1,1,0);
        assertEquals(152, h.left(320,160));
        assertEquals(472, h.left(640,160));
        assertEquals(211, h.top(240,21));
    }

    @Test void persistsColorAndPositionAndRecoversFromInvalidSettings(@TempDir Path dir) throws Exception {
        Path path = dir.resolve("glowify/ghost-hud.properties");
        assertEquals(GhostHud.DEFAULT, GhostHud.load(path));
        var h = new GhostHud(.25,.75,0x00EEFF);
        h.save(path);
        assertEquals("#00EEFF",h.hex());
        assertEquals(h,GhostHud.load(path));
        Files.writeString(path,"x=NaN\ncolor=#00FF00");
        assertEquals(GhostHud.DEFAULT,GhostHud.load(path));
    }
}
