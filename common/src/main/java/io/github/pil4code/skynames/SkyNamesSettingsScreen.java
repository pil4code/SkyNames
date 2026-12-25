package io.github.pil4code.skynames;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import static io.github.pil4code.skynames.SettingsButton.*;

final class SkyNamesSettingsScreen extends WorkspacePage {
    static final Identifier RAT = Identifier.fromNamespaceAndPath("skynames", "textures/gui/rat.png");
    private static final int HEIGHT = 232, ROW = 24;
    /** Null for most of the year. Then its row is left out. */
    private Season season = Season.now();
    private final Screen parent;
    private boolean saveFailed;

    SkyNamesSettingsScreen(Screen parent) {
        super(Component.literal("SkyNames Settings"),parent,5);
        this.parent = parent;
    }

    @Override
    protected void init() {
        navigation((width-panelWidth())/2+4,sheetTop(),panelWidth()-8);
        int x = left(), y = top();
        int w=panelWidth()-20;
        if (season != null) {
            addRenderableWidget(EditorControls.toggle(seasonLabel(), LevelColorsConfig.seasonalLook(), x+10, y+28, w, 18, on -> {
                saveFailed = !LevelColorsConfig.saveSeasonalLook(on);
                ChatRefresh.now(minecraft);
                refresh();
            }));
            help(0, "Dress up every name in chat, Tab and nametags. Your saved looks stay safe and come back when you turn this off. It ends by itself after "
                    + season.lastDay + ". Reduced motion turns off the snow in these menus.");
            y += ROW;
            if (choices()) {
                var design = LevelColorsConfig.christmasDesign();
                var blink = LevelColorsConfig.christmasBlink();
                var designs = Season.Design.values();
                var speeds = Season.Blink.values();
                EditorControls.segments(java.util.Arrays.stream(designs).map(each -> each.label).toList(), design.ordinal(),
                        x + 58, y + 28, w - 48, 18, this::addRenderableWidget, i -> christmas(designs[i], blink));
                EditorControls.segments(java.util.Arrays.stream(speeds).map(each -> each.label).toList(), blink.ordinal(),
                        x + 58, y + 52, w - 48, 18, button -> {
                            addRenderableWidget(button);
                            help(52, "How fast the letters change color. To keep other players' names still, use \"Animated names\" under \"Turn styling on or off\".");
                        }, i -> christmas(design, speeds[i]));
                y += ROW * 2;
            }
        }
         addRenderableWidget(EditorControls.toggle("Show my nametag in third person",LevelColorsConfig.showOwnNametag(),x+10,y+28,w,18,v->{
             saveFailed=!LevelColorsConfig.setShowOwnNametag(v);refresh();
         }));
         help(28,"Show your own nametag in third person. Nametag must also be on under Style, Where.");
         EditorControls.segments(java.util.List.of("Dark","Light","High contrast"),LevelColorsConfig.theme().ordinal(),
                 x+48,y+51,w-38,18,this::addRenderableWidget,i->{
             saveFailed=!LevelColorsConfig.saveAppearance(EditorTheme.values()[i],LevelColorsConfig.compactEditor());refresh();
         });
         int half=(w-4)/2;
         addRenderableWidget(EditorControls.toggle("Compact spacing",LevelColorsConfig.compactEditor(),x+10,y+76,half,18,v->{
             saveFailed=!LevelColorsConfig.saveAppearance(LevelColorsConfig.theme(),v);refresh();}));
         addRenderableWidget(EditorControls.toggle("Reduced motion",LevelColorsConfig.reducedMotion(),x+14+half,y+76,half,18,v->{
             saveFailed=!LevelColorsConfig.saveEditorPreferences(LevelColorsConfig.tourSeen(),v);refresh();}));
         help(76,"Calms the animations in SkyNames menus and stops the snow. Names can still blink or move.");
         addRenderableWidget(new SettingsButton("Turn styling on or off…", x + 10, y + 100, panelWidth() - 20, 20,
                button -> minecraft.setScreenAndShow(new GlobalStylingScreen(this))));
        help(100, "Pause styling, choose display surfaces, or limit rainbow animation.");
        addRenderableWidget(new SettingsButton("Preview text and my nametag…", x + 10, y + 124, panelWidth() - 20, 20,
                button -> minecraft.setScreenAndShow(new PreviewCameraScreen(this))));
        help(124, "Edit the sample chat and backdrop, or adjust your own third-person nametag.");
        addRenderableWidget(new SettingsButton("Backups and troubleshooting", x + 10, y + 148, panelWidth() - 20, 20,
                button -> minecraft.setScreenAndShow(new SupportSettingsScreen(this))));
        help(148, "Inspect recent styling decisions, copy or restore a backup, and find the screenshot shortcut.");
        int third=(w-8)/3;
        addRenderableWidget(new SettingsButton("What's new",x+10,y+172,third,18,b->minecraft.setScreenAndShow(new ChangelogScreen(this))));
        addRenderableWidget(new SettingsButton("Replay tour",x+14+third,y+172,third,18,b->minecraft.setScreenAndShow(new EditorTour(this))));
         addRenderableWidget(new SettingsButton("Reset display",x+18+third*2,y+172,w-third*2-8,18,b->{
             saveFailed=!LevelColorsConfig.saveAppearance(EditorTheme.DARK,false)
                     || !LevelColorsConfig.saveEditorPreferences(LevelColorsConfig.tourSeen(),false);
             refresh();
         }));
         addRenderableWidget(new SettingsButton("Back",x+panelWidth()-62,y+205,52,18,b->onClose()));
         var rat = addRenderableWidget(new SettingsButton("", x + 10, y + 203, 22, 22,
                button -> minecraft.setScreenAndShow(new RatScreen(this))));
        rat.setTooltip(Tooltip.create(Component.literal("A suspicious rat")));
    }

    private void christmas(Season.Design design, Season.Blink blink) {
        saveFailed = !LevelColorsConfig.saveChristmas(design, blink);
        ChatRefresh.now(minecraft);
        refresh();
    }
    /** The colors and blinking rows, shown only while they change something. */
    private boolean choices() { return season == Season.CHRISTMAS && LevelColorsConfig.seasonalLook(); }
    /** Builds the page again and keeps the place of someone who uses the keyboard. */
    private void refresh() {
        String place = minecraft.getLastInputType().isKeyboard() && getFocused() instanceof net.minecraft.client.gui.components.AbstractWidget chosen
                ? place(chosen) : null;
        clearWidgets();
        init();
        if (place == null) return;
        for (var child : children()) {
            if (child instanceof net.minecraft.client.gui.components.AbstractWidget widget && place(widget).equals(place)) {
                setFocused(widget);
                return;
            }
        }
    }
    /** The season can end while this page is open. */
    @Override public void tick() {
        super.tick();
        if (Season.now() == season) return;
        season = Season.now();
        refresh();
    }
    /** The same for a button before and after it was pressed. */
    private static String place(net.minecraft.client.gui.components.AbstractWidget widget) {
        return widget.getMessage().getString().replaceFirst(" (on|off)$", "");
    }
    private void help(int y, String hint) {
        if (children().getLast() instanceof net.minecraft.client.gui.components.AbstractWidget widget) {
            widget.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(hint)));
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = left(), y = top();
        graphics.fill(x, y, x + panelWidth(), y + sheetHeight(), shell());
        graphics.text(font, getTitle(), x + 10, y + 12, text(), false);
        int seasonY = y + 33;
        if (choices()) {
            graphics.text(font, "Colors", x + 10, y + 57, muted(), false);
            graphics.text(font, "Blinking", x + 10, y + 81, muted(), false);
        }
        y += seasonRows() * ROW;
        graphics.text(font,"Theme",x+10,y+56,muted(),false);
        if (!saveFailed && Season.worn() != null && LevelColorsConfig.globalStyling().paused()) {
            graphics.text(font, shorten("Styling is paused, so names look normal", panelWidth() - 104), x + 38, y + 210, muted(), false);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        if (season != null) {
            String name = minecraft.getUser().getName();
            boolean moves = LevelColorsConfig.globalStyling().chroma().animates(true, true);
            Component example = season.dress(LevelColorsConfig.getPersonalStyle(), name, -1).preview(name, -1, moves ? System.currentTimeMillis() : 0);
            int room = panelWidth() - 62 - font.width(seasonLabel()), right = x + panelWidth() - 43;
            if (room > 30) stage(graphics, example, right - Math.min(room, font.width(example)), seasonY, room);
        }
        graphics.blit(RenderPipelines.GUI_TEXTURED, RAT, x + 12, y + 205, 0, 0, 18, 18, 18, 18);
        drawNavigation(graphics,mouseX,mouseY,partialTick);
        if (saveFailed) {
            // Always in view, also when the end of the page is not.
            String problem = "Could not save settings";
            int row = Math.min(y + 210, height - 13);
            graphics.fill(x + 34, row - 4, x + 42 + font.width(problem), row + 12, shell());
            graphics.text(font, problem, x + 38, row, error(), false);
        }
    }

    @Override protected int contentHeight() { return sheetHeight()+headerSpace(); }
    private int sheetHeight() { return HEIGHT + seasonRows() * ROW; }
    private int seasonRows() { return season == null ? 0 : choices() ? 3 : 1; }
    private String seasonLabel() { return season.label + " look on every name"; }
    private int panelWidth() { return Math.min(width - 10, 360); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return sheetTop()+headerSpace(); }

    @Override
    public void onClose() {
        minecraft.setScreenAndShow(parent);
    }
}
