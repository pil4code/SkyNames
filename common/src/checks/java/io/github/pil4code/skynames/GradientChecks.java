package io.github.pil4code.skynames;

import com.google.gson.Gson;
import java.util.List;

public class GradientChecks {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        var gson = new Gson();
        var sample=net.minecraft.network.chat.Component.literal("[339] [MVP+] Player: hello");
        for(int frame=0;frame<Lettering.FRAMES.length;frame++){
            for(int font=0;font<4;font++){
                var look=new Lettering(font,2,frame);
                var design=new PersonalStyle("SkyNames❤","",false,false,false,false,false,
                        new LevelAppearance(true,"","",false),null,java.util.Map.of(),DisplaySurfaces.ALL,look,look,java.util.Map.of());
                check(design.styleLabel(sample,"Player",true,100).getString().equals(
                        look.edge(0)+look.convert("339")+look.edge(1)+" [MVP+] "+look.convert("SkyNames❤")+": hello"));
                var preset=new DesignPreset(DesignPreset.Scope.BOTH,design);
                check(DesignShare.importCode(DesignShare.exportCode("Visual",preset)).preset().equals(preset));
                var split=PersonalStyle.DEFAULT.variants(java.util.Map.of(DisplaySurfaces.Surface.CHAT,design));
                check(split.variant(DisplaySurfaces.Surface.TAB)==split && split.variant(DisplaySurfaces.Surface.CHAT)==design);
                check(gson.fromJson(gson.toJson(split),PersonalStyle.class).equals(split));
            }
        }
        for(int m=1;m<=3;m++){
            var look=new Lettering(0,m,0);
            check(look.animate(0xffffff,0,0)!=look.animate(0xffffff,0,1200));
        }
        var old = gson.fromJson("{\"colors\":[0,16777215,0]}", TextGradient.class);
        check(old.stopAt(1)==0.5 && old.colorAt(1,3)==0xffffff);
        var bar = new GradientBar(old);
        bar.layout(0,0,101);
        bar.press(50,4,0);
        bar.drag(25);
        bar.release(i->{throw new AssertionError("Drag opened picker");});
        var edited = bar.gradient(TextGradient.Motion.STATIC,TextGradient.Speed.NORMAL,false);
        check(edited.colorAt(1,5)==0xffffff && edited.stopAt(1)==0.25);
        check(gson.fromJson(gson.toJson(edited), TextGradient.class).equals(edited));
        bar.press(25,5,1);
        check(bar.colors.size()==2);
        for(int pos:List.of(10,30,50,70,90)) bar.press(pos,3,0);
        check(bar.colors.size()==6 && bar.positions.size()==6);
        bar.press(0,5,1);
        check(bar.colors.size()==6);
        check(!TextGradient.validPositions(List.of(0.,0.,1.),3));
        for (var motion:TextGradient.Motion.values()) {
            var a=new TextGradient(old.colors(),motion,TextGradient.Speed.FAST,true);
            var b=new TextGradient(old.colors(),motion,TextGradient.Speed.FAST,true,List.of(0.,0.5,1.));
            for(int t=0;t<2000;t+=47) for(int i=0;i<17;i++) check(a.colorAt(i,17,t)==b.colorAt(i,17,t));
        }
        var legacyCode = """
                {"type":"skynames-design","version":1,"name":"Legacy","preset":{"scope":"IGN",
                "design":{"alias":"Maple","color":"","nameGradient":{"colors":[0,16777215,0]}}}}
                """;
        var imported=DesignShare.importCode(legacyCode);
        check(imported!=null && imported.preset().design().nameGradient().stopAt(1)==0.5);
        var design=new DesignPreset(DesignPreset.Scope.BOTH,imported.preset().design().withGradient(false,edited));
        var exported=DesignShare.importCode(DesignShare.exportCode("Edited",design));
        check(exported!=null && exported.preset().equals(design));
        var oldAlerts=gson.fromJson("{\"volume\":75,\"duration\":5}",AlertOptions.class);
        check(oldAlerts.volume()==75 && oldAlerts.messageStyle().equals(ArrivalPreference.DEFAULT));
        System.out.println("Gradient editing, legacy spacing, animation and persistence checks passed");
    }
}
