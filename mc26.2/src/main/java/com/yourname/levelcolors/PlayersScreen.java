package com.yourname.levelcolors;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import static com.yourname.levelcolors.SettingsButton.*;

final class PlayersScreen extends WorkspacePage {
    private String query="",error="";
    private int page;
    private List<String> displayedKeys = List.of();
    private final List<SettingsButton> rows=new ArrayList<>();
    private SettingsButton previous,next;
    PlayersScreen(PersonalStyleScreen owner) { super(Component.literal("Players"),owner,1); }
    private int w() { return Math.min(390,width-12); }
    private int x() { return (width-w())/2; }
    @Override protected int contentHeight() { return 266; }
    @Override protected void init() {
        int x=x()+10,y=sheetTop(),w=w()-20;
        navigation(x-6,y,w+12);
        EditBox search=new EditBox(font,x,y+105,w,17,Component.literal("Search saved players"));
        search.setMaxLength(64);
        search.setValue(query);
        search.setHint(Component.literal("Search by IGN, alias or UUID"));
        addRenderableWidget(search);
        addRenderableWidget(new SettingsButton("My profile",x,y+128,w,18,b->edit(null)));
        addRenderableWidget(new SettingsButton("Groups",x+w-66,y+82,66,18,b->minecraft.setScreenAndShow(new StudioScreen(workspace,3))));
        rows.clear();
        for(int i=0;i<4;i++) {
            int index=i;
            rows.add(addRenderableWidget(new SettingsButton("",x,y+150+i*19,w,17,b->edit(displayedKeys.get(page*4+index)))));
        }
        previous=addRenderableWidget(new SettingsButton("Previous",x,y+228,65,16,b->{page--;refresh();}));
        next=addRenderableWidget(new SettingsButton("Next",x+w-55,y+228,55,16,b->{page++;refresh();}));
        search.setResponder(value->{query=value;page=0;refresh();});
        var add = addRenderableWidget(new SettingsButton("Add by IGN/UUID",x,y+49,w/2-2,20,b->
                minecraft.setScreenAndShow(new AddPlayerScreen(workspace,workspace::addPlayer))));
        add.setSelected(true);
        var lobby=addRenderableWidget(new SettingsButton("From lobby…",x+w/2+2,y+49,w/2-2,20,b->
                minecraft.setScreenAndShow(new LobbyPlayerScreen(this,name->{
                    error=workspace.addPlayer(name);
                    minecraft.setScreenAndShow(error==null?workspace:this);
                }))));
        lobby.active=minecraft.getConnection()!=null;
        refresh();
    }
    private List<String> matches() {
        String needle=query.strip().toLowerCase(Locale.ROOT);
        if (needle.matches("[a-f0-9]{32}")) needle = PlayerOverrides.key(needle);
        final String filter = needle;
        return workspace.profiles().entrySet().stream().filter(e->(e.getKey()+" "+
                java.util.Objects.toString(PlayerOverrides.knownName(minecraft,e.getKey()),"")+" "+e.getValue().alias()).toLowerCase(Locale.ROOT).contains(filter))
                .map(java.util.Map.Entry::getKey).toList();
    }
    private void refresh() {
        var keys=matches();page=Math.clamp(page,0,Math.max(0,(keys.size()-1)/4));
        displayedKeys = keys;
        for(int i=0;i<rows.size();i++){
            int j=page*4+i;var b=rows.get(i);
            b.visible=j<keys.size();
            if(b.visible){
                String key=keys.get(j),name=java.util.Objects.toString(PlayerOverrides.knownName(minecraft,key),key);
                b.setMessage(workspace.displayed(key).preview(name,-1,System.currentTimeMillis()));
                b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(key)));
            }
        }
        previous.visible=next.visible=keys.size()>4;
        previous.active=page>0;
        next.active=(page+1)*4<keys.size();
    }
    private void edit(String key) { workspace.select(key); minecraft.setScreenAndShow(workspace); }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float tick) {
        int y=sheetTop();g.fill(x(),y,x()+w(),y+266,shell());
        g.fill(x()+5,y+26,x()+w()-5,y+78,panel());
         g.text(font,"Add a player",x()+10,y+32,accent(),false);
         g.text(font,"Saved profiles",x()+10,y+89,text(),false);
         if(!rows.getFirst().visible) g.text(font,query.isBlank()?"Add a player to give them a local style.":"No matching players.",x()+12,y+157,muted(),false);
        g.text(font,"Alt+click in chat or Alt+right-click a player.",x()+12,y+249,muted(),false);
        if(error!=null && !error.isBlank()) g.fill(x()+9,y+246,x()+w()-9,y+261,shell());
        if(error!=null) g.text(font,error,x()+12,y+249,error(),false);
        super.extractRenderState(g,mx,my,tick);
        drawNavigation(g,mx,my,tick);
    }
    @Override public void onClose(){minecraft.setScreenAndShow(workspace);}
}
