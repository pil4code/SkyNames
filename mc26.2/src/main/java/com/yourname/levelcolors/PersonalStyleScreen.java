package com.yourname.levelcolors;

import com.yourname.levelcolors.mixin.EditBoxAccessor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import static com.yourname.levelcolors.SettingsButton.*;

public class PersonalStyleScreen extends WorkspacePage {
    private static final int HEIGHT = 228;
    private static final int GAP = 8;
    private static final int PLAYERS_PER_PAGE = 3;
    static final int[] PALETTE = {0x000000, 0x545E71, 0xFFFFFF, 0xF9CB5A, 0xFF883F, 0xF45366,
            0xFF66AD, 0xA881FF, 0x568DFF, 0x5EDBE8, 0x9DEBCF, 0x7ADA55};
    private static final String[] EFFECTS = {"Bold", "Italic", "Underline", "Strikethrough"};

    private PreviewScene scene;
     private GradientBar inlineGradient;
     private int glyphAnchor = -1;
     private boolean selectingGlyphs;
     private final Screen parent;
    private final Map<String, PersonalStyle> playerDrafts = new LinkedHashMap<>(LevelColorsConfig.individualStyles());
    private PersonalStyle ownDraft = LevelColorsConfig.getPersonalStyle();
    private String selectedPlayer;
    private int playerPage;
    private String saveError;
    private String alias;
    private String color;
    private boolean chroma;
    private TextEffects nameEffects;
    private TextEffects levelEffects;
    private boolean levelOverride;
    private String levelText;
    private String levelColor;
    private boolean levelChroma;
    private TextGradient nameGradient;
    private TextGradient levelGradient;
    private Map<Integer, GlyphStyle> nameCharacters = Map.of();
    private Map<Integer, GlyphStyle> levelCharacters = Map.of();
    private DisplaySurfaces surfaces = DisplaySurfaces.ALL;
    private boolean editingLevel;
    private Lettering ignLook=Lettering.NONE,levelLook=Lettering.NONE;
    private DisplaySurfaces.Surface targetSurface;
    private PersonalStyle shared;
    private final Map<DisplaySurfaces.Surface,PersonalStyle> separate=new java.util.EnumMap<>(DisplaySurfaces.Surface.class);
    final List<String> recentColors=new ArrayList<>(LevelColorsConfig.library.colors());
    final List<TextGradient> recentGradients=new ArrayList<>(LevelColorsConfig.library.gradients());
    final Map<String,List<String>> groups=new LinkedHashMap<>(LevelColorsConfig.library.groups());
    final Map<String,PersonalStyle> designs=new LinkedHashMap<>(LevelColorsConfig.library.designs());
    private boolean isGroup(){return selectedPlayer!=null && selectedPlayer.startsWith(":");}
    void editGroup(String group){
        storeDraft();
        selectedPlayer=":"+group;
        editingLevel=false;
        loadWhole(designs.getOrDefault(group,PersonalStyle.DEFAULT));
        sampleLevel=339;
        sampleInput="339";
        saveError=null;
    }
    void deleteGroup(String group){
        groups.remove(group);
        designs.remove(group);
        histories.remove(":"+group);
        if((":"+group).equals(selectedPlayer)) loadProfile(null);
    }
    private static <T> void remember(List<T> items,T item,int limit) {
        items.remove(item); items.addFirst(item);
        if(items.size()>limit) items.removeLast();
    }
    private void loadWhole(PersonalStyle profile) {
        targetSurface=null;
        separate.clear();
        separate.putAll(profile.variants());
        shared=profile.variants(Map.of());
        loadFields(shared);
    }
    PersonalStyle whole() {
        if(targetSurface==null) shared=currentStyle();
        else separate.put(targetSurface,currentStyle());
        return shared.withSurfaces(surfaces).variants(separate);
    }
    void switchTarget(DisplaySurfaces.Surface surface,boolean unlink) {
        whole();
        if(!unlink && surface!=null) separate.remove(surface);
        targetSurface=unlink?surface:null;
        loadFields(separate.getOrDefault(targetSurface,shared).withSurfaces(surfaces));
        histories.remove(selectedPlayer);
    }
    String targetLabel() {return targetSurface==null?"Shared":targetSurface==DisplaySurfaces.Surface.OVERHEAD?"Nametag":targetSurface==DisplaySurfaces.Surface.CHAT?"Chat":"Tab";}
    boolean levelMode(){ return editingLevel; }
    Lettering look(){return editingLevel?levelLook:ignLook;}
    void look(Lettering value) {
        if(editingLevel){levelLook=value;levelOverride=true;}else ignLook=value;
    }
    void symbol(String symbol) {
        String value=editingLevel?levelText:alias;
        if(value.isEmpty()) value=editingLevel?(sampleLevel<0?"":sampleInput):java.util.Objects.toString(profileName(),"");
        if(value.length()+symbol.length()>(editingLevel?24:32))return;
        if(editingLevel){levelText=value+symbol;levelOverride=true;}else alias=value+symbol;
    }
    void recent(String hex){applyColor(hex);remember(recentColors,hex,10);}
    void rememberGradient(TextGradient g){remember(recentGradients,g,5);}
    void recent(TextGradient g){loadFields(currentStyle().withGradient(editingLevel,g));remember(recentGradients,g,5);}
    PersonalStyle source(String key){return key==null?ownDraft:playerDrafts.get(key);}
    String selected(){return selectedPlayer;}
    String linkedGroup(String key) {
        if(key!=null) for(var e:groups.entrySet())
            if(designs.containsKey(e.getKey()) && e.getValue().contains(key))return e.getKey();
        return null;
    }
    PersonalStyle displayed(String key) {
        String group=linkedGroup(key);
        return group==null?source(key):designs.get(group).forMember(source(key));
    }
    void copyLook(String key){
        PersonalStyle from=key==null?source(null):displayed(key);
        loadFields(from.variant(targetSurface).withSurfaces(surfaces));
    }
    Component example(){return currentStyle().preview(java.util.Objects.toString(profileName(),"Player"),sampleLevel,System.currentTimeMillis());}

    private int sampleLevel;
    private String sampleInput;
    private boolean tourOffered;
    private SettingsButton saveButton;
    private SettingsButton levelUseButton;
    private EditBox styleField;
    private final List<SettingsButton> effectButtons = new ArrayList<>();
    private final Map<String, ArrivalPreference> arrivalDrafts = new LinkedHashMap<>(LevelColorsConfig.arrivalPreferences());
    private SettingsButton defaultColor;
    private ColorSwatch chromaSwatch;
    private Selection pendingSelection;
    private final Map<String, EditHistory> histories = new HashMap<>();

    private static final class EditHistory {
        final ArrayDeque<PersonalStyle> undo = new ArrayDeque<>();
        final ArrayDeque<PersonalStyle> redo = new ArrayDeque<>();
        PersonalStyle last;

        EditHistory(PersonalStyle initial) {
            last = initial;
        }
    }

    private record Selection(int cursor, int anchor, int from, int to) {
        boolean exists() { return from < to; }
    }

    public PersonalStyleScreen(Screen parent) {
        super(Component.literal("SkyNames"),parent,0);
        this.parent = parent;
        loadWhole(ownDraft);
    }

    private void loadFields(PersonalStyle style) {
        ignLook=style.ignLook();levelLook=style.levelLook();
        alias = style.alias();
        color = style.color();
        chroma = style.chroma();
        nameEffects = style.nameEffects();
        levelEffects = style.levelAppearance().effects();
        levelOverride = style.levelAppearance().enabled();
        levelText = style.levelAppearance().replacement();
        levelColor = style.levelAppearance().color();
        levelChroma = style.levelAppearance().chroma();
        nameGradient = style.nameGradient();
        levelGradient = style.levelAppearance().gradient();
        nameCharacters = style.nameCharacters();
        levelCharacters = style.levelAppearance().characters();
        surfaces = style.surfaces();
    }

    @Override
    protected void init() {
        histories.computeIfAbsent(selectedPlayer, unused -> new EditHistory(currentStyle()));
        if (sampleInput == null) {
            String target = profileName();
            Component row = selectedPlayer == null ? OwnTabRow.current(minecraft)
                    : target == null ? null : OwnTabRow.find(minecraft, target);
            sampleLevel = row == null ? -1 : PersonalStyle.levelInLabel(row, target);
            sampleInput = sampleLevel < 0 ? "" : Integer.toString(sampleLevel);
        }

        int top = panelTop();
         int left = editorLeft(), right = editorRight();
         navigation(panelLeft()+4, navY(), panelWidth()-8);
         scene = LevelColorsConfig.previewExpanded() ? new PreviewScene(profileName(), isGroup()?null:selectedPlayer) : null;
         TextGradient current = editingLevel ? levelGradient : nameGradient;
         inlineGradient = current == null ? null : new GradientBar(current);
         onScrollLayout();
         EditBox sample = field("Preview level", right - 42, top + editorY(55), 42, 4, sampleInput);
        sample.setHint(Component.literal("?"));
        sample.setTooltip(Tooltip.create(Component.literal("Preview only. Choose Level to change the displayed level.")));
        sample.setResponder(value -> {
            if (!value.matches("[0-9]{0,4}")) {
                sample.setValue(sampleInput);
                return;
            }
            sampleInput = value;
            if (validSample()) {
                sampleLevel = value.isEmpty() ? -1 : Integer.parseInt(value);
            }
        });

        buildStyleEditor(left, right, top);
        var previewButton = addRenderableWidget(new SettingsButton(scene == null ? "Show previews" : "Hide previews", left, top+editorY(57), 84, 18, button -> {
             if (!LevelColorsConfig.setPreviewExpanded(!LevelColorsConfig.previewExpanded())) saveError = "Preview preference could not be saved";
             rebuild();
         }));
         previewButton.setSelected(LevelColorsConfig.previewExpanded());
         previewButton.setTooltip(Tooltip.create(Component.literal("Show or hide the live previews")));
         int third = (right-left-15)/3;
         addRenderableWidget(EditorControls.toggle("Tab",surfaces.tab(),left,top+editorY(283),third-1,17,
                 v->surfaces=new DisplaySurfaces(v,surfaces.chat(),surfaces.overhead())));
         addRenderableWidget(EditorControls.toggle("Chat",surfaces.chat(),left+third,top+editorY(283),third-1,17,
                 v->surfaces=new DisplaySurfaces(surfaces.tab(),v,surfaces.overhead())));
         addRenderableWidget(EditorControls.toggle("Nametag",surfaces.overhead(),left+third*2,top+editorY(283),right-left-third*2,17,
                 v->surfaces=new DisplaySurfaces(surfaces.tab(),surfaces.chat(),v)));
         addRenderableWidget(new SettingsButton("Cancel", right - 108, top + editorY(311), 52, 18, button -> onClose()));
        saveButton = addRenderableWidget(new SettingsButton("Save", right - 52, top + editorY(311), 52, 18, button -> {
            storeDraft();
            TextGradient finalGradient=editingLevel?levelGradient:nameGradient;
            if(finalGradient!=null && !recentGradients.contains(finalGradient)) rememberGradient(finalGradient);
            var previous=LevelColorsConfig.library;
            LevelColorsConfig.library=new StyleLibrary(recentColors,recentGradients,groups,designs);
            if (LevelColorsConfig.saveProfiles(ownDraft, playerDrafts, arrivalDrafts)) {
                minecraft.gui.hud.getChat().rescaleChat();
                minecraft.setScreenAndShow(parent);
            } else {
                LevelColorsConfig.library=previous;
                saveError = "Save failed";
            }
        }));
        var chaos = addRenderableWidget(new SettingsButton("⚄", left + (selectedPlayer == null ? 0 : 53),
                top + editorY(311), 43, 18, button -> randomizeStyle()));
        chaos.setTooltip(Tooltip.create(Component.literal("Randomize style · Ctrl+Z to undo")));
        if (selectedPlayer != null && !isGroup()) {
            var arrival = new SettingsButton("Arrival alert", left+64, top+editorY(57), Math.min(128,right-left-112), 18, button -> {
                String key = selectedPlayer;
                String name = profileName();
                minecraft.setScreenAndShow(new ArrivalSettingsScreen(this, name == null ? "Player" : name, currentStyle(),
                        arrivalDrafts.getOrDefault(key, ArrivalPreference.DEFAULT), value -> arrivalDrafts.put(key, value)));
            });
            arrival.setSelected(true);
            arrival.setTooltip(Tooltip.create(Component.literal("Choose how this player announces their arrival in your lobby")));
            addRenderableWidget(arrival);
            addRenderableWidget(new SettingsButton("Remove", left, top + editorY(311), 49, 18, button -> {
                histories.remove(selectedPlayer);
                playerDrafts.remove(selectedPlayer);
                groups.replaceAll((g,list)->list.stream().filter(k->!k.equals(selectedPlayer)).toList());
                arrivalDrafts.remove(selectedPlayer);
                selectedPlayer = null;
                loadWhole(ownDraft);
                sampleInput = null;
                rebuild();
            }));
        }
        addRenderableWidget(new SettingsButton("Reset style",left,top+editorY(328),70,16,b->{
             var scope=editingLevel?DesignPreset.Scope.LEVEL:DesignPreset.Scope.IGN;
             loadFields(new DesignPreset(scope,PersonalStyle.DEFAULT).applyTo(currentStyle()));
             rebuild();
         }));
         addRenderableWidget(new SettingsButton("More · "+targetLabel(),left+(right-left)*2/3+2,top+editorY(84),(right-left)/3-2,18,
                 b->minecraft.setScreenAndShow(new StudioScreen(this,0))));
         saveButton.setSelected(true);
        updateSave();
        pinFooter("⚄","Remove","Cancel","Save");
    }

    private void randomizeStyle() {
        recordEdit();
        var rng = java.util.concurrent.ThreadLocalRandom.current();
        var colors = java.util.Arrays.stream(PALETTE).filter(rgb -> rgb != 0).boxed()
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        java.util.Collections.shuffle(colors, rng);
        var gradient = new TextGradient(colors.subList(0, rng.nextInt(2, 5)),
                rng.nextBoolean() ? TextGradient.Motion.FLOW : TextGradient.Motion.BOUNCE,
                TextGradient.Speed.values()[rng.nextInt(TextGradient.Speed.values().length)], rng.nextBoolean());
        var effects = new TextEffects(rng.nextBoolean(), rng.nextBoolean(), rng.nextBoolean(), rng.nextInt(5) == 0);
        if (editingLevel) {
            levelOverride = true;
            levelGradient = gradient;
            levelChroma = false;
            levelCharacters = Map.of();
            levelEffects = effects;
        } else {
            nameGradient = gradient;
            chroma = false;
            nameCharacters = Map.of();
            nameEffects = effects;
        }
        recordEdit();
        rebuild();
    }

    private void buildStyleEditor(int left, int right, int top) {
        int editorWidth = right - left;

        EditorControls.tabs(List.of("IGN", "Level"), editingLevel ? 1 : 0, left, top + editorY(84),
                editorWidth*2/3, 18, this::addRenderableWidget, index -> switchStyle(index == 1));

        effectButtons.clear();
        for (int index = 0; index < EFFECTS.length; index++) {
            int flag = index;
            String label = EFFECTS[index];
            var button = new SettingsButton(label.substring(0, 1), left + index * 24, top + editorY(110), 20, 19,
                    pressed -> toggleEffect(flag));
            button.keepKeyboardFocus();
            button.setSelected(GlyphStyle.NONE.effect(index, activeEffects()));
            button.setTooltip(Tooltip.create(Component.literal(label + " · selection or whole text")));
            effectButtons.add(addRenderableWidget(button));
        }
        if (editingLevel) {
            levelUseButton = addToggle("Use style", "Use level style", left + 99, top + editorY(110), editorWidth - 99, levelOverride,
                    value -> levelOverride = value);
        }

        EditBox text = field(editingLevel ? "Level replacement" : "Display alias", left, top + editorY(132),
                editorWidth, editingLevel ? 24 : 32, editingLevel ? levelText : alias);
        styleField = text;
        text.setInvertHighlightedTextColor(false);
        text.setHint(Component.literal(editingLevel ? "Keep actual level" : "Keep actual IGN"));
        text.addFormatter(this::formatField);
        text.setResponder(ignored -> {
            String value = text.getValue();
            if (editingLevel) {
                levelCharacters = GlyphStyle.edited(levelCharacters, levelText, value, text.getCursorPosition());
                levelText = value;
                if (!value.isBlank() && !levelOverride) {
                    levelOverride = true;
                    showToggle(levelUseButton, "Use level style", true);
                }
            } else {
                nameCharacters = GlyphStyle.edited(nameCharacters, alias, value, text.getCursorPosition());
                alias = value;
            }
        });
        if (pendingSelection != null) {
            text.setCursorPosition(Math.min(pendingSelection.cursor(), text.getValue().length()));
            text.setHighlightPos(Math.min(pendingSelection.anchor(), text.getValue().length()));
            setFocused(text);
            pendingSelection = null;
        }

        String hex = editingLevel ? levelColor : color;
        boolean rainbowActive = editingLevel ? levelChroma : chroma;
        TextGradient gradient = editingLevel ? levelGradient : nameGradient;
        int activeColor = !rainbowActive && gradient == null && hex.matches("[0-9a-fA-F]{6}") ? Integer.parseInt(hex, 16) : -1;
        int swatchCount = PALETTE.length + 1;
        for (int index = 0; index < PALETTE.length; index++) {
            int rgb = PALETTE[index];
            String code = String.format(Locale.ROOT, "%06X", rgb);
            int x = left + index * editorWidth / swatchCount;
            int w = left + (index + 1) * editorWidth / swatchCount - x - 2;
            var swatch = new ColorSwatch("#" + code, x, top + editorY(212), w, 13, rgb,
                    button -> setSelectedColor(code));
            swatch.keepKeyboardFocus();
            swatch.setSelected(activeColor == rgb);
            addRenderableWidget(swatch);
        }
        int chromaX = left + PALETTE.length * editorWidth / swatchCount;
        chromaSwatch = addRenderableWidget(new ColorSwatch("Chroma", chromaX, top + editorY(212), right - chromaX - 2,
                13, LevelColorUtil.chromaColor(System.currentTimeMillis()), button -> applyChroma()));
        chromaSwatch.keepKeyboardFocus();

        int buttonWidth = (editorWidth - 6) / 3;
        defaultColor = addRenderableWidget(new SettingsButton("Default", left, top + editorY(229), buttonWidth, 18,
                button -> clearColorOrSelection()));
        defaultColor.keepKeyboardFocus();
        addRenderableWidget(new SettingsButton("Custom", left + buttonWidth + 3, top + editorY(229), buttonWidth, 18,
                button -> {
                    Selection selection = selection();
                    pendingSelection = selection.exists() ? selection : null;
                    minecraft.setScreenAndShow(new ColorPickerScreen(this,
                            selection.exists() ? "Selection color" : "Custom color", hex, value -> {
                        remember(recentColors,value,10);
                        if (selection.exists()) {
                            int rgb = Integer.parseInt(value, 16);
                            updateCharacters(selection, style -> style.withColor(rgb));
                        } else {
                            applyColor(value);
                        }
                    }));
                }));
        int lastX = left + (buttonWidth + 3) * 2;
        var gradientButton = new SettingsButton("Gradient", lastX, top + editorY(229), right - lastX, 18,
                button -> openGradient());
        gradientButton.setSelected(gradient != null);
        gradientButton.setTooltip(Tooltip.create(Component.literal("Gradient for the selection or whole text")));
        addRenderableWidget(gradientButton);
    }

    private void openGradient() {
        String target = profileName();
        Selection selection = selection();
        PersonalStyle draft = currentStyle();
        boolean level = editingLevel;
        if (selection.exists()) {
            String raw = styleField.getValue();
            int first = raw.codePointCount(0, raw.length() - raw.stripLeading().length());
            String trimmed = raw.strip();
            int length = trimmed.codePointCount(0, trimmed.length());
            int from = Math.clamp(selection.from() - first, 0, length);
            int to = Math.clamp(selection.to() - first, from, length);
            pendingSelection = selection;
            minecraft.setScreenAndShow(new GradientScreen(this, "Selection gradient", null,
                    target == null ? "Player" : target, sampleLevel,
                    colors -> from == to ? draft : draft.withCharacterGradient(level, from, to, colors), this::loadFields));
        } else {
            TextGradient initial = level ? levelGradient : nameGradient;
            minecraft.setScreenAndShow(new GradientScreen(this, level ? "Level gradient" : "IGN gradient",
                    initial, target == null ? "Player" : target, sampleLevel,
                    colors -> draft.withGradient(level, colors), this::loadFields));
        }
    }

    private void switchStyle(boolean level) {
        editingLevel = level;
        rebuild();
    }

    private TextEffects activeEffects() {
        return editingLevel ? levelEffects : nameEffects;
    }

    private Map<Integer, GlyphStyle> activeCharacters() {
        return editingLevel ? levelCharacters : nameCharacters;
    }

    private Selection selection() {
        int cursor = styleField.getCursorPosition();
        int anchor = ((EditBoxAccessor) styleField).skynames$getSelectionAnchor();
        String text = styleField.getValue();
        int from = text.codePointCount(0, Math.min(cursor, anchor));
        int to = text.codePointCount(0, Math.max(cursor, anchor));
        return new Selection(cursor, anchor, from, to);
    }

    private void updateCharacters(Selection selection, UnaryOperator<GlyphStyle> update) {
        Map<Integer, GlyphStyle> changed = new LinkedHashMap<>(activeCharacters());
        for (int index = selection.from(); index < selection.to(); index++) {
            GlyphStyle style = update.apply(changed.getOrDefault(index, GlyphStyle.NONE));
            if (style == null) {
                changed.remove(index);
            } else {
                changed.put(index, style);
            }
        }
        if (editingLevel) {
            levelCharacters = changed;
            levelOverride = true;
        } else {
            nameCharacters = changed;
        }
    }

    private void toggleEffect(int effect) {
        Selection selection = selection();
        TextEffects current = activeEffects();
        if (selection.exists()) {
            boolean enable = !isEffectActive(selection, effect);
            updateCharacters(selection, style -> style.withEffect(effect, enable));
            pendingSelection = selection;
        } else {
            boolean[] values = {current.bold(), current.italic(), current.underline(), current.strikethrough()};
            values[effect] = !values[effect];
            var updated = new TextEffects(values[0], values[1], values[2], values[3]);
            if (editingLevel) {
                levelEffects = updated;
                levelOverride |= values[effect];
            } else {
                nameEffects = updated;
            }
        }
        rebuild();
    }

    private boolean isEffectActive(Selection selection, int effect) {
        TextEffects base = activeEffects();
        if (!selection.exists()) {
            return GlyphStyle.NONE.effect(effect, base);
        }
        for (int index = selection.from(); index < selection.to(); index++) {
            if (!activeCharacters().getOrDefault(index, GlyphStyle.NONE).effect(effect, base)) {
                return false;
            }
        }
        return true;
    }

    private void setSelectedColor(String hex) {
        remember(recentColors,hex,10);
        Selection selection = selection();
        if (selection.exists()) {
            int rgb = Integer.parseInt(hex, 16);
            updateCharacters(selection, style -> style.withColor(rgb));
            pendingSelection = selection;
            rebuild();
        } else {
            setColor(hex);
        }
    }

    private void applyChroma() {
        Selection selection = selection();
        if (selection.exists()) {
            updateCharacters(selection, GlyphStyle::withChroma);
        } else if (editingLevel) {
            levelChroma = true;
            levelGradient = null;
            levelOverride = true;
        } else {
            chroma = true;
            nameGradient = null;
        }
        pendingSelection = selection;
        rebuild();
    }

    private boolean isChromaActive(Selection selection) {
        boolean whole = editingLevel ? levelChroma : chroma;
        if (!selection.exists()) {
            return whole;
        }
        Map<Integer, GlyphStyle> characters = activeCharacters();
        for (int index = selection.from(); index < selection.to(); index++) {
            GlyphStyle style = characters.get(index);
            if (style == null ? !whole : !style.chroma() && (style.rgb() != null || !whole)) {
                return false;
            }
        }
        return true;
    }

    private void clearColorOrSelection() {
        Selection selection = selection();
        if (selection.exists()) {
            updateCharacters(selection, ignored -> null);
            pendingSelection = selection;
            rebuild();
        } else {
            setColor("");
        }
    }

    private FormattedCharSequence formatField(String slice, int offset) {
        String text = styleField.getValue();
        if (offset < 0 || offset > text.length()) {
            return FormattedCharSequence.forward(slice, Style.EMPTY);
        }
        int first = text.codePointCount(0, offset);
        int length = text.codePointCount(0, text.length());
        TextGradient gradient = editingLevel ? levelGradient : nameGradient;
        boolean rainbow = editingLevel ? levelChroma : chroma;
        String hex = editingLevel ? levelColor : color;
        long now = System.currentTimeMillis();
        int animatedColor = LevelColorUtil.chromaColor(now);
        int solid = rainbow ? animatedColor
                : hex.matches("[0-9a-fA-F]{6}") ? Integer.parseInt(hex, 16) : text() & 0xFFFFFF;
        Map<Integer, GlyphStyle> characters = activeCharacters();
        return sink -> {
            int index = first;
            for (int position = 0; position < slice.length();) {
                int codePoint = slice.codePointAt(position);
                GlyphStyle character = characters.get(index);
                int generated = gradient == null ? solid : gradient.colorAt(Math.min(index, Math.max(0, length - 1)), length,
                        now);
                int rgb = character == null ? generated : character.movingGradient() != null
                        ? character.movingGradient().tint(now, false).getValue() : character.chroma() ? animatedColor
                        : character.rgb() == null ? generated : character.rgb();
                if (!sink.accept(position, Style.EMPTY.withColor(rgb), codePoint)) {
                    return false;
                }
                index++;
                position += Character.charCount(codePoint);
            }
            return true;
        };
    }

    private void applyColor(String hex) {
        if (editingLevel) {
            levelColor = hex;
            levelChroma = false;
            levelGradient = null;
            if (!hex.isEmpty()) {
                levelOverride = true;
            }
        } else {
            color = hex;
            chroma = false;
            nameGradient = null;
        }
    }

    private void setColor(String hex) {
        applyColor(hex);
        rebuild();
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    void storeDraft() {
        recordEdit();
        if (isGroup()) {
            designs.put(selectedPlayer.substring(1),whole());
        } else if (selectedPlayer == null) {
            ownDraft = whole();
        } else {
            playerDrafts.put(selectedPlayer, whole());
        }
    }

    void select(String key) {
        storeDraft();
        loadProfile(key);
        rebuild();
    }

    private void loadProfile(String key) {
        selectedPlayer = key;
        editingLevel = false;
        loadWhole(key == null ? ownDraft : playerDrafts.get(key));
        sampleInput = null;
        saveError = null;
        histories.computeIfAbsent(key, unused -> new EditHistory(currentStyle()));
    }

    String addPlayer(String input) {
        String key = PlayerOverrides.key(input);
        if (key == null) {
            return "Enter a valid Minecraft IGN or UUID.";
        }
        if (key.equalsIgnoreCase(minecraft.getUser().getName()) || key.equals(minecraft.getUser().getProfileId().toString())) {
            return "Use My profile to edit yourself.";
        }
        String name = PlayerOverrides.knownName(minecraft, key);
        if (playerDrafts.containsKey(key) || name != null && playerDrafts.keySet().stream()
                .map(existing -> PlayerOverrides.knownName(minecraft, existing))
                .anyMatch(name::equalsIgnoreCase)) {
            return "That player already has an override.";
        }
        storeDraft();
        playerDrafts.put(key, PersonalStyle.DEFAULT);
        playerPage = (playerDrafts.size() - 1) / PLAYERS_PER_PAGE;
        loadProfile(key);
        return null;
    }

    public static PersonalStyleScreen forPlayer(Screen parent, String name) {
        PersonalStyleScreen editor = new PersonalStyleScreen(parent);
        String key = PlayerOverrides.key(name);
        if (key == null || name.equalsIgnoreCase(net.minecraft.client.Minecraft.getInstance().getUser().getName())) {
            return editor;
        }
        var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(name);
        String uuid = info == null ? null : info.getProfile().id().toString();
        if (uuid != null && editor.playerDrafts.containsKey(uuid)) {
            key = uuid;
        }
        editor.playerDrafts.putIfAbsent(key, PersonalStyle.DEFAULT);
        editor.playerPage = new ArrayList<>(editor.playerDrafts.keySet()).indexOf(key) / PLAYERS_PER_PAGE;
        editor.loadProfile(key);
        return editor;
    }

    private EditHistory recordEdit() {
        PersonalStyle style = currentStyle();
        EditHistory history = histories.computeIfAbsent(selectedPlayer, unused -> new EditHistory(style));
        if (!style.equals(history.last)) {
            history.undo.push(history.last);
            if (history.undo.size() > 100) {
                history.undo.removeLast();
            }
            history.redo.clear();
            history.last = style;
        }
        return history;
    }

    @Override
    public void tick() {
        super.tick();
         if (!tourOffered && !LevelColorsConfig.tourSeen()) {
             tourOffered = true;
             minecraft.setScreenAndShow(new EditorTour(this));
             return;
         }
        recordEdit();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!event.hasControlDownWithQuirk() || event.hasAltDown()
                || (event.key() != GLFW.GLFW_KEY_Z && event.key() != GLFW.GLFW_KEY_Y)) {
            return super.keyPressed(event);
        }
        EditHistory history = recordEdit();
        boolean redo = event.key() == GLFW.GLFW_KEY_Y || event.hasShiftDown();
        var from = redo ? history.redo : history.undo;
        var to = redo ? history.undo : history.redo;
        if (!from.isEmpty()) {
            to.push(history.last);
            history.last = from.pop();
            if (getFocused() == styleField) {
                pendingSelection = selection();
            }
            loadFields(history.last);
            rebuild();
        }
        return true;
    }

    private SettingsButton addToggle(String label, String tooltip, int x, int y, int width, boolean initial,
                           java.util.function.Consumer<Boolean> apply) {
        SettingsButton toggle = new SettingsButton(label, x, y, width, 19, button -> {
            SettingsButton control = (SettingsButton) button;
            boolean value = !control.isSelected();
            apply.accept(value);
            showToggle(control, tooltip, value);
        });
        showToggle(toggle, tooltip, initial);
        return addRenderableWidget(toggle);
    }

    private void showToggle(SettingsButton button, String label, boolean value) {
        button.setSelected(value);
        button.setTooltip(Tooltip.create(Component.literal(label + (value ? " is on" : " is off"))));
    }

    private EditBox field(String label, int x, int y, int width, int limit, String value) {
        EditBox box = new EditBox(font, x + 5, y + 5, width - 10, 12, Component.literal(label));
        box.setBordered(false);
        box.setMaxLength(limit);
        box.setValue(value);
        box.setTextColor(text());
        return addRenderableWidget(box);
    }

    private boolean validSample() {
        return sampleInput.matches("[0-9]{0,4}");
    }

    private String profileName() {
        if(isGroup())return "Player";
        return selectedPlayer == null ? minecraft.getUser().getName() : PlayerOverrides.knownName(minecraft, selectedPlayer);
    }

    private void updateSave() {
        PersonalStyle style = currentStyle();
        saveButton.active = validColors(style)
                && (selectedPlayer == null || validColors(ownDraft))
                && playerDrafts.entrySet().stream().filter(entry -> !entry.getKey().equals(selectedPlayer))
                .allMatch(entry -> validColors(entry.getValue()));
    }

    private static boolean validColors(PersonalStyle style) {
        return style.hasValidColor() && style.levelAppearance().hasValidColor();
    }

    private PersonalStyle currentStyle() {
        return new PersonalStyle(alias, color, chroma, nameEffects.bold(), nameEffects.italic(),
                nameEffects.underline(), nameEffects.strikethrough(),
                new LevelAppearance(levelOverride, levelText, levelColor, levelChroma, levelEffects, levelGradient,
                        levelCharacters), nameGradient, nameCharacters, surfaces,ignLook,levelLook,Map.of());
    }

    private int panelWidth() {
        return Math.min(LevelColorsConfig.previewExpanded() ? 650 : 396, width - 10);
    }

    private int panelLeft() {
        return (width - panelWidth()) / 2;
    }

    @Override protected int contentHeight() { return editorY(365); }
     private int editorY(int y) { return LevelColorsConfig.compactEditor() ? y - y/14 : y; }
     private int panelTop() { return sheetTop(); }
     private int navY() { return Math.max(0,(height-contentHeight())/2); }
     private int sidebarWidth() { return LevelColorsConfig.previewExpanded() ? Math.clamp(panelWidth()*2/5,100,260) : 0; }
     private int editorLeft() { return panelLeft()+sidebarWidth()+6; }
     private int editorRight() { return panelLeft()+panelWidth()-7; }
 
     @Override protected void onScrollLayout() {
         if (inlineGradient != null) inlineGradient.layout(editorLeft()+4,panelTop()+editorY(251),editorRight()-editorLeft()-8);
     }
 
     void openTab(int index) {
         storeDraft();
         Screen next = switch(index) {
             case 1 -> new PlayersScreen(this);
             case 2 -> new LevelColorsConfigScreen(this);
             case 3 -> new AlertOptionsScreen(this);
             case 4 -> new DesignPresetScreen(this,currentStyle(),editingLevel,this::loadFields);
             case 5 -> new SkyNamesSettingsScreen(this);
             default -> this;
         };
         minecraft.setScreenAndShow(next);
     }
 
     Map<String,PersonalStyle> profiles() { return java.util.Collections.unmodifiableMap(playerDrafts); }
 
     @Override boolean dirty() {
         storeDraft();
         return !ownDraft.equals(LevelColorsConfig.getPersonalStyle()) || !playerDrafts.equals(LevelColorsConfig.individualStyles())
                 || !arrivalDrafts.equals(LevelColorsConfig.arrivalPreferences()) || !groups.equals(LevelColorsConfig.library.groups()) || !designs.equals(LevelColorsConfig.library.designs());
     }
 
     private String glyphText() {
         if (!styleField.getValue().isEmpty()) return styleField.getValue();
         return editingLevel ? (sampleLevel < 0 ? "" : Integer.toString(sampleLevel)) : java.util.Objects.toString(profileName(),"");
     }
     private int glyphWidth() {
         String value=glyphText();
         int count=value.codePointCount(0,value.length());
         return Math.clamp((editorRight()-editorLeft())/Math.max(1,count),14,22);
     }
     private int glyphColumns() { return Math.max(1,(editorRight()-editorLeft())/glyphWidth()); }
     private int glyphTop() { return panelTop()+editorY(154); }
     private int glyphIndex(double x,double y) {
         int col=(int)((x-editorLeft())/glyphWidth()), row=(int)((y-glyphTop())/15);
         String value=glyphText();
         int i=row*glyphColumns()+col;
         return x>=editorLeft() && col<glyphColumns() && y>=glyphTop() && row<3 && i<value.codePointCount(0,value.length()) ? i : -1;
     }
     private void selectGlyph(int index) {
         String value=glyphText();
         int from=Math.min(index,glyphAnchor),to=Math.max(index,glyphAnchor)+1;
         setFocused(styleField);
         styleField.setCursorPosition(value.offsetByCodePoints(0,to));
         styleField.setHighlightPos(value.offsetByCodePoints(0,from));
     }
     private void syncBar() {
         TextGradient old=editingLevel ? levelGradient : nameGradient;
         TextGradient next=inlineGradient.gradient(old.motion(),old.speed(),old.reversed());
         if(editingLevel) levelGradient=next;
         else nameGradient=next;
     }
     @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent e, boolean twice) {
         if (e.y() < navY()+23 || e.y()>=Math.min(height,navY()+contentHeight())-23) return super.mouseClicked(e,twice);
         int i=glyphIndex(e.x(),e.y());
         if (i>=0 && e.button()==0) {
             if(styleField.getValue().isEmpty()) styleField.setValue(glyphText());
            if (!e.hasShiftDown() || glyphAnchor<0 || glyphAnchor>=styleField.getValue().codePointCount(0,styleField.getValue().length())) glyphAnchor=i;
             selectGlyph(i); selectingGlyphs=true; return true;
         }
         if (inlineGradient!=null && inlineGradient.press(e.x(),e.y(),e.button())) { syncBar(); return true; }
         return super.mouseClicked(e,twice);
     }
     @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent e,double dx,double dy) {
         if(selectingGlyphs) { int i=glyphIndex(e.x(),e.y()); if(i>=0) selectGlyph(i); return true; }
         if(inlineGradient!=null && inlineGradient.drag(e.x())) {syncBar();return true;}
         return super.mouseDragged(e,dx,dy);
     }
     @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent e) {
         if(selectingGlyphs) {selectingGlyphs=false;return true;}
         if(inlineGradient!=null && inlineGradient.release(index -> minecraft.setScreenAndShow(new ColorPickerScreen(this,
                 "Stop "+(index+1)+" color",String.format(Locale.ROOT,"%06X",inlineGradient.colors.get(index)),
                 hex->{remember(recentColors,hex,10);inlineGradient.colors.set(index,Integer.parseInt(hex,16));syncBar();})))) return true;
         return super.mouseReleased(e);
     }
 
     @Override public void extractRenderState(GuiGraphicsExtractor graphics,int mouseX,int mouseY,float partialTick) {
         int x=panelLeft(),y=panelTop(),left=editorLeft(),right=editorRight();
         graphics.fill(x,navY(),x+panelWidth(),Math.min(height,navY()+contentHeight()),shell());
         graphics.fill(left-3,y+editorY(27),right+3,y+editorY(309),panel());
         graphics.fill(left,y+editorY(132),right,y+editorY(152),input());
         graphics.fill(right-42,y+editorY(55),right,y+editorY(76),input());
         if (scene != null) scene.draw(graphics,x+4,navY()+25,x+sidebarWidth(),Math.min(height-3,navY()+contentHeight()-4),whole(),sampleLevel);
         graphics.text(font,isGroup()?font.plainSubstrByWidth("Group · "+selectedPlayer.substring(1),right-left-4):selectedPlayer==null?"My profile":font.plainSubstrByWidth(java.util.Objects.toString(profileName(),"Player")+(linkedGroup(selectedPlayer)==null?"":" · Group: "+linkedGroup(selectedPlayer)),right-left-4),
                 left,y+editorY(36),text(),false);
         if(isGroup() && right-left>260) graphics.text(font,"Blank IGN keeps aliases",left+90,y+editorY(61),muted(),false);
         graphics.text(font,"Sample level",right-font.width("Sample level"),y+editorY(46),muted(),false);
         graphics.text(font,"Show on",left,y+editorY(271),muted(),false);
         if(inlineGradient!=null) inlineGradient.draw(graphics);
         else graphics.text(font,"Choose a gradient to edit its stops",left,y+editorY(252),muted(),false);
         Selection selection = selection();
        chromaSwatch.setRgb(LevelColorUtil.chromaColor(System.currentTimeMillis()));
        chromaSwatch.setSelected(isChromaActive(selection));
        for (int effect = 0; effect < effectButtons.size(); effect++) {
            effectButtons.get(effect).setSelected(isEffectActive(selection, effect));
        }
        String resetLabel = selection.exists() ? "Clear" : "Default";
        if (!defaultColor.getMessage().getString().equals(resetLabel)) {
            defaultColor.setMessage(Component.literal(resetLabel));
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        String raw=glyphText();
         int columns=glyphColumns(),cell=glyphWidth();
         for(int i=0,offset=0;offset<raw.length();i++) {
             int end=raw.offsetByCodePoints(offset,1),gx=left+(i%columns)*cell,gy=glyphTop()+(i/columns)*15;
             boolean chosen=i>=selection.from() && i<selection.to();
             graphics.fill(gx,gy,gx+cell-1,gy+14,chosen?accent():input());
             graphics.text(font,raw.substring(offset,end),gx+(cell-6)/2,gy+3,chosen?LevelColorsConfig.theme().selectedText:text(),false);
             offset=end;
         }
         graphics.text(font,selection.exists()?"Selected letters":"Color and effects",left,y+editorY(201),muted(),false);
         graphics.text(font,"Ctrl+Z undo · Ctrl+Y redo",left,y+editorY(301),muted(),false);
        if (dirty()) graphics.text(font,"Unsaved",left,y+editorY(47),accent(),false);
         if (saveError != null || !saveButton.active) {
            graphics.text(font, saveError == null ? "Check colors" : saveError,
                    x + 72, y + 13, error(), false);
        }
        drawNavigation(graphics,mouseX,mouseY,partialTick);
    }

    @Override
    public void onClose() {
        if (dirty()) confirmDiscard(() -> minecraft.setScreenAndShow(parent));
        else minecraft.setScreenAndShow(parent);
    }
}
