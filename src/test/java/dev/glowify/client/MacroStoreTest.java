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
        return new MacroStore.Frame(new Input(a,!a,a,!a,a,!a,a), 385.125f, -61.75f, !a, a ? 0 : 8, a,!a,a,!a, null);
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

    @Test void previousReleaseFilesSurviveUpgradeAndSnapshotIsNotOverwritten() throws IOException {
        Path root = Files.createDirectories(dir.resolve("reruns"));
        var store = new MacroStore(root);
        for (String version : List.of("1.6.0", "1.7.0")) {
            try (var in = getClass().getResourceAsStream("/reruns/" + version + ".bin")) {
                Files.copy(in, root.resolve(java.util.UUID.randomUUID() + ".rerun"));
            }
        }
        store.backupForVersion("1.8.0");
        var runs = store.list();
        assertEquals(2, runs.size());
        try (var zip = new java.util.zip.ZipFile(dir.resolve("rerun-backups/glowify-1.8.0.zip").toFile())) {
            for (var run : runs) {
                String filename = run.id() + ".rerun";
                assertEquals(25, store.read(run.id()).size());
                assertArrayEquals(Files.readAllBytes(root.resolve(filename)), zip.getInputStream(zip.getEntry(filename)).readAllBytes());
            }
        }
        store.delete(runs.getFirst());
        store.backupForVersion("1.8.0");
        store.backupForVersion("1.9.0");
        try (var first = new java.util.zip.ZipFile(dir.resolve("rerun-backups/glowify-1.8.0.zip").toFile());
             var next = new java.util.zip.ZipFile(dir.resolve("rerun-backups/glowify-1.9.0.zip").toFile())) {
            assertEquals(2, first.size());
            assertEquals(1, next.size());
        }
        assertEquals(1,store.list().size());
    }

    @Test void threePlacementsKeepTimingFacesAndSourceAcrossRename() throws IOException {
        var store = new MacroStore(dir);
        var frames = new java.util.ArrayList<MacroStore.Frame>();
        for (int i = 0; i < 12; i++) {
            var hit = i % 4 == 0 ? new MacroStore.Place("minecraft:dirt", i != 8, -i, -1, 3, "UP", .25, 1, .75) : null;
            frames.add(new MacroStore.Frame(Input.EMPTY, 90, 45, true, 3, false, false, false, false, hit));
        }
        var entry = store.save("Bridge", frames);
        store.rename(entry, "Bridge 2");
        assertEquals(frames, new MacroStore(dir).read(entry.id()));
    }
}
