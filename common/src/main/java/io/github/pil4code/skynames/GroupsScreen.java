package io.github.pil4code.skynames;

import static io.github.pil4code.skynames.SettingsButton.*;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;

/** One look for several players: a list of groups, or the members of one group. */
final class GroupsScreen extends WorkspacePage {
    private int fewest() { return group == null ? 5 : 4; }
    private int rowsShown() {
        return fewest() + PlayersScreen.extraRows(group == null ? session.groups().size() : session.players().size(), fewest(), height);
    }
    private final EditorSession session;
    private String group;
    private String typed = "", problem;
    private int page;
    private List<String> rows = List.of(), order;

    GroupsScreen(PersonalStyleScreen owner, String group) {
        super(Component.literal("Groups"), owner, 1);
        this.session = owner.session;
        this.group = group;
    }

    private int w() { return Math.min(390, width - 8); }
    private int x() { return (width - w()) / 2; }
    @Override protected int contentHeight() { return PlayersScreen.HEIGHT + (rowsShown() - fewest()) * 19; }
    private void open(String name) { minecraft.setScreenAndShow(new GroupsScreen(workspace, name)); }
    private void refresh() {
        clearWidgets();
        init();
    }

    @Override protected void init() {
        int x = x() + 8, y = sheetTop(), w = w() - 16;
        navigation(x() + 4, y, w() - 8);
        PlayersScreen.kinds(this, 1, x, y + 27, w, this::addRenderableWidget);
        if (group == null) list(x, y, w);
        else members(x, y, w);
        page = Math.clamp(page, 0, Math.max(0, (rows.size() - 1) / rowsShown()));
        for (int row = 0; row < rowsShown() && page * rowsShown() + row < rows.size(); row++) row(rows.get(page * rowsShown() + row), x, y + (group == null ? 111 : 130) + row * 19, w);
        saveBar(x(), w());
        if (rows.size() > rowsShown()) {
            addRenderableWidget(new SettingsButton("Previous", x, y + contentHeight() - 43, 60, 16, button -> { page--; refresh(); })).active = page > 0;
            addRenderableWidget(new SettingsButton("Next", x + w - 60, y + contentHeight() - 43, 60, 16, button -> { page++; refresh(); })).active = (page + 1) * rowsShown() < rows.size();
        }
    }

    private void list(int x, int y, int w) {
        rows = new ArrayList<>(session.groups());
        var name = addRenderableWidget(new EditBox(font, x, y + 71, w - 90, 18, Component.literal("Group name")));
        name.setMaxLength(DesignShare.NAME_LIMIT);
        name.setValue(typed);
        name.setHint(hint("Group name, like Guild or Friends"));
        name.setResponder(value -> typed = value);
        enter = addRenderableWidget(new SettingsButton("Create group", x + w - 86, y + 71, 86, 18, button -> {
            String chosen = typed.strip();
            if (create()) open(chosen);
        }));
        enter.setSelected(true);
    }

    private void members(int x, int y, int w) {
        rows = new ArrayList<>(session.players().keySet());
        // Members first, so it is clear who is in. The order then stays, so nobody moves under the mouse.
        if (order == null) {
            order = new ArrayList<>(rows);
            order.sort(java.util.Comparator.comparing(key -> !session.members(group).contains(key)));
        }
        order.retainAll(rows);
        rows.removeAll(order);
        order.addAll(0, rows);
        rows = order;
        var name = addRenderableWidget(new EditBox(font, x, y + 92, w - 148, 17, Component.literal("Player name")));
        name.setMaxLength(36);
        name.setValue(typed);
        name.setHint(hint("Add someone by name"));
        name.setResponder(value -> typed = value);
        enter = addRenderableWidget(new SettingsButton("Add", x + w - 145, y + 92, 40, 17, button -> {
            addTyped();
            refresh();
            children().stream().filter(EditBox.class::isInstance).findFirst().ifPresent(this::setFocused);
        }));
        enter.setSelected(true);
        var lobby = addRenderableWidget(new SettingsButton("From this lobby…", x + w - 102, y + 92, 102, 17, button -> {
            var inside = new java.util.HashSet<String>();
            for (String key : session.members(group)) inside.add(workspace.playerLabel(key).toLowerCase(java.util.Locale.ROOT));
            minecraft.setScreenAndShow(new LobbyPlayerScreen(this, inside, names -> {
                join(workspace.addPlayers(names));
                minecraft.setScreenAndShow(this);
            }));
        }));
        lobby.active = minecraft.getConnection() != null;
        int quarter = w / 4;
        addRenderableWidget(new SettingsButton("All groups", x, y + 71, quarter - 2, 18, button -> open(null)));
        addRenderableWidget(new SettingsButton(session.hasDesign(group) ? "Edit look" : "Create look", x + quarter, y + 71, quarter - 2, 18, button -> {
            workspace.show(() -> session.openGroup(group));
            minecraft.setScreenAndShow(workspace);
        })).setSelected(true);
        addRenderableWidget(new SettingsButton("Rename…", x + quarter * 2, y + 71, quarter - 2, 18, button ->
                minecraft.setScreenAndShow(new NameScreen(this, "Rename group", group, chosen -> {
                    if (!session.renameGroup(group, chosen)) return chosen.isEmpty() ? "Type a name" : "Use a different name";
                    group = chosen;
                    return null;
                }))));
        addRenderableWidget(new SettingsButton("Delete", x + quarter * 3, y + 71, w - quarter * 3, 18, button ->
                minecraft.setScreenAndShow(new ConfirmScreen(yes -> {
                    if (yes) session.removeGroup(group);
                    minecraft.setScreenAndShow(yes ? new GroupsScreen(workspace, null) : this);
                }, Component.literal("Delete " + group + "?"), Component.literal("Members go back to their own looks."),
                        Component.literal("Delete"), Component.literal("Keep")))));
    }

    private boolean create() {
        String chosen = typed.strip();
        problem = session.addGroup(chosen) ? null : chosen.isEmpty() ? "Type a name first" : "That name is already used or can't be used";
        if (problem == null) typed = "";
        return problem == null;
    }

    private boolean addTyped() {
        var added = workspace.addPlayers(List.of(typed.strip()));
        problem = added.isEmpty() ? "That isn't another player's name" : null;
        if (!added.isEmpty()) typed = "";
        join(added);
        return problem == null;
    }

    @Override protected boolean commitTyped() {
        if (typed.isBlank()) problem = null;
        else if (!(group == null ? create() : addTyped())) return false;
        refresh();
        return true;
    }

    /** Someone typed in but not added yet is added on the way out. */
    @Override public void removed() {
        if (group != null && !typed.isBlank() && session.groups().contains(group)) addTyped();
    }

    private void join(List<String> keys) {
        for (String key : keys) if (!session.members(group).contains(key)) session.toggleMember(group, key);
    }

    private void row(String key, int x, int y, int w) {
        SettingsButton button;
        if (group == null) {
            int count = session.members(key).size();
            button = new SettingsButton(key + "  ·  " + count + (count == 1 ? " player" : " players"), x, y, w, 17, ignored -> open(key));
        } else {
            boolean member = session.members(group).contains(key);
            button = new SettingsButton((member ? "✓ " : "") + workspace.playerLabel(key), x, y, w, 17, ignored -> {
                session.toggleMember(group, key);
                refresh();
            });
            button.setSelected(member);
            String other = session.linkedGroup(key);
            if (member && other != null && !other.equals(group)) {
                button.setTooltip(Tooltip.create(Component.literal("Also in " + other + ", which comes first, so that look is shown")));
            }
        }
        addRenderableWidget(button);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
        int x = x() + 8, y = sheetTop();
        g.fill(x(), y, x() + w(), y + contentHeight(), shell());
        if (group == null) {
            g.text(font, "Give several players the same look at once.", x, y + 54, muted(), false);
            g.text(font, "Your groups", x, y + 97, text(), false);
            if (rows.isEmpty()) g.text(font, "No groups yet. Name one above to start.", x, y + 116, muted(), false);
        } else {
            g.text(font, group, x, y + 54, accentText(), false);
            int from = x + font.width(group) + 12;
            if (session.hasDesign(group)) stage(g, session.design(group).preview("Player", -1, System.currentTimeMillis()), from, y + 54, x() + w() - 12 - from);
            else g.text(font, "No look yet, so members keep their own", from, y + 54, muted(), false);
            g.text(font, "Saved players. Click to put them in or take them out.", x, y + 116, text(), false);
            if (rows.isEmpty()) g.text(font, "Nobody saved yet. Add someone above.", x, y + 135, muted(), false);
        }
        super.extractRenderState(g, mouseX, mouseY, tick);
        drawNavigation(g, mouseX, mouseY, tick);
        if (problem != null) barProblem(g, problem);
        else barText(g, "First group in the list wins");
    }

    @Override public void onClose() {
        if (group == null) minecraft.setScreenAndShow(workspace);
        else open(null);
    }
}
