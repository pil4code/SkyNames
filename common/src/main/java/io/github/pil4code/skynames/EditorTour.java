package io.github.pil4code.skynames;
 
 import net.minecraft.client.gui.GuiGraphicsExtractor;
 import net.minecraft.client.gui.screens.Screen;
 import net.minecraft.network.chat.Component;
 
 final class EditorTour extends EditorSheet {
     private static final String[] TITLES = {"Make your name yours", "Style your friends too", "Press Save when you're done"};
     private static final String[] DETAILS = {
         "Type a nickname or keep your own, then choose a color. The preview shows how it looks in game. Not sure? Press Random.",
         "Open Players to add a friend or a whole group. Open Levels to color everyone's level number.",
         "Only you see these looks. Undo takes back any change to a look, so try things out."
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
         g.text(font,TITLES[step],x+10,y+30,SettingsButton.accentText(),false);
         int row=y+49;
         for(var line:font.split(Component.literal(DETAILS[step]),panelWidth()-20)) {
             g.text(font,line,x+10,row,SettingsButton.text(),false);row+=11;
         }
         if(saveFailed) g.text(font,"Tour preference unsaved. Esc to continue.",x+10,y+100,SettingsButton.error(),false);
         super.extractRenderState(g,mx,my,tick);
     }
     @Override public void onClose() {
         // Everything is new to them, so there is no "what's new" to show.
         if (!LevelColorsConfig.tourSeen()) LevelColorsConfig.saveChangelogSeen(Changelog.latest());
         if(saveFailed || LevelColorsConfig.saveEditorPreferences(true,LevelColorsConfig.reducedMotion())) minecraft.setScreenAndShow(parent);
         else saveFailed=true;
     }
 }
