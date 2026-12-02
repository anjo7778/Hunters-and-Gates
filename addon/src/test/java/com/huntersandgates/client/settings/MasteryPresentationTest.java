package com.huntersandgates.client.settings;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy.MasteryRule;
import com.huntersandgates.policy.PowerPolicy.MasteryMode;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MasteryPresentationTest {
    @Test void restrictedPolicyMarksOnlyStagesAtOrBelowItsCap(){
        for(var cap:PowerMastery.values()){
            if(cap==PowerMastery.TRANSCENDENT)continue;
            var rule=new MasteryRule(MasteryMode.RESTRICTED,cap);
            for(var stage:PowerMastery.values())
                assertEquals(stage.ordinal()<=cap.ordinal()?1:-1,MasteryPresentation.stageState(rule,stage));
            assertEquals("Cap: "+cap.displayName(),MasteryPresentation.limit(rule));
        }
    }
    @Test void aptitudeDependentPolicyDoesNotImplyKnownProgress(){
        var balanced=new MasteryRule(MasteryMode.BALANCED,PowerMastery.MASTER);
        var unrestricted=new MasteryRule(MasteryMode.UNRESTRICTED,PowerMastery.MASTER);
        for(var stage:PowerMastery.values()){
            assertEquals(0,MasteryPresentation.stageState(balanced,stage));
            assertEquals(1,MasteryPresentation.stageState(unrestricted,stage));
        }
        assertEquals("Cap depends on aptitude",MasteryPresentation.limit(balanced));
        assertEquals("All earned stages allowed",MasteryPresentation.limit(unrestricted));
    }
    @Test void stageStripFitsBothRowHeights(){
        for(boolean dense:new boolean[]{true,false}){
            assertTrue(MasteryPresentation.captionY(dense)>=(dense?4:22)+20);
            assertTrue(MasteryPresentation.stripY(dense)>=MasteryPresentation.captionY(dense)+9);
            assertTrue(MasteryPresentation.stripY(dense)+15<=MasteryPresentation.itemHeight(dense)-4);
        }
    }
}
