package com.yourname.levelcolors;



record Lettering(int font, int motion, int frame) {

    static final String[] FONTS={"Normal","Small caps","Full width","Upside down"};
    static final String[] MOTIONS={"Still","Shine","Pulse","Wave"};
    static final String[] FRAMES={"[]","【】","〈〉","()","{}","✦✦","♡♡",""};
    static final Lettering NONE = new Lettering(0,0,0);
    Lettering {
        font=Math.floorMod(font,FONTS.length);
        motion=Math.floorMod(motion,MOTIONS.length);
        frame=Math.floorMod(frame,FRAMES.length);
    }
    String convert(String raw) {
        if(font==0) return raw;
        int[] points=raw.codePoints().toArray();
        StringBuilder out=new StringBuilder();
        String keys="abcdefghijklmnopqrstuvwxyz0123456789";
        String table=font==1?"ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘQʀꜱᴛᴜᴠᴡxʏᴢ0123456789":"ɐqɔpǝɟƃɥᴉɾʞןɯuodbɹsʇnʌʍxʎz0ƖᄅƐㄣϛ9ㄥ86";
        for(int i=0;i<points.length;i++){
            int c=points[font==3?points.length-1-i:i];
            int k=keys.indexOf(Character.toLowerCase(c));
            out.appendCodePoint(font==2 ? (c>=33 && c<=126?c+65248:c) : k<0?c:table.charAt(k));
        }
        return out.toString();
    }
    String edge(int side){return FRAMES[frame].isEmpty()?"":FRAMES[frame].substring(side,side+1);}
    int animate(int rgb,int i,long now) {
        double phase=Math.floorMod(now,2400)/2400.0;
        double wave=0.5+0.5*Math.cos(2*Math.PI*(phase-i*0.105));
        double amount=motion==1?Math.pow(wave,8):motion==2?0.32*(1-Math.cos(phase*2*Math.PI)):0.6*wave;
        int sum=(rgb>>16&255)+(rgb>>8&255)+(rgb&255);
        int dest=motion==1 ? (sum>690?0x85bcff:0xffffff) : (sum<110?0xeeeeff:0);
        int result=0;
        for(int shift=0;shift<24;shift+=8)
            result|=(int)Math.round(((rgb>>shift)&255)*(1-amount)+((dest>>shift)&255)*amount)<<shift;
        return result;
    }
}
