package dev.glowify.client;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class RerunMenu extends Screen {
    private enum View { LIST, EDIT, DELETE }
    private View view = View.LIST;
    private List<MacroStore.Entry> entries = List.of();
    private MacroStore.Entry selected;
    private int page, rows, left, top, span;
    private String draft = "", error = "";

    RerunMenu() { super(Component.literal("Saved reruns")); }

    private Button button(String label, int x, int y, int size, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
            .bounds(x, y, size, 20).build());
    }

    private void change(View next) {
        view = next;
        error = "";
        rebuildWidgets();
    }

    private void failure(IOException ex) {
        error = "Cannot access rerun files. See the game log.";
        System.getLogger("Glowify").log(System.Logger.Level.ERROR, error, ex);
    }

    @Override protected void init() {
        span = Math.min(width - 20, 440);
        left = (width - span) / 2;
        rows = Math.max(1, Math.min(8, (height - 96) / 30));
        top = (height - rows * 30) / 2;
        int center = width / 2;
        if (view != View.LIST) {
            int y = height / 2;
            if (view == View.EDIT) {
                EditBox name = addRenderableWidget(new EditBox(font, center - 120, y - 16, 240, 20, Component.literal("Name")));
                name.setMaxLength(40);
                name.setValue(draft);
                name.setResponder(s -> draft = s);
                setInitialFocus(name);
            }
            button(view == View.EDIT ? "Save" : "Confirm delete", center - 120, y + 16, 116, () -> {
                try {
                    if (view == View.DELETE) Rerun.macros.delete(selected);
                    else if (draft.isBlank()) { error = "Enter a name."; return; }
                    else Rerun.macros.rename(selected, draft);
                    change(View.LIST);
                } catch (IOException ex) { failure(ex); }
            });
            button("Cancel", center + 4, y + 16, 116, () -> change(View.LIST));
            return;
        }
        try { entries = Rerun.macros.list(); }
        catch (IOException ex) { failure(ex); }
        page = Math.min(page, Math.max(0, (entries.size() - 1) / rows));
        for (int i = 0; i < rows && page * rows + i < entries.size(); i++) {
            var entry = entries.get(page * rows + i);
            int y = top + i * 30 + 4;
            button("Play", left + span - 152, y, 45, () -> {
                try {
                    if (Rerun.playSaved(minecraft, entry)) onClose();
                    else error = "Finish your current action first.";
                } catch (IOException ex) { failure(ex); }
            });
            button("Edit", left + span - 103, y, 44, () -> {
                selected = entry;
                draft = entry.name();
                change(View.EDIT);
            });
            button("Delete", left + span - 55, y, 51, () -> {
                selected = entry;
                change(View.DELETE);
            });
        }
        int bottom = top + rows * 30 + 6;
        button("<", left, bottom, 32, () -> { page--; change(View.LIST); }).active = page > 0;
        button(">", left + span - 32, bottom, 32, () -> { page++; change(View.LIST); }).active = (page+1)*rows < entries.size();
        button("Ghost HUD", center - 92, bottom, 96, () -> minecraft.setScreen(new GhostHudScreen(this)));
        button("Done", center + 8, bottom, 84, this::onClose);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        int center = width / 2;
        if (view == View.LIST) {
            g.drawCenteredString(font, "Saved reruns  •  " + entries.size(), center, top - 33, 0xFFFFFFFF);
            g.drawCenteredString(font, "Play starts here and repeats recorded actions.", center, top - 18, 0xFFB2EADD);
            if (entries.isEmpty()) g.drawCenteredString(font, "Record your first run with /rerun macro", center, height / 2, 0xFFFFFFFF);
            for (int i = 0; i < rows && page * rows + i < entries.size(); i++) {
                var e = entries.get(page * rows + i);
                int y = top + i * 30;
                g.fill(left, y, left + span, y + 28, 0xD018252B);
                g.drawString(font, font.plainSubstrByWidth(e.name(), span - 164), left + 6, y + 4, 0xFFFFFFFF);
                g.drawString(font, String.format(Locale.ROOT, "%d ticks  •  %.1f s", e.ticks(), e.ticks()/20.0),
                    left + 6, y + 16, 0xFF85DCCA);
            }
        } else {
            g.drawCenteredString(font, view == View.EDIT ? "Edit rerun name" : "Delete this rerun permanently?",
                center, height/2 - 40, 0xFFFFFFFF);
            if (view == View.DELETE) g.drawCenteredString(font, font.plainSubstrByWidth(selected.name(), span),
                center, height/2 - 10, 0xFFFFB4A6);
        }
        if (!error.isEmpty()) g.drawCenteredString(font, error, center, height - 13, 0xFFFF9988);
        super.render(g, mx, my, delta);
    }

    @Override public boolean isPauseScreen() { return false; }
}
