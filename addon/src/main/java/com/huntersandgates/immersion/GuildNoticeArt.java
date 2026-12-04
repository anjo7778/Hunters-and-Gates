package com.huntersandgates.immersion;

import java.util.Arrays;
import static com.huntersandgates.immersion.SpotlightPosterArt.*;

/** Original, dated guild-directory art. The motif matches the native crest family. */
public final class GuildNoticeArt {
    private GuildNoticeArt() {}

    public static byte[] render(String guild,String region,GuildCrest crest,boolean regional,long day) {
        if(guild==null||region==null||crest==null||crest.motif()==null||crest.palette()==null
                ||crest.code()==null||!crest.code().matches("[0-9A-F]{8}")||day<0)
            throw new IllegalArgumentException("Invalid guild notice data");
        byte[] pixels=new byte[SIZE*SIZE];
        Arrays.fill(pixels,DARK);
        rect(pixels,2,2,124,1,ACCENT);rect(pixels,2,125,124,1,ACCENT);
        rect(pixels,2,2,1,124,ACCENT);rect(pixels,125,2,1,124,ACCENT);
        centered(pixels,"HUNTER PRESS",6,1,SOFT);
        centered(pixels,"GUILD NOTICE",14,2,TEXT);
        rect(pixels,38,29,52,40,PANEL);
        for(int y=-19;y<=19;y++)for(int x=-24;x<=24;x++){
            boolean edge=Math.abs(x)>=22||Math.abs(y)>=17;
            boolean motif=switch(crest.motif()){
                case DIAMOND -> Math.abs(x)+Math.abs(y)<=14;
                case CIRCLE -> x*x+y*y<=121;
                case CROSS -> Math.abs(x)<=3||Math.abs(y)<=3;
                case CHEVRON -> y>=-9&&y<=12&&Math.abs(x)<=((y+9)*2/3);
                case VERTICAL -> Math.abs(x)<=4;
                case HORIZONTAL -> Math.abs(y)<=4;
            };
            if(edge||motif)pixels[(49+y)*SIZE+64+x]=ACCENT;
        }
        centered(pixels,shortLabel(guild,"GUILD"),74,2,TEXT);
        centered(pixels,shortLabel(region,"REGION"),87,1,SOFT);
        centered(pixels,regional?"REGIONAL OFFICE":"HOME REGION",95,1,TEXT);
        centered(pixels,"ASK ABOUT JOINING",103,1,ACCENT);
        centered(pixels,"CREST "+crest.code(),111,1,SOFT);
        centered(pixels,"DAY "+day,118,1,TEXT);
        return pixels;
    }
}
