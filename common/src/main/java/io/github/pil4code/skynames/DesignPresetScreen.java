package io.github.pil4code.skynames;

import static io.github.pil4code.skynames.SettingsButton.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Save the open look, reuse a saved or ready-made one, and share looks as codes. */
final class DesignPresetScreen extends WorkspacePage {
    private static final int HEIGHT = 219, ROWS = 3;
    private final Screen parent;
    private final PersonalStyle draft;
    private final Consumer<PersonalStyle> apply;
    private final EditorControls.Toast toast = new EditorControls.Toast();
    private DesignPreset.Scope scope = DesignPreset.Scope.BOTH;
    private String typed = "", selected;
    private int page;

    DesignPresetScreen(Screen parent, PersonalStyle draft, Consumer<PersonalStyle> apply) {
        super(Component.literal("Presets"), parent, 4);
        this.parent = parent;
        this.draft = draft;
        this.apply = apply;
    }

    @Override protected int contentHeight() { return HEIGHT + headerSpace(); }
    private int panelWidth() { return Math.min(width - 8, 400); }
    private int left() { return (width - panelWidth()) / 2 + 8; }
    private int column() { return (panelWidth() - 28) / 2; }
    private int right() { return left() + column() + 12; }
    private int top() { return sheetTop() + headerSpace(); }
    private void rebuild() {
        clearWidgets();
        init();
    }
    private SettingsButton button(String label, int x, int y, int w, Runnable run) {
        return addRenderableWidget(new SettingsButton(label, x, top() + y, w, 17, ignored -> run.run()));
    }

    @Override protected void init() {
        navigation(left() - 4, sheetTop(), panelWidth() - 8);
        int x = left(), w = column();
        EditorControls.segments(List.of("Name", "Level", "Both"), scope.ordinal(), x, top() + 17, w, 17, this::addRenderableWidget, index -> {
            scope = DesignPreset.Scope.values()[index];
            rebuild();
        });
        var name = addRenderableWidget(new EditBox(font, x, top() + 38, w, 17, Component.literal("Preset name")));
        name.setMaxLength(DesignShare.NAME_LIMIT);
        name.setValue(typed);
        name.setHint(hint("Give it a name"));
        var save = button("Save as preset", x, 59, w, this::savePreset);
        save.setSelected(true);
        enter = save;
        save.active = DesignShare.validName(typed.strip());
        name.setResponder(value -> {
            typed = value;
            save.active = DesignShare.validName(value.strip());
        });

        for (int row = 0; row < 2; row++) {
            ReadyMade look = ReadyMade.ALL.get(row);
            var chip = button(look.name(), x, 97 + row * 19, w, () -> use(look.applyTo(draft)));
            chip.setLook("", look.look().preview(look.name(), -1, 0));
        }
        button("See all " + ReadyMade.ALL.size() + "…", x, 135, w, () -> minecraft.setScreenAndShow(new CardScreen(this, "Ready-made looks", 3,
                ReadyMade.ALL.stream().map(look -> new CardScreen.Card(look.name(),
                        now -> look.applyTo(draft).preview(workspace == null ? "SkyNames" : workspace.realName(), 356, now),
                        () -> apply.accept(look.applyTo(draft)))).toList(), -1, false, parent))).setSelected(true);
        button("Paste a shared code", x, 160, w, this::importPreset)
                .setTooltip(Tooltip.create(Component.literal("Adds the look someone copied for you")));
        var copy = button("Copy from a player…", x, 181, w, () -> minecraft.setScreenAndShow(new CopyLookScreen(workspace)));
        copy.active = workspace != null && !workspace.session.players().isEmpty();

        var presets = new ArrayList<>(LevelColorsConfig.getDesignPresets().entrySet());
        int pages = Math.max(1, (presets.size() + ROWS - 1) / ROWS);
        page = Math.clamp(page, 0, pages - 1);
        for (int index = page * ROWS; index < Math.min(presets.size(), (page + 1) * ROWS); index++) {
            var entry = presets.get(index);
            var card = addRenderableWidget(new PresetCard(entry.getKey(), entry.getValue(), right(), top() + 17 + index % ROWS * 31, w, () -> {
                selected = entry.getKey();
                rebuild();
            }));
            card.setSelected(entry.getKey().equals(selected));
        }
        if (pages > 1) {
            button("Previous", right(), 111, 58, () -> turn(-1)).active = page > 0;
            button("Next", right() + w - 58, 111, 58, () -> turn(1)).active = page + 1 < pages;
        }
        if (selected != null) {
            int half = w / 2;
            button("Use this look", right(), 139, w, () -> use(LevelColorsConfig.getDesignPresets().get(selected).applyTo(draft))).setSelected(true);
            button("Copy code", right(), 160, half - 1, this::copyCode);
            button("Rename…", right() + half + 1, 160, w - half - 1, this::rename);
            button("Replace", right(), 181, half - 1, this::confirmReplace)
                    .setTooltip(Tooltip.create(Component.literal("Overwrite it with the look you are editing")));
            button("Delete", right() + half + 1, 181, w - half - 1, this::confirmDelete);
        }
    }

    private void turn(int by) {
        page += by;
        selected = null;
        rebuild();
    }

    private void use(PersonalStyle style) {
        apply.accept(style);
        onClose();
    }

    private void savePreset() { add(typed.strip(), new DesignPreset(scope, draft), "Preset saved"); }

    private void add(String name, DesignPreset preset, String message) {
        if (LevelColorsConfig.designNameInUse(name, null)) {
            toast.show("You already have a preset with that name", false);
        } else if (LevelColorsConfig.addDesignPreset(name, preset)) {
            selected = name;
            typed = "";
            page = (LevelColorsConfig.getDesignPresets().size() - 1) / ROWS;
            toast.show(message, true);
            rebuild();
        } else {
            toast.show("Could not save the preset", false);
        }
    }

    private void copyCode() {
        minecraft.keyboardHandler.setClipboard(DesignShare.exportCode(selected, LevelColorsConfig.getDesignPresets().get(selected)));
        toast.show("Copied. Too long for chat, so send it on Discord.", true);
    }

    private void importPreset() {
        String clipboard = minecraft.keyboardHandler.getClipboard();
        // People often copy the words around a code too.
        int from = clipboard.indexOf('{'), to = clipboard.lastIndexOf('}');
        var code = from < 0 || to < from ? null : DesignShare.importCode(clipboard.substring(from, to + 1));
        if (code == null) {
            toast.show(clipboard.contains("skynames-design") ? "That code is damaged or incomplete" : "There is no SkyNames code in your clipboard", false);
            return;
        }
        String base = code.name().strip(), name = base;
        for (int copy = 2; LevelColorsConfig.designNameInUse(name, null); copy++) {
            String suffix = " (" + copy + ")";
            int end = Math.min(base.length(), DesignShare.NAME_LIMIT - suffix.length());
            if (Character.isHighSurrogate(base.charAt(end - 1))) end--;
            name = base.substring(0, end) + suffix;
        }
        add(name, code.preset(), "Preset added");
    }

    private void rename() {
        String old = selected;
        minecraft.setScreenAndShow(new NameScreen(this, "Rename preset", old, name -> {
            if (name.equals(old)) return null;
            if (!DesignShare.validName(name)) return "Type a name";
            if (LevelColorsConfig.designNameInUse(name, old)) return "That name is already used";
            if (!LevelColorsConfig.renameDesignPreset(old, name)) return "Could not rename it";
            selected = name;
            return null;
        }));
    }

    private void confirmReplace() {
        String name = selected;
        confirm("Replace " + name + "?", "Its saved look becomes the one you are editing.", "Replace", () -> {
            boolean saved = LevelColorsConfig.updateDesignPreset(name, draft);
            toast.show(saved ? "Preset replaced" : "Could not replace the preset", saved);
        });
    }

    private void confirmDelete() {
        String name = selected;
        confirm("Delete " + name + "?", "Players already using this look keep it.", "Delete", () -> {
            boolean deleted = LevelColorsConfig.deleteDesignPreset(name);
            if (deleted) selected = null;
            toast.show(deleted ? "Preset deleted" : "Could not delete the preset", deleted);
        });
    }

    private void confirm(String title, String detail, String yes, Runnable action) {
        minecraft.setScreenAndShow(new ConfirmScreen(confirmed -> {
            if (confirmed) action.run();
            minecraft.setScreenAndShow(this);
        }, Component.literal(title), Component.literal(detail), Component.literal(yes), Component.literal("Cancel")));
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
        int y = top();
        g.fill(left() - 8, y, left() - 8 + panelWidth(), y + HEIGHT, shell());
        g.text(font, "Save the look you're editing", left(), y + 5, text(), false);
        g.text(font, "Ready-made looks", left(), y + 85, text(), false);
        g.text(font, "Your presets", right(), y + 5, text(), false);
        if (LevelColorsConfig.getDesignPresets().isEmpty()) g.text(font, "Nothing saved yet", right(), y + 24, muted(), false);
        else if (selected == null) g.text(font, "Click one to use or share it", right(), y + 143, muted(), false);
        super.extractRenderState(g, mouseX, mouseY, tick);
        toast.draw(g, left() - 8 + panelWidth() / 2, Math.min(height - 2, y + HEIGHT - 2));
        drawNavigation(g, mouseX, mouseY, tick);
    }

    @Override public void onClose() { minecraft.setScreenAndShow(parent); }

    private static final class PresetCard extends SettingsButton {
        private final String name;
        private final DesignPreset preset;

        PresetCard(String name, DesignPreset preset, int x, int y, int w, Runnable press) {
            super(name, x, y, w, 29, ignored -> press.run());
            this.name = name;
            this.preset = preset;
        }

        @Override protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
            var font = net.minecraft.client.Minecraft.getInstance().font;
            g.fill(getX(), getY(), getRight(), getBottom(), isHoveredOrFocused() ? LevelColorsConfig.theme().hover : panel());
            if (isSelected()) g.outline(getX(), getY(), getWidth(), getHeight(), accent());
            String covers = switch (preset.scope()) { case IGN -> "  name"; case LEVEL -> "  level"; case BOTH -> ""; };
            g.enableScissor(getX() + 4, getY(), getRight() - 3, getBottom());
            g.text(font, name, getX() + 6, getY() + 5, text(), false);
            g.text(font, covers, getX() + 6 + font.width(name), getY() + 5, muted(), false);
            g.disableScissor();
            stage(g, preset.design().preview("SkyNames", 356, System.currentTimeMillis()), getX() + 8, getY() + 17, getWidth() - 16, isHoveredOrFocused());
        }
    }
}
