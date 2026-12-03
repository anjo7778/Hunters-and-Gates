package com.huntersandgates.progression;

import com.huntersandgates.policy.PowerMastery;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FamilyProgressTest{
    private MasteryChallenge drill(String id,PowerMastery stage){return new MasteryChallenge(id,stage,Set.of(MasteryEvidence.Kind.HIT),Set.of("bone_barrage"),3,3,2,100,2,false);}
    private MasteryEvidence hit(UUID event,UUID encounter,UUID target,long tick,boolean temp){return new MasteryEvidence(event,encounter,target,"bone_barrage",MasteryEvidence.Kind.HIT,tick,4,true,temp,false);}
    @Test void repetitionReplayTemporaryTargetsAndClockRollbackCannotFarmMastery(){
        var challenge=drill("controlled_barrage",PowerMastery.INTERMEDIATE);var encounter=UUID.randomUUID();var target=UUID.randomUUID();
        var event=hit(UUID.randomUUID(),encounter,target,100,false);var first=FamilyProgress.BEGINNER.observe(List.of(challenge),event);
        assertSame(first,first.observe(List.of(challenge),event));
        assertSame(first,first.observe(List.of(challenge),hit(UUID.randomUUID(),encounter,target,300,false)));
        assertSame(first,first.observe(List.of(challenge),hit(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),500,true)));
        assertSame(first,first.observe(List.of(challenge),hit(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),1,false)));
        assertEquals(PowerMastery.BEGINNER,first.earned());
    }
    @Test void distinctUsefulEncountersUnlockOnlyTheNextStageAndReleaseWitnessStorage(){
        var challenges=List.of(drill("control",PowerMastery.INTERMEDIATE),drill("crossfire",PowerMastery.ADVANCED));var progress=FamilyProgress.BEGINNER;
        for(int i=1;i<=3;i++)progress=progress.observe(challenges,hit(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),i*100,false));
        assertEquals(PowerMastery.INTERMEDIATE,progress.earned());assertEquals(Set.of("control"),progress.completed());assertTrue(progress.evidence().isEmpty());
        for(int i=4;i<=6;i++)progress=progress.observe(challenges,hit(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),i*100,false));
        assertEquals(PowerMastery.ADVANCED,progress.earned());
    }
    @Test void multipleFamiliesKeepIndependentEarnedProgressAndLegacySkills(){
        var portfolio=PowerPortfolio.EMPTY.acquire("sans").acquire("fire");
        var inherited=FamilyProgress.BEGINNER.preserveLegacy(PowerMastery.MASTER,List.of("sans_authority"));
        portfolio=portfolio.progress("sans",inherited).select("fire");
        assertEquals(PowerMastery.MASTER,portfolio.families().get("sans").earned());assertEquals(PowerMastery.BEGINNER,portfolio.families().get("fire").earned());
        var saved=portfolio;assertThrows(IllegalArgumentException.class,()->saved.progress("sans",FamilyProgress.BEGINNER));
        assertThrows(IllegalArgumentException.class,()->saved.acquire("../unsafe"));assertThrows(UnsupportedOperationException.class,()->saved.families().clear());
    }
    @Test void migratedNativePortfoliosDoNotGainFamilyMasteryFromNativeLevels(){
        var id=UUID.randomUUID();var state=com.huntersandgates.society.NativePowerState.fresh(id,"sans");
        assertSame(state,state.observeMastery(100));
        var legacy=new com.huntersandgates.society.NativePowerState(id,"sans",90,Map.of("bone_barrage",100L),PowerMastery.MASTER);
        var migrated=legacy.withPortfolio(PowerPortfolio.EMPTY.acquire("sans").progress("sans",FamilyProgress.BEGINNER.preserveLegacy(legacy.earnedMastery(),List.of("bone_barrage"))));
        assertSame(migrated,migrated.observeMastery(100));
        assertEquals(legacy.readyAt(),migrated.readyAt());assertEquals(legacy.globalReadyAt(),migrated.globalReadyAt());
    }
}
