package io.github.pil4code.skynames;

import static io.github.pil4code.skynames.SettingsButton.*;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Tick any number of players who are in the lobby right now. */
final class LobbyPlayerScreen extends EditorSheet {
    private static final int ROWS = 7;
    private final Screen parent;
    private final Consumer<List<String>> done;
    private final Set<String> hidden, picked = new LinkedHashSet<>();
    private List<String> names = List.of();
    private String query = "";
    private int page;

    /** Players whose lowercase name is in hidden are left out, because they are already added. */
    LobbyPlayerScreen(Screen parent, Set<String> hidden, Consumer<List<String>> done) {
        super(Component.literal("Players in this lobby"));
        this.parent = parent;
        this.hidden = hidden;
        this.done = done;
    }

    @Override protected int contentHeight() { return 208; }
    private int w() { return Math.min(width - 12, 250); }
    private int x() { return (width - w()) / 2; }

    @Override protected void init() {
        var connection = minecraft.getConnection();
        names = connection == null ? List.of() : connection.getListedOnlinePlayers().stream().map(info -> info.getProfile().name())
                .filter(name -> PlayerOverrides.key(name) != null && !name.equalsIgnoreCase(minecraft.getUser().getName())
                        && !hidden.contains(name.toLowerCase(Locale.ROOT)))
                .distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
        int x = x() + 10, y = sheetTop(), w = w() - 20;
        var search = addRenderableWidget(new EditBox(font, x, y + 22, w, 17, Component.literal("Search")));
        search.setHint(hint("Search"));
        search.setMaxLength(16);
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            page = 0;
            rebuild();
        });
        var shown = matches();
        page = Math.clamp(page, 0, Math.max(0, (shown.size() - 1) / ROWS));
        for (int row = 0; row < ROWS && page * ROWS + row < shown.size(); row++) {
            String name = shown.get(page * ROWS + row);
            boolean on = picked.contains(name);
            addRenderableWidget(new SettingsButton((on ? "✓ " : "") + name, x, y + 43 + row * 19, w, 17, button -> {
                if (!picked.remove(name)) picked.add(name);
                rebuild();
            })).setSelected(on);
        }
        int bottom = y + contentHeight() - 24;
        if (shown.size() > ROWS) {
            addRenderableWidget(new SettingsButton("<", x, bottom, 22, 17, button -> { page--; rebuild(); })).active = page > 0;
            addRenderableWidget(new SettingsButton(">", x + 25, bottom, 22, 17, button -> { page++; rebuild(); })).active = (page + 1) * ROWS < shown.size();
        }
        addRenderableWidget(new SettingsButton("Cancel", x + w - 122, bottom, 50, 17, button -> onClose()));
        var add = addRenderableWidget(new SettingsButton(picked.isEmpty() ? "Add" : "Add " + picked.size(), x + w - 68, bottom, 68, 17, button ->
                done.accept(new ArrayList<>(picked))));
        add.active = !picked.isEmpty();
        add.setSelected(true);
    }

    private List<String> matches() {
        String filter = query.strip().toLowerCase(Locale.ROOT);
        return names.stream().filter(name -> name.toLowerCase(Locale.ROOT).contains(filter)).toList();
    }

    private void rebuild() {
        boolean typing = getFocused() instanceof EditBox;
        clearWidgets();
        init();
        if (typing) children().stream().filter(EditBox.class::isInstance).findFirst().ifPresent(this::setFocused);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
        int y = sheetTop();
        g.fill(x(), y, x() + w(), y + contentHeight(), shell());
        g.text(font, getTitle(), x() + 10, y + 8, text(), false);
        if (matches().isEmpty()) g.text(font, names.isEmpty() ? "Nobody new is here" : "Nobody matches that", x() + 10, y + 48, muted(), false);
        super.extractRenderState(g, mouseX, mouseY, tick);
    }

    @Override public void onClose() { minecraft.setScreenAndShow(parent); }
}
