package dev.glowify.client;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import net.minecraft.world.entity.player.Input;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MacroStoreTest {
    @TempDir Path dir;
    private static MacroStore.Frame sample(boolean a) {
        return new MacroStore.Frame(new Input(a,!a,a,!a,a,!a,a), 385.125f, -61.75f, !a, a ? 0 : 8, a,!a,a,!a);
    }

    @Test void preservesEveryInputAcrossRestartEditAndDelete() throws IOException {
        var store = new MacroStore(dir);
        var frames = List.of(sample(true),sample(false));
        var first = store.save("Run", frames);
        var second = store.save("Run", frames);
        var reopened = new MacroStore(dir);
        assertEquals(2,reopened.list().size());
        assertEquals(frames,reopened.read(first.id()));
        reopened.rename(first, "  Parkour 1  ");
        assertTrue(store.list().stream().anyMatch(e -> e.name().equals("Parkour 1") && e.id().equals(first.id())));
        assertEquals(frames,store.read(first.id()));
        store.delete(first);
        assertEquals(List.of(second),reopened.list());
    }

    @Test void invalidChangesLeaveOldRecordingIntact() throws IOException {
        var store = new MacroStore(dir);
        var run = store.save("Run", List.of(sample(true)));
        assertThrows(IOException.class, () -> store.rename(run, "  "));
        assertThrows(IOException.class, () -> store.save("Empty",List.of()));
        assertEquals(List.of(run),store.list());
        var file = dir.resolve(run.id()+".rerun");
        try (var channel = Files.newByteChannel(file, StandardOpenOption.WRITE)) {
            channel.truncate(Files.size(file)-1);
        }
        assertThrows(IOException.class, () -> store.read(run.id()));
    }
}
