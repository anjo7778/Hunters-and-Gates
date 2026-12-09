package com.huntersandgates.appearance;

/** Bounded, deterministic presentation of an already active Sans cast. */
public final class SansEyePulse {
    private SansEyePulse() {}
    public enum Kind { BONE, SHORTCUT, BLASTER }

    /** Cast ages follow the actual entity; steady presentation uses synchronized world time. */
    public record Cue(Kind kind,int argb,int age,int lifetime,int sourceId,
                      SansEyeSettings.Side side,boolean steady,boolean interpolateAge) {
        public Cue(Kind kind,int argb,int age,int lifetime,int sourceId,
                   SansEyeSettings.Side side,boolean steady){
            this(kind,argb,age,lifetime,sourceId,side,steady,true);
        }
        public Cue(Kind kind,int argb,int age,int lifetime,int sourceId){
            this(kind,argb,age,lifetime,sourceId,SansEyeSettings.Side.LEFT,false);
        }
        public Cue withSide(SansEyeSettings.Side value){
            return new Cue(kind,argb,age,lifetime,sourceId,value,steady,interpolateAge);
        }
        public boolean valid() {
            return kind!=null&&side!=null&&(argb>>>24)>0&&age>=0&&lifetime>0
                    &&lifetime<=200&&age<lifetime&&sourceId>0;
        }
    }

    /** Prefer the blaster, then shortcut, then bone; stable tie-break on entity id. */
    public static Cue preferred(Cue a,Cue b) {
        if(a==null||!a.valid())return b!=null&&b.valid()?b:null;
        if(b==null||!b.valid())return a;
        if(a.kind()!=b.kind())return a.kind().ordinal()>b.kind().ordinal()?a:b;
        if(a.age()!=b.age())return a.age()<b.age()?a:b;
        return a.sourceId()>=b.sourceId()?a:b;
    }

    /** A steady mode keeps its world-time shimmer during casts while retaining the cast's identity and tint. */
    public static Cue selectForSettings(Cue cast,boolean steady,int argb,SansEyeSettings.Side side,
                                       int phase,int playerId) {
        boolean hasCast=cast!=null&&cast.valid();
        if(!steady)return hasCast?cast.withSide(side):null;
        return new Cue(hasCast?cast.kind():Kind.BONE,hasCast?cast.argb():argb,
                phase,121,hasCast?cast.sourceId():playerId,side,true);
    }

    public static double opacity(Cue cue,double partialTick) {
        if(cue==null||!cue.valid()||!Double.isFinite(partialTick)
                ||partialTick<0||partialTick>1)return 0;
        // Replicated formation-node ages do not advance at every client tick.
        // Adding that unrelated tick's repeating partial value can make an age-0
        // eye appear and disappear before the next native age is received.
        double age=cue.age()+(cue.interpolateAge()?partialTick:0);
        if(age>=cue.lifetime())return 0;
        if(cue.steady())return .85+.1*Math.cos(age*.3);
        double fadeIn=Math.min(1,age/2);
        double fadeOut=Math.min(1,(cue.lifetime()-age)/4);
        double shimmer=.90+.10*Math.cos(age*.65);
        return fadeIn*fadeOut*shimmer;
    }
}
