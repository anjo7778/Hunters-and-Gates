package com.huntersandgates.immersion;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

/** Original 128px map layout; palette indices are resolved by the native map adapter. */
public final class SpotlightPosterArt {
    public static final int SIZE = 128;
    public static final byte DARK=0, PANEL=1, TEXT=2, ACCENT=3, SOFT=4;
    private static final Set<String> RANKS=Set.of("E","D","C","B","A","S","SS","SSS","EX","X");
    private static final String ALPHABET="ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789 -?.:";
    // Original 3x5 bitmap lettering: one octal digit encodes each three-pixel row.
    private static final String[] GLYPHS={
            "25755","65656","34443","65556","74647","74644","34553","55755","72227","11153",
            "55655","44447","57755","57775","25552","65644","25571","65655","74717","72222",
            "55557","55552","55775","55255","55222","71247",
            "75557","26227","61247","71217","55711","74617","74657","71122","75757","75717",
            "00000","00700","61202","00002","02020"};
    private SpotlightPosterArt() {}

    public static byte[] render(String name,String rank,int clears,int rescues,int discoveries,int wins,long day) {
        if(name==null||rank==null||!RANKS.contains(rank)||day<0||clears<0||rescues<0||discoveries<0||wins<0
                ||(long)clears+rescues+discoveries+wins>512)
            throw new IllegalArgumentException("Invalid public poster data");
        byte[] pixels=new byte[SIZE*SIZE];
        Arrays.fill(pixels,DARK);
        rect(pixels,2,2,124,1,ACCENT);rect(pixels,2,125,124,1,ACCENT);
        rect(pixels,2,2,1,124,ACCENT);rect(pixels,125,2,1,124,ACCENT);
        centered(pixels,"HUNTER PRESS",6,1,SOFT);
        centered(pixels,"SPOTLIGHT",14,2,TEXT);
        rect(pixels,8,29,112,53,PANEL);
        // Symbolic Hunter silhouette, deliberately not an inferred face or skin.
        rect(pixels,15,33,50,45,DARK);
        rect(pixels,33,37,14,14,SOFT);
        rect(pixels,30,39,3,10,SOFT);rect(pixels,47,39,3,10,SOFT);
        rect(pixels,35,51,10,5,SOFT);
        rect(pixels,27,55,26,18,TEXT);
        rect(pixels,23,58,4,15,TEXT);rect(pixels,53,58,4,15,TEXT);
        rect(pixels,20,73,40,3,ACCENT);
        rect(pixels,38,57,4,13,ACCENT);
        rect(pixels,73,34,40,43,DARK);
        text(pixels,"RANK",85,39,1,SOFT);
        int rankScale=3;
        text(pixels,rank,93-width(rank,rankScale)/2,49,rankScale,ACCENT);
        centered(pixels,shortName(name),87,2,TEXT);
        centered(pixels,"CLEARS "+clears+"  RESCUES "+rescues,101,1,TEXT);
        centered(pixels,"FINDS "+discoveries+"  WINS "+wins,109,1,TEXT);
        centered(pixels,"DAY "+day,117,1,SOFT);
        return pixels;
    }

    /** Full original Unicode name stays in item lore; map lettering has a bounded fallback. */
    public static String shortName(String name) {
        return shortLabel(name,"HUNTER");
    }
    static String shortLabel(String name,String fallback) {
        if(name==null)return fallback;
        String normalized=Normalizer.normalize(name,Normalizer.Form.NFKD).toUpperCase(Locale.ROOT);
        StringBuilder result=new StringBuilder();
        normalized.codePoints().forEach(cp->{
            int type=Character.getType(cp);
            if(type==Character.NON_SPACING_MARK||type==Character.COMBINING_SPACING_MARK
                    ||type==Character.ENCLOSING_MARK||Character.isISOControl(cp)||type==Character.FORMAT)return;
            result.append(cp<128&&ALPHABET.indexOf(cp)>=0?(char)cp:'?');
        });
        String plain=result.toString().strip();
        if(plain.isEmpty()||plain.chars().noneMatch(Character::isLetterOrDigit))return fallback;
        return plain.length()>14?plain.substring(0,11)+"...":plain;
    }
    private static int width(String text,int scale){return (text.length()*4-1)*scale;}
    static void centered(byte[] pixels,String text,int y,int scale,byte color){
        text(pixels,text,(SIZE-width(text,scale))/2,y,scale,color);
    }
    private static void text(byte[] pixels,String value,int x,int y,int scale,byte color){
        for(int i=0;i<value.length();i++){
            int index=ALPHABET.indexOf(value.charAt(i));
            String rows=GLYPHS[index<0?ALPHABET.indexOf('?'):index];
            for(int row=0;row<5;row++)for(int col=0;col<3;col++)
                if(((rows.charAt(row)-'0')&(1<<(2-col)))!=0)
                    rect(pixels,x+(i*4+col)*scale,y+row*scale,scale,scale,color);
        }
    }
    static void rect(byte[] pixels,int x,int y,int w,int h,byte color){
        if(x<0||y<0||w<0||h<0||x+w>SIZE||y+h>SIZE)throw new IllegalArgumentException("Poster geometry exceeds map");
        for(int row=y;row<y+h;row++)Arrays.fill(pixels,row*SIZE+x,row*SIZE+x+w,color);
    }
}
