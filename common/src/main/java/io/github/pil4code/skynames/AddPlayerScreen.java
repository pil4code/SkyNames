package io.github.pil4code.skynames;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Function;

import static io.github.pil4code.skynames.SettingsButton.*;

final class AddPlayerScreen extends EditorSheet {
    private final Screen parent;
    /** Opened once the player is added. */
    private final Screen done;
    private final Function<String, String> addPlayer;
    private EditBox identifier;
    private SettingsButton addButton;
    private String value = "";
    private String error;

    AddPlayerScreen(Screen parent, Screen done, Function<String, String> addPlayer) {
        super(Component.literal("Add player"));
        this.parent = parent;
        this.done = done;
        this.addPlayer = addPlayer;
    }

    @Override
    protected void init() {
        int x = left();
        int y = top();
        identifier = new EditBox(font, x + 13, y + 55, panelWidth() - 26, 20, Component.literal("Player name or UUID"));
        identifier.setMaxLength(36);
        identifier.setValue(value);
        identifier.setResponder(text -> {
            value = text;
            error = null;
            addButton.active = !text.isBlank();
        });
        addRenderableWidget(identifier);
        int right = x + panelWidth() - 13;
        addRenderableWidget(new SettingsButton("Cancel", right - 132, y + 100, 62, 20, button -> onClose()));
        addButton = addRenderableWidget(new SettingsButton("Add player", right - 66, y + 100, 66, 20, button -> submit()));
        addButton.setSelected(true);
        enter = addButton;
        addButton.active = !value.isBlank();
        setInitialFocus(identifier);
    }

    private void submit() {
        error = addPlayer.apply(value);
        if (error == null) {
            minecraft.setScreenAndShow(done);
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
        graphics.text(font, "Minecraft name or UUID", x + 13, y + 42, muted(), false);
        if (error != null) {
            graphics.text(font, error, x + 13, y + 82, error(), false);
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreenAndShow(parent);
    }
}
