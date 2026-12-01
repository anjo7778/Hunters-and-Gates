package com.huntersandgates.platform;
import java.util.UUID;

/** Stable individual potential is independent of family rarity and demonstrated rank. */
public record HumanPotential(Rank ceiling) {
    public enum Rank { E,D,C,B,A,S,SS,SSS,EX,X,GOD }
    public HumanPotential {if(ceiling==null||ceiling==Rank.GOD)throw new IllegalArgumentException("NPC ceiling cannot exceed X");}
    public boolean permits(Rank requested,boolean player){return player||requested.ordinal()<=ceiling.ordinal();}
    public static HumanPotential predetermined(UUID identity,long seed){
        long v=identity.getMostSignificantBits()^Long.rotateLeft(identity.getLeastSignificantBits(),23)^seed^0x71a5a62f67a2d9b3L;
        v=(v^(v>>>30))*0xbf58476d1ce4e5b9L;v=(v^(v>>>27))*0x94d049bb133111ebL;v^=v>>>31;
        int ticket=(int)Long.remainderUnsigned(v,10000);int[] limits={1800,4400,6800,8400,9400,9800,9920,9970,9995,10000};
        for(int i=0;i<limits.length;i++)if(ticket<limits[i])return new HumanPotential(Rank.values()[i]);
        throw new AssertionError();
    }
}
