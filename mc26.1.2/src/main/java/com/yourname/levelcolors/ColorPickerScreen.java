package com.yourname.levelcolors;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.awt.Color;
import java.util.Locale;
import java.util.function.Consumer;

import static com.yourname.levelcolors.SettingsButton.*;

final class ColorPickerScreen extends EditorSheet {
    private static final int HEIGHT = 234;
    private static final int PLANE_HEIGHT = 82;
    private static final java.util.LinkedList<Integer> recent = new java.util.LinkedList<>();
    private final String startValue;
    private final Screen parent;
    private final Consumer<String> apply;
    private final float[] hsv;
    private String value;
    private EditBox hex;
    private SettingsButton done;
    private boolean updatingHex;
    private boolean draggingPlane;
    private boolean draggingHue;

    ColorPickerScreen(Screen parent, String label, String initial, Consumer<String> apply) {
        super(Component.literal(label));
        this.parent = parent;
        this.apply = apply;
        value = initial.matches("[0-9a-fA-F]{6}") ? initial : "FFFFFF";
        startValue = value;
        int rgb = Integer.parseInt(value, 16);
        hsv = Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
    }

    @Override
    protected void init() {
        int left = left();
        int y = top();
        hex = new EditBox(font, left + 43, y + 133, 64, 19, Component.literal("Hex color"));
        hex.setMaxLength(6);
        hex.setValue(value);
        hex.setResponder(text -> {
            value = text;
            boolean valid = text.matches("[0-9a-fA-F]{6}");
            if (valid && !updatingHex) {
                int rgb = Integer.parseInt(text, 16);
                Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, hsv);
            }
            done.active = valid;
        });
        addRenderableWidget(hex);
        int right = left + panelWidth() - 12;
        int cell = Math.min(18, planeWidth()/PersonalStyleScreen.PALETTE.length);
        int sx = planeX();
        for (int rgb : PersonalStyleScreen.PALETTE) {
            addSwatch(rgb, sx, y+156, cell);
            sx += cell;
        }
        sx = planeX()+44;
        for (int rgb : recent) {
            addSwatch(rgb, sx, y+177, cell);
            sx += cell;
        }
        addRenderableWidget(new SettingsButton("Cancel", right - 123, y + 202, 57, 20, button -> onClose()));
        done = addRenderableWidget(new SettingsButton("Done", right - 61, y + 202, 61, 20, button -> {
            Integer rgb = Integer.parseInt(value,16);
            recent.remove(rgb);
            recent.addFirst(rgb);
            if (recent.size() > 6) recent.removeLast();
            apply.accept(value.toUpperCase(Locale.ROOT));
            minecraft.setScreenAndShow(parent);
        }));
        done.active = value.matches("[0-9a-fA-F]{6}");
        done.setSelected(true);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && event.x() >= planeX() && event.x() < planeX() + planeWidth()) {
            int y = top() + 30;
            draggingPlane = event.y() >= y && event.y() < y + PLANE_HEIGHT;
            draggingHue = event.y() >= y + 88 && event.y() < y + 98;
            if (draggingPlane || draggingHue) {
                pick(event.x(), event.y());
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingPlane || draggingHue) {
            pick(event.x(), event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingPlane || draggingHue) {
            draggingPlane = false;
            draggingHue = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    private void pick(double x, double y) {
        float position = Math.clamp((float) ((x - planeX()) / (planeWidth() - 1)), 0f, 1f);
        if (draggingHue) {
            hsv[0] = position;
        } else {
            hsv[1] = position;
            hsv[2] = 1f - Math.clamp((float) ((y - top() - 30) / (PLANE_HEIGHT - 1)), 0f, 1f);
        }
        updatingHex = true;
        hex.setValue(String.format(Locale.ROOT, "%06X", Color.HSBtoRGB(hsv[0], hsv[1], hsv[2]) & 0xFFFFFF));
        updatingHex = false;
    }

    private void addSwatch(int rgb,int x,int y,int size) {
        String color = String.format(Locale.ROOT,"%06X",rgb);
        addRenderableWidget(new ColorSwatch("#"+color,x,y,size-1,15,rgb,b->hex.setValue(color)));
    }

    @Override protected int contentHeight() { return HEIGHT; }
    private int panelWidth() { return Math.min(width - 12, 300); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return sheetTop(); }
    private int planeX() { return left() + 12; }
    private int planeWidth() { return panelWidth() - 24; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = left();
        int y = top();
        int plane = planeX();
        int w = planeWidth();
        graphics.fill(x, y, x + panelWidth(), y + HEIGHT, shell());
        graphics.fill(x, y, x + panelWidth(), y + 2, accent());
        for (int offset = 0; offset < w; offset++) {
            float proportion = (float) offset / (w - 1);
            graphics.fillGradient(plane + offset, y + 30, plane + offset + 1, y + 30 + PLANE_HEIGHT,
                    Color.HSBtoRGB(hsv[0], proportion, 1), 0xFF000000);
            graphics.fill(plane + offset, y + 118, plane + offset + 1, y + 128, Color.HSBtoRGB(proportion, 1, 1));
        }
        int markerX = plane + Math.round(hsv[1] * (w - 1));
        int markerY = y + 30 + Math.round((1 - hsv[2]) * (PLANE_HEIGHT - 1));
        graphics.fill(markerX - 3, markerY - 3, markerX + 4, markerY + 4, 0xFFFFFFFF);
        graphics.fill(markerX - 1, markerY - 1, markerX + 2, markerY + 2, Color.HSBtoRGB(hsv[0], hsv[1], hsv[2]));
        int hueX = plane + Math.round(hsv[0] * (w - 1));
        graphics.fill(hueX - 1, y + 117, hueX + 2, y + 129, 0xFFFFFFFF);
        graphics.fill(x + 114, y + 134, x + 146, y + 151, Color.HSBtoRGB(hsv[0], hsv[1], hsv[2]));
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.text(font, getTitle(), x + 12, y + 12, text(), false);
        graphics.text(font,"Recent",planeX(),y+180,muted(),false);
        if (recent.isEmpty()) graphics.text(font,"Choose a color to save it here",planeX()+44,y+180,muted(),false);
        graphics.text(font, "Hex", x + 12, y + 138, muted(), false);
    }

    @Override
    public void onClose() {
        if (!value.equalsIgnoreCase(startValue)) confirmDiscard(()->minecraft.setScreenAndShow(parent));
        else minecraft.setScreenAndShow(parent);
    }
}
