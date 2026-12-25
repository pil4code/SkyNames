package io.github.pil4code.skynames;

import static io.github.pil4code.skynames.SettingsButton.*;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;

/** The player's own saved looks, to switch between here or with a key. */
final class OutfitsScreen extends EditorSheet {
    private static final int ROWS = 6;
    private final PersonalStyleScreen owner;
    private final EditorSession session;
    private int page;

    OutfitsScreen(PersonalStyleScreen owner) {
        super(Component.literal("Your outfits"));
        this.owner = owner;
        this.session = owner.session;
    }

    @Override protected int contentHeight() { return 196; }
    private int w() { return Math.min(340, width - 8); }
    private int x() { return (width - w()) / 2; }
    private void rebuild() {
        clearWidgets();
        init();
    }

    @Override protected void init() {
        int x = x() + 8, y = sheetTop(), w = w() - 16;
        var outfits = session.outfits();
        page = Math.clamp(page, 0, Math.max(0, (outfits.size() - 1) / ROWS));
        for (int row = 0; row < ROWS && page * ROWS + row < outfits.size(); row++) {
            int index = page * ROWS + row, top = y + 36 + row * 19;
            Outfit outfit = outfits.get(index);
            boolean worn = index == session.wearing(), edited = worn && session.outfitEdited();
            var wear = addRenderableWidget(new SettingsButton("", x, top, w - (edited ? 150 : 100), 17, button -> {
                owner.show(() -> {
                    session.openMe();
                    session.wear(index);
                });
                rebuild();
            }));
            var look = outfit.look().preview(minecraft.getUser().getName(), -1, System.currentTimeMillis());
            // The whole name if there is room for it next to the look.
            int room = wear.getWidth() - 14 - font.width("✓   →  ") - font.width(look);
            wear.setLook((worn && !edited ? "✓ " : "") + shorten(outfit.name(), Math.max(80, room)) + "  →  ", look);
            wear.setTooltip(Tooltip.create(Component.literal(worn && !edited ? "You're wearing this"
                    : edited ? "Go back to this outfit as it was saved. Your edited look is kept as a new outfit." : "Wear this")));
            if (edited) {
                var update = addRenderableWidget(new SettingsButton("Update", x + w - 148, top, 48, 17, button -> {
                    session.updateOutfit();
                    rebuild();
                }));
                update.setSelected(true);
                update.setTooltip(Tooltip.create(Component.literal("Save your edited look in this outfit")));
            }
            addRenderableWidget(new SettingsButton("Rename", x + w - 98, top, 48, 17, button ->
                    minecraft.setScreenAndShow(new NameScreen(this, "Rename outfit", outfit.name(), name ->
                            name.equals(outfit.name()) || session.renameOutfit(index, name) ? null : name.isEmpty() ? "Type a name" : "Use a different name"))));
            addRenderableWidget(new SettingsButton("Delete", x + w - 48, top, 48, 17, button -> minecraft.setScreenAndShow(new ConfirmScreen(yes -> {
                if (yes) session.removeOutfit(index);
                minecraft.setScreenAndShow(this);
            }, Component.literal("Delete " + outfit.name() + "?"), Component.literal("Your current look stays as it is."),
                    Component.literal("Delete"), Component.literal("Keep")))));
        }
        int bottom = y + contentHeight() - 22;
        if (outfits.size() > ROWS) {
            addRenderableWidget(new SettingsButton("Previous", x, y + 151, 58, 16, button -> { page--; rebuild(); })).active = page > 0;
            addRenderableWidget(new SettingsButton("Next", x + 61, y + 151, 40, 16, button -> { page++; rebuild(); })).active = (page + 1) * ROWS < outfits.size();
        }
        var add = addRenderableWidget(new SettingsButton("Save current look as a new outfit", x, bottom, w - 58, 17, button ->
                minecraft.setScreenAndShow(new NameScreen(this, "Name this outfit", LevelColorsConfig.freeName(session.outfits(), "Outfit"), name ->
                        session.addOutfit(name) ? null : name.isEmpty() ? "Type a name" : "Use a different name"))));
        add.active = outfits.size() < Outfit.LIMIT;
        if (!add.active) add.setTooltip(Tooltip.create(Component.literal("You have " + outfits.size() + " outfits. Delete one to make room.")));
        addRenderableWidget(new SettingsButton("Done", x + w - 54, bottom, 54, 17, button -> onClose())).setSelected(true);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
        int x = x() + 9, y = sheetTop();
        g.fill(x(), y, x() + w(), y + contentHeight(), shell());
        g.text(font, getTitle(), x, y + 8, text(), false);
        g.text(font, font.plainSubstrByWidth("You can switch with a key too. Set it in Controls.", w() - 18), x, y + 21, muted(), false);
        if (session.outfits().isEmpty()) g.text(font, "None yet. Save the look you have now to start.", x, y + 42, muted(), false);
        super.extractRenderState(g, mouseX, mouseY, tick);
    }

    @Override public void onClose() { minecraft.setScreenAndShow(owner); }
}
