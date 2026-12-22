package io.github.pil4code.skynames;

import static io.github.pil4code.skynames.SettingsButton.*;

import java.util.function.Function;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Asks for one short name. The action returns what is wrong with it, or null. */
final class NameScreen extends EditorSheet {
    private final Screen parent;
    private final Function<String, String> action;
    private String value, problem;

    NameScreen(Screen parent, String title, String initial, Function<String, String> action) {
        super(Component.literal(title));
        this.parent = parent;
        this.value = initial;
        this.action = action;
    }

    @Override protected int contentHeight() { return 82; }
    private int w() { return Math.min(240, width - 12); }
    private int x() { return (width - w()) / 2; }

    @Override protected void init() {
        int x = x() + 10, y = sheetTop(), w = w() - 20;
        var name = addRenderableWidget(new EditBox(font, x, y + 24, w, 18, getTitle()));
        name.setMaxLength(DesignShare.NAME_LIMIT);
        name.setValue(value);
        name.setResponder(typed -> value = typed);
        addRenderableWidget(new SettingsButton("Cancel", x + w - 110, y + 58, 52, 17, button -> onClose()));
        enter = addRenderableWidget(new SettingsButton("Done", x + w - 54, y + 58, 54, 17, button -> {
            problem = action.apply(value.strip());
            if (problem == null) onClose();
        }));
        enter.setSelected(true);
        setInitialFocus(name);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
        g.fill(x(), sheetTop(), x() + w(), sheetTop() + contentHeight(), shell());
        g.text(font, getTitle(), x() + 10, sheetTop() + 10, text(), false);
        if (problem != null) g.text(font, problem, x() + 10, sheetTop() + 46, error(), false);
        super.extractRenderState(g, mouseX, mouseY, tick);
    }

    @Override public void onClose() { minecraft.setScreenAndShow(parent); }
}
