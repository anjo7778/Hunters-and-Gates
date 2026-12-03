package com.huntersandgates.society.raid;

import java.util.Objects;

/** Public native gate-definition metadata, not a spawned layout or a scout's report. */
public record RaidDungeonProfile(Source source,String binding,int rank,boolean red,
                                 int minLevel,int maxLevel,int creatureTypes,String bossKey) {
    public enum Source { UNKNOWN, BOUND_UNREVIEWED, DEFINITION }
    public RaidDungeonProfile {
        Objects.requireNonNull(source);
        if(rank<1||rank>9||binding==null||bossKey==null
                ||!binding.matches("[a-z0-9_./-]{0,160}")||!bossKey.matches("[a-z0-9_./:-]{0,240}"))
            throw new IllegalArgumentException("Invalid native dungeon metadata");
        if(source==Source.DEFINITION){
            if(binding.isEmpty()||minLevel<1||maxLevel<minLevel||creatureTypes<1)
                throw new IllegalArgumentException("Incomplete native dungeon definition");
        }else if(red||minLevel!=0||maxLevel!=0||creatureTypes!=0||!bossKey.isEmpty()
                ||(source==Source.UNKNOWN)!=binding.isEmpty())
            throw new IllegalArgumentException("Unexpected unreviewed dungeon fields");
    }
    public static RaidDungeonProfile unknown(int rank){
        return new RaidDungeonProfile(Source.UNKNOWN,"",rank,false,0,0,0,"");
    }
    public static RaidDungeonProfile bound(int rank,String binding){
        return new RaidDungeonProfile(Source.BOUND_UNREVIEWED,binding,rank,false,0,0,0,"");
    }
    public boolean reviewed(){return source==Source.DEFINITION;}
    /** Bounded uncertainty allowance for different possible creature types, not a monster count. */
    public int approachPercent(){return reviewed()?100+2*Math.min(10,creatureTypes-1):100;}
    /** Rank is already accounted for. Only level spread widens the estimated work. */
    public int attritionPercent(){
        if(!reviewed())return 100;
        long spread=(100L*(maxLevel-minLevel)+maxLevel-1)/maxLevel;
        return 100+(int)((spread+4)/5);
    }
    public int objectivePercent(){return reviewed()&&!bossKey.isEmpty()?110:100;}
    /** Stable definition key for the model seed. Full equality is still required by the native token. */
    long seedSalt(){
        if(!reviewed())return 0;
        long hash=binding.hashCode();hash=31*hash+rank;hash=31*hash+(red?1:0);
        hash=31*hash+minLevel;hash=31*hash+maxLevel;hash=31*hash+creatureTypes;
        return 31*hash+bossKey.hashCode();
    }
}
