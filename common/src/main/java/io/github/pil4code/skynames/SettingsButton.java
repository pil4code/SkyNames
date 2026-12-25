package io.github.pil4code.skynames;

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
    /** The accent for text on a panel, which needs to be darker in the light theme. */
    static int accentText() { return LevelColorsConfig.theme() == EditorTheme.LIGHT ? 0xFF064A3A : accent(); }
    static int text() { return LevelColorsConfig.theme().text; }
    static int muted() { return LevelColorsConfig.theme().muted; }
    static int error() { return LevelColorsConfig.theme().error; }

    /** Looks are always shown on dark, as in chat, so any color can be read in every theme. */
    static final int STAGE = 0xFF0B1017, STAGE_TEXT = 0xFFF1F8FE;
    /** Draws a look on its dark strip. The text starts at x. */
    static void stage(GuiGraphicsExtractor g, Component look, int x, int y, int most) { stage(g, look, x, y, most, false); }

    /** A look that is too long ends in dots. With reveal it slides, so all of it can be read. */
    static void stage(GuiGraphicsExtractor g, Component look, int x, int y, int most, boolean reveal) {
        Font font = Minecraft.getInstance().font;
        int full = font.width(look), width = Math.min(most, full), hidden = full - width;
        g.fill(x - 3, y - 2, x + width + 3, y + 10, STAGE);
        g.enableScissor(x - 3, y - 2, x + width + 3, y + 10);
        g.text(font, look, x - (reveal ? slide(hidden, System.currentTimeMillis(), LevelColorsConfig.reducedMotion()) : 0), y, STAGE_TEXT, false);
        g.disableScissor();
        if (hidden > 0 && !reveal) {
            int dots = font.width("…");
            g.fill(x + width - dots - 1, y - 2, x + width + 3, y + 10, STAGE);
            g.text(font, "…", x + width - dots, y, STAGE_TEXT, false);
        }
    }

    /** How far text that is too long has moved: it waits, slides to its end, waits and comes back. With calm it jumps. */
    static int slide(int hidden, long now, boolean calm) {
        if (hidden <= 0) return 0;
        long pause = 1200, travel = calm ? 0 : hidden * 40L, at = Math.floorMod(now, 2 * (pause + travel));
        if (at < pause) return 0;
        if (at < pause + travel) return (int) ((at - pause) / 40);
        if (at < 2 * pause + travel) return hidden;
        return (int) ((2 * (pause + travel) - at) / 40);
    }

    private String lead;
    private Component look;
    /** Shows a label followed by a look. */
    void setLook(String lead, Component look) {
        this.lead = lead;
        this.look = look;
        setMessage(Component.literal(lead).append(look));
    }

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
        int start = x + Math.max(look == null ? 2 : 6, (getWidth() - font.width(getMessage())) / 2), row = y + (getHeight() - 8) / 2;
        if (look == null) graphics.text(font, getMessage(), start, row, ink, false);
        else {
            graphics.text(font, lead, start, row, ink, false);
            stage(graphics, look, start + font.width(lead), row, Math.max(0, right - 6 - start - font.width(lead)), isHoveredOrFocused());
        }
        graphics.disableScissor();
    }
}
