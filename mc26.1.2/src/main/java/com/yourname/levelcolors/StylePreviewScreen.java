package com.yourname.levelcolors;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

import static com.yourname.levelcolors.SettingsButton.*;

public final class StylePreviewScreen extends EditorSheet {
    private static final int HEIGHT = 198;
    private final Screen parent;
    private final PersonalStyle style;
    private final String name;
    private final int level;
    private PreviewScene scene;

    StylePreviewScreen(Screen parent, PersonalStyle style, String name, int level) {
        super(Component.literal("In-game preview"));
        this.parent = parent;
        this.style = style;
        this.name = name == null ? "Player" : name;
        this.level = level;
    }

    @Override
    protected void init() {
        scene = new PreviewScene(name,name);
        addRenderableWidget(new SettingsButton("Back to editor", left() + panelWidth() - 86, top() + 6,
                78, 17, button -> onClose()));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = left(), y = top(), right = x + panelWidth();
        graphics.fill(x, y, right, y + HEIGHT, shell());
        graphics.text(font, getTitle(), x + 9, y + 11, text(), false);
        scene.draw(graphics,x+3,y+26,right-3,y+HEIGHT-3,style,level);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override protected int contentHeight() { return HEIGHT; }
    private int panelWidth() { return Math.min(width - 10, 430); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return sheetTop(); }

    @Override
    public void onClose() {
        minecraft.setScreenAndShow(parent);
    }
}
