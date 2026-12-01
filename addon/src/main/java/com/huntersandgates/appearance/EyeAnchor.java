package com.huntersandgates.appearance;

import java.util.Locale;

/** A face-relative eye placement, independent of skin texture resolution. */
public record EyeAnchor(double x,double y,double scale) {
    public static final EyeAnchor DEFAULT=new EyeAnchor(.75,.5625,1);
    public EyeAnchor {
        if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(scale)
                ||x<.10||x>.90||y<.10||y>.90||scale<.35||scale>1.6)
            throw new IllegalArgumentException("Eye position must be within 10–90% of the face; size 0.35–1.6.");
    }
    public double modelX(){return (x-.5)*.5;}
    public double modelY(){return (y-1)*.5;}
    /** Fixed depth preserves normal hair and head-layer occlusion. */
    public double modelZ(){return -4.04/16;}
    public String encode(){return String.format(Locale.ROOT,"1:%.6f,%.6f,%.6f",x,y,scale);}
    public static EyeAnchor decode(String encoded){
        if(encoded==null||encoded.length()>96||!encoded.startsWith("1:"))
            throw new IllegalArgumentException("Invalid eye anchor format");
        var fields=encoded.substring(2).split(",",-1);
        if(fields.length!=3)throw new IllegalArgumentException("Invalid eye anchor field count");
        return new EyeAnchor(Double.parseDouble(fields[0]),Double.parseDouble(fields[1]),Double.parseDouble(fields[2]));
    }
}
