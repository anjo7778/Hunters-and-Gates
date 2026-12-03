package com.huntersandgates.families.sans;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
final class SansTechniqueRulesTest {
    @Test void allGatesDenyNpcLowLevelAndMissingMastery(){
        String[] ids={"sans_bone_lance","sans_soul_impact","sans_soul_restoration","sans_soul_grip","sans_bone_vortex","sans_soul_crush"};
        int[] levels={15,35,38,41,55,55};int[] required={0,1,1,2,2,2};
        for(int i=0;i<ids.length;i++){
            assertEquals(levels[i],SansTechniqueRules.minimumLevel(ids[i]));
            assertFalse(SansTechniqueRules.eligible(ids[i],false,100,5,required[i]));
            assertFalse(SansTechniqueRules.eligible(ids[i],true,levels[i]-1,5,required[i]));
            assertFalse(SansTechniqueRules.eligible(ids[i],true,levels[i],required[i]-1,required[i]));
            assertTrue(SansTechniqueRules.eligible(ids[i],true,levels[i],required[i],required[i]));
            assertTrue(SansTechniqueRules.eligible(ids[i],true,10000,5,required[i]));
        }
        assertFalse(SansTechniqueRules.playerOnly("shortcut"));
        assertFalse(SansTechniqueRules.eligible("unknown",true,100,5,0));
    }
    @Test void restorationIsFiniteAndCannotOverhealOrRevive(){
        assertEquals(15f,SansTechniqueRules.restoration(50,100),.001f);
        assertEquals(2f,SansTechniqueRules.restoration(98,100),.001f);
        assertEquals(0f,SansTechniqueRules.restoration(100,100));
        assertEquals(0f,SansTechniqueRules.restoration(0,100));
        assertEquals(0f,SansTechniqueRules.restoration(50,Float.NaN));
        assertEquals(0f,SansTechniqueRules.restoration(Float.POSITIVE_INFINITY,100));
    }
}
