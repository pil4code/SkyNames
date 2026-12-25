package io.github.pil4code.skynames;

import static io.github.pil4code.skynames.SettingsButton.*;

import io.github.pil4code.skynames.DisplaySurfaces.Surface;
import io.github.pil4code.skynames.mixin.EditBoxAccessor;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.UnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

/**
 * The main editor. From top to bottom: whose look, a preview, name or level, the text, its letters,
 * and one section of options at a time. Drafts live in {@link EditorSession}.
 */
public class PersonalStyleScreen extends WorkspacePage {
    static final int[] PALETTE = {0x000000, 0x545E71, 0xFFFFFF, 0xF9CB5A, 0xFF883F, 0xF45366,
            0xFF66AD, 0xA881FF, 0x568DFF, 0x5EDBE8, 0x9DEBCF, 0x7ADA55};
    private static final List<String> SYMBOLS = List.of("★", "✦", "✧", "❤", "♡", "✿", "❀", "☀", "☽", "☁", "❄", "☃", "⚡", "⚔", "⚒",
            "☠", "♛", "♞", "♣", "♠", "♫", "♪", "✓", "✈", "☻", "☺", "∞", "☯", "✪");
    /** Shown on the Style page. The rest are one click away. */
    private static final List<Typeface> FONTS = List.of(Typeface.NORMAL, Typeface.SMALL_CAPS, Typeface.UPSIDE_DOWN, Typeface.CHUNKY,
            Typeface.GOTHIC, Typeface.SCRIPT, Typeface.COMIC, Typeface.FUTURISTIC, Typeface.HOLLOW, Typeface.GLITCH, Typeface.CALLIGRAPHY);
    private static final String[] EFFECTS = {"Bold", "Italic", "Underline", "Strike"};
    private static final TextGradient FIRST_GRADIENT = new TextGradient(List.of(0x9DEBCF, 0x9B7BFF));

    private enum Section { COLOR("Color"), FONT("Font"), EFFECTS("Effects"), SYMBOLS("Symbols"), BRACKETS("Brackets"), WHERE("Where");
        final String label;
        Section(String label) { this.label = label; }
    }

    final EditorSession session = new EditorSession();
    private final Screen parent;
    private Part part = Part.NAME;
    private Section section = Section.COLOR;
    private String notice = LevelColorsConfig.loadProblem();
    /** -1 while nobody has seen this player's level. */
    private int sampleLevel = -1;
    private String sampleInput;
    private boolean tourOffered;

    // The chosen letters, counted in the text as it is shown. Empty means the whole text.
    private int from, to, anchor = -1;
    private boolean selecting;
    private int lastCursor, lastHighlight;
    /** Where to put the cursor back after a rebuild, or -1. */
    private int cursor = -1;

    private PreviewScene scene;
    private EditBox field;
    private GradientBar bar;
    private SettingsButton undo, redo, wholeText;
    private int headerLeft;

    public PersonalStyleScreen(Screen parent) {
        super(Component.literal("SkyNames"), parent, 0);
        this.parent = parent;
    }

    public static PersonalStyleScreen forPlayer(Screen parent, String name) {
        var editor = new PersonalStyleScreen(parent);
        var client = Minecraft.getInstance();
        String key = PlayerOverrides.key(name);
        if (key == null || name.equalsIgnoreCase(client.getUser().getName())) return editor;
        var info = SkyBlock.online(client, name);
        String saved = PlayerOverrides.findKey(editor.session.players(), LevelColorsConfig.playerIds(), name,
                info == null ? null : info.getProfile().id());
        if (saved == null) {
            saved = PlayerOverrides.newKey(LevelColorsConfig.playerIds(), key, info);
            LevelColorsConfig.noteName(saved, name);
        }
        editor.session.openPlayer(saved);
        return editor;
    }

    // Used by the other pages

    void show(Runnable open) {
        open.run();
        part = Part.NAME;
        section = Section.COLOR;
        sampleInput = null;
        notice = null;
        clearSelection();
    }

    /** Adds a player and opens their profile. Returns what went wrong, or null. */
    String addPlayer(String input) {
        String key = PlayerOverrides.key(input);
        if (key == null) return "Enter a valid Minecraft name or UUID.";
        var user = minecraft.getUser();
        if (key.equalsIgnoreCase(user.getName()) || key.equals(user.getProfileId().toString())) return "That's you. Use Your look instead.";
        String name = PlayerOverrides.knownName(minecraft, key);
        var info = name == null ? null : SkyBlock.online(minecraft, name);
        String saved = PlayerOverrides.findKey(session.players(), LevelColorsConfig.playerIds(), name == null ? key : name,
                info != null ? info.getProfile().id() : PlayerOverrides.isUuid(key) ? java.util.UUID.fromString(key) : null);
        if (saved != null) return "That player is already saved.";
        String fresh = PlayerOverrides.newKey(LevelColorsConfig.playerIds(), key, info);
        LevelColorsConfig.noteName(fresh, input.strip());
        session.addPlayer(fresh);
        show(() -> session.openPlayer(fresh));
        return null;
    }

    void openTab(int index) {
        minecraft.setScreenAndShow(switch (index) {
            case 1 -> new PlayersScreen(this);
            case 2 -> new LevelColorsConfigScreen(this);
            case 3 -> new AlertOptionsScreen(this);
            case 4 -> new DesignPresetScreen(this, session.style(), this::applyStyle);
            case 5 -> new SkyNamesSettingsScreen(this);
            default -> this;
        });
    }

    private void applyStyle(PersonalStyle style) {
        session.style(style, null);
        clearSelection();
    }

    /** Adds several players at once without leaving the page. Returns their keys. */
    List<String> addPlayers(List<String> names) {
        var keys = new ArrayList<String>();
        for (String name : names) {
            String key = PlayerOverrides.key(name);
            if (key == null || key.equalsIgnoreCase(minecraft.getUser().getName()) || key.equals(minecraft.getUser().getProfileId().toString())) continue;
            var info = SkyBlock.online(minecraft, name);
            String saved = PlayerOverrides.findKey(session.players(), LevelColorsConfig.playerIds(), name, info == null ? null : info.getProfile().id());
            if (saved == null) {
                saved = PlayerOverrides.newKey(LevelColorsConfig.playerIds(), key, info);
                LevelColorsConfig.noteName(saved, name);
                session.addPlayer(saved);
            }
            keys.add(saved);
        }
        return keys;
    }

    String playerLabel(String key) {
        if (key == null) return "You";
        String name = PlayerOverrides.knownName(minecraft, key);
        return name != null ? name : "Offline player " + key.substring(0, 8);
    }

    // Text shown while editing

    /** What color choices apply to. Everything else always applies to the open part. */
    private Part painted() { return section == Section.BRACKETS ? Part.BRACKETS : part; }
    private Look look() { return look(part); }
    private Look look(Part of) { return session.style().look(of); }
    private void look(Look next) { look(part, next, null); }
    private void look(Part of, Look next, String gesture) {
        notice = null;
        session.look(of, next, gesture);
    }
    private boolean groupDecides() {
        return linked() && (part != Part.NAME || !session.design(session.linkedGroup(session.player())).alias().isEmpty());
    }
    /** Members of a group with a look only have their own nickname. */
    private boolean linked() { return session.linkedGroup(session.player()) != null; }

    private String realText() { return part == Part.LEVEL ? Integer.toString(sampleLevel) : part == Part.RANK ? "[MVP+]" : realName(); }
    private String shownText() { return Look.expand(look().text(), realText()); }
    private static int points(String text) { return text.codePointCount(0, text.length()); }
    /** A position in the text box, counted in the text as it is shown. */
    private int shownIndex(String typed, int position) {
        String before = typed.substring(0, position);
        return points(before.isEmpty() ? "" : Look.expand(before, realText()));
    }

    // Selection

    private boolean selected() { return from < to && section != Section.BRACKETS; }
    private void clearSelection() { from = to = 0; anchor = -1; }

    /** Follows a selection made in the text box itself. */
    private void followTextBox() {
        int cursor = field.getCursorPosition(), highlight = ((EditBoxAccessor) field).skynames$getSelectionAnchor();
        if (cursor == lastCursor && highlight == lastHighlight) return;
        lastCursor = cursor;
        lastHighlight = highlight;
        if (!letterPicks()) return;
        from = shownIndex(field.getValue(), Math.min(cursor, highlight));
        to = shownIndex(field.getValue(), Math.max(cursor, highlight));
    }

    private void updateLetters(UnaryOperator<GlyphStyle> change) {
        Map<Integer, GlyphStyle> letters = new LinkedHashMap<>(look().glyphs());
        for (int index = from; index < to; index++) {
            GlyphStyle style = change.apply(letters.getOrDefault(index, GlyphStyle.NONE));
            if (style.equals(GlyphStyle.NONE)) letters.remove(index);
            else letters.put(index, style);
        }
        look(look().withGlyphs(letters));
    }

    // Layout. Spare height first makes the rows taller, then spaces them out.

    private static final int MOST_AIR = 14;
    private boolean wide() { return wide(width); }
    private int panelWidth() { return Math.min(wide() ? 740 : 440, width - 8); }
    private int panelLeft() { return (width - panelWidth()) / 2; }
    private int left() { return panelLeft() + 6 + (wide() ? sceneWidth() : 0); }
    private int right() { return panelLeft() + panelWidth() - 6; }
    private int sceneWidth() { return panelWidth() * 2 / 5; }
    private int previewHeight() { return wide() ? 0 : 38; }
    private static int tall(int air) { return 17 + Math.min(4, air / 2); }
    private static int step(int air) { return tall(air) + 4 + air / 2; }
    private static int needed(int air, boolean wide) {
        return 56 + air + (wide ? 0 : 38 + air) + tall(air) + 4 + air + 30 + air / 4 + tall(air) + air
                + tall(air) + 3 + air / 2 + step(air) * 3 + 25 + air;
    }
    private static boolean wide(int width) { return LevelColorsConfig.previewExpanded() && width >= 600; }
    /** How tall this page is in a window of this size. The other pages start at the same height, so the tabs stay put. */
    static int heightFor(int width, int height) { return needed(air(width, height), wide(width)); }
    private int air() { return air(width, height); }
    private static int air(int width, int height) {
        int air = LevelColorsConfig.compactEditor() ? 4 : MOST_AIR;
        while (air > 0 && needed(air, wide(width)) > height - 12) air--;
        return air;
    }
    /** Height of a button, and how far down its label is. */
    private int tall() { return tall(air()); }
    private int label() { return (tall() - 7) / 2; }
    private int step() { return step(air()); }
    private int headerY() { return sheetTop() + 26 + air() / 2; }
    private int previewY() { return sheetTop() + 56 + air(); }
    private int targetY() { return previewY() + previewHeight() + (wide() ? 0 : air()); }
    private int textY() { return targetY() + tall() + 4 + air(); }
    private int tabsY() { return textY() + 30 + air() / 4 + tall() + air(); }
    private int sectionY() { return tabsY() + tall() + 3 + air() / 2; }
    @Override protected int contentHeight() { return heightFor(width, height); }

    /** Ranks differ in length, so single letters can only be picked in a rank the player typed. */
    private boolean letterPicks() { return !linked() && (part != Part.RANK || !look().text().isEmpty() && !Look.hasToken(look().text())); }
    private int letterWidth() { return Math.clamp((right() - left()) / Math.max(1, points(shownText())), 7, 20); }
    private int letterY() { return textY() + tall() + 12 + air() / 4; }
    private int letterAt(double x, double y, boolean dragging) {
        int count = points(shownText());
        if (!letterPicks() || count == 0 || !dragging && (y < letterY() || y >= letterY() + 15)) return -1;
        int index = Math.floorDiv((int) x - left(), letterWidth());
        return dragging ? Math.clamp(index, 0, count - 1) : index >= 0 && index < count ? index : -1;
    }

    @Override protected void onScrollLayout() {
        if (bar != null) bar.layout(left() + 4, sectionY() + step() * (section == Section.BRACKETS ? 2 : 1) + (tall() - 13) / 2, right() - left() - 8);
    }

    private void rebuild() {
        boolean typing = field != null && field.isFocused();
        if (field != null) cursor = field.getCursorPosition();
        clearWidgets();
        init();
        if (typing) setFocused(field);
    }

    @Override protected void init() {
        if (sampleInput == null) {
            sampleLevel = realLevel();
            sampleInput = Integer.toString(sampleLevel);
        }
        if (part == Part.LEVEL && sampleLevel < 0) {
            sampleLevel = 100;
            sampleInput = "100";
        }
        to = Math.min(to, points(shownText()));
        from = Math.min(from, to);
        bar = null;
        int x = left(), w = right() - x, top = sheetTop();
        navigation(panelLeft() + 4, top, panelWidth() - 8);
        scene = new PreviewScene(session.player() == null ? realName() : PlayerOverrides.knownName(minecraft, session.player()),
                session.player());
        header(headerY());

        int y = targetY();
        boolean sided = part != Part.NAME;
        EditorControls.segments(List.of("Name", "Level number", "Rank"), part.ordinal(), x, y, sided ? w - 76 : w, tall(), this::addRenderableWidget, index -> {
            part = Part.values()[index];
            // The example level belongs to that tab only. Elsewhere only a real level is shown.
            if (part != Part.LEVEL) sampleInput = null;
            if (part != Part.LEVEL && section == Section.BRACKETS) section = Section.COLOR;
            clearSelection();
            field = null;
            rebuild();
        });
        if (part == Part.LEVEL) sampleBox(right() - 32, y);
        if (part == Part.RANK) {
            var hide = addRenderableWidget(EditorControls.toggle("Hide", session.style().extras().hideRank(), right() - 72, y, 72, tall(), on -> {
                var extras = session.style().extras();
                session.style(session.style().withExtras(new Extras(extras.rank(), on, extras.brackets())), null);
            }));
            hide.setTooltip(tip("Leave the rank out completely"));
            hide.active = !linked();
        }
        textBox(x, textY(), w);
        wholeText = addRenderableWidget(new SettingsButton("Whole text", right() - 62, textY() + tall() + 1, 62, 11, button -> {
            clearSelection();
            rebuild();
        }));
        wholeText.setTooltip(tip("Stop styling single letters"));

        String group = session.linkedGroup(session.player());
        if (group != null) {
            action("Edit group look", "Change the look for everyone in " + group, x, sectionY(), w / 2 - 2, () -> {
                show(() -> session.openGroup(group));
                rebuild();
            }).setSelected(true);
            action("Take out of group", "Use this player's own look again", x + w / 2 + 2, sectionY(), w - w / 2 - 2, () -> {
                session.toggleMember(group, session.player());
                rebuild();
            });
        } else {
            sections(x, tabsY(), w);
            switch (section) {
                case COLOR -> colors(x, sectionY(), w);
                case FONT -> fonts(x, w);
                case EFFECTS -> effects(x, w);
                case SYMBOLS -> symbols(x, w);
                case BRACKETS -> brackets(x, w);
                case WHERE -> where(x, w);
            }
        }
        footer(x, w);
    }

    String realName() {
        if (session.isGroup()) return "Player";
        return session.isMe() ? minecraft.getUser().getName() : Objects.requireNonNullElse(PlayerOverrides.knownName(minecraft, session.player()), "Player");
    }

    private int realLevel() {
        if (session.isGroup()) return -1;
        Component row = session.isMe() ? OwnTabRow.current(minecraft) : OwnTabRow.find(minecraft, realName());
        int found = row == null ? -1 : PersonalStyle.levelInLabel(row, realName());
        return found >= 0 || session.isMe() ? found : LevelColorsConfig.lastLevel(session.player());
    }

    private void header(int y) {
        int x = right();
        if (session.isMe()) {
            action("Outfits", "Save several looks and switch between them", x -= 50, y, 50, () -> minecraft.setScreenAndShow(new OutfitsScreen(this)));
            x -= 2;
        }
        if (session.player() != null) {
            String key = session.player();
            action("Remove", "Delete this player's saved look", x -= 48, y, 48, () ->
                    minecraft.setScreenAndShow(new net.minecraft.client.gui.screens.ConfirmScreen(yes -> {
                        if (yes) show(() -> session.removePlayer(key));
                        minecraft.setScreenAndShow(this);
                    }, Component.literal("Remove " + playerLabel(key) + "?"), Component.literal("Their look and alert are deleted."),
                            Component.literal("Remove"), Component.literal("Keep"))));
            action("Alert", "Tell me when this player joins my lobby", x -= 40, y, 38, () -> minecraft.setScreenAndShow(
                    new ArrivalSettingsScreen(this, realName(), session.displayed(), session.arrival(key), value -> session.arrival(key, value))));
        }
        action("Change player", "Style someone else, or a whole group", x -= 84, y, 82, () -> openTab(1));
        headerLeft = x;
    }

    private void sampleBox(int x, int y) {
        var sample = addRenderableWidget(new EditBox(font, x, y, 32, tall(), Component.literal("Example level")));
        sample.setMaxLength(4);
        sample.setValue(sampleInput);
        sample.setTooltip(tip("Only changes the preview, so you can see how other levels would look"));
        sample.setResponder(value -> {
            if (!value.matches("[0-9]{0,4}")) {
                sample.setValue(sampleInput);
                return;
            }
            sampleInput = value;
            if (!value.isEmpty()) sampleLevel = Integer.parseInt(value);
        });
    }

    private void textBox(int x, int y, int w) {
        field = addRenderableWidget(new EditBox(font, x + 5, y + label(), w - 10, 12, Component.literal(part == Part.NAME ? "Nickname" : part == Part.LEVEL ? "Level text" : "Rank text")));
        field.setBordered(false);
        field.setMaxLength(limit());
        field.setValue(look().text());
        field.setTextColor(STAGE_TEXT);
        field.setEditable(!groupDecides());
        field.setInvertHighlightedTextColor(false);
        field.setHint(Component.literal(groupDecides() ? "The group decides this" : part == Part.LEVEL ? "Type here to replace the number"
                : part == Part.RANK ? "Type here to replace the rank, like [KING]"
                : session.isGroup() ? "Leave empty so everyone keeps their own name" : "Type a nickname, or leave empty").withColor(0x9FB0BC));
        field.addFormatter(this::formatField);
        field.setResponder(value -> {
            if (!value.equals(value.stripLeading())) {
                field.setValue(value.stripLeading());
                return;
            }
            typed(value);
        });
        if (cursor >= 0) {
            field.setCursorPosition(Math.min(cursor, field.getValue().length()));
            field.setHighlightPos(field.getCursorPosition());
            cursor = -1;
        }
        lastCursor = field.getCursorPosition();
        lastHighlight = lastCursor;
    }

    private int limit() { return part == Part.NAME ? 32 : 24; }

    private void typed(String value) {
        Look before = look();
        if (value.strip().equals(before.text())) return;
        String real = realText();
        Map<Integer, GlyphStyle> letters = Map.of();
        if (!before.text().isEmpty() && !value.isBlank()) {
            String shown = Look.expand(value, real);
            int cursor = Math.min(field.getCursorPosition(), value.length());
            String after = value.substring(cursor);
            int caret = shown.length() - (after.isEmpty() ? 0 : Look.expand(after, real).length());
            letters = GlyphStyle.edited(before.glyphs(), Look.expand(before.text(), real), shown, caret);
        }
        clearSelection();
        look(part, before.withText(value).withGlyphs(letters), "text");
    }

    private void sections(int x, int y, int w) {
        var visible = java.util.Arrays.stream(Section.values()).filter(option -> part == Part.LEVEL || option != Section.BRACKETS).toList();
        EditorControls.tabs(visible.stream().map(option -> option.label).toList(), visible.indexOf(section), x, y, w, tall(),
                this::addRenderableWidget, index -> {
                    section = visible.get(index);
                    rebuild();
                });
    }

    // Color

    private Look.Paint paint() {
        if (!selected()) return look(painted()).paint();
        GlyphStyle letter = look().glyphs().getOrDefault(from, GlyphStyle.NONE);
        return letter.movingGradient() != null ? Look.Paint.GRADIENT : letter.chroma() ? Look.Paint.RAINBOW
                : letter.rgb() != null ? Look.Paint.SOLID : Look.Paint.NONE;
    }

    private void colors(int x, int y, int w) {
        EditorControls.segments(List.of(selected() ? "Same as rest" : painted() == Part.LEVEL ? "Automatic" : "Original", "One color", "Gradient", "Rainbow"),
                paint().ordinal(), x, y, w, tall(), this::addRenderableWidget, index -> choosePaint(Look.Paint.values()[index]));
        // Brackets have one row less, so their extra options are behind the button.
        boolean roomy = section != Section.BRACKETS;
        switch (paint()) {
            case SOLID -> palette(x, y + step(), w, roomy);
            case GRADIENT -> {
                if (selected()) {
                    action("Edit gradient…", "Colors and movement for the chosen letters", x, y + step(), w, this::openGradient);
                    return;
                }
                if (!roomy) {
                    action("Edit gradient…", "Colors and movement for the brackets", x, y + step(), w, this::openGradient);
                    return;
                }
                bar = new GradientBar(look(painted()).gradient());
                onScrollLayout();
                var motion = look(painted()).gradient().motion();
                EditorControls.segments(List.of("Still", "Flow", "Bounce"), motion.ordinal(), x, y + step() * 2, w - 84, tall(),
                        this::addRenderableWidget, index -> {
                            var old = look(painted()).gradient();
                            paint(new TextGradient(old.colors(), TextGradient.Motion.values()[index], old.speed(), old.reversed(), old.positions()), null);
                            rebuild();
                        });
                action("More options…", "Speed, direction and recent gradients", right() - 80, y + step() * 2, 80, this::openGradient);
            }
            default -> {}
        }
    }

    private void paint(TextGradient gradient, String gesture) { look(painted(), look(painted()).painted("", false, gradient), gesture); }

    private void palette(int x, int y, int w, boolean roomy) {
        Look look = look(painted());
        Integer current = selected() ? look.glyphs().getOrDefault(from, GlyphStyle.NONE).rgb()
                : look.color().isEmpty() ? null : Integer.valueOf(Integer.parseInt(look.color(), 16));
        Runnable pick = () -> minecraft.setScreenAndShow(new ColorPickerScreen(this, selected() ? "Color for the chosen letters" : "Pick a color",
                current == null ? "" : String.format(Locale.ROOT, "%06X", current), this::setColor));
        int swatches = roomy ? w : w - 48;
        for (int index = 0; index < PALETTE.length; index++) swatch(PALETTE[index], x + index * swatches / PALETTE.length, y, swatches / PALETTE.length - 2, current);
        if (!roomy) {
            action("Pick…", "Any color you like", right() - 46, y, 46, pick);
            return;
        }
        action("Pick any color…", "Open the color picker", x, y + step(), 88, pick);
        int recentX = x + 134, size = Math.min(20, Math.max(8, (right() - recentX) / 10));
        int index = 0;
        for (String hex : session.recentColors()) swatch(Integer.parseInt(hex, 16), recentX + size * index++, y + step(), size - 2, current);
    }

    private void swatch(int rgb, int x, int y, int w, Integer current) {
        String hex = String.format(Locale.ROOT, "%06X", rgb);
        var swatch = addRenderableWidget(new ColorSwatch("#" + hex, x, y, w, tall(), rgb, button -> {
            setColor(hex);
            rebuild();
        }));
        swatch.setSelected(current != null && current == rgb);
    }

    private void setColor(String hex) {
        session.remember(hex);
        if (selected()) updateLetters(letter -> letter.withColor(Integer.parseInt(hex, 16)));
        else look(painted(), look(painted()).painted(hex, false, null), null);
    }

    private void choosePaint(Look.Paint paint) {
        if (paint == paint() && !selected()) return;
        switch (paint) {
            case NONE -> {
                if (selected()) updateLetters(letter -> new GlyphStyle(null, letter.bold(), letter.italic(), letter.underline(), letter.strikethrough()));
                else paint(null, null);
            }
            case SOLID -> setColor(selected() && !session.recentColors().isEmpty() ? session.recentColors().getFirst() : session.lastColor(painted(), "5EDBE8"));
            case RAINBOW -> {
                if (selected()) updateLetters(GlyphStyle::withChroma);
                else look(painted(), look(painted()).painted("", true, null), null);
            }
            case GRADIENT -> {
                if (selected()) {
                    openGradient();
                    return;
                }
                paint(session.lastGradient(painted(), FIRST_GRADIENT), null);
            }
        }
        rebuild();
    }

    private void openGradient() {
        Part of = painted();
        Look before = look(of);
        int start = from, end = to;
        boolean letters = selected();
        java.util.function.Function<TextGradient, Look> apply = letters
                ? gradient -> before.withGlyphs(GlyphStyle.gradient(before.glyphs(), start, end, gradient))
                : gradient -> before.painted("", false, gradient);
        minecraft.setScreenAndShow(new GradientScreen(this, letters ? "Gradient for the chosen letters" : "Gradient",
                letters ? null : before.gradient(), session.recentGradients(),
                (gradient, now) -> example(session.style().withLook(of, apply.apply(gradient)), now),
                gradient -> {
                    session.remember(gradient);
                    look(of, apply.apply(gradient), null);
                }));
    }

    /** The open part as it would look in game. */
    private Component example(PersonalStyle style, long now) {
        return part == Part.RANK ? style.styleLabel(Component.literal("[MVP+] " + realName()).withColor(0x55FFFF), realName(), false, now)
                : style.preview(realName(), sampleLevel, now);
    }

    private void syncBar() {
        var old = look(painted()).gradient();
        paint(bar.gradient(old.motion(), old.speed(), old.reversed()), "drag");
    }

    // Effects, symbols, brackets

    private boolean hasEffect(int effect) {
        if (!selected()) return GlyphStyle.NONE.effect(effect, look().effects());
        for (int index = from; index < to; index++) {
            if (!look().glyphs().getOrDefault(index, GlyphStyle.NONE).effect(effect, look().effects())) return false;
        }
        return true;
    }

    private void effects(int x, int w) {
        int y = sectionY();
        for (int index = 0; index < EFFECTS.length; index++) {
            int effect = index;
            action(EFFECTS[index], "", x + index * w / 4, y, w / 4 - 2, () -> {
                boolean enable = !hasEffect(effect);
                if (selected()) updateLetters(letter -> letter.withEffect(effect, enable));
                else look(look().withEffect(effect, enable));
                rebuild();
            }).setSelected(hasEffect(effect));
        }
        Lettering lettering = look().lettering();
        EditorControls.segments(List.of(Lettering.MOTIONS), lettering.motion(), x + 44, y + step(), w - 44, tall(), this::addRenderableWidget, index -> {
            look(look().withLettering(lettering.withMotion(index)));
            rebuild();
        });
        action("Normal", "The dark shadow Minecraft adds", x + 44, y + step() * 2, 60, () -> {
            look(look().withLettering(lettering.withShadow(null)));
            rebuild();
        }).setSelected(lettering.shadow() == null);
        Runnable pick = () -> minecraft.setScreenAndShow(new ColorPickerScreen(this, "Shadow color",
                lettering.shadow() == null ? "7A3CFF" : String.format(Locale.ROOT, "%06X", lettering.shadow()),
                hex -> look(look().withLettering(lettering.withShadow(Integer.parseInt(hex, 16))))));
        action("Colored…", "Pick a shadow color. Bright ones look like a glow.", x + 107, y + step() * 2, 60, pick).setSelected(lettering.shadow() != null);
        if (lettering.shadow() != null) addRenderableWidget(new ColorSwatch("Shadow color", x + 170, y + step() * 2, 26, tall(), lettering.shadow(), button -> pick.run()));
    }

    private void fonts(int x, int w) {
        Lettering lettering = look().lettering();
        Typeface current = lettering.typeface();
        var shown = new ArrayList<>(FONTS);
        if (!shown.contains(current)) shown.set(shown.size() - 1, current);
        for (int index = 0; index < shown.size(); index++) {
            Typeface face = shown.get(index);
            var button = action(face.label, face.label, x + index % 4 * w / 4, sectionY() + index / 4 * step(), w / 4 - 2, () -> {
                look(look().withLettering(look().lettering().withTypeface(face)));
                rebuild();
            });
            button.setMessage(TextStyleUtil.styled(face.label, Look.PLAIN.withLettering(Lettering.NONE.withTypeface(face))));
            button.setSelected(face == current);
        }
        action("All " + Typeface.values().length + " fonts…", "", x + 3 * w / 4, sectionY() + 2 * step(), w / 4 - 2, () -> {
            var faces = List.of(Typeface.values());
            minecraft.setScreenAndShow(new CardScreen(this, "Choose a font", 3, faces.stream().map(face -> new CardScreen.Card(face.label,
                    now -> example(session.style().withLook(part, look().withLettering(look().lettering().withTypeface(face))), now),
                    () -> look(look().withLettering(look().lettering().withTypeface(face))))).toList(), faces.indexOf(look().lettering().typeface()), true, this));
        });
    }

    private void symbols(int x, int w) {
        var shown = new ArrayList<>(session.symbols());
        for (String symbol : SYMBOLS) if (shown.size() < 29 && !shown.contains(symbol)) shown.add(symbol);
        for (int index = 0; index < shown.size(); index++) {
            String symbol = shown.get(index);
            action(symbol, "", x + index % 10 * w / 10, sectionY() + index / 10 * step(), w / 10 - 2, () -> addSymbol(symbol));
        }
        action("More", "Every symbol, and your favorites", x + 9 * w / 10, sectionY() + 2 * step(), w / 10 - 2, () ->
                minecraft.setScreenAndShow(new SymbolScreen(this, this::addSymbol))).setSelected(true);
    }

    /** Adds a symbol at the cursor. With no text yet it goes after a stand-in, so the real name or level stays live. */
    private void addSymbol(String symbol) {
        String old = look().text();
        String base = old.isEmpty() ? part.token : old;
        if (base.length() + symbol.length() > limit()) {
            notice = "There is no room for another symbol";
            return;
        }
        int at = old.isEmpty() || field == null ? base.length() : Math.min(field.getCursorPosition(), base.length());
        int token = base.indexOf(part.token);
        if (token >= 0 && at > token && at < token + part.token.length()) at = token + part.token.length();
        String next = base.substring(0, at) + symbol + base.substring(at);
        int shownAt = at == 0 ? 0 : points(Look.expand(base.substring(0, at), realText())), added = points(symbol);
        Map<Integer, GlyphStyle> letters = new LinkedHashMap<>();
        look().glyphs().forEach((index, style) -> letters.put(index < shownAt ? index : index + added, style));
        look(look().withText(next).withGlyphs(letters));
        clearSelection();
        cursor = at + symbol.length();
        field = null;
        if (Compat.screen(minecraft) == this) rebuild();
    }

    private void brackets(int x, int w) {
        Lettering lettering = look().lettering();
        for (int index = 0; index < Lettering.FRAMES.length; index++) {
            int frame = index;
            boolean none = index == Lettering.FRAMES.length - 1;
            var option = new Lettering(0, 0, index);
            action(none ? "None" : option.edge(0) + " " + option.edge(1), none ? "No brackets" : "", x + index * w / 8, sectionY(), w / 8 - 2, () -> {
                look(look().withLettering(lettering.withFrame(frame)));
                rebuild();
            }).setSelected(index == lettering.frame());
        }
        colors(x, sectionY() + step(), w);
    }

    // Where the look appears

    private void where(int x, int w) {
        int y = sectionY();
        var shown = session.profile().surfaces();
        addRenderableWidget(EditorControls.toggle("Tab", shown.tab(), x, y, w / 3 - 2, tall(),
                on -> session.surfaces(new DisplaySurfaces(on, shown().chat(), shown().overhead()))));
        addRenderableWidget(EditorControls.toggle("Chat", shown.chat(), x + w / 3, y, w / 3 - 2, tall(),
                on -> session.surfaces(new DisplaySurfaces(shown().tab(), on, shown().overhead()))));
        addRenderableWidget(EditorControls.toggle("Nametag", shown.overhead(), x + w / 3 * 2, y, w - w / 3 * 2, tall(),
                on -> session.surfaces(new DisplaySurfaces(shown().tab(), shown().chat(), on))));
        Surface place = session.place();
        boolean separate = place != null && session.isSeparate(place);
        EditorControls.segments(List.of("All", placeLabel(Surface.TAB), placeLabel(Surface.CHAT), placeLabel(Surface.OVERHEAD)),
                place == null ? 0 : place.ordinal() + 1, x, y + step() * 2, separate ? w - 60 : w, tall(), this::addRenderableWidget, index -> {
                    session.place(index == 0 ? null : Surface.values()[index - 1]);
                    clearSelection();
                    field = null;
                    rebuild();
                });
        if (separate) action("Undo split", "Use the same look as everywhere else again", right() - 56, y + step() * 2, 56, () -> {
            session.shareLook(place);
            field = null;
            rebuild();
        });
    }

    private DisplaySurfaces shown() { return session.profile().surfaces(); }
    private String placeLabel(Surface surface) { return placeName(surface) + (session.isSeparate(surface) ? " •" : ""); }
    private static String placeName(Surface surface) {
        return switch (surface) { case TAB -> "Tab"; case CHAT -> "Chat"; case OVERHEAD -> "Nametag"; };
    }

    // Footer

    private void footer(int x, int w) {
        int y = fixedTop() + contentHeight() - 20;
        undo = action("Undo", "Ctrl+Z", x, y, 36, this::undo);
        redo = action("Redo", "Ctrl+Y", x + 38, y, 36, this::redo);
        var random = action("Random", "Try a random look. You can undo it.", x + 76, y, 48, this::randomize);
        var reset = action("Reset", "Clear everything under " + (part == Part.NAME ? "Name" : part == Part.LEVEL ? "Level number" : "Rank"), x + 126, y, 38, () -> {
            clearSelection();
            var cleared = session.style().withLook(part, Look.PLAIN);
            if (part == Part.LEVEL) cleared = cleared.withLook(Part.BRACKETS, Look.PLAIN);
            if (part == Part.RANK) cleared = cleared.withExtras(new Extras(null, false, cleared.extras().brackets()));
            session.style(cleared, null);
            field = null;
            rebuild();
        });
        boolean linked = session.linkedGroup(session.player()) != null;
        random.active = reset.active = !linked;
        var cancel = action("Cancel", "", right() - 92, y, 44, this::onClose);
        var save = action("Save", "", right() - 46, y, 46, this::save);
        save.setSelected(true);
        var buttons = new ArrayList<>(List.of(undo, redo, random, reset, cancel, save));
        if (width >= 600) buttons.add(action(wide() ? "Small preview" : "Big preview", "Show Tab, chat and your character", right() - 176, y, 80, () -> {
            if (!LevelColorsConfig.setPreviewExpanded(!LevelColorsConfig.previewExpanded())) notice = "That setting could not be saved";
            rebuild();
        }));
        for (var button : buttons) button.setHeight(17);
        // Beside the big preview, so the player can use the full height.
        pinFooter(wide() ? left() - 3 : panelLeft(), wide() ? right() - left() + 9 : panelWidth(), buttons);
    }

    private void save() {
        if (saveDrafts()) {
            minecraft.setScreenAndShow(parent);
        } else {
            notice = Objects.requireNonNullElse(LevelColorsConfig.loadProblem(), "Could not save. Your changes are still here.");
        }
    }

    /** Saves every page's edits. Also used by the player and group lists. */
    boolean saveDrafts() {
        for (Part of : Part.values()) {
            var gradient = look(of).gradient();
            if (gradient != null && !session.recentGradients().contains(gradient)) session.remember(gradient);
        }
        if (!session.save()) return false;
        ChatRefresh.now(minecraft);
        return true;
    }

    private void undo() { notice = null; if (session.undo()) afterHistory(); }
    private void redo() { notice = null; if (session.redo()) afterHistory(); }
    private void afterHistory() {
        clearSelection();
        rebuild();
    }

    private void randomize() {
        var random = ThreadLocalRandom.current();
        var colors = new ArrayList<Integer>();
        for (int rgb : PALETTE) if (rgb != 0) colors.add(rgb);
        java.util.Collections.shuffle(colors, random);
        var gradient = new TextGradient(colors.subList(0, random.nextInt(2, 5)),
                TextGradient.Motion.values()[random.nextInt(TextGradient.Motion.values().length)],
                TextGradient.Speed.values()[random.nextInt(TextGradient.Speed.values().length)], random.nextBoolean());
        clearSelection();
        look(new Look(look().text(), "", false, new TextEffects(random.nextBoolean(), random.nextInt(4) == 0, random.nextInt(4) == 0, false),
                gradient, Map.of(), look().lettering()));
        rebuild();
    }

    private SettingsButton action(String label, String hint, int x, int y, int w, Runnable run) {
        var button = addRenderableWidget(new SettingsButton(label, x, y, w, tall(), ignored -> run.run()));
        button.keepKeyboardFocus();
        if (!hint.isEmpty()) button.setTooltip(tip(hint));
        return button;
    }
    private static Tooltip tip(String text) { return Tooltip.create(Component.literal(text)); }

    // Input

    @Override public void tick() {
        super.tick();
        if (!tourOffered && !LevelColorsConfig.tourSeen()) {
            tourOffered = true;
            minecraft.setScreenAndShow(new EditorTour(this));
        } else if (!tourOffered && !Changelog.latest().equals(LevelColorsConfig.changelogSeen())) {
            tourOffered = true;
            minecraft.setScreenAndShow(new ChangelogScreen(this));
        }
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.hasControlDownWithQuirk() && !event.hasAltDown()
                && (event.key() == GLFW.GLFW_KEY_Z || event.key() == GLFW.GLFW_KEY_Y)) {
            if (event.key() == GLFW.GLFW_KEY_Y || event.hasShiftDown()) redo();
            else undo();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (overBars(event.y())) return super.mouseClicked(event, twice);
        int letter = event.button() == 0 && session.linkedGroup(session.player()) == null ? letterAt(event.x(), event.y(), false) : -1;
        if (letter >= 0) {
            if (!event.hasShiftDown() || anchor < 0) anchor = letter;
            select(letter);
            selecting = true;
            return true;
        }
        if (bar != null && bar.press(event.x(), event.y(), event.button())) {
            syncBar();
            return true;
        }
        return super.mouseClicked(event, twice);
    }

    private void select(int letter) {
        from = Math.min(anchor, letter);
        to = Math.max(anchor, letter) + 1;
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (selecting) {
            select(letterAt(event.x(), event.y(), true));
            return true;
        }
        if (bar != null && bar.drag(event.x())) {
            syncBar();
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (selecting) {
            selecting = false;
            rebuild();
            return true;
        }
        if (bar != null) {
            var pressed = bar;
            if (pressed.release(index -> minecraft.setScreenAndShow(new ColorPickerScreen(this, "Gradient color " + (index + 1),
                    String.format(Locale.ROOT, "%06X", pressed.colors.get(index)), hex -> {
                        session.remember(hex);
                        pressed.colors.set(index, Integer.parseInt(hex, 16));
                        bar = pressed;
                        syncBar();
                    })))) {
                session.endGesture();
                return true;
            }
            session.endGesture();
        }
        return super.mouseReleased(event);
    }

    // Drawing

    private FormattedCharSequence formatField(String slice, int offset) {
        String typed = field.getValue();
        if (offset < 0 || offset > typed.length()) return FormattedCharSequence.forward(slice, Style.EMPTY);
        Look look = look();
        long now = System.currentTimeMillis();
        int length = Math.max(1, points(shownText()));
        return sink -> {
            for (int position = 0; position < slice.length();) {
                int point = slice.codePointAt(position);
                int index = Math.min(shownIndex(typed, Math.min(typed.length(), offset + position)), length - 1);
                int base = look.gradient() != null ? look.gradient().colorAt(index, length, now)
                        : look.chroma() ? LevelColorUtil.chromaColor(now)
                        : look.color().matches("[0-9a-fA-F]{6}") ? Integer.parseInt(look.color(), 16) : STAGE_TEXT & 0xFFFFFF;
                Style style = look.glyphs().getOrDefault(index, GlyphStyle.NONE)
                        .apply(Style.EMPTY.withColor(base), PersonalStyle.chromaTint(now, false), now, false);
                if (!sink.accept(position, Style.EMPTY.withColor(style.getColor()), point)) return false;
                position += Character.charCount(point);
            }
            return true;
        };
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
        boolean before = selected();
        followTextBox();
        if (before != selected() && section == Section.COLOR && !selecting) rebuild();
        int x = left(), r = right(), top = sheetTop(), y = targetY();
        String group = session.linkedGroup(session.player());
        undo.active = session.canUndo();
        redo.active = session.canRedo();
        wholeText.visible = selected();

        g.fill(panelLeft(), fixedTop(), panelLeft() + panelWidth(), Math.min(height, fixedTop() + contentHeight()), shell());
        int box = textY();
        g.fill(x - 3, tabsY() - 3, r + 3, sectionY() + step() * 3 - 1 + air() / 2, panel());
        g.fill(x, box, r, box + tall(), STAGE);
        g.outline(x, box, r - x, tall(), field.isFocused() ? accent() : LevelColorsConfig.theme().hover);
        PersonalStyle shown = session.displayed();
        if (wide()) scene.draw(g, panelLeft() + 4, fixedTop() + 26, x - 6, fixedTop() + contentHeight() - 5, shown, sampleLevel);
        else scene.drawRows(g, x, previewY(), r, shown, sampleLevel);

        String who = session.isGroup() ? "Group: " + session.group() : session.isMe() ? "Your look" : playerLabel(session.player());
        g.text(font, shorten(who, headerLeft - x - 4), x, headerY() + label(), text(), false);
        Season season = Season.worn();
        String status = notice != null ? notice : group != null ? "Wears the look of group " + group
                : session.place() != null ? "Editing only the " + placeName(session.place()) + " look" : session.dirty() ? "Not saved yet"
                : season != null ? season.label + " look is on in Settings" : "Only you can see these looks";
        g.text(font, shorten(status, r - x), x, headerY() + tall() + 2, notice != null ? error() : session.dirty() || session.place() != null || group != null ? accentText() : muted(), false);
        if (part == Part.LEVEL) g.text(font, "Example", r - 73, y + label(), muted(), false);

        g.text(font, group != null ? !groupDecides() ? "You can still give them their own nickname." : "Edit the group look to change this."
                : selected() ? "Styling " + (to - from) + (to - from == 1 ? " letter" : " letters")
                : !letterPicks() ? "Styling the whole rank, whichever one it is."
                : Look.hasToken(look().text()) ? part.token + (part == Part.LEVEL ? " is the real level." : part == Part.RANK ? " is the real rank." : " is the real name.") + " Click letters to pick some."
                : "Styling everything. Click letters to pick some.", x, textY() + tall() + 3, selected() ? accentText() : muted(), false);
        if (letterPicks()) letters(g, x);
        if (group == null) sectionText(g, x);
        super.extractRenderState(g, mouseX, mouseY, tick);
        drawNavigation(g, mouseX, mouseY, tick);
    }

    private void letters(GuiGraphicsExtractor g, int left) {
        String shown = shownText();
        int cell = letterWidth(), y = letterY();
        for (int index = 0, offset = 0; offset < shown.length() && (index + 1) * cell <= right() - left; index++) {
            int end = shown.offsetByCodePoints(offset, 1), x = left + index * cell;
            String letter = shown.substring(offset, end);
            boolean chosen = index >= from && index < to;
            g.fill(x, y, x + cell - 1, y + 13, chosen ? accent() : LevelColorsConfig.theme().button);
            g.text(font, letter, x + (cell - font.width(letter)) / 2, y + 3, chosen ? LevelColorsConfig.theme().selectedText : text(), false);
            offset = end;
        }
    }

    private void sectionText(GuiGraphicsExtractor g, int x) {
        int y = sectionY();
        switch (section) {
            case COLOR -> {
                if (bar != null) bar.draw(g);
                String hint = switch (paint()) {
                    case NONE -> selected() ? "These letters match the rest of the text." : part == Part.LEVEL ? "Uses the colors set in the Levels tab." : "Keeps the color Hypixel gives it.";
                    case RAINBOW -> "Cycles through every color.";
                    default -> null;
                };
                if (hint != null) g.text(font, hint, x, y + step() + label(), muted(), false);
                if (paint() == Look.Paint.SOLID && !session.recentColors().isEmpty()) g.text(font, "Recent", x + 96, y + step() * 2 + label(), muted(), false);
            }
            case EFFECTS -> {
                g.text(font, "Motion", x, y + step() + label(), muted(), false);
                g.text(font, "Shadow", x, y + step() * 2 + label(), muted(), false);
                if (look().lettering().shadow() != null) g.text(font, font.plainSubstrByWidth("Nametags have no shadow", right() - x - 202), x + 202, y + step() * 2 + label(), muted(), false);
            }
            case WHERE -> g.text(font, "Use a different look in just one place:", x, y + step() + label() + 2, muted(), false);
            case BRACKETS -> {
                String hint = switch (paint()) { case NONE -> "Brackets keep Hypixel's gray."; case RAINBOW -> "Cycles through every color."; default -> null; };
                if (hint != null) g.text(font, hint, x, y + step() * 2 + label(), muted(), false);
            }
            default -> {}
        }
    }

    @Override boolean dirty() { return session.dirty(); }

    @Override public void onClose() {
        if (dirty()) confirmDiscard(() -> minecraft.setScreenAndShow(parent));
        else minecraft.setScreenAndShow(parent);
    }
}
