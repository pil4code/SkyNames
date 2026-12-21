package com.yourname.levelcolors;
 
 import net.minecraft.client.gui.GuiGraphicsExtractor;
 import net.minecraft.client.gui.screens.Screen;
 import net.minecraft.network.chat.Component;
 
 final class EditorTour extends EditorSheet {
     private static final String[] TITLES = {"Style your name", "Choose players and levels", "Save a design"};
     private static final String[] DETAILS = {
         "Leave IGN blank to keep your name or type an alias. Pick a color for the whole name, or select letters first. Only you see these changes.",
         "Use Level in Style for your own level. Sample level only changes the preview. Open Players to edit someone else, or Levels to style everyone in a range.",
         "Save applies your edits locally. Open Presets to reuse a look or share its code. Alerts controls what happens when a saved player arrives."
     };
     private final Screen parent;
     private int step;
     private boolean saveFailed;
     EditorTour(Screen parent) { super(Component.literal("SkyNames tour")); this.parent=parent; }
     private int panelWidth() { return Math.min(width-12,290); }
     @Override protected int contentHeight() { return 145; }
     @Override protected void init() {
         int x=(width-panelWidth())/2+10,right=width-x,y=sheetTop()+119;
         addRenderableWidget(new SettingsButton("Skip tour",x,y,62,18,b->onClose()));
         if(step>0) addRenderableWidget(new SettingsButton("Back",right-114,y,50,18,b->move(-1)));
         addRenderableWidget(EditorControls.action(step==2?"Finish":"Next","",EditorControls.Kind.PRIMARY,right-60,y,60,18,
                 ()->{if(step==2) onClose();else move(1);}));
     }
     private void move(int delta) {step+=delta;clearWidgets();init();}
     @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float tick) {
         int x=(width-panelWidth())/2,y=sheetTop();
         g.fill(x,y,x+panelWidth(),y+contentHeight(),SettingsButton.shell());
         g.text(font,"SkyNames tour  "+(step+1)+" / 3",x+10,y+10,SettingsButton.muted(),false);
         g.text(font,TITLES[step],x+10,y+30,SettingsButton.accent(),false);
         int row=y+49;
         for(var line:font.split(Component.literal(DETAILS[step]),panelWidth()-20)) {
             g.text(font,line,x+10,row,SettingsButton.text(),false);row+=11;
         }
         if(saveFailed) g.text(font,"Tour preference unsaved. Esc to continue.",x+10,y+100,SettingsButton.error(),false);
         super.extractRenderState(g,mx,my,tick);
     }
     @Override public void onClose() {
         if(saveFailed || LevelColorsConfig.saveEditorPreferences(true,LevelColorsConfig.reducedMotion())) minecraft.setScreenAndShow(parent);
         else saveFailed=true;
     }
 }
