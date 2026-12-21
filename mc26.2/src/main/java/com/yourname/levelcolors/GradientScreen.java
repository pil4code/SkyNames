package com.yourname.levelcolors;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.BiFunction;

import static com.yourname.levelcolors.SettingsButton.*;

final class GradientScreen extends EditorSheet {
    private static final int HEIGHT = 236;
    private final TextGradient startValue;
    private final Screen parent;
    private final BiFunction<TextGradient, Long, Component> design;
    private final Consumer<TextGradient> apply;
    private GradientBar bar;
    private TextGradient preview;
    private TextGradient.Motion motion;
    private TextGradient.Speed speed;
    private boolean reverse;

    GradientScreen(Screen parent, String title, TextGradient initial, String username, int sampleLevel,
                   Function<TextGradient, PersonalStyle> design, Consumer<PersonalStyle> apply) {
        this(parent, title, initial, (gradient, time) -> design.apply(gradient).preview(username, sampleLevel, time),
                gradient -> apply.accept(design.apply(gradient)));
    }

    GradientScreen(Screen parent, String title, TextGradient initial,
                   BiFunction<TextGradient, Long, Component> design, Consumer<TextGradient> apply) {
        super(Component.literal(title));
        this.parent = parent;
        this.design = design;
        this.apply = apply;
        motion = initial == null ? TextGradient.Motion.STATIC : initial.motion();
        speed = initial == null ? TextGradient.Speed.NORMAL : initial.speed();
        reverse = initial != null && initial.reversed();
        List<Integer> colors = initial == null ? List.of(0x9DEBCF, 0x9B7BFF) : initial.colors();
        bar = new GradientBar(initial != null && initial.isValid() ? initial : new TextGradient(colors));
        startValue = gradient();
    }

    @Override protected int contentHeight() { return HEIGHT; }
    private int panelWidth() { return Math.min(width-12, 340); }
    private int left() { return (width-panelWidth())/2; }
    private int inner() { return panelWidth()-24; }
    private void rebuild() { clearWidgets(); init(); }
    @Override protected void onScrollLayout() {
        bar.layout(left()+16,sheetTop()+60,inner()-8);
    }

    @Override protected void init() {
        int x=left()+12, y=sheetTop(), w=inner(), right=x+w;
        onScrollLayout();
        int sw = Math.min(32,(w-50)/6);
        for (int i=0;i<bar.colors.size();i++) {
            int index=i;
            addRenderableWidget(new ColorSwatch("Edit stop "+(i+1),x+i*sw,y+83,sw-2,15,bar.colors.get(i),b->edit(index)));
        }
        EditorControls.segments(List.of("Static","Flow","Bounce"),motion.ordinal(),x+54,y+112,w-54,17,
                this::addRenderableWidget,i->{motion=TextGradient.Motion.values()[i]; rebuild();});
        EditorControls.segments(List.of("Slow","Normal","Fast"),speed.ordinal(),x+54,y+134,w-54,17,
                b->{b.active=motion!=TextGradient.Motion.STATIC; addRenderableWidget(b);},
                i->{speed=TextGradient.Speed.values()[i]; rebuild();});
        EditorControls.segments(List.of("Forward","Reverse"),reverse?1:0,x+54,y+156,w-54,17,
                b->{b.active=motion!=TextGradient.Motion.STATIC; addRenderableWidget(b);},i->{reverse=i==1; rebuild();});
        addRenderableWidget(EditorControls.action("Rainbow","Start with six rainbow colors",EditorControls.Kind.SECONDARY,
                x,y+182,66,18,()->{
                    bar=new GradientBar(new TextGradient(List.of(0xff4040,0xffb340,0xf9f54a,0x49e97d,0x449dff,0xcc5aff)));
                    motion=TextGradient.Motion.FLOW; rebuild();
                }));
        addRenderableWidget(EditorControls.action("Cancel","Discard gradient edits",EditorControls.Kind.SECONDARY,
                right-126,y+210,60,18,this::onClose));
        addRenderableWidget(EditorControls.action("Apply","Apply to the current draft",EditorControls.Kind.PRIMARY,
                right-62,y+210,62,18,()->{if(parent instanceof PersonalStyleScreen editor) editor.rememberGradient(gradient()); apply.accept(gradient()); minecraft.setScreenAndShow(parent);}));
        preview=gradient();
    }

    private TextGradient gradient() { return bar.gradient(motion,speed,reverse); }
    private void edit(int index) {
        minecraft.setScreenAndShow(new ColorPickerScreen(this,"Stop "+(index+1)+" color",
                String.format(Locale.ROOT,"%06X",bar.colors.get(index)),hex->bar.colors.set(index,Integer.parseInt(hex,16))));
    }
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean twice) {
        if (bar.press(event.x(),event.y(),event.button())) { rebuild(); return true; }
        return super.mouseClicked(event,twice);
    }
    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event,double dx,double dy) {
        if (bar.drag(event.x())) { preview=gradient(); return true; }
        return super.mouseDragged(event,dx,dy);
    }
    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        return bar.release(this::edit) || super.mouseReleased(event);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float tick) {
        int x=left(),y=sheetTop(),right=x+panelWidth();
        g.fill(x,y,right,y+HEIGHT,shell());
        g.text(font,getTitle(),x+12,y+9,text(),false);
        g.fill(x+12,y+23,right-12,y+43,input());
        g.enableScissor(x+14,y+23,right-14,y+43);
        g.text(font,design.apply(preview,System.currentTimeMillis()),x+17,y+29,text(),false);
        g.disableScissor();
        g.text(font,"Click to add or edit · Drag to move",x+12,y+47,muted(),false);
        bar.draw(g);
        g.text(font,"Right-click a middle stop to remove",x+12,y+101,muted(),false);
        g.text(font,"Motion",x+12,y+117,text(),false);
        g.text(font,"Speed",x+12,y+139,text(),false);
        g.text(font,"Direction",x+12,y+161,text(),false);
        super.extractRenderState(g,mx,my,tick);
    }
    @Override public void onClose() {
        if (!gradient().equals(startValue)) confirmDiscard(()->minecraft.setScreenAndShow(parent));
        else minecraft.setScreenAndShow(parent);
    }
}
