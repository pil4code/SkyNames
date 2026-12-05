package com.yourname.levelcolors;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Locale;
import java.util.function.Consumer;

import static com.yourname.levelcolors.SettingsButton.*;

final class DesignPresetScreen extends WorkspacePage {
    private static final int HEIGHT = 287;
    private static final int PAGE_SIZE = 3;
    private final Screen parent;
    private final PersonalStyle draft;
    private final Consumer<PersonalStyle> apply;
    private DesignPreset.Scope scope;
    private String presetName = "";
    private String selected;

    private final EditorControls.Toast toast = new EditorControls.Toast();
    private int page;

    DesignPresetScreen(Screen parent, PersonalStyle draft, boolean editingLevel, Consumer<PersonalStyle> apply) {
        super(Component.literal("Design presets"),parent,4);
        this.parent = parent;
        this.draft = draft;
        this.apply = apply;
        scope = editingLevel ? DesignPreset.Scope.LEVEL : DesignPreset.Scope.IGN;
    }

    @Override
    protected void init() {
        navigation((width-panelWidth())/2+4,sheetTop(),panelWidth()-8);
        int left = left() + 12;
        int top = top();
        int column = (panelWidth() - 32) / 2;
        int right = left + column + 8;
        int part = (column - 8) / 3;
        int half = (column - 4) / 2;

        DesignPreset.Scope[] scopes = DesignPreset.Scope.values();
        for (int index = 0; index < scopes.length; index++) {
            DesignPreset.Scope option = scopes[index];
            var button = new SettingsButton(scopeLabel(option), left + index * (part + 4), top + 54, part, 18, clicked -> {
                scope = option;
                rebuild();
            });
            button.setSelected(scope == option);
            addRenderableWidget(button);
        }
        EditBox input = new EditBox(font, left, top + 80, column, 19, Component.literal("Design preset name"));
        input.setMaxLength(DesignShare.NAME_LIMIT);
        input.setHint(Component.literal("Preset name"));
        input.setValue(presetName);
        addRenderableWidget(input);
        var save=addRenderableWidget(new SettingsButton(selected==null?"Save new design":"Save new name",left,top+106,column,18,b->{
             if(selected==null) savePreset(); else renamePreset();
         }));
         save.setSelected(true);
         input.setResponder(value->{presetName=value; save.active=validNameChange();});
         save.active=validNameChange();
         var create=addRenderableWidget(new SettingsButton("New from current style",left,top+128,column,18,b->{
             selected=null;presetName="";rebuild();
         }));
         create.active=selected!=null;
         var importCode=addRenderableWidget(new SettingsButton("Import code",left,top+151,column,20,b->importPreset()));
         importCode.setSelected(true);
         importCode.setTooltip(Tooltip.create(Component.literal("Import a design from the clipboard")));
         String[] names={"Aurora","Ember","Glacier"};
         int[][] palettes={{0x59e0bb,0x9480ff},{0xffc950,0xff604f},{0xf1fbff,0x50abfd}};
         for(int i=0;i<names.length;i++) {
             var colors=palettes[i];
             var gradient=new TextGradient(java.util.List.of(colors[0],colors[1]));
             var starter=PersonalStyle.DEFAULT.withGradient(false,gradient).withGradient(true,gradient);
             var chip=addRenderableWidget(new SettingsButton(names[i],left,top+186+i*20,column,17,b->{
                 apply.accept(draft.withGradient(false,gradient).withGradient(true,gradient));onClose();
             }));
             chip.setMessage(starter.preview(names[i],200,0));
             chip.setTooltip(Tooltip.create(Component.literal("Use "+names[i]+" colors for the IGN and level")));
         }
         var entries = new ArrayList<>(LevelColorsConfig.getDesignPresets().entrySet());
        int pages = Math.max(1, (entries.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.clamp(page, 0, pages - 1);
        int first = page * PAGE_SIZE;
        for (int index = first; index < Math.min(first + PAGE_SIZE, entries.size()); index++) {
            var entry = entries.get(index);
            String name = entry.getKey();
            String label = name + " · " + scopeLabel(entry.getValue().scope());
            var select = new SettingsButton(label, right, top + 50 + (index - first) * 32, column, 29, button -> {
                selected = name;
                presetName = name;

                rebuild();
            }) {
                 @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float tick) {
                     int x=getX(),y=getY();
                     g.fill(x,y,x+getWidth(),y+getHeight(),isHoveredOrFocused()?LevelColorsConfig.theme().hover:panel());
                     if(isSelected()) g.fill(x,y,x+2,y+getHeight(),accent());
                     g.text(font,font.plainSubstrByWidth(name,getWidth()-8),x+5,y+3,text(),false);
                     g.enableScissor(x+4,y+13,x+getWidth()-2,y+getHeight());
                     g.text(font,entry.getValue().design().preview("SkyNames",200,System.currentTimeMillis()),x+5,y+17,text(),true);
                     g.disableScissor();
                 }
             };
             select.setSelected(name.equals(selected));
             select.setTooltip(Tooltip.create(Component.literal(label)));
            addRenderableWidget(select);
        }
        if (pages > 1) {
            var previous = new SettingsButton("<", right, top + 148, 25, 16, button -> page(-1));
            previous.active = page > 0;
            addRenderableWidget(previous);
            var next = new SettingsButton(">", right + column - 25, top + 148, 25, 16, button -> page(1));
            next.active = page + 1 < pages;
            addRenderableWidget(next);
        }
        addSelectionAction("Apply", right, top + 169, half, button -> {
            apply.accept(LevelColorsConfig.getDesignPresets().get(selected).applyTo(draft));
            onClose();
        });
        addSelectionAction("Copy code", right + half + 4, top + 169, column - half - 4, button -> copyPreset());
        addSelectionAction("Update", right, top + 191, half, button -> confirmUpdate())
                .setTooltip(Tooltip.create(Component.literal("Replace the saved design with the current editor design")));
        addSelectionAction("Delete", right + half + 4, top + 191, column - half - 4, button -> confirmDelete());
        addRenderableWidget(new SettingsButton("Back", right + column - 54, top + 262, 54, 17, button -> onClose()));
    }

    private boolean validNameChange() {
         return DesignShare.validName(presetName.strip()) && !presetName.strip().equals(selected);
     }
 
     private SettingsButton addSelectionAction(String name, int x, int y, int width, SettingsButton.OnPress action) {
        SettingsButton button = addRenderableWidget(new SettingsButton(name, x, y, width, 18, action));
        button.active = selected != null;
        return button;
    }

    private void page(int direction) {
        page += direction;
        selected = null;
        rebuild();
    }

    private static String scopeLabel(DesignPreset.Scope scope) {
        String name = scope.name().toLowerCase(Locale.ROOT);
        return scope == DesignPreset.Scope.IGN ? "IGN" : Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    private void savePreset() {
        String name = presetName.strip();
        if (LevelColorsConfig.designNameInUse(name, null)) {
            feedback("That preset name is in use", false);
        } else if (LevelColorsConfig.addDesignPreset(name, new DesignPreset(scope, draft))) {
            selectNew(name, "Design saved");
        } else {
            feedback("Could not save design", false);
        }
    }

    private void renamePreset() {
        String name = presetName.strip();
        if (LevelColorsConfig.designNameInUse(name, selected)) {
            feedback("That preset name is in use", false);
        } else if (LevelColorsConfig.renameDesignPreset(selected, name)) {
            selected = name;
            feedback("Design renamed", true);
            rebuild();
        } else {
            feedback("Could not rename design", false);
        }
    }

    private void copyPreset() {
        String code = DesignShare.exportCode(selected, LevelColorsConfig.getDesignPresets().get(selected));
        minecraft.keyboardHandler.setClipboard(code);
        feedback("Design code copied", true);
    }

    private void importPreset() {
        DesignShare.Code code = DesignShare.importCode(minecraft.keyboardHandler.getClipboard());
        if (code == null) {
            feedback("Clipboard has no valid design code", false);
            return;
        }
        String base = code.name().strip();
        String name = base;
        for (int copy = 2; LevelColorsConfig.designNameInUse(name, null); copy++) {
            String suffix = " (" + copy + ")";
            int end = Math.min(base.length(), DesignShare.NAME_LIMIT - suffix.length());
            if (Character.isHighSurrogate(base.charAt(end - 1))) {
                --end;
            }
            name = base.substring(0, end) + suffix;
        }
        if (LevelColorsConfig.addDesignPreset(name, code.preset())) {
            selectNew(name, "Design imported");
        } else {
            feedback("Could not import design", false);
        }
    }

    private void confirmUpdate() {
        String name = selected;
        minecraft.setScreenAndShow(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                boolean saved = LevelColorsConfig.updateDesignPreset(name, draft);
                feedback(saved ? "Design updated" : "Could not update design", saved);
            }
            minecraft.setScreenAndShow(this);
        }, Component.literal("Update " + name + "?"),
                Component.literal("Replace its saved look with the current design."),
                Component.literal("Update"), Component.literal("Cancel")));
    }

    private void confirmDelete() {
        String name = selected;
        minecraft.setScreenAndShow(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                boolean deleted = LevelColorsConfig.deleteDesignPreset(name);
                if (deleted) {
                    selected = null;
                    presetName = "";
                }
                feedback(deleted ? "Design deleted" : "Could not delete design", deleted);
            }
            minecraft.setScreenAndShow(this);
        }, Component.literal("Delete " + name + "?"),
                Component.literal("Profiles using this look keep their settings."),
                Component.literal("Delete"), Component.literal("Cancel")));
    }

    private void selectNew(String name, String message) {
        selected = name;
        presetName = name;
        page = (LevelColorsConfig.getDesignPresets().size() - 1) / PAGE_SIZE;
        feedback(message, true);
        rebuild();
    }

    private void feedback(String message, boolean success) {

        toast.show(message,success);
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    @Override protected int contentHeight() { return HEIGHT+headerSpace(); }
    private int panelWidth() { return Math.min(width - 12, 382); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return sheetTop()+headerSpace(); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = left();
        int y = top();
        int column = (panelWidth() - 32) / 2;
        graphics.fill(x, y, x + panelWidth(), y + HEIGHT, shell());
        graphics.fill(x, y, x + panelWidth(), y + 2, accent());
        graphics.fill(x + 16 + column, y + 36, x + 17 + column, y + 179, panel());
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.text(font, getTitle(), x + 12, y + 12, text(), false);
        graphics.text(font, selected==null?"New design":"Rename saved design", x + 12, y + 40, muted(), false);
        graphics.text(font, "Saved designs", x + 20 + column, y + 40, muted(), false);
        graphics.text(font,"Starter looks",x+12,y+175,muted(),false);
        if (LevelColorsConfig.getDesignPresets().isEmpty()) {
            graphics.text(font, "No designs yet", x + 20 + column, y + 60, muted(), false);
        }
        toast.draw(graphics,x+panelWidth()/2,Math.min(height-2,y+260));
        drawNavigation(graphics,mouseX,mouseY,partialTick);
    }

    @Override
    public void onClose() {
        minecraft.setScreenAndShow(parent);
    }
}
