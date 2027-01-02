package dev.glowify.client;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.minecraft.world.entity.player.Input;

/** One file per recording. Display names never form part of the file path. */
final class MacroStore {
    // Hit coordinates are relative to the clicked block. The block itself is relative to the run start.
    record Place(String item, boolean virtual, int dx, int dy, int dz, String face,
                 double x, double y, double z) {
        private static Place read(DataInputStream in) throws IOException {
            var p = new Place(in.readUTF(), in.readBoolean(), in.readInt(), in.readInt(), in.readInt(),
                in.readUTF(), in.readDouble(), in.readDouble(), in.readDouble());
            if (p.item.length() > 256 || !List.of("UP","DOWN","EAST","WEST","NORTH","SOUTH").contains(p.face)
                    || !valid(p.x) || !valid(p.y) || !valid(p.z)) throw new IOException("Invalid placement");
            return p;
        }
        private static boolean valid(double n) { return n >= -1 && n <= 2; }
        private void write(DataOutputStream out) throws IOException {
            out.writeUTF(item);
            out.writeBoolean(virtual);
            out.writeInt(dx);
            out.writeInt(dy);
            out.writeInt(dz);
            out.writeUTF(face);
            out.writeDouble(x);
            out.writeDouble(y);
            out.writeDouble(z);
        }
    }

    record Frame(Input keys, float yaw, float pitch, boolean sprint, int slot,
                 boolean attack, boolean mine, boolean use, boolean hold, Place place) {}
    record Entry(UUID id, String name, long created, int ticks) {}
    private static final int LEGACY = 0x47520101;
    private static final int FORMAT = 0x47520102;
    static final int MAX_TICKS = 72000;
    private final Path root;

    MacroStore(Path root) { this.root = root; }
    private Path file(UUID id) { return root.resolve(id + ".rerun"); }

    // Snapshot original bytes before decoding so even unknown formats survive an upgrade.
    void backupForVersion(String version) throws IOException {
        if (!Files.isDirectory(root)) return;
        Path backups = root.resolveSibling("rerun-backups");
        Path target = backups.resolve("glowify-" + version.replaceAll("[^a-zA-Z0-9._-]", "_") + ".zip");
        if (Files.exists(target)) return;
        try (var paths = Files.newDirectoryStream(root, "*.rerun")) {
            var files = new ArrayList<Path>();
            for (Path path : paths) {
                if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) files.add(path);
            }
            if (files.isEmpty()) return;
            Files.createDirectories(backups);
            Path tmp = Files.createTempFile(backups, "upgrade-", ".tmp");
            try {
                try (var zip = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
                    for (Path path : files) {
                        zip.putNextEntry(new ZipEntry(path.getFileName().toString()));
                        Files.copy(path, zip);
                        zip.closeEntry();
                    }
                }
                Files.move(tmp, target);
            } finally {
                Files.deleteIfExists(tmp);
            }
        }
    }

    List<Entry> list() throws IOException {
        List<Entry> entries = new ArrayList<>();
        if (!Files.exists(root)) return entries;
        try (var paths = Files.newDirectoryStream(root, "*.rerun")) {
            for (Path path : paths) {
                try (var in = open(path)) {
                    String filename = path.getFileName().toString();
                    entries.add(header(UUID.fromString(filename.substring(0, filename.length()-6)), in));
                } catch (IOException | IllegalArgumentException badFile) {
                    System.getLogger("Glowify").log(System.Logger.Level.WARNING, "Skipping invalid rerun " + path, badFile);
                }
            }
        }
        entries.sort(Comparator.comparingLong(Entry::created).reversed());
        return entries;
    }

    private DataInputStream open(Path path) throws IOException {
        return new DataInputStream(new BufferedInputStream(Files.newInputStream(path)));
    }

    private Entry header(UUID id, DataInputStream in) throws IOException {
        int format = in.readInt();
        if (format != FORMAT && format != LEGACY) throw new IOException("Unknown rerun format");
        Entry e = new Entry(id, in.readUTF(), in.readLong(), in.readInt());
        if (e.name().isBlank() || e.name().length() > 40 || e.ticks() < 1 || e.ticks() > MAX_TICKS)
            throw new IOException("Invalid rerun");
        return e;
    }

    List<Frame> read(UUID id) throws IOException {
        try (var in = open(file(id))) {
            in.mark(4);
            boolean legacy = in.readInt() == LEGACY;
            in.reset();
            Entry e = header(id, in);
            var frames = new ArrayList<Frame>(e.ticks());
            for (int i = 0; i < e.ticks(); i++) {
                int b = in.readUnsignedShort();
                float yaw = in.readFloat(), pitch = in.readFloat();
                int slot = in.readUnsignedByte();
                if (slot > 8 || !Float.isFinite(yaw) || !Float.isFinite(pitch) || Math.abs(pitch) > 90 || b > (legacy ? 4095 : 8191))
                    throw new IOException("Invalid rerun frame");
                Input keys = new Input((b&1)!=0, (b&2)!=0, (b&4)!=0, (b&8)!=0, (b&16)!=0, (b&32)!=0, (b&64)!=0);
                frames.add(new Frame(keys, yaw, pitch, (b&128)!=0, slot, (b&256)!=0, (b&512)!=0, (b&1024)!=0, (b&2048)!=0,
                    (b&4096)!=0 ? Place.read(in) : null));
            }
            return frames;
        }
    }

    Entry save(String name, List<Frame> frames) throws IOException {
        return write(new Entry(UUID.randomUUID(), name.strip(), System.currentTimeMillis(), frames.size()), frames);
    }

    void rename(Entry e, String name) throws IOException {
        write(new Entry(e.id(), name.strip(), e.created(), e.ticks()), read(e.id()));
    }

    void delete(Entry e) throws IOException { Files.delete(file(e.id())); }

    private Entry write(Entry e, List<Frame> frames) throws IOException {
        if (e.name().isBlank() || e.name().length() > 40 || frames.isEmpty() || frames.size() > MAX_TICKS
                || frames.size() != e.ticks()) throw new IOException("Invalid rerun");
        Files.createDirectories(root);
        Path tmp = Files.createTempFile(root, "save-", ".tmp");
        try {
            try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
                out.writeInt(FORMAT);
                out.writeUTF(e.name());
                out.writeLong(e.created());
                out.writeInt(e.ticks());
                for (Frame f : frames) {
                    Input k = f.keys();
                    out.writeShort((k.forward()?1:0) | (k.backward()?2:0) | (k.left()?4:0) | (k.right()?8:0)
                        | (k.jump()?16:0) | (k.shift()?32:0) | (k.sprint()?64:0) | (f.sprint()?128:0)
                        | (f.attack()?256:0) | (f.mine()?512:0) | (f.use()?1024:0) | (f.hold()?2048:0)
                        | (f.place()!=null?4096:0));
                    out.writeFloat(f.yaw());
                    out.writeFloat(f.pitch());
                    out.writeByte(f.slot());
                    if (f.place() != null) f.place().write(out);
                }
            }
            try {
                Files.move(tmp, file(e.id()), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, file(e.id()), StandardCopyOption.REPLACE_EXISTING);
            }
            return e;
        } finally { Files.deleteIfExists(tmp); }
    }
}
