package com.yourname.levelcolors;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.IOException;

import static com.yourname.levelcolors.SettingsButton.*;

final class SupportSettingsScreen extends EditorSheet {
    private static final int HEIGHT = 199;
    private final Screen parent;
    private EditBox target;
    private String name;
    private String status;
    private boolean failed;

    SupportSettingsScreen(Screen parent) {
        super(Component.literal("Diagnostics and backups"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        control("Record diagnostics: " + (StylingDiagnostics.enabled ? "On" : "Off"), 25,
                "Record recent styling decisions locally while you play.", button -> {
            StylingDiagnostics.enabled = !StylingDiagnostics.enabled;
            if (!StylingDiagnostics.enabled) StylingDiagnostics.observations.clear();
            button.setMessage(Component.literal("Record diagnostics: " + (StylingDiagnostics.enabled ? "On" : "Off")));
        });
        target = addRenderableWidget(new EditBox(font, left() + 10, top() + 48,
                panelWidth() - 20, 18, Component.literal("Player IGN")));
        target.setMaxLength(16);
        target.setValue(name == null ? minecraft.getUser().getName() : name);
        target.setResponder(value -> name = value);
        help(48, 18, "Enter the original IGN, then look for its latest chat, tab, and overhead observations.");
        control("Copy backup", 112, "Copy saved profiles, ranges, presets, and settings as JSON.", button -> {
            try {
                minecraft.keyboardHandler.setClipboard(LevelColorsConfig.exportBackup());
                report("Backup JSON copied.", false);
            } catch (IOException exception) {
                report("Could not read the saved config.", true);
            }
        });
        control("Restore clipboard backup…", 134, "Replace saved settings from a SkyNames backup. A recovery copy is saved first.",
                button -> confirmRestore());
        var shortcut = addRenderableWidget(new net.minecraft.client.gui.components.StringWidget(left()+10,top()+157,panelWidth()-20,18,Component.literal("Screenshot shortcut in Minecraft Controls"),font));
        shortcut.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Bind Toggle SkyNames screenshot mode in Minecraft Controls. In SkyBlock it shows your tag, freezes Chroma, and shows other players' original text.")));
        addRenderableWidget(new SettingsButton("Back", left() + panelWidth() - 62, top() + 176, 52, 18, button -> onClose()));
    }

    private void confirmRestore() {
        String backup = minecraft.keyboardHandler.getClipboard();
        minecraft.setScreenAndShow(new ConfirmScreen(confirmed -> {
            if (!confirmed) {
                minecraft.setScreenAndShow(this);
            } else if (LevelColorsConfig.restoreBackup(backup)) {
                minecraft.gui.hud.getChat().rescaleChat();
                var restored = new SupportSettingsScreen(new SkyNamesSettingsScreen(new PersonalStyleScreen(null)));
                restored.report("Backup restored.", false);
                minecraft.setScreenAndShow(restored);
            } else {
                report("Invalid backup or save failed.", true);
                minecraft.setScreenAndShow(this);
            }
        }, Component.literal("Restore SkyNames backup?"),
                Component.literal("This replaces saved profiles, presets, ranges, and settings. Any open editor draft will close.")));
    }

    private void report(String message, boolean error) {
        status = message;
        failed = error;
    }

    private void control(String label, int y, String hint, SettingsButton.OnPress action) {
        addRenderableWidget(new SettingsButton(label, left() + 10, top() + y, panelWidth() - 20, 18, action));
        help(y, 18, hint);
    }

    private void help(int y, int height, String hint) {
        if (children().getLast() instanceof net.minecraft.client.gui.components.AbstractWidget widget) {
            widget.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(hint)));
        }
    }

    @Override protected int contentHeight() { return HEIGHT; }
    private int panelWidth() { return Math.min(width - 10, 350); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return sheetTop(); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = left(), y = top();
        graphics.fill(x, y, x + panelWidth(), y + HEIGHT, shell());
        graphics.fill(x, y, x + panelWidth(), y + 2, accent());
        graphics.text(font, getTitle(), x + 10, y + 10, text(), false);
        graphics.enableScissor(x + 9, y + 68, x + panelWidth() - 9, y + 108);
        int row = y + 73;
        for (var surface : DisplaySurfaces.Surface.values()) {
            String detail = StylingDiagnostics.enabled ? StylingDiagnostics.describe(target.getValue(), surface) : "Recording is off";
            graphics.text(font, surface.name() + " · " + detail, x + 10, row, muted(), false);
            row += 11;
        }
        graphics.disableScissor();
        graphics.text(font, "Screenshot mode · Minecraft key binds", x + 10, y + 162, muted(), false);
        if (status != null) graphics.text(font, status, x + 10, y + 182, failed ? error() : text(), false);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() { minecraft.setScreenAndShow(parent); }
}
