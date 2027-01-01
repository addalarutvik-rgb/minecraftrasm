package dev.glowify.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

record GhostHud(double x, double y, int rgb) {
    static final GhostHud DEFAULT = new GhostHud(.5, 0, 0x83F5D1);
    static final int MARGIN = 8;

    GhostHud {
        if (!Double.isFinite(x) || !Double.isFinite(y) || x < 0 || x > 1 || y < 0 || y > 1
                || rgb < 0 || rgb > 0xFFFFFF) throw new IllegalArgumentException("Invalid HUD settings");
    }

    static String xyz(double x, double y, double z) {
        return String.format(Locale.ROOT, "X %.3f   Y %.3f   Z %.3f", x, y, z);
    }

    static String angles(float yaw, float pitch) {
        float wrapped = yaw % 360;
        if (wrapped >= 180) wrapped -= 360;
        if (wrapped < -180) wrapped += 360;
        return String.format(Locale.ROOT, "Yaw %.1f°   Pitch %.1f°", wrapped, pitch);
    }

    int left(int width, int textWidth) { return offset(x, width, textWidth); }
    int top(int height, int textHeight) { return offset(y, height, textHeight); }
    private static int offset(double fraction, int size, int extent) {
        return MARGIN + (int)Math.round(fraction * Math.max(0, size - extent - 2*MARGIN));
    }

    static double fraction(double center, int size, int extent) {
        int room = size - extent - 2*MARGIN;
        if (room <= 0) return .5;
        return Math.clamp((center - MARGIN - extent / 2.0) / room, 0, 1);
    }

    String hex() { return String.format(Locale.ROOT, "#%06X", rgb); }

    static GhostHud load(Path path) {
        if (!Files.isRegularFile(path)) return DEFAULT;
        Properties p = new Properties();
        try (var in = Files.newBufferedReader(path)) {
            p.load(in);
            return new GhostHud(Double.parseDouble(p.getProperty("x", ".5")),
                Double.parseDouble(p.getProperty("y", "0")), Integer.decode(p.getProperty("color", DEFAULT.hex())));
        } catch (IOException | IllegalArgumentException ex) {
            return DEFAULT;
        }
    }

    void save(Path path) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, "x=" + x + "\ny=" + y + "\ncolor=" + hex() + "\n");
    }
}
