package com.huntersandgates.test;

import java.util.Objects;

/** Test-input approach progress only; native geometry/admission remains the caller's authority. */
public final class BoardingPadProgress<K> {
    private K selected;
    private boolean reached;
    public boolean towardDoor(K door,double padDistanceSquared){
        if(door==null||!Double.isFinite(padDistanceSquared)||padDistanceSquared<0){clear();return false;}
        if(!Objects.equals(selected,door)){selected=door;reached=false;}
        reached|=padDistanceSquared<=.25*.25;
        return reached;
    }
    public void clear(){selected=null;reached=false;}
}
