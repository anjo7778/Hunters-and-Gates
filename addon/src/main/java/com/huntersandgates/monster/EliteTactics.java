package com.huntersandgates.monster;

import java.util.Objects;
import static com.huntersandgates.monster.MonsterCampaigns.Objective;
import static com.huntersandgates.monster.MonsterSocietyState.EliteTrait;

/** Individual physical decisions derived from existing saved trait, campaign and
 * current injury. No new power level, resource pool, roster or forced invasion. */
public final class EliteTactics {
    public enum Posture {
        RECOVER(10,.45,100), DEFEND(14,.20,55), WATCH(20,.25,65), PURSUE(24,.15,40);
        public final int radius;
        public final double retreatBelow;
        public final int abilityCooldown;
        Posture(int radius,double retreatBelow,int abilityCooldown){
            this.radius=radius;this.retreatBelow=retreatBelow;this.abilityCooldown=abilityCooldown;
        }
    }
    private EliteTactics(){}
    public static Posture choose(EliteTrait trait,Objective campaign,double health,int stock,int population){
        Objects.requireNonNull(trait);Objects.requireNonNull(campaign);
        if(!Double.isFinite(health)||health<=0||health>1||stock<0||population<=0)
            return Posture.RECOVER;
        // An individual's survival can override a colony's expansion order.
        if(health<=.30||stock<population||campaign==Objective.RECOVER||campaign==Objective.EXTINCT)
            return Posture.RECOVER;
        if(campaign==Objective.DEFEND||campaign==Objective.OCCUPY)return Posture.DEFEND;
        boolean aggressive=switch(trait){
            case TRIBE_CHAMPION,WAR_CAPTAIN,ABYSSAL_VANGUARD,APEX_PREDATOR -> true;
            default -> false;
        };
        if(campaign==Objective.CONQUER&&aggressive)return Posture.PURSUE;
        if(campaign==Objective.EXPLORE||campaign==Objective.EXPAND)return Posture.WATCH;
        return Posture.DEFEND;
    }
}
