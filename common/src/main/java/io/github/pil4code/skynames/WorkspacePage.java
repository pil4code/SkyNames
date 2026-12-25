package io.github.pil4code.skynames;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A page of the editor: tabs stay at the top and the main buttons at the bottom while the rest scrolls. */
abstract class WorkspacePage extends EditorSheet {
    static final List<String> TABS = List.of("Style", "Players", "Levels", "Alerts", "Presets", "Settings");
    private static final int BAR = 23;
    final PersonalStyleScreen workspace;
    final int tab;
    private final List<SettingsButton> tabs = new ArrayList<>(), footer = new ArrayList<>();
    private int footerLeft, footerWidth;

    WorkspacePage(Component title, Screen parent, int tab) {
        super(title);
        this.workspace = parent instanceof PersonalStyleScreen main ? main : null;
        this.tab = tab;
    }

    final PersonalStyleScreen owner() { return this instanceof PersonalStyleScreen main ? main : workspace; }
    int headerSpace() { return owner() == null ? 0 : 24; }
    @Override protected int startY() {
        int middle = super.startY();
        return owner() == null || owner() == this ? middle
                : Math.min(middle, Math.max(0, (height - PersonalStyleScreen.heightFor(width, height)) / 2));
    }
    final int fixedTop() { return startY(); }
    final int footerY() { return Math.min(height, fixedTop() + contentHeight()) - BAR; }

    @Override protected boolean fixed(AbstractWidget widget) { return tabs.contains(widget) || footer.contains(widget); }

    @Override protected int viewTop() { return tabs.isEmpty() ? 0 : fixedTop() + BAR; }
    @Override protected int viewBottom() { return footer.isEmpty() ? height : footerY(); }

    final void navigation(int x, int y, int w) {
        tabs.clear();
        footer.clear();
        if (owner() == null) return;
        EditorControls.segments(TABS, tab, x, fixedTop() + 1, w, 19, button -> {
            tabs.add(button);
            addRenderableWidget(button);
        }, index -> { if (index != tab) leave(() -> owner().openTab(index)); });
    }

    /** Keeps these buttons in a bar across the bottom of the panel. */
    final void pinFooter(int left, int width, List<SettingsButton> buttons) {
        footer.clear();
        footer.addAll(buttons);
        footerLeft = left;
        footerWidth = width;
        for (var button : footer) button.setY(footerY() + 3);
    }

    private String barMessage;
    private boolean barFailed;

    /** Finishes a name that was typed but not added yet, so Save never drops it. False if something is wrong with it. */
    protected boolean commitTyped() { return true; }

    /** Back and Save at the bottom, for pages that edit the same drafts as Style. */
    final void saveBar(int left, int width) {
        barMessage = null;
        var back = addRenderableWidget(new SettingsButton("Back", left + width - 104, 0, 44, 17, button -> onClose()));
        var save = addRenderableWidget(new SettingsButton("Save", left + width - 56, 0, 50, 17, button -> {
            if (!commitTyped()) return;
            barFailed = !workspace.saveDrafts();
            barMessage = barFailed ? "Could not save" : "Saved";
        }));
        save.setSelected(true);
        pinFooter(left, width, List.of(back, save));
    }
    final void barText(GuiGraphicsExtractor g, String fallback) {
        boolean dirty = workspace.session.dirty();
        String text = barMessage != null && (barFailed || !dirty) ? barMessage : dirty ? "Not saved yet" : fallback;
        g.text(font, font.plainSubstrByWidth(text, footerWidth - 120), footerLeft + 8, footerY() + 8,
                barFailed ? SettingsButton.error() : dirty || barMessage != null ? SettingsButton.accentText() : SettingsButton.muted(), false);
    }
    final void barProblem(GuiGraphicsExtractor g, String text) {
        g.text(font, font.plainSubstrByWidth(text, footerWidth - 120), footerLeft + 8, footerY() + 8, SettingsButton.error(), false);
    }

    final boolean overBars(double y) {
        return !tabs.isEmpty() && y >= fixedTop() && y < fixedTop() + BAR || !footer.isEmpty() && y >= footerY();
    }

    /** Everything but the bars, which drawNavigation puts on top. What scrolled under a bar does not notice the mouse. */
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
        var bars = new ArrayList<SettingsButton>();
        for (var button : tabs) if (button.visible) bars.add(button);
        for (var button : footer) if (button.visible) bars.add(button);
        for (var button : bars) button.visible = false;
        boolean covered = overBars(mouseY);
        super.extractRenderState(g, covered ? -1 : mouseX, covered ? -1 : mouseY, tick);
        for (var button : bars) button.visible = true;
    }

    /** Draws the bars on top of anything that scrolled under them. */
    final void drawNavigation(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
        scrollBar(g);
        if (!footer.isEmpty()) {
            g.fill(footerLeft, footerY(), footerLeft + footerWidth, footerY() + BAR, SettingsButton.shell());
            for (var button : footer) button.extractRenderState(g, mouseX, mouseY, tick);
        }
        if (tabs.isEmpty()) return;
        var first = tabs.getFirst();
        var last = tabs.getLast();
        g.fill(first.getX() - 4, fixedTop(), last.getRight() + 4, fixedTop() + BAR + 1, SettingsButton.shell());
        for (var button : tabs) button.extractRenderState(g, mouseX, mouseY, tick);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (!overBars(event.y())) return super.mouseClicked(event, twice);
        for (var button : event.y() < fixedTop() + BAR ? tabs : footer) if (button.mouseClicked(event, twice)) return true;
        return true;
    }

    boolean dirty() { return false; }

    void leave(Runnable next) {
        if (!dirty() || this == owner()) next.run();
        else confirmDiscard(next);
    }
}
