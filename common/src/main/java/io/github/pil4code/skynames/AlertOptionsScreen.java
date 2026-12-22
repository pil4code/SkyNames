package io.github.pil4code.skynames;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.Supplier;
import static io.github.pil4code.skynames.SettingsButton.*;

final class AlertOptionsScreen extends WorkspacePage {
    private static final int HEIGHT = 316;
    private final Screen parent;
    private LobbyAlerts.Mode mode = LevelColorsConfig.lobbyAlerts();
    private int cooldown, volume, duration;
    private boolean quiet, styled, grouped, summary;
    private AlertOptions.Sound sound;
    private AlertOptions.Placement placement;
    private ArrivalPreference messageStyle;
    private String status;
    private boolean error;

    AlertOptionsScreen(Screen parent) {
        super(Component.literal("Arrival alerts"),parent,3);
        this.parent = parent;
        load(LevelColorsConfig.alertOptions());
     }

     private void load(AlertOptions options) {
         messageStyle = options.messageStyle();
        cooldown = options.cooldown();
        volume = options.volume();
        duration = options.duration();
        quiet = options.quietUnfocused();
        styled = options.styledNames();
        grouped = options.grouped();
        summary = options.summary();
        sound = options.sound();
        placement = options.placement();
    }

    @Override
    protected void init() {
        navigation((width-panelWidth())/2+4,sheetTop(),panelWidth()-8);
        int x=column(0), y=top(), w=panelWidth()-20;
         segments(java.util.List.of("Off","On screen","Chat","Both"),mode.ordinal(),x,y+38,w,i->mode=LobbyAlerts.Mode.values()[i]);
         addRenderableWidget(new SettingsButton("Edit message…",x,y+60,cellWidth(),17,b->
                 minecraft.setScreenAndShow(new ArrivalSettingsScreen(this,"SamplePlayer",PersonalStyle.DEFAULT,messageStyle,
                         value->messageStyle=new ArrivalPreference(ArrivalPreference.Channel.INHERIT,value.message(),null,value.design())))));
         addRenderableWidget(EditorControls.toggle("Styled names",styled,column(1),y+60,cellWidth(),17,v->styled=v));
         segments(java.util.List.of("Silent","Chime"),sound.ordinal(),x,y+102,cellWidth(),i->sound=AlertOptions.Sound.values()[i]);
         addRenderableWidget(EditorControls.slider("Volume","%",100,volume,column(1),y+102,cellWidth(),17,v->volume=v));
         addRenderableWidget(EditorControls.toggle("Mute when unfocused",quiet,x,y+123,w,17,v->quiet=v));
         segments(java.util.List.of("Hotbar","Top right"),placement.ordinal(),x,y+165,cellWidth(),i->placement=AlertOptions.Placement.values()[i]);
         addRenderableWidget(new AbstractSliderButton(column(1),y+165,cellWidth(),17,Component.literal("Duration "+duration+" s"),(duration-2)/8.0) {
             protected void updateMessage(){setMessage(Component.literal("Duration "+(2+Math.round(value*8))+" s"));}
             protected void applyValue(){duration=2+(int)Math.round(value*8);}
         });
         addRenderableWidget(EditorControls.toggle("Combine several arrivals into one",grouped,x,y+186,w,17,v->grouped=v));
         sectionReset(21,"Alerts",()->{mode=LobbyAlerts.Mode.OFF;styled=AlertOptions.DEFAULT.styledNames();messageStyle=ArrivalPreference.DEFAULT;});
         sectionReset(85,"Sound",()->{sound=AlertOptions.DEFAULT.sound();volume=AlertOptions.DEFAULT.volume();quiet=AlertOptions.DEFAULT.quietUnfocused();});
         sectionReset(148,"On-screen display",()->{placement=AlertOptions.DEFAULT.placement();duration=AlertOptions.DEFAULT.duration();grouped=AlertOptions.DEFAULT.grouped();});
         sectionReset(211,"Behavior",()->{cooldown=AlertOptions.DEFAULT.cooldown();summary=AlertOptions.DEFAULT.summary();});
         var times=java.util.List.of(0,30,120,300);
         segments(java.util.List.of("Off","30 sec","2 min","5 min"),times.indexOf(cooldown),x+57,y+228,w-57,i->cooldown=times.get(i));
         addRenderableWidget(EditorControls.toggle("Also count saved players already here",summary,x,y+249,w,17,v->summary=v));
         addRenderableWidget(new SettingsButton("Reset alert defaults",x,y+272,120,17,b->{
             mode=LobbyAlerts.Mode.OFF;load(AlertOptions.DEFAULT);clearWidgets();init();
         }));
         int right=x+w, bottom=y+290;
         var test = addRenderableWidget(new SettingsButton("Test alert", left() + 10, bottom, 66, 17, button -> {
            LobbyAlerts.test(minecraft, mode, AlertDisplay.message(messageStyle,"SamplePlayer",PersonalStyle.DEFAULT,options()), options());
            status = mode == LobbyAlerts.Mode.CHAT ? "Test sent to chat." : null;
            error = false;
        }));
        var cancel = addRenderableWidget(new SettingsButton("Cancel", right - 118, bottom, 54, 17, button -> onClose()));
        var save = addRenderableWidget(new SettingsButton("Save", right - 60, bottom, 60, 17, button -> {
            if (LevelColorsConfig.saveLobbyAlerts(mode, options())) { status = "Saved"; error = false; }
            else { status = "Could not save alert settings."; error = true; }
        }));
        save.setSelected(true);
        pinFooter(left(),panelWidth(),java.util.List.of(test,cancel,save));
    }

    private void sectionReset(int y,String section,Runnable reset) {
         addRenderableWidget(EditorControls.action("Reset","Restore defaults for "+section,EditorControls.Kind.SECONDARY,
                 left()+panelWidth()-44,top()+y,34,13,()->{reset.run();clearWidgets();init();}));
     }
     LobbyAlerts.Mode draftMode() { return mode; }
     AlertOptions options() {
        return new AlertOptions(cooldown, sound, volume, quiet, placement, duration, styled, grouped, summary,messageStyle);
    }

    private void segments(java.util.List<String> labels,int selected,int x,int y,int w,java.util.function.IntConsumer change) {
         EditorControls.segments(labels,selected,x,y,w,17,this::addRenderableWidget,i->{change.accept(i);clearWidgets();init();});
     }
     @Override boolean dirty() { return mode!=LevelColorsConfig.lobbyAlerts() || !options().equals(LevelColorsConfig.alertOptions()); }
     @Override protected int contentHeight() { return HEIGHT+headerSpace(); }
    private int panelWidth() { return Math.min(width - 12, 392); }
    private int cellWidth() { return (panelWidth() - 26) / 2; }
    private int column(int index) { return left() + 10 + index * (cellWidth() + 6); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return sheetTop()+headerSpace(); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tick) {
        int x = left(), y = top();
        graphics.fill(x, y, x + panelWidth(), y + HEIGHT, shell());
        EditorControls.card(graphics,"When a saved player joins your lobby",x+5,y+18,panelWidth()-10,62);
         EditorControls.card(graphics,"Sound",x+5,y+82,panelWidth()-10,62);
         EditorControls.card(graphics,"On-screen display",x+5,y+145,panelWidth()-10,62);
         EditorControls.card(graphics,"Don't repeat the same player for",x+5,y+208,panelWidth()-10,62);
         graphics.text(font,"Wait",x+10,y+233,text(),false);
         if(dirty()) graphics.text(font,"Not saved yet",x+10,y+5,accentText(),false);
        if (status != null && !(dirty() && status.equals("Saved"))) graphics.text(font, status, x + panelWidth() - 10 - font.width(status), y + 276, error ? error() : accentText(), false);
        super.extractRenderState(graphics, mouseX, mouseY, tick);
        AlertDisplay.draw(graphics);
        drawNavigation(graphics,mouseX,mouseY,tick);
    }

    @Override
    public void onClose() { leave(()->minecraft.setScreenAndShow(parent)); }
}
