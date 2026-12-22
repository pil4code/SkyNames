package io.github.pil4code.skynames;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

final class ColorSwatch extends SettingsButton {
    private int rgb;

    ColorSwatch(String label, int x, int y, int width, int height, int rgb, OnPress action) {
        super(label, x, y, width, height, action);
        setRgb(rgb);
        setTooltip(Tooltip.create(Component.literal(label)));
    }

    void setRgb(int rgb) {
        this.rgb = rgb;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int left = getX();
        int top = getY();
        int right = left + getWidth();
        int bottom = top + getHeight();
        int border = isSelected() ? accent() : isHoveredOrFocused() ? text() : 0xFF435A6B;
        graphics.fill(left, top, right, bottom, border);
        graphics.fill(left + 2, top + 2, right - 2, bottom - 2, 0xFF000000 | rgb);
    }
}
