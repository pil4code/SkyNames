package com.yourname.levelcolors;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

abstract class WorkspacePage extends EditorSheet {
    static final List<String> TABS = List.of("Style", "Players", "Levels", "Alerts", "Presets", "Settings");
    final PersonalStyleScreen workspace;
    final int tab;
    WorkspacePage(Component title, Screen parent, int tab) {
        super(title);
        this.workspace = parent instanceof PersonalStyleScreen main ? main : null;
        this.tab = tab;
    }
    final PersonalStyleScreen owner() {
        return this instanceof PersonalStyleScreen main ? main : workspace;
    }
    int headerSpace() { return owner() == null ? 0 : 24; }
    private final java.util.ArrayList<SettingsButton> navButtons = new java.util.ArrayList<>();
     @Override protected boolean fixed(net.minecraft.client.gui.components.AbstractWidget widget) { return navButtons.contains(widget) || footer.contains(widget); }
    final int fixedTop() { return Math.max(0,(height-contentHeight())/2); }
     private final java.util.ArrayList<SettingsButton> footer = new java.util.ArrayList<>();
     final void pinFooter(String... labels) {
         footer.clear();
         for(String label:labels) {
             for(var child:children()) if(child instanceof SettingsButton b && b.getMessage().getString().equals(label)) footer.add(b);
         }
         positionFooter();
     }
     private int footerY() { return Math.min(height, fixedTop()+contentHeight())-23; }
     private void positionFooter() {
         for(var b:footer) b.setY(footerY()+2);
     }
     final void drawNavigation(net.minecraft.client.gui.GuiGraphicsExtractor g,int mx,int my,float tick) {
         if(!footer.isEmpty()) {
             positionFooter();
             int left=footer.stream().mapToInt(b->b.getX()).min().orElse(0);
             int right=footer.stream().mapToInt(b->b.getX()+b.getWidth()).max().orElse(width);
             g.fill(left-2,footerY(),right+2,footerY()+23,SettingsButton.shell());
             for(var b:footer) b.extractRenderState(g,mx,my,tick);
         }
         if(navButtons.isEmpty()) return;
         var first=navButtons.getFirst(); var last=navButtons.getLast();
         int y=fixedTop();
         g.fill(first.getX()-3,y,last.getX()+last.getWidth()+3,y+23,SettingsButton.shell());
         for (var button:navButtons) {
             button.setY(y+1);
             button.extractRenderState(g,mx,my,tick);
         }
     }
     @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent e,boolean twice) {
         if(!footer.isEmpty() && e.y()>=footerY() && e.y()<footerY()+23) {
             int left=footer.stream().mapToInt(b->b.getX()).min().orElse(width);
             int right=footer.stream().mapToInt(b->b.getX()+b.getWidth()).max().orElse(0);
             if(e.x()>=left-2 && e.x()<=right+2) {
                 for(var b:footer) if(b.mouseClicked(e,twice)) return true;
                 return true;
             }
         }
         if(!navButtons.isEmpty() && e.y()>=fixedTop() && e.y()<fixedTop()+23) {
             for (var b:navButtons) if(b.mouseClicked(e,twice)) return true;
             return true;
         }
         return super.mouseClicked(e,twice);
     }
     final void navigation(int x, int y, int w) {
        if (owner() == null) return;
        navButtons.clear();
        EditorControls.tabs(TABS, tab, x, fixedTop()+1, w, 19, b->{navButtons.add(b); addRenderableWidget(b);},
                index -> { if (index != tab) leave(() -> owner().openTab(index)); });
    }
    boolean dirty() { return false; }
    void leave(Runnable next) {
        if (!dirty() || this == owner()) next.run();
        else confirmDiscard(next);
    }
}
