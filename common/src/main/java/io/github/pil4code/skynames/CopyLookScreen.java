package io.github.pil4code.skynames;

import static io.github.pil4code.skynames.SettingsButton.*;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Copies another profile's look into the one that is open. */
final class CopyLookScreen extends EditorSheet {
    private static final int ROWS = 6;
    private final PersonalStyleScreen owner;
    private final List<String> keys = new ArrayList<>();
    private int page;

    CopyLookScreen(PersonalStyleScreen owner) {
        super(Component.literal("Copy a look from"));
        this.owner = owner;
        keys.add(null);
        keys.addAll(owner.session.players().keySet());
        if (!owner.session.isGroup()) keys.remove(owner.session.player());
    }

    @Override protected int contentHeight() { return 164; }
    private int w() { return Math.min(260, width - 12); }
    private int x() { return (width - w()) / 2; }

    @Override protected void init() {
        int x = x() + 10, y = sheetTop(), w = w() - 20;
        for (int row = 0; row < ROWS && page * ROWS + row < keys.size(); row++) {
            String key = keys.get(page * ROWS + row);
            var button = addRenderableWidget(new SettingsButton("", x, y + 24 + row * 19, w, 17, ignored -> {
                owner.session.style(owner.session.displayed(key).variant(owner.session.place()), null);
                minecraft.setScreenAndShow(owner);
            }));
            button.setLook(shorten(owner.playerLabel(key), 100) + "  →  ",
                    (owner.session.displayed(key).preview(owner.playerLabel(key), key == null ? -1 : LevelColorsConfig.lastLevel(key), System.currentTimeMillis())));
        }
        if (keys.size() > ROWS) {
            addRenderableWidget(new SettingsButton("Previous", x, y + 141, 58, 17, button -> turn(-1))).active = page > 0;
            addRenderableWidget(new SettingsButton("Next", x + 61, y + 141, 40, 17, button -> turn(1))).active = (page + 1) * ROWS < keys.size();
        }
        addRenderableWidget(new SettingsButton("Cancel", x + w - 52, y + 141, 52, 17, button -> onClose()));
    }

    private void turn(int by) {
        page += by;
        clearWidgets();
        init();
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
        int y = sheetTop();
        g.fill(x(), y, x() + w(), y + contentHeight(), shell());
        g.text(font, getTitle(), x() + 10, y + 9, text(), false);
        super.extractRenderState(g, mouseX, mouseY, tick);
    }

    @Override public void onClose() { minecraft.setScreenAndShow(owner); }
}
