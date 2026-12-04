package com.huntersandgates.equipment;

/** Provisional integer market appraisal anchored to actual native mana-crystal prices. */
public final class EquipmentPriceRules {
    public static final long MAX_PRICE=1_000_000_000_000L;
    public enum Grade {
        E(1),D(1),C(1),B(1),A(1),S(1),SS(3),SSS(8),EX(20),X(50),OMEGA(150),GOD(500);
        public final int anchorMultiplier;
        Grade(int multiplier){this.anchorMultiplier=multiplier;}
        public String nativeAnchor(){return ordinal()<=S.ordinal()?name().toLowerCase(java.util.Locale.ROOT):"s";}
        /** This is a finished equipment acquisition policy, not a Hunter rank requirement. */
        public boolean discoveryOnly(){return this==OMEGA||this==GOD;}
    }
    public enum Rarity {
        COMMON(100),UNCOMMON(130),RARE(200),EPIC(350),LEGENDARY(600),MYTHICAL(1000),UNIQUE(2500),DIVINE(5000);
        final int percent;
        Rarity(int percent){this.percent=percent;}
    }
    public enum Kind {
        ORE(25),RAW(25),INGOT(45),COMPONENT(75),RUNESTONE(150),WEAPON(400),ARMOR(250),ARTIFACT(500);
        final int percent;
        Kind(int percent){this.percent=percent;}
    }
    private static final int[] EVOLUTION={100,125,160,220,350};
    public record Profile(Grade grade,Rarity rarity,Kind kind){
        public Profile{java.util.Objects.requireNonNull(grade);java.util.Objects.requireNonNull(rarity);java.util.Objects.requireNonNull(kind);}
        public boolean finishedEquipment(){return kind==Kind.WEAPON||kind==Kind.ARMOR||kind==Kind.ARTIFACT;}
        public boolean discoveryOnly(){return (finishedEquipment()||kind==Kind.RUNESTONE)&&grade.discoveryOnly();}
        public boolean unique(){return rarity==Rarity.UNIQUE;}
    }
    /** MAX_PRICE and every factor are bounded so all intermediate products fit long. */
    private static long scale(long value,int factor,int divisor){
        return Math.min(MAX_PRICE,Math.max(0,value)*factor/divisor);
    }
    /**
     * An indicative appraisal, not a buyback guarantee or a gold mint.
     * Missing native anchor is unavailable; never silently invent a new currency value.
     * conditionBasisPoints: wear/charge fraction 0..10000. Ordinary worn gear retains a
     * salvage floor; finite-charge artifacts retain value only for remaining charges.
     */
    public static long value(Profile profile,long anchor,int count,int reinforcement,int evolution,boolean socketed,
                             int conditionBasisPoints,boolean finiteCharges){
        return value(profile,anchor,count,reinforcement,evolution,socketed?1:0,conditionBasisPoints,finiteCharges);
    }
    public static long value(Profile profile,long anchor,int count,int reinforcement,int evolution,int socketCount,
                             int conditionBasisPoints,boolean finiteCharges){
        if(socketCount<0||socketCount>4)return 0;
        if(profile==null||anchor<=0||count<1||count>99||reinforcement<0||reinforcement>3||evolution<0||evolution>4
            ||(evolution>0&&reinforcement!=3)||conditionBasisPoints<0||conditionBasisPoints>10000)return 0;
        boolean gear=profile.kind()==Kind.WEAPON||profile.kind()==Kind.ARMOR;
        if((!gear&&(reinforcement!=0||evolution!=0||socketCount!=0))||(finiteCharges&&profile.kind()!=Kind.ARTIFACT))return 0;
        long result=scale(Math.min(anchor,MAX_PRICE),profile.grade().anchorMultiplier,1);
        result=Math.max(1,scale(result,profile.kind().percent,100));
        result=scale(result,profile.rarity().percent,100);
        result=scale(result,100+15*reinforcement,100);
        result=scale(result,EVOLUTION[evolution],100);
        if(socketCount>0)result=scale(result,100+20*socketCount,100);
        int condition=finiteCharges?conditionBasisPoints:gear?3000+7*conditionBasisPoints/10:10000;
        result=scale(result,condition,10000);
        if(result==0&&condition>0)result=1;
        return scale(result,count,1);
    }
    private EquipmentPriceRules(){}
}
