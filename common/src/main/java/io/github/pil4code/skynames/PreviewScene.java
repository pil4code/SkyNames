package io.github.pil4code.skynames;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

import static io.github.pil4code.skynames.SettingsButton.*;

final class PreviewScene {
     private final net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
     private final net.minecraft.client.gui.Font font = minecraft.font;
     private final Component actualTab;
    private final String knownName;
     private final java.util.UUID id;
     private final java.util.function.Supplier<net.minecraft.client.renderer.PlayerSkinRenderCache.RenderInfo> lookup;
     private final net.minecraft.client.gui.components.PlayerSkinWidget skin;
     private final Component targetHead;
     private static final String[] NAMES = {"Juniper","Ashfall","Rowan","Cedar","Birch","Aster","Aspen","Hazel"};
     private static final int[] LEVELS = {417,386,307,235,141,469,354,185};
     private static final Component[] HEADS = java.util.Arrays.stream(NAMES).map(n -> head(ResolvableProfile.createResolved(
             new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(n.getBytes(java.nio.charset.StandardCharsets.UTF_8)), n))))
             .toArray(Component[]::new);
     private static Component head(ResolvableProfile profile) {
         return Component.object(new net.minecraft.network.chat.contents.objects.PlayerSprite(profile, true));
     }
     private String name;
     private int level;
     private PersonalStyle style;

     PreviewScene(String knownName, String key) {
         this.knownName = knownName;
         id = key == null ? minecraft.getUser().getProfileId()
                 : PlayerOverrides.isUuid(key) ? java.util.UUID.fromString(key) : null;
         var connection = minecraft.getConnection();
         var info = connection == null ? null : id == null ? connection.getPlayerInfo(knownName) : connection.getPlayerInfo(id);
         var profile = info != null ? ResolvableProfile.createResolved(info.getProfile())
                 : key == null ? ResolvableProfile.createResolved(minecraft.getGameProfile())
                 : id != null ? ResolvableProfile.createUnresolved(id) : ResolvableProfile.createUnresolved(knownName);
         targetHead = head(profile);
         lookup = minecraft.playerSkinRenderCache().createLookup(profile);
         skin = new net.minecraft.client.gui.components.PlayerSkinWidget(60,60,minecraft.getEntityModels(),
                 () -> info == null ? lookup.get().playerSkin() : info.getSkin());
         actualTab = knownName == null ? null : OwnTabRow.find(minecraft, knownName);
     }

     /** The small preview: one line for each place a name appears. */
     void drawRows(GuiGraphicsExtractor g,int x,int top,int right,PersonalStyle style,int level) {
         prepare(style,level);
         long now=System.currentTimeMillis();
         int row=top;
         for(var surface:new DisplaySurfaces.Surface[]{DisplaySurfaces.Surface.CHAT,DisplaySurfaces.Surface.TAB,DisplaySurfaces.Surface.OVERHEAD}) {
             String label=switch(surface){case CHAT->"Chat";case TAB->"Tab";case OVERHEAD->"Nametag";};
             g.fill(x,row,right,row+11,0xFF0B1017);
             g.text(font,label,x+4,row+2,0xFF8FA3B0,false);
             chatLine(g,target(surface,now),x+50,right,row,0);
             row+=12;
         }
     }

     private void prepare(PersonalStyle style,int level) {
         this.style = style;
         this.level = level;
         String resolved = knownName == null ? lookup.get().gameProfile().name() : knownName;
         name = resolved.isBlank() ? "Player" : resolved;
     }

     void draw(GuiGraphicsExtractor g,int x,int top,int right,int bottom,PersonalStyle style,int level) {
         prepare(style,level);
         int gap = 5;
         int available = bottom-top-2*gap;
         // Chat and Tab only need room for their lines. The player gets the rest.
         int firstEnd = top+Math.min(available/3,80), secondStart = firstEnd+gap;
         int secondEnd = secondStart+Math.min(available/3,78), thirdStart = secondEnd+gap;
         card(g,"Chat",x,top,right,firstEnd);
         card(g,"Tab",x,secondStart,right,secondEnd);
         card(g,"Nametag",x,thirdStart,right,bottom);
         int l=x+5,r=right-5;
         var prefs = LevelColorsConfig.preview();
         long now = System.currentTimeMillis();
         int bg = (int)(255*minecraft.options.getBackgroundOpacity(0.5f))<<24;
         var messages = java.util.List.of(
                 sample(5,true).append(Component.literal(": Anyone at the forge?").withColor(0xFFFFFF)),
                 sample(0,true).append(Component.literal(": Just finished my daily.").withColor(0xFFFFFF)),
                 sample(3,true).append(Component.literal(": "+prefs.first()).withColor(0xFFFFFF)),
                 target(DisplaySurfaces.Surface.CHAT,now),
                 sample(4,true).append(Component.literal(": "+prefs.last()).withColor(0xFFFFFF)),
                 sample(2,true).append(Component.literal(": Which lobby?").withColor(0xFFFFFF)));
         int chatTop = top+17;
         var lines = new java.util.ArrayList<net.minecraft.util.FormattedCharSequence>();
         int targetStart = 0;
         for (int i=0; i<messages.size(); i++) {
             if (i==3) targetStart = lines.size();
             lines.addAll(font.split(messages.get(i),Math.max(1,r-l-4)));
         }
         int visible = Math.min(lines.size(),Math.max(1,(firstEnd-chatTop)/10));
         int start = Math.clamp(targetStart-visible/2,0,lines.size()-visible);
         int yChat = firstEnd-visible*10-1;
         for (int i=0;i<visible;i++) {
             int y = yChat+i*10;
             g.fill(l,y,r,y+10,STAGE);
             g.text(font,PersonalStyle.animateChat(lines.get(start+i)),l+2,y+1,0xFFFFFFFF,true);
         }

         int tabTop = secondStart+16;
         int availableRows = Math.max(1,(secondEnd-tabTop-1)/10);
         boolean footer = availableRows >= 4;
         int rows = Math.min(1+NAMES.length,Math.max(1,availableRows-1-(footer ? 1 : 0)));
         int rosterWidth = Math.min(193,r-l);
         int rosterLeft = (l+r-rosterWidth)/2;
         int rosterRight = rosterLeft+rosterWidth;
         int tabY = tabTop+Math.max(0,(availableRows-rows-1-(footer ? 1 : 0))*5);
         g.enableScissor(rosterLeft,tabTop,rosterRight,secondEnd);
         g.fill(rosterLeft,tabY,rosterRight,tabY+(1+rows+(footer ? 1 : 0))*10,STAGE);
         g.fill(rosterLeft,tabY,rosterRight,tabY+(1+rows+(footer ? 1 : 0))*10,0xAD181818);
         Component title = Component.literal("Players ").withColor(0x55FF55).withStyle(net.minecraft.ChatFormatting.BOLD)
                 .append(Component.literal("(54)").withStyle(s->s.withColor(0xFFFFFF).withBold(false)));
         g.text(font,title,(l+r-font.width(title))/2,tabY+1,0xFFFFFFFF,true);
         for (int i=0;i<rows;i++) {
             Component entry = i==0 ? Component.empty().append(targetHead).append(" ").append(target(DisplaySurfaces.Surface.TAB,now))
                     : sample(i-1,false);
             chatLine(g,entry,rosterLeft,rosterRight,tabY+10+i*10,0);
         }
         if (footer) chatLine(g,Component.literal("and "+(54-rows)+" other players...").withColor(0xAAAAAA),
                 rosterLeft,rosterRight,tabY+(rows+1)*10,0);

         g.disableScissor();

         int sky=thirdStart+17, ground=bottom-3, center=(l+r)/2;
         g.fill(l,sky,r,ground,prefs.scene().sky);
         g.fill(l,sky+(ground-sky)*3/4,r,ground,prefs.scene().ground);
         int modelTop=sky+15, modelBottom=ground-1, modelHeight=Math.max(1,modelBottom-modelTop);
         var entity=minecraft.level==null ? null : minecraft.level.players().stream()
                 .filter(p->id!=null ? p.getUUID().equals(id) : p.getGameProfile().name().equalsIgnoreCase(name))
                 .findFirst().orElse(null);
         if(entity!=null) {
             InventoryScreen.extractEntityInInventoryFollowsMouse(g,l,modelTop,r,modelBottom,
                     Math.max(1,modelHeight*4/9),0f,center,modelTop+modelHeight/2,entity);
         } else {
             skin.setPosition(l,modelTop);
             skin.setWidth(r-l);
             skin.setHeight(modelHeight);
             skin.extractRenderState(g,-1,-1,0);
         }
         Component tag=target(DisplaySurfaces.Surface.OVERHEAD,now);
         int half=Math.min((r-l)/2,font.width(tag)/2+3);
         var camera=LevelColorsConfig.camera();
         int opacity=camera.opacity()<0 ? bg : (int)(255*camera.opacity()/100f)<<24;
         chatLine(g,tag,center-half,center+half,sky+3-camera.offsetStep(),opacity);
     }

     private void card(GuiGraphicsExtractor g,String title,int x,int y,int right,int bottom) {
         g.fill(x,y,right,bottom,panel());
         g.fill(x+4,y+4,x+6,y+13,accent());
         g.text(font,Component.literal(title).withStyle(net.minecraft.ChatFormatting.BOLD),x+10,y+5,text(),false);
     }
     private Component target(DisplaySurfaces.Surface surface, long now) {
        PersonalStyle style=this.style.variant(surface);
        boolean chat = surface == DisplaySurfaces.Surface.CHAT;
        Component message = Component.literal(": " + LevelColorsConfig.preview().sample()).withColor(0xFFFFFF);
        // An unknown level is left out instead of made up.
        String shownLevel = level < 0 ? null : Integer.toString(level);
        Component label = actualTab != null && PersonalStyle.levelInLabel(actualTab, name) == level
                && surface == DisplaySurfaces.Surface.TAB ? actualTab : player(shownLevel, name, 0xFFFFFF);
        if (chat) {
            label = player(shownLevel, "", 0xFFFFFF).append(Component.literal("[MVP+] ").withColor(0x55FFFF)).append(targetHead)
                    .append(Component.literal(name).withColor(0x55FFFF)).append(message);
        }
        return this.style.surfaces().allows(surface) ? style.styleLabel(label, name, chat, now) : label;
    }

    private static net.minecraft.network.chat.MutableComponent player(String level, String name, int color) {
        var prefix = level == null ? Component.empty()
                : numericPrefix(level,LevelAppearance.tierColor(Integer.parseInt(level)));
        return prefix.append(Component.literal(name).withColor(color));
    }

    private static net.minecraft.network.chat.MutableComponent prefix(int level) {
        return numericPrefix(Integer.toString(level),LevelAppearance.tierColor(level));
    }

    private static net.minecraft.network.chat.MutableComponent numericPrefix(String value,int color) {
        return Component.literal("[").withColor(0xAAAAAA)
                .append(Component.literal(value).withColor(color))
                .append("] ");
    }
    private static net.minecraft.network.chat.MutableComponent sample(int i, boolean chat) {
        var row = Component.empty();
        if (!chat) row.append(HEADS[i]).append(" ");
        row.append(prefix(LEVELS[i]));
        int color = i==4 ? 0x55FF55 : i%3==0 && !chat ? 0xFFAA00 : 0x55FFFF;
        if (chat && i==0) row.append(Component.literal("☘ ").withColor(0xAAAAAA));
        if (chat) row.append(Component.literal(i==4 ? "[VIP] " : "[MVP+] ").withColor(color)).append(HEADS[i]);
        row.append(Component.literal(NAMES[i]).withColor(color));
        if (!chat && i==0) row.append(Component.literal(" ☘").withColor(0xAAAAAA));
        return row;
    }

    private void chatLine(GuiGraphicsExtractor graphics, Component line, int x, int right, int y, int background) {
        graphics.fill(x, y, right, y + 10, background);
        graphics.enableScissor(x, y, right, y + 10);
        int overflow = Math.max(0,font.width(line) - (right-x-4));
         int offset = 0;
         if (overflow > 0 && !LevelColorsConfig.reducedMotion()) {
             long travel = overflow*65L;
             long phase = Math.floorMod(System.currentTimeMillis(),2*travel+3000);
             long distance = phase<1500+travel ? phase-1500 : 2*travel+3000-phase;
             offset = (int)(Math.clamp(distance,0L,travel)/65);
         }
         graphics.text(font, PersonalStyle.animateChat(line.getVisualOrderText()), x + 2-offset, y + 1, 0xFFFFFFFF, true);
        graphics.disableScissor();
    }
}
