package com.huntersandgates.client.settings;

/** Pure bounded geometry for the existing native combat strip; no cast or input state. */
public final class NativeCombatLayout {
    private NativeCombatLayout(){}
    public static int fillPixels(double value,double max,int width){
        if(width<=0||!Double.isFinite(value)||!Double.isFinite(max)||max<=0||value<=0)return 0;
        if(value>=max)return width;
        return (int)Math.round(width*(value/max));
    }
    public static boolean skillStrip(int width,int height){
        // Keep the original layout on tiny viewports, where the existing
        // right-hand native job controls already meet the central strip.
        return width>=240&&height>=120;
    }
    public static int stripX(int width){return width/2-90;}
    public static int selectedLabelWidth(int width){
        return Math.max(0,(width-34)-(width/2+74));
    }
    public static int pageChipWidth(int width){
        return Math.max(0,Math.min(28,stripX(width)-8));
    }
    /** Match only the pinned native eight-slot template draw positions. */
    public static int drawnSlot(int width,int height,int x,int y,int page){
        if(!skillStrip(width,height)||page<1||page>2||y!=height-21)return 0;
        long dx=(long)x-(stripX(width)+1);
        if(dx<0||dx>140||dx%20!=0)return 0;
        return (page-1)*8+(int)dx/20+1;
    }
    /** Compact mnemonic for our own registered, iconless contributed powers. */
    public static String skillBadge(String id){
        if(id==null||id.length()>128||!id.matches("[a-z0-9]+(?:_[a-z0-9]+)*"))return "";
        String[] words=id.split("_");
        if(words.length==1)return words[0].substring(0,Math.min(2,words[0].length())).toUpperCase(java.util.Locale.ROOT);
        StringBuilder label=new StringBuilder(3);
        for(String word:words){label.append(Character.toUpperCase(word.charAt(0)));if(label.length()==3)break;}
        return label.toString();
    }
    /** Preserve the actual page numbering; the native owner chooses the page. */
    public static String pageLabel(int page){
        if(page!=1&&page!=2)throw new IllegalArgumentException("Unknown native skill page");
        return "P"+page;
    }
    /** Never overflow the native float-backed HP/MP display. */
    public static String amount(double value){
        if(!Double.isFinite(value)||value<0)return "—";
        if(value<1_000_000_000d)return Long.toString(Math.round(value));
        return String.format(java.util.Locale.ROOT,"%.2e",value);
    }
}
