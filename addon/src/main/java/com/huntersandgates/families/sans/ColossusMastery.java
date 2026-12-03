package com.huntersandgates.families.sans;

import java.util.*;

/** Session challenge witnesses. Only confirmed damage and actual successful native upkeep are submitted. */
public final class ColossusMastery {
    public static final int SINGLE_SECONDS=60,DUAL_SECONDS=120, RECENT_COMBAT_TICKS=200;
    private final int stage;
    private final int[] paid=new int[2],hits=new int[2];
    private final long[] lastHit={-1,-1},lastPaid={-1,-1};
    private final Set<UUID> targets=new HashSet<>();
    public ColossusMastery(int stage){if(stage<1||stage>2)throw new IllegalArgumentException("No further certificate");this.stage=stage;}
    public int stage(){return stage;}
    public int requiredSeconds(){return stage==1?SINGLE_SECONDS:DUAL_SECONDS;}
    public int requiredHits(){return stage==1?10:20;}
    public int requiredTargets(){return stage==1?3:5;}
    public int seconds(int slot){return paid[slot];}
    public int hits(){return hits[0]+hits[1];}
    public int distinctTargets(){return targets.size();}
    public boolean strike(int slot,UUID target,long tick,double actual){
        if(slot<0||slot>=stage||target==null||tick<0||!Double.isFinite(actual)||actual<.5
                ||lastHit[slot]>=0&&tick-lastHit[slot]<20)return false;
        lastHit[slot]=tick;
        if(hits[slot]<requiredHits())hits[slot]++;
        if(targets.size()<requiredTargets())targets.add(target);
        return true;
    }
    /** Each eligible slot earns one second only from its paid receipt; never from elapsed idle time. */
    public boolean upkeep(Set<Integer> receipts,Set<Integer> ready,long tick){
        if(receipts==null||ready==null||tick<0)return false;
        for(int slot=0;slot<stage;slot++)if(!ready.contains(slot)||lastHit[slot]<0||tick<lastHit[slot]||tick-lastHit[slot]>RECENT_COMBAT_TICKS)return false;
        boolean changed=false;
        for(int slot=0;slot<stage;slot++)if(receipts.contains(slot)&&paid[slot]<requiredSeconds()
                &&(lastPaid[slot]<0||tick-lastPaid[slot]>=20)){
            paid[slot]++;lastPaid[slot]=tick;changed=true;
        }
        return changed;
    }
    public boolean complete(){
        if(hits()<requiredHits()||targets.size()<requiredTargets())return false;
        for(int slot=0;slot<stage;slot++)if(paid[slot]<requiredSeconds()||hits[slot]<(stage==1?1:5))return false;
        return true;
    }
}
