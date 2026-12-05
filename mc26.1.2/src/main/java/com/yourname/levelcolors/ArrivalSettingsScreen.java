package com.yourname.levelcolors;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import com.yourname.levelcolors.mixin.EditBoxAccessor;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.function.Consumer;
import static com.yourname.levelcolors.SettingsButton.*;

final class ArrivalSettingsScreen extends EditorSheet {
    private static final int HEIGHT = 223;
    private static final String[] EFFECTS = {"Bold", "Italic", "Underline", "Strikethrough"};
    private EditBox field;
    private ColorSwatch chromaSwatch;
    private ArrivalDesign design;
    private Selection restoreSelection;
    private record Selection(int cursor, int anchor, int start, int end) {
        boolean exists() { return start < end; }
    }

    private final ArrivalPreference startValue;
    private final Screen parent;
    private final Consumer<ArrivalPreference> commit;
    private final String name;
    private final PersonalStyle style;
    private ArrivalPreference.Channel channel;
    private String message;
    private Integer cooldown;
    private boolean sentToChat;

    ArrivalSettingsScreen(Screen parent, String name, PersonalStyle style, ArrivalPreference initial, Consumer<ArrivalPreference> commit) {
        super(Component.literal("Arrival alert"));
        this.parent = parent;
        this.name = name;
        this.style = style;
        this.commit = commit;
        startValue = initial;
        channel = initial.channel();
        message = initial.message();
        design = initial.design();
        cooldown = initial.cooldown();
    }

    @Override
    protected void init() {
        int x = left() + 10, y = top(), w = panelWidth() - 20;
        if (!(parent instanceof AlertOptionsScreen)) {
             EditorControls.segments(java.util.List.of("Inherit","Off","Screen","Chat","Both"),channel.ordinal(),x,y+28,w,17,
                     this::addRenderableWidget,i->{channel=ArrivalPreference.Channel.values()[i];clearWidgets();init();});
             var times=java.util.Arrays.asList(null,0,30,120,300);
             EditorControls.segments(java.util.List.of("Inherit","Off","30 sec","2 min","5 min"),times.indexOf(cooldown),x,y+54,w,17,
                     this::addRenderableWidget,i->{cooldown=times.get(i);clearWidgets();init();});
         }
         field = addRenderableWidget(new EditBox(font, x, y + 86, w, 18, Component.literal("Arrival message")));
        field.setMaxLength(96);
        field.setHint(Component.literal("Blank uses the default message"));
        field.setValue(message);
        field.setInvertHighlightedTextColor(false);
        field.addFormatter(this::formatField);
        field.setResponder(value -> {
            design = new ArrivalDesign(design.color(), design.chroma(), design.effects(), design.gradient(),
                    GlyphStyle.edited(design.glyphs(), message, value, field.getCursorPosition()));
            message = value;
        });
        if (restoreSelection != null) {
            focusMessage(restoreSelection);
            restoreSelection = null;
        }

        for (int index = 0; index < EFFECTS.length; index++) {
            int effect = index;
            var button = styleButton(EFFECTS[index].substring(0, 1), x + index * 23, y + 108, 20,
                    () -> toggleEffect(effect));
            button.setTooltip(Tooltip.create(Component.literal(EFFECTS[index] + " · selection or whole message")));
        }
        styleButton("Gradient", x + 94, y + 108, 54, this::openGradient);
        styleButton("Reset", x + 151, y + 108, 38, this::resetStyle);

        for (int index = 0; index < PersonalStyleScreen.PALETTE.length; index++) {
            int rgb = PersonalStyleScreen.PALETTE[index];
            int count = PersonalStyleScreen.PALETTE.length + 1;
            int start = x + index * w / count;
            int end = x + (index + 1) * w / count;
            var swatch = new ColorSwatch(String.format("#%06X", rgb), start, y + 130, end - start - 2, 16, rgb,
                    button -> applyColor(rgb, false));
            swatch.keepKeyboardFocus();
            addRenderableWidget(swatch);
        }
        int chromaX = x + PersonalStyleScreen.PALETTE.length * w / (PersonalStyleScreen.PALETTE.length + 1);
        chromaSwatch = addRenderableWidget(new ColorSwatch("Chroma", chromaX, y + 130, x + w - chromaX, 16,
                LevelColorUtil.chromaColor(System.currentTimeMillis()), button -> applyColor(null, true)));
        chromaSwatch.keepKeyboardFocus();
        styleButton("Custom color", x, y + 150, 80, this::openColorPicker);
        addRenderableWidget(new SettingsButton("Test alert", x, y + 199, 65, 18, button -> {
            var preference = preference();
            var options = previewOptions();
            var mode = preference.mode(previewMode());
            LobbyAlerts.test(minecraft, mode, AlertDisplay.animatedMessage(preference, name, style, options), options);
            sentToChat = mode == LobbyAlerts.Mode.CHAT || mode == LobbyAlerts.Mode.BOTH;
        }));
        addRenderableWidget(new SettingsButton("Cancel", x + w - 118, y + 199, 54, 18, button -> onClose()));
        addRenderableWidget(new SettingsButton("Done", x + w - 60, y + 199, 60, 18, button -> {
            commit.accept(preference());
            minecraft.setScreenAndShow(parent);
        })).setTooltip(Tooltip.create(Component.literal("Use Save in the profile editor to apply this alert.")));
    }

    private ArrivalPreference preference() { return preference(design); }

    private ArrivalPreference preference(ArrivalDesign appearance) {
        return new ArrivalPreference(channel, message, cooldown, appearance);
    }

    private SettingsButton styleButton(String label, int x, int y, int width, Runnable action) {
        var button = new SettingsButton(label, x, y, width, 17, ignored -> action.run());
        button.keepKeyboardFocus();
        return addRenderableWidget(button);
    }

    private Selection selection() {
        int cursor = field.getCursorPosition();
        int anchor = ((EditBoxAccessor) field).skynames$getSelectionAnchor();
        return new Selection(cursor, anchor, message.codePointCount(0, Math.min(cursor, anchor)),
                message.codePointCount(0, Math.max(cursor, anchor)));
    }

    private void focusMessage(Selection selection) {
        setFocused(field);
        field.setCursorPosition(selection.cursor());
        field.setHighlightPos(selection.anchor());
    }

    private void changeGlyphs(Selection selection, UnaryOperator<GlyphStyle> change) {
        var glyphs = new LinkedHashMap<>(design.glyphs());
        for (int index = selection.start(); index < selection.end(); index++) {
            var glyph = change.apply(glyphs.getOrDefault(index, GlyphStyle.NONE));
            if (glyph == null) glyphs.remove(index);
            else glyphs.put(index, glyph);
        }
        design = new ArrivalDesign(design.color(), design.chroma(), design.effects(), design.gradient(), glyphs);
    }

    private void toggleEffect(int effect) {
        var selection = selection();
        var base = design.effects();
        if (selection.exists()) {
            boolean active = true;
            for (int index = selection.start(); index < selection.end(); index++) {
                active &= design.glyphs().getOrDefault(index, GlyphStyle.NONE).effect(effect, base);
            }
            boolean enable = !active;
            changeGlyphs(selection, glyph -> glyph.withEffect(effect, enable));
        } else {
            boolean[] flags = {base.bold(), base.italic(), base.underline(), base.strikethrough()};
            flags[effect] = !flags[effect];
            design = new ArrivalDesign(design.color(), design.chroma(), new TextEffects(flags[0], flags[1], flags[2], flags[3]),
                    design.gradient(), design.glyphs());
        }
        focusMessage(selection);
    }

    private void applyColor(Integer rgb, boolean chroma) {
        var selection = selection();
        if (selection.exists()) changeGlyphs(selection, glyph -> chroma ? glyph.withChroma() : glyph.withColor(rgb));
        else design = new ArrivalDesign(rgb, chroma, design.effects(), null, design.glyphs());
        focusMessage(selection);
    }

    private void resetStyle() {
        var selection = selection();
        if (selection.exists()) changeGlyphs(selection, ignored -> null);
        else design = ArrivalDesign.DEFAULT;
        focusMessage(selection);
    }

    private void openColorPicker() {
        var selection = selection();
        restoreSelection = selection;
        int length = message.codePointCount(0, message.length());
        var color = design.apply(Style.EMPTY, Math.min(selection.start(), Math.max(0, length - 1)), length,
                System.currentTimeMillis(), false).getColor();
        String initial = color == null ? "" : String.format("%06X", color.getValue());
        minecraft.setScreenAndShow(new ColorPickerScreen(this, "Arrival color", initial, value -> {
            int rgb = Integer.parseInt(value, 16);
            if (selection.exists()) changeGlyphs(selection, glyph -> glyph.withColor(rgb));
            else design = new ArrivalDesign(rgb, false, design.effects(), null, design.glyphs());
        }));
    }

    private void openGradient() {
        var selection = selection();
        restoreSelection = selection;
        minecraft.setScreenAndShow(new GradientScreen(this, "Arrival gradient", selection.exists() ? null : design.gradient(),
                (gradient, time) -> AlertDisplay.message(preference(withGradient(selection, gradient)), name, style,
                        previewOptions()),
                gradient -> design = withGradient(selection, gradient)));
    }

    private ArrivalDesign withGradient(Selection selection, TextGradient gradient) {
        if (!selection.exists()) return new ArrivalDesign(null, false, design.effects(), gradient, design.glyphs());
        Map<Integer, GlyphStyle> glyphs = GlyphStyle.gradient(design.glyphs(), selection.start(), selection.end(), gradient);
        return new ArrivalDesign(design.color(), design.chroma(), design.effects(), design.gradient(), glyphs);
    }

    private FormattedCharSequence formatField(String slice, int offset) {
        if (offset < 0 || offset > message.length()) return FormattedCharSequence.forward(slice, Style.EMPTY);
        int start = message.codePointCount(0, offset);
        int length = message.codePointCount(0, message.length());
        long now = System.currentTimeMillis();
        return sink -> {
            int index = start;
            for (int position = 0; position < slice.length();) {
                int codePoint = slice.codePointAt(position);
                var color = design.apply(Style.EMPTY.withColor(text() & 0xFFFFFF), index++, length, now, false).getColor();
                if (!sink.accept(position, Style.EMPTY.withColor(color), codePoint)) return false;
                position += Character.charCount(codePoint);
            }
            return true;
        };
    }

    private LobbyAlerts.Mode previewMode() {
         return parent instanceof AlertOptionsScreen global ? global.draftMode() : LevelColorsConfig.lobbyAlerts();
     }
     private AlertOptions previewOptions() {
         if (!(parent instanceof AlertOptionsScreen global)) return LevelColorsConfig.alertOptions();
         var o=global.options();
         return new AlertOptions(o.cooldown(),o.sound(),o.volume(),o.quietUnfocused(),o.placement(),o.duration(),
                 o.styledNames(),o.grouped(),o.summary(),preference());
     }

     private String cooldownLabel() {
        return "Cooldown: " + (cooldown == null ? "Use global setting" : AlertOptions.cooldownLabel(cooldown));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = left(), y = top(), right = x + panelWidth();
        graphics.fill(x, y, right, y + HEIGHT, shell());
        graphics.fill(x, y, right, y + 2, accent());
        graphics.text(font, parent instanceof AlertOptionsScreen ? "Default arrival message" : "Arrival alert · " + name, x + 10, y + 11, text(), false);
        if (!(parent instanceof AlertOptionsScreen)) graphics.text(font,"Repeat cooldown",x+10,y+45,muted(),false);
        graphics.text(font, "Message · {name} IGN · {alias} display name", x + 10, y + 76, muted(), false);
        graphics.enableScissor(x + 10, y + 171, right - 10, y + 197);
        var preference = preference();
        String example = preference.mode(previewMode()) == LobbyAlerts.Mode.OFF
                ? "Preview (alert off) · " : "Preview · ";
        Component preview = Component.literal(example).append(AlertDisplay.message(preference, name, style, previewOptions()));
        int row = y + 172;
        for (var line : font.split(preview, panelWidth() - 20)) {
            graphics.text(font, line, x + 10, row, muted(), false);
            row += 10;
        }
        if (sentToChat && row <= y + 186) graphics.text(font, "Test sent to chat.", x + 10, row, muted(), false);
        graphics.disableScissor();
        chromaSwatch.setRgb(LevelColorUtil.chromaColor(System.currentTimeMillis()));
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        AlertDisplay.draw(graphics);
    }

    @Override protected int contentHeight() { return HEIGHT; }
    private int panelWidth() { return Math.min(width - 12, 316); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return sheetTop(); }

    @Override
    public void onClose() {
        if (!preference().equals(startValue)) confirmDiscard(()->minecraft.setScreenAndShow(parent));
        else minecraft.setScreenAndShow(parent);
    }
}
