package com.yourname.levelcolors;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

import static com.yourname.levelcolors.SettingsButton.*;

final class DisplayOptionsScreen extends EditorSheet {
    private static final int HEIGHT = 170;
    private final Screen parent;
    private final Consumer<DisplaySurfaces> apply;
    private boolean tab;
    private boolean chat;
    private boolean overhead;

    DisplayOptionsScreen(Screen parent, DisplaySurfaces display, Consumer<DisplaySurfaces> apply) {
        super(Component.literal("Show on"));
        this.parent = parent;
        this.apply = apply;
        tab = display.tab();
        chat = display.chat();
        overhead = display.overhead();
    }

    @Override
    protected void init() {
        int x = left();
        int y = top();
        int w = panelWidth();
        toggle("Tab", tab, x + 12, y + 48, w - 24, enabled -> tab = enabled);
        toggle("Chat", chat, x + 12, y + 72, w - 24, enabled -> chat = enabled);
        toggle("Nametag", overhead, x + 12, y + 96, w - 24, enabled -> overhead = enabled);
        int right = x + w - 12;
        addRenderableWidget(new SettingsButton("Cancel", right - 124, y + 136, 56, 20, button -> onClose()));
        var done = addRenderableWidget(new SettingsButton("Done", right - 62, y + 136, 62, 20, button -> {
            apply.accept(new DisplaySurfaces(tab, chat, overhead));
            onClose();
        }));
        done.setSelected(true);
    }

    private void toggle(String label, boolean active, int x, int y, int width, Consumer<Boolean> update) {
        addRenderableWidget(EditorControls.toggle(label,active,x,y,width,19,update));
    }

    @Override protected int contentHeight() { return HEIGHT; }
    private int panelWidth() { return Math.min(width - 12, 260); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return sheetTop(); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = left();
        int y = top();
        graphics.fill(x, y, x + panelWidth(), y + HEIGHT, shell());
        graphics.fill(x, y, x + panelWidth(), y + 2, accent());
        EditorControls.card(graphics,"Choose where this profile is styled",x+6,y+26,panelWidth()-12,95);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.text(font, getTitle(), x + 12, y + 12, text(), false);

    }

    @Override
    public void onClose() {
        minecraft.setScreenAndShow(parent);
    }
}
