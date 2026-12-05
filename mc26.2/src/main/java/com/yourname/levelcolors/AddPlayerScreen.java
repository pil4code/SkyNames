package com.yourname.levelcolors;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Function;

import static com.yourname.levelcolors.SettingsButton.*;

final class AddPlayerScreen extends EditorSheet {
    private final Screen parent;
    private final Function<String, String> addPlayer;
    private EditBox identifier;
    private SettingsButton addButton;
    private String value = "";
    private String error;

    AddPlayerScreen(Screen parent, Function<String, String> addPlayer) {
        super(Component.literal("Add player"));
        this.parent = parent;
        this.addPlayer = addPlayer;
    }

    @Override
    protected void init() {
        int x = left();
        int y = top();
        identifier = new EditBox(font, x + 13, y + 55, panelWidth() - 26, 20, Component.literal("Player IGN or UUID"));
        identifier.setMaxLength(36);
        identifier.setValue(value);
        identifier.setResponder(text -> {
            value = text;
            error = null;
            addButton.active = !text.isBlank();
        });
        addRenderableWidget(identifier);
        int right = x + panelWidth() - 13;
        var lobby = addRenderableWidget(new SettingsButton("From lobby…", x + 13, y + 100,
                Math.max(55, right - 136 - x - 13), 20, button ->
                minecraft.setScreenAndShow(new LobbyPlayerScreen(this, name -> {
                    value = name;
                    minecraft.setScreenAndShow(this);
                }))));
        lobby.active = minecraft.getConnection() != null;
        addRenderableWidget(new SettingsButton("Cancel", right - 132, y + 100, 62, 20, button -> onClose()));
        addButton = addRenderableWidget(new SettingsButton("Add player", right - 66, y + 100, 66, 20, button -> submit()));
        addButton.setSelected(true);
        addButton.active = !value.isBlank();
        setInitialFocus(identifier);
    }

    private void submit() {
        error = addPlayer.apply(value);
        if (error == null) {
            onClose();
        }
    }

    @Override protected int contentHeight() { return 132; }
    private int panelWidth() {
        return Math.min(width - 12, 274);
    }

    private int left() {
        return (width - panelWidth()) / 2;
    }

    private int top() {
        return sheetTop();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = left();
        int y = top();
        int right = x + panelWidth();
        graphics.fill(x, y, right, y + 132, shell());
        graphics.fill(x, y, right, y + 2, accent());
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.text(font, getTitle(), x + 13, y + 15, text(), false);
        graphics.text(font, "Minecraft IGN or UUID", x + 13, y + 42, muted(), false);
        if (error != null) {
            graphics.text(font, error, x + 13, y + 82, error(), false);
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreenAndShow(parent);
    }
}
