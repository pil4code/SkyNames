package io.github.pil4code.skynames;

import static io.github.pil4code.skynames.SettingsButton.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Every symbol, by kind. Left-click adds one, right-click keeps it on the Style page. */
final class SymbolScreen extends EditorSheet {
    static final Map<String, List<String>> KINDS = new LinkedHashMap<>();
    static {
        kind("Stars", "★☆✦✧✪✫✬✭✮✯✰✡✴✵✶✷✸✹✺✻✼✽❂❇❈❉❊❋⁂⚝⛤⛥");
        kind("Hearts", "❤♥♡❥❣❦❧ღ✿❀❁✾❃⚘☘☙♣♠♦♧♤♢");
        kind("Nature", "☀☼☁☂☃❄❅❆⛄⛅☽☾⚡☄≈♨⚶⚛☣☢");
        kind("Games", "⚔⚒⛏⚓⚑⚐♛♕♚♔♜♞♟♘⚀⚁⚂⚃⚄⚅⛨☠➹➶✈⌛⏳");
        kind("Faces", "☻☺☹ツッ〠ಠ☃⛇ʘಥ");
        kind("Music", "♩♪♫♬♭♯♮☎✉✎✏✂✆☕⌚");
        kind("Shapes", "■□▪▫▲△▼▽◆◇○●◎◉◐◑◒◓◢◣◤◥◈◘◙❖");
        kind("Arrows", "→←↑↓↔↕➤➜➔➙➛➝➞➥»«›‹↯↺↻⇒⇐⇔");
        kind("Marks", "✓✔✕✖✗✘☑☒†‡§¶©®™°•·…∞Ω∆∑√π¿¡☯☮☪☥♲♻⚠");
    }
    private static void kind(String name, String symbols) {
        KINDS.put(name, symbols.codePoints().filter(point -> point != '§').distinct().mapToObj(Character::toString).toList());
    }

    private static final int COLUMNS = 11, CELL = 22;
    private static String kind = "Stars";
    private final PersonalStyleScreen owner;
    private final Consumer<String> add;

    SymbolScreen(PersonalStyleScreen owner, Consumer<String> add) {
        super(Component.literal("Symbols"));
        this.owner = owner;
        this.add = add;
    }

    @Override protected int contentHeight() { return 188; }
    private int cell() { return Math.min(CELL + 10, (width - 24) / COLUMNS); }
    private int w() { return cell() * COLUMNS + 16; }
    private int x() { return (width - w()) / 2; }

    @Override protected void init() {
        int x = x() + 8, y = sheetTop(), w = w() - 16;
        var names = List.copyOf(KINDS.keySet());
        for (int row = 0; row < 2; row++) {
            int from = row * 5, to = Math.min(names.size(), from + 5), first = from;
            EditorControls.segments(names.subList(from, to), names.indexOf(kind) - from, x, y + 22 + row * 18, w, 16, this::addRenderableWidget, index -> {
                kind = names.get(first + index);
                clearWidgets();
                init();
            });
        }
        var symbols = KINDS.get(kind);
        for (int index = 0; index < symbols.size(); index++) {
            String symbol = symbols.get(index);
            var button = addRenderableWidget(new SettingsButton(symbol, x + index % COLUMNS * cell(), y + 62 + index / COLUMNS * 19, cell() - 2, 17, ignored -> {
                add.accept(symbol);
                minecraft.setScreenAndShow(owner);
            }) {
                @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
                    if (event.button() != 1 || !isMouseOver(event.x(), event.y())) return super.mouseClicked(event, twice);
                    owner.session.toggleSymbol(symbol);
                    setSelected(owner.session.symbols().contains(symbol));
                    return true;
                }
            });
            button.setSelected(owner.session.symbols().contains(symbol));
        }
        addRenderableWidget(new SettingsButton("Cancel", x + w - 54, y + 166, 54, 17, button -> onClose()));
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
        int y = sheetTop();
        g.fill(x(), y, x() + w(), y + contentHeight(), shell());
        g.text(font, getTitle(), x() + 9, y + 9, text(), false);
        g.text(font, font.plainSubstrByWidth("Right-click to keep one on the Style page.", w() - 74), x() + 9, y + 171, muted(), false);
        super.extractRenderState(g, mouseX, mouseY, tick);
    }

    @Override public void onClose() { minecraft.setScreenAndShow(owner); }
}
