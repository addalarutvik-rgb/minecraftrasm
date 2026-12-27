package dev.glowify.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.glowify.client.RerunTape.Result.*;

class RerunTapeTest {
    @Test void timerUsesGameTicks() {
        var tape = new RerunTape<Integer>();
        for (int i = 1; i <= 41; i++) {
            tape.add(i);
            assertEquals(i == 20 || i == 40, tape.updateTimer());
        }
    }

    @Test void replayOnceThenWaitForLanding() {
        var tape = new RerunTape<String>();
        tape.add("walk");
        tape.add("jump");
        assertEquals("walk", tape.next());
        assertEquals(RUNNING, tape.finishTick(true));
        assertEquals("jump", tape.next());
        assertEquals(RUNNING, tape.finishTick(false));
        assertNull(tape.next());
        assertEquals(LANDED, tape.finishTick(true));
    }

    @Test void cancelDiscardsOldFramesAndResetsLandingTimeout() {
        var tape = new RerunTape<String>();
        tape.add("discard");
        tape.clear();
        tape.add("retry");
        assertEquals("retry", tape.next());
        for (int i = 1; i < 600; i++) assertEquals(RUNNING, tape.finishTick(false));
        assertEquals(TIMEOUT, tape.finishTick(false));
        tape.clear();
        assertEquals(RUNNING, tape.finishTick(false));
    }
}
