package com.huntersandgates.immersion;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** A stable decorative identity derived from an existing guild UUID, never an authority token. */
public record GuildCrest(Palette palette, Motif motif, String code) {
    public enum Palette {
        NIGHT("BLACK","LIGHT_BLUE",0x77C9F0),
        CRIMSON("RED","WHITE",0xF29B9B),
        OCEAN("BLUE","YELLOW",0xF1D76C),
        FOREST("GREEN","WHITE",0x9DDA9C),
        VIOLET("PURPLE","LIGHT_BLUE",0xC1A0EF),
        STEEL("GRAY","WHITE",0xD3DBE5),
        EMBER("BLACK","ORANGE",0xF5A65A),
        TEAL("CYAN","WHITE",0x81DDD7);
        public final String field, accent;
        public final int displayRgb;
        Palette(String field,String accent,int displayRgb) {
            this.field=field; this.accent=accent; this.displayRgb=displayRgb;
        }
    }
    public enum Motif { DIAMOND, CIRCLE, CROSS, CHEVRON, VERTICAL, HORIZONTAL }

    public static GuildCrest of(UUID guildId) {
        Objects.requireNonNull(guildId);
        long bits=guildId.getMostSignificantBits() ^ Long.rotateLeft(guildId.getLeastSignificantBits(),23);
        bits=(bits^(bits>>>30))*0xbf58476d1ce4e5b9L;
        bits=(bits^(bits>>>27))*0x94d049bb133111ebL;
        bits^=bits>>>31;
        Palette palette=Palette.values()[(int)Long.remainderUnsigned(bits,Palette.values().length)];
        Motif motif=Motif.values()[(int)Long.remainderUnsigned(bits>>>8,Motif.values().length)];
        return new GuildCrest(palette,motif,String.format(Locale.ROOT,"%08X",(int)(bits>>>32)));
    }

    public static String cleanName(String name,int limit) {
        if (limit<1) throw new IllegalArgumentException("Invalid label limit");
        String clean=name==null?"":name.replaceAll("[\\p{Cntrl}\\p{Cf}§]","").strip();
        if(clean.isBlank())clean="Guild";
        int count=clean.codePointCount(0,clean.length());
        return count<=limit?clean:clean.substring(0,clean.offsetByCodePoints(0,limit));
    }
    public String materials() {
        return palette.field.toLowerCase(Locale.ROOT).replace('_',' ')+" banner + 2 "
                +palette.accent.toLowerCase(Locale.ROOT).replace('_',' ')+" dye";
    }
    public String description() {
        return "Crest "+code+" · "+palette.name().toLowerCase(Locale.ROOT)+" · "
                +motif.name().toLowerCase(Locale.ROOT)+" · "+materials();
    }
}
