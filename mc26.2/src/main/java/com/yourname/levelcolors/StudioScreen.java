package com.yourname.levelcolors;

import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import static com.yourname.levelcolors.SettingsButton.*;

final class StudioScreen extends EditorSheet {
    private final PersonalStyleScreen owner;
    private int tab,page,x,y,w;
    private String group,notice="";
    private static final String[] TABS={"Effects","Surfaces","Recent","Groups","Copy"};
    StudioScreen(PersonalStyleScreen owner,int tab){
        super(Component.literal("Style tools"));
        this.owner=owner;
        this.tab=tab;
        owner.storeDraft();
    }
    protected int contentHeight(){return 238;}
    private void refresh(){clearWidgets();init();}
    private SettingsButton button(String text,int left,int top,int width,Runnable action){
        return addRenderableWidget(new SettingsButton(text,x+left,y+top,width,17,b->action.run()));
    }
    @Override public void onClose(){minecraft.setScreenAndShow(owner);}
    @Override protected void init(){
        if(notice.startsWith("Add a player") || notice.startsWith("Create a group")) notice="";
        w=Math.min(368,width-28);x=(width-w)/2;y=sheetTop();
        for(int i=0;i<TABS.length;i++){
            int t=i;
            button(TABS[i],i*w/5,6,w/5-2,()->{tab=t;page=0;group=null;notice="";refresh();}).setSelected(i==tab);
        }
        switch(tab){
            case 0 -> effects();
            case 1 -> surfaces();
            case 2 -> recent();
            default -> people();
        }
        button("Back to editor",w-94,215,94,this::onClose).setSelected(true);
    }
    private void effects(){
        Lettering a=owner.look();
        int f=a.font(),m=a.motion(),b=a.frame();
        button("Letters · "+Lettering.FONTS[f],0,66,w/2-2,()->{owner.look(new Lettering(f+1,m,b));refresh();});
        button("Animation · "+Lettering.MOTIONS[m],w/2+2,66,w/2-2,()->{owner.look(new Lettering(f,m+1,b));refresh();});
        if(owner.levelMode())button("Brackets · "+(b==7?"None":Lettering.FRAMES[b]),0,87,w,()->{owner.look(new Lettering(f,m,b+1));refresh();});
        else button("Reset letters and animation",0,87,w,()->{owner.look(Lettering.NONE);refresh();});
        int i=0;
        for(String icon:List.of("★","☆","✦","✧","❤","♡","☀","☁","☂","☃","☯","☕","⚡","⚔","⚒","⚑","♛","♞","♦","♣","♠","♫","♪","✓","✿","✈","☻","☺","∞","✪")){
            button(icon,(i%10)*w/10,127+i/10*20,w/10-2,()->{owner.symbol(icon);refresh();});
            i++;
        }
    }
    private void surfaces(){
        button("Edit shared design",0,68,w,()->{owner.switchTarget(null,false);onClose();});
        int i=0;
        for(var s:DisplaySurfaces.Surface.values()){
            boolean own=owner.whole().variants().containsKey(s);
            String name=List.of("Tab","Chat","Nametag").get(i);
            button(name+(own?" · Edit separate":" · Make separate"),0,92+i*23,w-94,()->{owner.switchTarget(s,true);onClose();}).setSelected(own);
            button("Use shared",w-90,92+i*23,90,()->{owner.switchTarget(s,false);refresh();}).active=own;
            i++;
        }
    }
    private void recent(){
        int i=0;
        for(String hex:owner.recentColors){
            int rgb=Integer.parseInt(hex,16);
            addRenderableWidget(new ColorSwatch("#"+hex,x+i*w/10,y+77,w/10-2,18,rgb,b->{owner.recent(hex);onClose();}));
            i++;
        }
        i=0;
        for(var gradient:owner.recentGradients){
            button("Apply",w-56,113+i*19,56,()->{owner.recent(gradient);onClose();});
            i++;
        }
    }

    private void people(){
        boolean copy=tab==4;
        var keys=new ArrayList<String>();
        if(copy || group!=null){
            if(copy && owner.selected()!=null)keys.add(null);
            keys.addAll(owner.profiles().keySet());
            if(copy)keys.remove(owner.selected());
        }else{
            keys.addAll(owner.groups.keySet());
            var field=addRenderableWidget(new EditBox(font,x,y+62,w-77,17,Component.literal("Group name")));
            field.setMaxLength(24);
            field.setHint(Component.literal("New group name"));
            button("Create",w-73,62,73,()->{
                String name=field.getValue().strip();
                if(!DesignShare.validName(name)||owner.groups.containsKey(name)){notice="Choose a unique group name";return;}
                group=name;owner.groups.put(group,List.of());page=0;notice="";refresh();
            });
        }
        if(group!=null){
            button("Groups",0,62,62,()->{group=null;page=0;refresh();});
            button("Edit design",66,62,w-130,()->{owner.editGroup(group);onClose();}).setSelected(true);
            button("Delete",w-60,62,60,()->{owner.deleteGroup(group);group=null;page=0;refresh();});
        }
        page=Math.clamp(page,0,Math.max(0,(keys.size()-1)/5));
        for(int i=0;i<5&&i+page*5<keys.size();i++){
            String k=keys.get(i+page*5);
            String label=copy||group!=null?k==null?"My profile":Objects.toString(PlayerOverrides.knownName(minecraft,k),k):k;
            boolean member=group!=null&&owner.groups.get(group).contains(k);
            button((member?"✓ ":"")+label,0,84+i*20,w,()->{
                if(copy){owner.copyLook(k);onClose();}
                else if(group==null){group=k;page=0;notice="";refresh();}
                else{
                    var members=new ArrayList<>(owner.groups.get(group));
                    if(member) members.remove(k); else members.add(k);
                    owner.groups.put(group,List.copyOf(members));refresh();
                }
            }).setSelected(member);
        }
        if(keys.isEmpty())notice=copy||group!=null?"Add a player in Players first":"Create a group to get started";
        if(keys.size()>5){
            button("Previous",0,187,68,()->{page--;refresh();}).active=page>0;
            button("Next",w-68,187,68,()->{page++;refresh();}).active=(page+1)*5<keys.size();
        }
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){
        y=sheetTop();
        g.fill(x-7,y,x+w+7,y+238,shell());
        g.fill(x,y+28,x+w,y+57,panel());
        g.text(font,group!=null?"Group · "+group:owner.targetLabel()+" / "+(owner.levelMode()?"Level":"IGN"),x+5,y+32,accent(),false);
        g.enableScissor(x,y+43,x+w,y+57);
        g.text(font,group!=null && owner.designs.containsKey(group)?owner.designs.get(group).preview("Player",339,System.currentTimeMillis()):owner.example(),x+5,y+45,text(),false);
        g.disableScissor();
        if(tab==0){
            g.text(font,"Append a symbol",x,y+113,muted(),false);
            g.text(font,"Click a style to cycle through the options.",x,y+194,muted(),false);
        }else if(tab==1){
            g.text(font,"Separate designs keep their own edits.",x,y+170,muted(),false);
            g.text(font,"Use shared removes the separate design.",x,y+184,muted(),false);
        }else if(tab==2){
            g.text(font,"Recent colors",x,y+63,muted(),false);
            g.text(font,"Recent gradients",x,y+100,muted(),false);
            if(owner.recentColors.isEmpty())g.text(font,"Pick a color in Style to add it here.",x,y+80,text(),false);
            if(owner.recentGradients.isEmpty())g.text(font,"Apply a gradient to remember it here.",x,y+117,text(),false);
            int row=0;
            for(var gradient:owner.recentGradients){
                for(int i=0;i<w-62;i++)g.fill(x+i,y+115+row*19,x+i+1,y+128+row*19,0xff000000|gradient.colorAt(i,w-62,System.currentTimeMillis()));
                row++;
            }
        }else if(tab==3 && group!=null){
            String tip=owner.designs.containsKey(group)?"Saved edits update members. First group wins.":"Edit design to link members. Blank IGN keeps aliases.";
            g.text(font,font.plainSubstrByWidth(tip,w-2),x,y+205,muted(),false);
        }else if(tab==4)g.text(font,"Copy name and level from a profile",x,y+65,muted(),false);
        String hint=!notice.isEmpty()?notice:group!=null?group+" · "+owner.groups.get(group).size()+" selected":"Save changes in the editor";
        g.text(font,font.plainSubstrByWidth(hint,w-100),x,y+219,muted(),false);
        super.extractRenderState(g,mx,my,dt);
    }
}
