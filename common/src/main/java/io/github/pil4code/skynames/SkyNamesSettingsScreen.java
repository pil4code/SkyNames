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
    private static final int HEIGHT = 232;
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

    private void refresh() {clearWidgets();init();}
    private void help(int y, String hint) {
        if (children().getLast() instanceof net.minecraft.client.gui.components.AbstractWidget widget) {
            widget.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(hint)));
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = left(), y = top();
        graphics.fill(x, y, x + panelWidth(), y + HEIGHT, shell());
        graphics.text(font,"Theme",x+10,y+56,muted(),false);
        graphics.text(font, getTitle(), x + 10, y + 12, text(), false);
        if (saveFailed) {
            graphics.text(font, "Could not save settings", x + 38, y + 210, error(), false);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, RAT, x + 12, y + 205, 0, 0, 18, 18, 18, 18);
        drawNavigation(graphics,mouseX,mouseY,partialTick);
    }

    @Override protected int contentHeight() { return HEIGHT+headerSpace(); }
    private int panelWidth() { return Math.min(width - 10, 360); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return sheetTop()+headerSpace(); }

    @Override
    public void onClose() {
        minecraft.setScreenAndShow(parent);
    }
}
