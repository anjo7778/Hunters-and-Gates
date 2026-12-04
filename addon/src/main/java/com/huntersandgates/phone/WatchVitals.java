package com.huntersandgates.phone;

/** Bounded personal readings; no other actor's hidden stats. */
public record WatchVitals(boolean enabled,int health,int food,int mana) {
    public WatchVitals {
        if(health<0||health>100||food<0||food>20||mana< -1||mana>100
                ||!enabled&&(health!=0||food!=0||mana!=-1))
            throw new IllegalArgumentException("Invalid watch reading");
    }
    public static WatchVitals off(){return new WatchVitals(false,0,0,-1);}
    public String summary(){
        return enabled?"Watch · HP "+health+"% · Food "+food+"/20"+(mana<0?"":" · Mana "+mana+"%"):"Watch HUD off";
    }
}
