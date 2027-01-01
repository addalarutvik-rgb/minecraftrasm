package dev.glowify.client;

import java.io.IOException;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

final class GhostHudScreen extends Screen {
    private static final String SAMPLE = GhostHud.xyz(123.456, 64, -789.123);
    private static final String LOOK = GhostHud.angles(-94.2f, 15.5f);
    private final Screen parent;
    private GhostHud draft = Rerun.hud;
    private String color = draft.hex();
    private boolean moving, dragging;
    private String error = "";

    GhostHudScreen(Screen parent) {
        super(Component.literal("Ghost HUD"));
        this.parent = parent;
    }

    private static int textHeight(Font font) { return 2 * font.lineHeight + 3; }

    static void drawHud(GuiGraphics g, Font font, GhostHud hud, String xyz, String angles) {
        int w = Math.max(font.width(xyz), font.width(angles));
        int h = textHeight(font);
        int x = hud.left(g.guiWidth(), w), y = hud.top(g.guiHeight(), h);
        g.fill(x - 4, y - 3, x + w + 4, y + h + 2, 0xA012161C);
        g.drawString(font, xyz, x, y, 0xFF000000 | hud.rgb());
        g.drawString(font, angles, x, y + font.lineHeight + 3, 0xFF000000 | hud.rgb());
    }

    private void button(String label, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, w, 20).build());
    }

    @Override protected void init() {
        if (moving) return;
        int cx = width / 2, cy = height / 2;
        EditBox field = addRenderableWidget(new EditBox(font, cx - 32, cy - 19, 86, 20, Component.literal("Hex color")));
        field.setMaxLength(7);
        field.setValue(color);
        field.setResponder(value -> {
            color = value;
            if (color.matches("#?[0-9a-fA-F]{6}")) {
                draft = new GhostHud(draft.x(), draft.y(), Integer.parseInt(color.replace("#", ""), 16));
                error = "";
            } else error = "Enter six hex digits, for example #FFAA00";
        });
        button("Move HUD", cx - 105, cy + 9, 103, () -> {
            moving = true;
            rebuildWidgets();
        });
        button("Reset", cx + 2, cy + 9, 103, () -> {
            draft = GhostHud.DEFAULT;
            field.setValue(draft.hex());
        });
        button("Save", cx - 105, cy + 36, 103, () -> {
            if (!color.matches("#?[0-9a-fA-F]{6}")) return;
            try {
                draft.save(Rerun.HUD_FILE);
                Rerun.hud = draft;
                onClose();
            } catch (IOException ex) { error = "Unable to save HUD settings."; }
        });
        button("Cancel", cx + 2, cy + 36, 103, this::onClose);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        int cx = width / 2, cy = height / 2;
        if (moving) {
            if (!dragging) g.drawCenteredString(font, "Click or drag to position, then release", cx, cy, 0xFFFFFFFF);
            drawHud(g, font, draft, SAMPLE, LOOK);
            return;
        }
        g.drawCenteredString(font, title, cx, cy - 76, 0xFFFFFFFF);
        g.drawCenteredString(font, SAMPLE, cx, cy - 54, 0xFF000000 | draft.rgb());
        g.drawCenteredString(font, LOOK, cx, cy - 42, 0xFF000000 | draft.rgb());
        g.drawString(font, "Color", cx - 76, cy - 13, 0xFFFFFFFF);
        g.fill(cx + 61, cy - 17, cx + 77, cy - 1, 0xFF000000 | draft.rgb());
        if (!error.isEmpty()) g.drawCenteredString(font, error, cx, cy + 64, 0xFFFF9999);
        super.render(g, mx, my, delta);
    }

    private void position(MouseButtonEvent e) {
        int w = Math.max(font.width(SAMPLE), font.width(LOOK));
        draft = new GhostHud(GhostHud.fraction(e.x(), width, w),
            GhostHud.fraction(e.y(), height, textHeight(font)), draft.rgb());
    }

    @Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        if (!moving || e.button() != 0) return super.mouseClicked(e, twice);
        dragging = true;
        position(e);
        return true;
    }

    @Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (!dragging) return super.mouseDragged(e, dx, dy);
        position(e);
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent e) {
        if (!dragging || e.button() != 0) return super.mouseReleased(e);
        position(e);
        moving = dragging = false;
        rebuildWidgets();
        return true;
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
