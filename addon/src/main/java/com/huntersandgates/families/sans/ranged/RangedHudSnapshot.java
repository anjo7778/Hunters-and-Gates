package com.huntersandgates.families.sans.ranged;

/** Bounded owner-only presentation. These observations confer no native
 * resources, target rights, learning, casts, mastery or Authority. */
public record RangedHudSnapshot(int nativeTick,int blasters,int blasterLimit,int bones,int boneLimit,
        int recovery,String dodge,String formation,String firing,String type,String pattern,
        boolean activity,boolean focused,double karma,boolean recoveryObserved,double recovered,
        boolean netObserved,double net,boolean eye,int hallTier,boolean gateActive,int gateRecovery,int verdictRecovery) {
    public RangedHudSnapshot(int nativeTick,int blasters,int blasterLimit,int bones,int boneLimit,int recovery,
            String dodge,String formation,String firing,String type,String pattern,boolean activity,boolean focused,double karma,
            boolean recoveryObserved,double recovered,boolean netObserved,double net,boolean eye){
        this(nativeTick,blasters,blasterLimit,bones,boneLimit,recovery,dodge,formation,firing,type,pattern,activity,focused,karma,recoveryObserved,recovered,netObserved,net,eye,0,false,-1,-1);
    }
    public RangedHudSnapshot(int nativeTick,int blasters,int blasterLimit,int bones,int boneLimit,int recovery,
            String dodge,String formation,String firing,String type,String pattern,boolean activity,boolean focused,double karma,
            boolean recoveryObserved,double recovered,boolean netObserved,double net){
        this(nativeTick,blasters,blasterLimit,bones,boneLimit,recovery,dodge,formation,firing,type,pattern,activity,focused,karma,recoveryObserved,recovered,netObserved,net,false);
    }
    public RangedHudSnapshot {
        if(nativeTick<0||blasters<0||blasters>RangedCapacityLedger.MAX_BLASTER_POINTS
                ||blasterLimit<1||blasterLimit>RangedCapacityLedger.MAX_BLASTER_POINTS||bones<0||bones>384||boneLimit<1||boneLimit>384
                ||recovery<0||recovery>Integer.MAX_VALUE||!word(dodge)||!word(formation)||!word(firing)||!word(type)||!word(pattern)
                ||!Double.isFinite(karma)||karma<0||karma>RangedKarmaLedger.TARGET_MAX||!focused&&karma!=0
                ||!Double.isFinite(recovered)||recovered<0||!recoveryObserved&&recovered!=0
                ||!Double.isFinite(net)||!netObserved&&net!=0||hallTier<0||hallTier>3
                ||gateRecovery< -1||verdictRecovery< -1||gateActive&&gateRecovery<0
                ||(eye||hallTier>0||gateActive)&&!activity)throw new IllegalArgumentException("Invalid bounded Sans HUD observation");
    }
    private static boolean word(String s){return s!=null&&s.matches("[A-Z][A-Z0-9_]{0,47}");}
}
