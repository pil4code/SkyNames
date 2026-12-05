package com.yourname.levelcolors;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

class SettingsButton extends Button {
    static int shell() { return LevelColorsConfig.theme().shell; }
    static int panel() { return LevelColorsConfig.theme().panel; }
    static int input() { return LevelColorsConfig.theme().input; }
    static int accent() { return LevelColorsConfig.theme().accent; }
    static int text() { return LevelColorsConfig.theme().text; }
    static int muted() { return LevelColorsConfig.theme().muted; }
    static int error() { return LevelColorsConfig.theme().error; }

    private long lastFrame;
     private double hoverAmount;
     private long pressTime;
     @Override public void onPress(net.minecraft.client.input.InputWithModifiers event) {
         pressTime=System.nanoTime();
         super.onPress(event);
     }

     private boolean selected;
    private boolean keepFocus;

    SettingsButton(String label, int x, int y, int width, int height, OnPress action) {
        super(x, y, width, height, Component.literal(label), action, DEFAULT_NARRATION);
    }

    private static int blendColor(double t,int from,int to) {
         int rgb=0xff000000;
         for(int shift=0;shift<=16;shift+=8) {
             int a=(from>>>shift)&255,b=(to>>>shift)&255;
             rgb|=(int)Math.round(a+(b-a)*t)<<shift;
         }
         return rgb;
     }

     void setSelected(boolean selected) {
        this.selected = selected;
    }

    boolean isSelected() {
        return selected;
    }

    void keepKeyboardFocus() {
        keepFocus = true;
    }

    @Override
    public boolean shouldTakeFocusAfterInteraction() {
        return !keepFocus && super.shouldTakeFocusAfterInteraction();
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        int right = x + getWidth();
        int bottom = y + getHeight();
        EditorTheme theme = LevelColorsConfig.theme();
        int fill = !active ? input() : selected ? (isHoveredOrFocused() ? theme.selectedHover : accent())
                : isHoveredOrFocused() ? theme.hover : theme.button;
        long now = System.nanoTime();
         double target = isHoveredOrFocused() && active ? 1.0 : 0.0;
         double blend = LevelColorsConfig.reducedMotion() || lastFrame == 0 ? 1.0 : Math.min(1.0,(now-lastFrame)/85_000_000.0);
         hoverAmount += (target-hoverAmount)*blend;
         lastFrame = now;
         if(active) fill = blendColor(hoverAmount,selected?accent():theme.button,selected?theme.selectedHover:theme.hover);
         if(active && !LevelColorsConfig.reducedMotion() && now-pressTime<95_000_000L) fill=theme.selectedHover;
         graphics.fill(x, y + 1, right, bottom - 1, fill);
        graphics.fill(x + 1, y, right - 1, y + 1, fill);
        graphics.fill(x + 1, bottom - 1, right - 1, bottom, fill);
        if (theme == EditorTheme.LIGHT && active) {
            graphics.outline(x, y, getWidth(), getHeight(), 0xFF738697);
        }
        if (isFocused()) {
            graphics.fill(x + 1, bottom - 2, right - 1, bottom - 1, selected ? theme.selectedText : accent());
        }
        Font font = Minecraft.getInstance().font;
        int ink = !active ? muted() : selected ? theme.selectedText : text();
        graphics.enableScissor(x + 2, y, right - 2, bottom);
        graphics.text(font, getMessage(), x + Math.max(2, (getWidth() - font.width(getMessage())) / 2),
                y + (getHeight() - 8) / 2, ink, false);
        graphics.disableScissor();
    }
}
