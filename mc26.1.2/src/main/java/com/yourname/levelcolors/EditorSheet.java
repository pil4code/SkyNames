package com.yourname.levelcolors;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A centered dialog that can scroll when GUI scaling leaves too little height. */
abstract class EditorSheet extends Screen {
    private int offset;
    EditorSheet(Component title) { super(title); }
    protected abstract int contentHeight();
    protected final int sheetTop() {
        offset = Math.clamp(offset, 0, Math.max(0, contentHeight()-height));
        return Math.max(0,(height-contentHeight())/2)-offset;
    }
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
        },Component.literal("Discard unsaved changes?"),Component.literal("Your last saved design will be kept."),
        Component.literal("Discard"),Component.literal("Keep editing")));
    }
}
