package com.yourname.levelcolors;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static com.yourname.levelcolors.SettingsButton.*;

final class LobbyPlayerScreen extends EditorSheet {
    private static final int PAGE_SIZE = 4;
    private final Screen parent;
    private final Consumer<String> pick;
    private List<String> names = List.of();
    private final SettingsButton[] rows = new SettingsButton[PAGE_SIZE];
    private SettingsButton previous;
    private SettingsButton next;
    private String query = "";
    private int page;

    LobbyPlayerScreen(Screen parent, Consumer<String> pick) {
        super(Component.literal("Players in tab"));
        this.parent = parent;
        this.pick = pick;
    }

    @Override
    protected void init() {
        var connection = minecraft.getConnection();
        names = connection == null ? List.of() : connection.getListedOnlinePlayers().stream()
                .map(info -> info.getProfile().name())
                .filter(name -> PlayerOverrides.key(name) != null && !name.equalsIgnoreCase(minecraft.getUser().getName()))
                .distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
        int x = left();
        int y = top();
        int w = panelWidth();
        EditBox search = addRenderableWidget(new EditBox(font, x + 10, y + 25, w - 20, 18,
                Component.literal("Search by IGN")));
        search.setHint(Component.literal("Search by IGN"));
        search.setMaxLength(16);
        search.setValue(query);
        for (int i = 0; i < rows.length; i++) {
            rows[i] = addRenderableWidget(new SettingsButton("", x + 10, y + 49 + i * 19, w - 20, 17,
                    button -> pick.accept(button.getMessage().getString())));
        }
        previous = addRenderableWidget(new SettingsButton("<", x + 10, y + 129, 24, 18, button -> {
            page--;
            updateRows();
        }));
        next = addRenderableWidget(new SettingsButton(">", x + 38, y + 129, 24, 18, button -> {
            page++;
            updateRows();
        }));
        addRenderableWidget(new SettingsButton("Back", x + w - 66, y + 129, 56, 18, button -> onClose()));
        search.setResponder(value -> {
            query = value;
            page = 0;
            updateRows();
        });
        updateRows();
        setInitialFocus(search);
    }

    private void updateRows() {
        String filter = query.strip().toLowerCase(Locale.ROOT);
        List<String> matches = names.stream().filter(name -> name.toLowerCase(Locale.ROOT).contains(filter)).toList();
        page = Math.min(page, Math.max(0, (matches.size() - 1) / PAGE_SIZE));
        for (int i = 0; i < rows.length; i++) {
            int index = page * PAGE_SIZE + i;
            rows[i].visible = index < matches.size();
            rows[i].active = rows[i].visible;
            if (rows[i].visible) {
                rows[i].setMessage(Component.literal(matches.get(index)));
            }
        }
        previous.active = page > 0;
        next.active = (page + 1) * PAGE_SIZE < matches.size();
    }

    @Override protected int contentHeight() { return 155; }
    private int panelWidth() { return Math.min(width - 12, 238); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return sheetTop(); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = left();
        int y = top();
        graphics.fill(x, y, x + panelWidth(), y + 155, shell());
        graphics.fill(x, y, x + panelWidth(), y + 2, accent());
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.text(font, getTitle(), x + 10, y + 10, text(), false);
        if (!rows[0].visible) {
            graphics.text(font, "No matching players", x + 10, y + 55, muted(), false);
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreenAndShow(parent);
    }
}
