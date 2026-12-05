package com.yourname.levelcolors;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Function;
import java.util.function.UnaryOperator;

import static com.yourname.levelcolors.SettingsButton.*;

final class GlobalStylingScreen extends EditorSheet {
    private static final int HEIGHT = 181;
    private final Screen parent;
    private boolean saveFailed;

    GlobalStylingScreen(Screen parent) {
        super(Component.literal("Global styling"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        control(28, s -> label("Pause all styling", s.paused()), "Show original names and levels without changing profiles.",
                s -> new GlobalStyling(!s.paused(), s.surfaces(), s.chroma()));
        control(52, s -> label("Chat styling", s.surfaces().chat()), "Applies to all profiles and level ranges.",
                s -> new GlobalStyling(s.paused(), new DisplaySurfaces(s.surfaces().tab(), !s.surfaces().chat(), s.surfaces().overhead()), s.chroma()));
        control(76, s -> label("Tab styling", s.surfaces().tab()), "Applies to the regular and SkyHanni compact tab lists.",
                s -> new GlobalStyling(s.paused(), new DisplaySurfaces(!s.surfaces().tab(), s.surfaces().chat(), s.surfaces().overhead()), s.chroma()));
        control(100, s -> label("Overhead styling", s.surfaces().overhead()), "Controls styling on overhead tags.",
                s -> new GlobalStyling(s.paused(), new DisplaySurfaces(s.surfaces().tab(), s.surfaces().chat(), !s.surfaces().overhead()), s.chroma()));
        control(124, s -> "Animate Chroma: " + s.chroma().label, "Other Chroma colors stay still.",
                s -> new GlobalStyling(s.paused(), s.surfaces(), s.chroma().next()));
        addRenderableWidget(new SettingsButton("Reset to default",left()+10,top()+153,100,18,b->{
             saveFailed=!LevelColorsConfig.saveGlobalStyling(GlobalStyling.DEFAULT);
             if(!saveFailed) {clearWidgets();init();}
         }));
         addRenderableWidget(new SettingsButton("Back", left() + panelWidth() - 62, top() + 153, 52, 18, button -> onClose()));
    }

    private void control(int y, Function<GlobalStyling, String> label, String hint, UnaryOperator<GlobalStyling> change) {
        var button = addRenderableWidget(new SettingsButton(label.apply(LevelColorsConfig.globalStyling()),
                left() + 10, top() + y, panelWidth() - 20, 20, pressed -> {
            saveFailed = !LevelColorsConfig.saveGlobalStyling(change.apply(LevelColorsConfig.globalStyling()));
            if (!saveFailed) {
                minecraft.gui.hud.getChat().rescaleChat();
                pressed.setMessage(Component.literal(label.apply(LevelColorsConfig.globalStyling())));
            }
        }));
        button.setTooltip(Tooltip.create(Component.literal(hint)));
    }

    private static String label(String name, boolean enabled) {
        return name + ": " + (enabled ? "On" : "Off");
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = left(), y = top();
        graphics.fill(x, y, x + panelWidth(), y + HEIGHT, shell());
        graphics.fill(x, y, x + panelWidth(), y + 2, accent());
        graphics.text(font, getTitle(), x + 10, y + 12, text(), false);
        if (saveFailed) {
            graphics.text(font, "Could not save settings", x + 10, y + 158, error(), false);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override protected int contentHeight() { return HEIGHT; }
    private int panelWidth() { return Math.min(width - 10, 264); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return sheetTop(); }

    @Override
    public void onClose() {
        minecraft.setScreenAndShow(parent);
    }
}
