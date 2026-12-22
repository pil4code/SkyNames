package io.github.pil4code.skynames;

import static io.github.pil4code.skynames.SettingsButton.*;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Choose whose look to edit. */
final class PlayersScreen extends WorkspacePage {
    static final int ROWS = 5, HEIGHT = 250;
    /** More rows when there are more people and there is room for them. */
    static int extraRows(int items, int rows, int height) { return Math.clamp(Math.min(items - rows, (height - 16 - HEIGHT) / 19), 0, 6); }
    private String query = "";
    private int page;
    private List<String> keys = List.of();
    private EditBox search;

    PlayersScreen(PersonalStyleScreen owner) { super(Component.literal("Players"), owner, 1); }

    static void kinds(WorkspacePage page, int selected, int x, int y, int w, java.util.function.Consumer<SettingsButton> add) {
        EditorControls.segments(List.of("People", "Groups"), selected, x, y, w, 18, add, index -> {
            if (index != selected) page.minecraft().setScreenAndShow(index == 0 ? new PlayersScreen(page.workspace) : new GroupsScreen(page.workspace, null));
        });
    }

    private int w() { return Math.min(390, width - 8); }
    private int x() { return (width - w()) / 2; }
    @Override protected int contentHeight() { return HEIGHT + (rowsShown() - ROWS) * 19; }
    private int rowsShown() { return ROWS + extraRows(workspace.session.players().size(), ROWS, height); }

    @Override protected void init() {
        int x = x() + 8, y = sheetTop(), w = w() - 16;
        navigation(x() + 4, y, w() - 8);
        kinds(this, 0, x, y + 27, w, this::addRenderableWidget);
        addRenderableWidget(new SettingsButton("Your look", x, y + 49, w, 18, button -> edit(null)));
        var add = addRenderableWidget(new SettingsButton("Add by name…", x, y + 71, w / 2 - 2, 18, button ->
                minecraft.setScreenAndShow(new AddPlayerScreen(this, workspace, workspace::addPlayer))));
        add.setTooltip(Tooltip.create(Component.literal("Type a Minecraft name or UUID")));
        var lobby = addRenderableWidget(new SettingsButton("Pick from lobby…", x + w / 2 + 2, y + 71, w - w / 2 - 2, 18, button ->
                minecraft.setScreenAndShow(new LobbyPlayerScreen(this, savedNames(workspace), names -> {
                    var added = workspace.addPlayers(names);
                    // One person is most likely about to be styled. Several are more likely for a group.
                    if (added.size() == 1) edit(added.getFirst());
                    else minecraft.setScreenAndShow(this);
                }))));
        lobby.active = minecraft.getConnection() != null;
        keys = matches();
        boolean many = workspace.session.players().size() > rowsShown() || !query.isEmpty();
        if (many) {
            search = addRenderableWidget(new EditBox(font, x + 80, y + 93, w - 80, 15, Component.literal("Search")));
            search.setMaxLength(64);
            search.setValue(query);
            search.setHint(hint("Search"));
            search.setResponder(value -> {
                query = value;
                page = 0;
                clearWidgets();
                init();
                setFocused(search);
            });
        }
        page = Math.clamp(page, 0, Math.max(0, (keys.size() - 1) / rowsShown()));
        for (int row = 0; row < rowsShown() && page * rowsShown() + row < keys.size(); row++) {
            String key = keys.get(page * rowsShown() + row);
            var button = addRenderableWidget(new SettingsButton("", x, y + 111 + row * 19, w, 17, ignored -> edit(key)));
            String group = workspace.session.linkedGroup(key);
            button.setLook(shorten(workspace.playerLabel(key), 130) + "  →  ",
                    (workspace.session.displayed(key).preview(workspace.playerLabel(key), LevelColorsConfig.lastLevel(key), System.currentTimeMillis())));
            button.setTooltip(Tooltip.create(Component.literal(group == null ? "Edit this look" : "Wears the look of group " + group)));
        }
        if (keys.size() > rowsShown()) {
            addRenderableWidget(new SettingsButton("Previous", x, y + contentHeight() - 43, 60, 16, button -> turn(-1))).active = page > 0;
            addRenderableWidget(new SettingsButton("Next", x + w - 60, y + contentHeight() - 43, 60, 16, button -> turn(1))).active = (page + 1) * rowsShown() < keys.size();
        }
        saveBar(x(), w());
    }

    static java.util.Set<String> savedNames(PersonalStyleScreen workspace) {
        var names = new java.util.HashSet<String>();
        for (String key : workspace.session.players().keySet()) names.add(workspace.playerLabel(key).toLowerCase(Locale.ROOT));
        return names;
    }

    private void turn(int by) {
        page += by;
        clearWidgets();
        init();
    }

    private List<String> matches() {
        String typed = query.strip().toLowerCase(Locale.ROOT);
        String filter = typed.matches("[a-f0-9]{32}") ? PlayerOverrides.key(typed) : typed;
        return workspace.session.players().entrySet().stream().filter(entry -> (entry.getKey() + " "
                + Objects.toString(PlayerOverrides.knownName(minecraft, entry.getKey()), "") + " " + entry.getValue().alias())
                .toLowerCase(Locale.ROOT).contains(filter)).map(java.util.Map.Entry::getKey).toList();
    }

    private void edit(String key) {
        workspace.show(() -> workspace.session.openPlayer(key));
        minecraft.setScreenAndShow(workspace);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
        int x = x() + 8, y = sheetTop();
        g.fill(x(), y, x() + w(), y + contentHeight(), shell());
        g.text(font, "Saved players", x, y + 97, text(), false);
        if (keys.isEmpty()) {
            g.text(font, query.isEmpty() ? "Nobody yet. Add a friend to give them their own look." : "Nobody matches that search.", x, y + 116, muted(), false);
        }
        super.extractRenderState(g, mouseX, mouseY, tick);
        drawNavigation(g, mouseX, mouseY, tick);
        barText(g, "Tip: Alt+click a name in chat");
    }

    @Override public void onClose() { minecraft.setScreenAndShow(workspace); }
}
