package io.github.pil4code.skynames;

import static io.github.pil4code.skynames.SettingsButton.*;

import java.util.List;
import java.util.function.LongFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A page of things to pick from, each shown as it will look. */
final class CardScreen extends EditorSheet {
    record Card(String label, LongFunction<Component> example, Runnable pick) {}

    private static final int CARD = 29;
    private final Screen parent;
    private final List<Card> cards;
    private final Screen after;
    private final int columns;
    private final boolean stay;
    private int page, chosen;

    /** With stay, picking only tries the card on. Otherwise it also opens the screen in after. */
    CardScreen(Screen parent, String title, int columns, List<Card> cards, int chosen, boolean stay, Screen after) {
        super(Component.literal(title));
        this.parent = parent;
        this.after = after;
        this.columns = columns;
        this.cards = cards;
        this.chosen = chosen;
        this.stay = stay;
        page = Integer.MIN_VALUE;
    }

    private int rows() { return Math.clamp((height - 66) / (CARD + 2), 1, (cards.size() + columns - 1) / columns); }
    private int perPage() { return rows() * columns; }
    private int pages() { return Math.max(1, (cards.size() + perPage() - 1) / perPage()); }
    @Override protected int contentHeight() { return 52 + rows() * (CARD + 2); }
    private int w() { return Math.min(width - 8, 140 * columns + 16); }
    private int x() { return (width - w()) / 2; }

    @Override protected void init() {
        page = Math.clamp(page == Integer.MIN_VALUE ? Math.max(0, chosen) / perPage() : page, 0, pages() - 1);
        int x = x() + 8, y = sheetTop(), w = w() - 16;
        for (int index = page * perPage(); index < Math.min(cards.size(), (page + 1) * perPage()); index++) {
            int at = index, slot = index - page * perPage(), left = x + slot % columns * w / columns;
            var button = addRenderableWidget(new CardButton(cards.get(index), left, y + 24 + slot / columns * (CARD + 2), w / columns - 2, () -> {
                chosen = at;
                cards.get(at).pick().run();
                if (!stay) minecraft.setScreenAndShow(after);
                else rebuild();
            }));
            button.setSelected(index == chosen);
        }
        int bottom = y + contentHeight() - 22;
        if (pages() > 1) {
            addRenderableWidget(new SettingsButton("Previous", x, bottom, 58, 17, button -> turn(-1))).active = page > 0;
            addRenderableWidget(new SettingsButton("Next", x + 61, bottom, 40, 17, button -> turn(1))).active = page + 1 < pages();
        }
        addRenderableWidget(new SettingsButton(stay ? "Done" : "Cancel", x + w - 56, bottom, 54, 17, button -> onClose())).setSelected(stay);
    }

    private void turn(int by) {
        page += by;
        rebuild();
    }
    private void rebuild() {
        clearWidgets();
        init();
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
        int y = sheetTop();
        g.fill(x(), y, x() + w(), y + contentHeight(), shell());
        g.text(font, getTitle(), x() + 9, y + 9, text(), false);
        if (pages() > 1) g.text(font, (page + 1) + " / " + pages(), x() + 114, y + contentHeight() - 17, muted(), false);
        super.extractRenderState(g, mouseX, mouseY, tick);
    }

    @Override public void onClose() { minecraft.setScreenAndShow(parent); }

    private static final class CardButton extends SettingsButton {
        private final Card card;

        CardButton(Card card, int x, int y, int w, Runnable press) {
            super(card.label(), x, y, w, CARD, ignored -> press.run());
            this.card = card;
        }

        @Override protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
            var font = net.minecraft.client.Minecraft.getInstance().font;
            g.fill(getX(), getY(), getRight(), getBottom(), isHoveredOrFocused() ? LevelColorsConfig.theme().hover : panel());
            if (isSelected()) g.outline(getX(), getY(), getWidth(), getHeight(), accent());
            g.enableScissor(getX() + 3, getY() + 1, getRight() - 3, getBottom() - 1);
            g.text(font, card.label(), getX() + 6, getY() + 4, muted(), false);
            // On black, as in chat, so every color can be judged in every theme.
            g.fill(getX() + 4, getY() + 14, getRight() - 4, getBottom() - 2, 0xFF0B1017);
            Component example = card.example().apply(System.currentTimeMillis());
            int hidden = isHoveredOrFocused() ? font.width(example) - (getWidth() - 14) : 0;
            g.enableScissor(getX() + 4, getY() + 14, getRight() - 4, getBottom() - 2);
            g.text(font, example, getX() + 7 - slide(hidden, System.currentTimeMillis(), LevelColorsConfig.reducedMotion()), getY() + 17, 0xFFFFFFFF, true);
            g.disableScissor();
            g.disableScissor();
        }
    }
}
