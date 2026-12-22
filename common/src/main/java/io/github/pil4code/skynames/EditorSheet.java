package io.github.pil4code.skynames;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A centered dialog that can scroll when GUI scaling leaves too little height. */
abstract class EditorSheet extends Screen {
    private int offset;
    EditorSheet(Component title) { super(title); }
    /** Pressed by Enter while typing. */
    protected SettingsButton enter;
    protected abstract int contentHeight();
    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        boolean confirm = event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER;
        if (confirm && enter != null && enter.active && getFocused() instanceof net.minecraft.client.gui.components.EditBox) {
            enter.onPress(event);
            return true;
        }
        return super.keyPressed(event);
    }
    /** Example text for Minecraft's black text boxes. */
    static Component hint(String text) { return Component.literal(text).withColor(0x9FB0BC); }
    final String shorten(String text, int room) {
        return font.width(text) <= room ? text : font.plainSubstrByWidth(text, room - font.width("…")) + "…";
    }
    /** A thin bar at the edge while there is more to see. */
    final void scrollBar(net.minecraft.client.gui.GuiGraphicsExtractor g) {
        int hidden = contentHeight() - height;
        if (hidden <= 0) return;
        int track = height - 48, thumb = Math.max(12, track * height / contentHeight());
        g.fill(width - 3, 24, width - 1, 24 + track, SettingsButton.input());
        g.fill(width - 3, 24 + (track - thumb) * offset / hidden, width - 1, 24 + (track - thumb) * offset / hidden + thumb, SettingsButton.muted());
    }
    final net.minecraft.client.Minecraft minecraft() { return minecraft; }
    protected final int sheetTop() {
        offset = Math.clamp(offset, 0, Math.max(0, contentHeight()-height));
        return startY()-offset;
    }
    /** Where the dialog starts before scrolling. */
    protected int startY() { return Math.max(0,(height-contentHeight())/2); }
    protected boolean fixed(AbstractWidget widget) { return false; }
    protected void onScrollLayout() {}
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        if (super.mouseScrolled(x,y,horizontal,vertical)) return true;
        int old = offset;
        offset = Math.clamp(old-(int)Math.round(vertical*18),0,Math.max(0,contentHeight()-height));
        if (offset == old) return false;
        for (var child : children()) {
            if (child instanceof AbstractWidget widget && !fixed(widget)) widget.setY(widget.getY()+old-offset);
        }
        onScrollLayout();
        return true;
    }
    final void confirmDiscard(Runnable next) {
        minecraft.setScreenAndShow(new net.minecraft.client.gui.screens.ConfirmScreen(discard -> {
            if (discard) next.run();
            else minecraft.setScreenAndShow(this);
        },Component.literal("Discard unsaved changes?"),Component.literal("Your last saved version will be kept."),
        Component.literal("Discard"),Component.literal("Keep editing")));
    }
}
