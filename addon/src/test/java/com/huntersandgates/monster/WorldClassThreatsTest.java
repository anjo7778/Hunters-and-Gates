package com.huntersandgates.monster;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.monster.MonsterDisasters.*;
import static com.huntersandgates.monster.MonsterSocietyState.*;

final class WorldClassThreatsTest {
    private static final UUID ID=new UUID(40,1);
    private static UUID source(int n){return new UUID(41,n+1);}
    private static MonsterSocietyState nativeSources(int rank,int count){
        var state=new MonsterSocietyState(0,0);
        for(int i=0;i<count;i++)assertTrue(state.disasters().observeEscape(ID,source(i),Species.DRAGON,rank,"Observed source",new BlockAnchor(8,64,8),0));
        return state;
    }
    @Test void onlyWitnessedActiveExceptionalIncidentsRaiseTheNativeRequirement(){
        var state=nativeSources(8,32);var ledger=state.disasters();
        assertTrue(WorldClassThreats.reports(state).isEmpty());
        assertEquals(8,WorldClassThreats.responseRank(state,ID,8));
        assertTrue(ledger.witness(ID,0));
        byte[] before=state.encode();
        assertEquals(32,WorldClassThreats.assess(state,ID).orElseThrow().trackedEscapes());
        assertEquals(9,WorldClassThreats.responseRank(state,ID,8));
        assertEquals(7,WorldClassThreats.responseRank(state,ID,7),"Mismatched native ID/rank never escalates");
        assertArrayEquals(before,state.encode(),"Projection is read-only");
        state=MonsterSocietyState.decode(before);ledger=state.disasters();
        assertEquals(9,WorldClassThreats.responseRank(state,ID,8));
        assertTrue(ledger.confirmDeath(ID,source(0),1));ledger.refresh(state,1);
        assertEquals(8,WorldClassThreats.responseRank(state,ID,8));
        assertFalse(ledger.canResolve(state,ID));
        var god=nativeSources(9,1);assertTrue(god.disasters().witness(ID,0));
        assertTrue(WorldClassThreats.assess(god,ID).isPresent());
        assertTrue(god.disasters().confirmDeath(ID,source(0),1));god.disasters().refresh(god,1);
        assertTrue(WorldClassThreats.reports(god).isEmpty());
        var ordinary=nativeSources(6,100);ordinary.disasters().witness(ID,0);
        assertEquals(6,WorldClassThreats.responseRank(ordinary,ID,6));
        assertTrue(WorldClassThreats.reports(ordinary).isEmpty());
    }
    @Test void individualSurvivalOverridesAggressiveCampaignWithoutChangingItsOwner(){
        var conquer=MonsterCampaigns.Objective.CONQUER;
        assertEquals(EliteTactics.Posture.PURSUE,EliteTactics.choose(EliteTrait.WAR_CAPTAIN,conquer,.9,100,10));
        assertEquals(EliteTactics.Posture.RECOVER,EliteTactics.choose(EliteTrait.WAR_CAPTAIN,conquer,.25,100,10));
        assertEquals(EliteTactics.Posture.RECOVER,EliteTactics.choose(EliteTrait.WAR_CAPTAIN,conquer,.9,2,10));
        assertEquals(EliteTactics.Posture.DEFEND,EliteTactics.choose(EliteTrait.ANCIENT_GUARDIAN,conquer,.9,100,10));
        assertEquals(EliteTactics.Posture.WATCH,EliteTactics.choose(EliteTrait.BROOD_SENTINEL,MonsterCampaigns.Objective.EXPLORE,.9,100,10));
        assertTrue(EliteTactics.Posture.RECOVER.retreatBelow>EliteTactics.Posture.PURSUE.retreatBelow);
    }
}
