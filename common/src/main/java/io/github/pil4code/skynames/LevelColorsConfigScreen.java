package io.github.pil4code.skynames;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static io.github.pil4code.skynames.SettingsButton.*;

public class LevelColorsConfigScreen extends WorkspacePage {
    private static final int HEIGHT = 230;
    private static final int PAGE_SIZE = 3;

    private final Screen parent;
    private final List<RangeDraft> ranges = new ArrayList<>();
    private final List<Button> rangeButtons = new ArrayList<>();
    private java.util.List<java.util.List<?>> original;
     private int selected;
    private int page;
    private Button saveButton;
    private SettingsButton addRangeButton;
    private boolean saveFailed, saved;

    public LevelColorsConfigScreen(Screen parent) {
        super(Component.literal("Level colors for everyone"),parent,2);
        this.parent = parent;
        LevelColorUtil.getTiers().forEach(tier -> ranges.add(new RangeDraft(tier)));
        original = snapshot();
    }

    @Override
    protected void init() {
        navigation((width-panelWidth())/2+4,sheetTop(),panelWidth()-8);
        rangeButtons.clear();
        selected = Math.clamp(selected, 0, Math.max(0, ranges.size() - 1));
        int left = panelLeft() + 12;
        int top = panelTop();
        int editor = left + 106;
        int editorWidth = panelWidth() - 130;
        int pages = Math.max(1, (ranges.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.clamp(page, 0, pages - 1);
        int first = page * PAGE_SIZE;

        for (int row = 0; row < PAGE_SIZE && first + row < ranges.size(); row++) {
            int index = first + row;
            SettingsButton rangeButton = new SettingsButton(rangeLabel(index).getString(), left,
                    top + 43 + row * 25, 96, 21, button -> {
                selected = index;
                rebuild();
            });
            rangeButton.setSelected(index == selected);
            rangeButtons.add(addRenderableWidget(rangeButton));
        }
        Button previous = addRenderableWidget(new SettingsButton("<", left, top + 121, 23, 18, button -> {
            --page;
            selected = page * PAGE_SIZE;
            rebuild();
        }));
        previous.active = page > 0;
        Button next = addRenderableWidget(new SettingsButton(">", left + 73, top + 121, 23, 18, button -> {
            ++page;
            selected = page * PAGE_SIZE;
            rebuild();
        }));
        next.active = page + 1 < pages;
        addRangeButton = addRenderableWidget(new SettingsButton("Add levels", left, top + 147, 96, 20, button -> addRange()));

        if (!ranges.isEmpty()) {
            RangeDraft range = ranges.get(selected);
            int half = (editorWidth - 6) / 2;
            field("From level", range.from, 4, editor, top + 45, half, value -> range.from = value);
            field("To level", range.to, 4, editor + half + 6, top + 45, half, value -> range.to = value);
            if (range.mode == RangeColor.SOLID) {
                int rgb = range.color.matches("[0-9a-fA-F]{6}") ? Integer.parseInt(range.color, 16) : 0xFFFFFF;
                Runnable pick = () -> minecraft.setScreenAndShow(new ColorPickerScreen(this, "Color for these levels", range.color, value -> range.color = value));
                addRenderableWidget(new ColorSwatch("Pick a color", editor, top + 87, 30, 17, rgb, button -> pick.run()));
                addRenderableWidget(new SettingsButton("Pick a color…", editor + 33, top + 87, editorWidth - 33, 17, button -> pick.run()));
            } else if (range.mode == RangeColor.GRADIENT) {
                addRenderableWidget(new SettingsButton("Edit gradient…", editor, top + 87, editorWidth, 17, button ->
                        minecraft.setScreenAndShow(new GradientScreen(this, "Level range gradient", range.gradient, List.of(),
                                range::gradientPreview, value -> range.gradient = value))));
            }
            EditorControls.segments(List.of("One color","Gradient","Rainbow"),range.mode.ordinal(),editor,top+69,editorWidth,15,
                     this::addRenderableWidget,i->{range.mode=RangeColor.values()[i];rebuild();});
             field("Replacement text", range.text, 24, editor, top + 119, editorWidth, value -> range.text = value)
                    .setHint(hint("Empty keeps it. {level} is the number"));
            addRenderableWidget(new SettingsButton("Delete these", editor, top + 168, 94, 20, button -> {
                ranges.remove(selected);
                rebuild();
            }));
        }

        addRenderableWidget(new SettingsButton("Use defaults",left,top+171,96,17,b->{
             ranges.clear();LevelColorUtil.defaultTiers().forEach(t->ranges.add(new RangeDraft(t)));selected=page=0;rebuild();
         }));
         int right = panelLeft() + panelWidth() - 12;
        var cancel = addRenderableWidget(new SettingsButton("Cancel", right - 142, top + 201, 60, 17, button -> onClose()));
        SettingsButton save = new SettingsButton("Save levels", right - 78, top + 201, 78, 17, button -> {
            List<LevelColorUtil.Tier> committed = ranges.stream().map(RangeDraft::toTier).toList();
            if (LevelColorsConfig.saveRanges(committed)) {
                ChatRefresh.now(minecraft);
                original=snapshot();
                saved=true;
                saveFailed=false;
            } else {
                saveFailed = true;
            }
        });
        save.setSelected(true);
        saveButton = addRenderableWidget(save);
        updateSave();
        pinFooter(panelLeft(),panelWidth(),List.of(cancel,save));
    }

    private java.util.List<java.util.List<?>> snapshot() {
         return ranges.stream().<java.util.List<?>>map(r->List.of(r.from,r.to,r.color,r.mode,r.gradient,r.text)).toList();
     }
     @Override boolean dirty() { return !original.equals(snapshot()); }
 
     private void addRange() {
        LevelColorUtil.Tier open = nextRange();
        if (open == null) {
            return;
        }
        ranges.add(new RangeDraft(open));
        selected = ranges.size() - 1;
        page = selected / PAGE_SIZE;
        rebuild();
    }

    private LevelColorUtil.Tier nextRange() {
        List<RangeDraft> sorted = ranges.stream()
                .filter(range -> parseLevel(range.from) >= 0 && parseLevel(range.to) >= parseLevel(range.from))
                .sorted(Comparator.comparingInt(range -> parseLevel(range.from))).toList();
        int afterLast = sorted.stream().mapToInt(range -> parseLevel(range.to)).max().orElse(-1) + 1;
        if (afterLast <= 9999) {
            return new LevelColorUtil.Tier(afterLast, Math.min(afterLast + 19, 9999), 0xFFFFFF, false);
        }
        int nextFree = 0;
        for (RangeDraft range : sorted) {
            int first = parseLevel(range.from);
            if (nextFree < first) {
                return new LevelColorUtil.Tier(nextFree, Math.min(nextFree + 19, first - 1), 0xFFFFFF, false);
            }
            nextFree = Math.max(nextFree, parseLevel(range.to) + 1);
        }
        return null;
    }

    private Component rangeLabel(int index) {
        RangeDraft range = ranges.get(index);
        String label = (range.from.isEmpty() ? "?" : range.from) + " - " + (range.to.isEmpty() ? "?" : range.to);
        return Component.literal(label);
    }

    private EditBox field(String label, String value, int limit, int x, int y, int width,
                          Consumer<String> onChange) {
        EditBox box = new EditBox(font, x, y, width, 20, Component.literal(label));
        box.setMaxLength(limit);
        box.setValue(value);
        box.setResponder(updated -> {
            onChange.accept(updated);
            saveFailed = false;
            for (int row = 0; row < rangeButtons.size(); row++) {
                rangeButtons.get(row).setMessage(rangeLabel(page * PAGE_SIZE + row));
            }
            updateSave();
        });
        return addRenderableWidget(box);
    }

    private void updateSave() {
        saveButton.active = validationError() == null;
        addRangeButton.active = nextRange() != null;
        addRangeButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(addRangeButton.active
                ? "Levels that aren't in this list keep Hypixel's colors" : "Every level from 0 to 9999 is covered")));
    }

    private String validationError() {
        for (RangeDraft range : ranges) {
            if (parseLevel(range.from) < 0 || parseLevel(range.to) < 0) return "Type both levels";
            if (parseLevel(range.from) > parseLevel(range.to)) return "From must be below To";
            if (!range.valid()) return "Pick a color";
        }
        List<RangeDraft> sorted = ranges.stream()
                .sorted(Comparator.comparingInt(range -> parseLevel(range.from))).toList();
        for (int index = 1; index < sorted.size(); index++) {
            if (parseLevel(sorted.get(index).from) <= parseLevel(sorted.get(index - 1).to)) {
                return "Levels " + sorted.get(index - 1).from + " and " + sorted.get(index).from + " overlap";
            }
        }
        return null;
    }

    private static int parseLevel(String value) {
        return value.matches("[0-9]{1,4}") ? Integer.parseInt(value) : -1;
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    @Override protected int contentHeight() { return HEIGHT+headerSpace(); }
    private int panelWidth() {
        return Math.min(width - 12, 384);
    }

    private int panelLeft() {
        return (width - panelWidth()) / 2;
    }

    private int panelTop() {
        return sheetTop()+headerSpace();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = panelLeft();
        int y = panelTop();
        int right = x + panelWidth();
        int editor = x + 118;
        int half = (panelWidth() - 136) / 2;
        graphics.fill(x, y, right, y + HEIGHT, shell());
        graphics.fill(x + 6, y + 25, x + 113, y + 190, panel());
        graphics.fill(editor - 3, y + 25, right - 6, y + 190, panel());
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.text(font, getTitle(), x + 12, y + 12, text(), false);
        String scope = dirty() ? "Not saved yet" : saved ? "Saved" : "";
        graphics.text(font, scope, right - 12 - font.width(scope), y + 12, accentText(), false);
        graphics.text(font, "Levels", x + 12, y + 31, muted(), false);
        int pageCount = Math.max(1, (ranges.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        graphics.text(font, (page + 1) + " / " + pageCount, x + 45, y + 126, muted(), false);
        if (ranges.isEmpty()) {
            graphics.text(font, "No level colors", editor, y + 47, text(), false);
            graphics.text(font, "Press Add levels to start.", editor, y + 64, muted(), false);
        } else {
            graphics.text(font, "From level", editor, y + 33, muted(), false);
            graphics.text(font, "To level", editor + half + 6, y + 33, muted(), false);
            RangeDraft draft = ranges.get(selected);
            graphics.text(font, "Show this instead of the number", editor, y + 107, muted(), false);
            if (draft.valid()) {
                LevelColorUtil.Tier tier = draft.toTier();
                long now = System.currentTimeMillis();
                int stripWidth=right-12-editor;
                 for(int pixel=0;pixel<stripWidth;pixel++) {
                     int level=tier.startLevel+(int)Math.round((tier.endLevel-tier.startLevel)*pixel/(double)Math.max(1,stripWidth-1));
                     graphics.fill(editor+pixel,y+142,editor+pixel+1,y+147,0xff000000|tier.colorAt(level,now));
                 }
                 int color = tier.colorAt(tier.startLevel, now);
                String display = draft.shown(draft.from);
                graphics.enableScissor(editor, y + 143, right - 12, y + 168);
                Component sample = draft.mode == RangeColor.GRADIENT ? draft.gradientPreview(draft.gradient, now)
                        : Component.literal("[").append(Component.literal(display).withColor(color)).append("]");
                graphics.text(font, "Preview", editor, y + 152, muted(), false);
                stage(graphics, sample, editor + 48, y + 152, right - 18 - editor - 48);
                graphics.disableScissor();
            }
        }
        String error = saveFailed ? "Could not save" : validationError();
        drawNavigation(graphics,mouseX,mouseY,partialTick);
        if (error != null) graphics.text(font, font.plainSubstrByWidth(error, panelWidth() - 168), x + 12, footerY() + 8, error(), false);
    }

    @Override
    public void onClose() {
        leave(()->minecraft.setScreenAndShow(parent));
    }

    private enum RangeColor {
        SOLID, GRADIENT, CHROMA
    }

    private static final class RangeDraft {
        private String from;
        private String to;
        private String color;
        private RangeColor mode;
        private TextGradient gradient;
        private String text;

        RangeDraft(LevelColorUtil.Tier tier) {
            from = Integer.toString(tier.startLevel);
            to = Integer.toString(tier.endLevel);
            color = String.format(Locale.ROOT, "%06X", tier.colorRgb & 0xFFFFFF);
            boolean hasGradient = tier.gradient != null && tier.gradient.isValid();
            gradient = hasGradient ? tier.gradient : new TextGradient(List.of(0x9DEBCF, 0x9B7BFF));
            mode = hasGradient ? RangeColor.GRADIENT : tier.chroma ? RangeColor.CHROMA : RangeColor.SOLID;
            text = tier.displayText == null ? "" : tier.displayText;
        }

        String shown(String level) { return text.isBlank() ? level : Look.expand(text, level); }

        boolean valid() {
            return parseLevel(from) >= 0 && parseLevel(to) >= parseLevel(from)
                    && (mode != RangeColor.SOLID || color.matches("[0-9a-fA-F]{6}"));
        }

        LevelColorUtil.Tier toTier() {
            LevelColorUtil.Tier tier = new LevelColorUtil.Tier(parseLevel(from), parseLevel(to),
                    color.matches("[0-9a-fA-F]{6}") ? Integer.parseInt(color, 16) : 0xFFFFFF,
                    mode == RangeColor.CHROMA);
            tier.gradient = mode == RangeColor.GRADIENT ? gradient : null;
            tier.displayText = text;
            return tier;
        }

        Component gradientPreview(TextGradient colors, long now) {
            int start = Math.max(0, parseLevel(from));
            int end = Math.max(start, parseLevel(to));
            var result = Component.empty();
            int[] samples = {start, start + (end - start) / 2, end};
            int previous = -1;
            for (int level : samples) {
                if (level == previous) continue;
                if (previous >= 0) result.append("   ");
                String display = shown(Integer.toString(level));
                result.append("[").append(Component.literal(display).withColor(
                        colors.colorAt(level - start, end - start + 1, now))).append("]");
                previous = level;
            }
            return result;
        }
    }
}
