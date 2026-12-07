package com.huntersandgates.families.sans;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SansRefinementPresentationTest {
    @Test void admittedSourcesPresentOnlyTheirOwnStableMode(){
        for(var mode:SansSustainedProfiles.Mode.values()){
            if(mode==SansSustainedProfiles.Mode.NONE)continue;
            assertEquals(mode,SansSustainedProfiles.presentedMode(mode.root,mode.id(),true));
            assertEquals(SansSustainedProfiles.Mode.NONE,SansSustainedProfiles.presentedMode(mode.root,mode.id(),false));
            assertEquals(SansSustainedProfiles.Mode.NONE,SansSustainedProfiles.presentedMode(mode.root,"",true));
            assertEquals(SansSustainedProfiles.Mode.NONE,SansSustainedProfiles.presentedMode(mode.root,"unknown",true));
            for(var other:SansSustainedProfiles.Mode.values()){
                if(other==mode)continue;
                assertEquals(SansSustainedProfiles.Mode.NONE,SansSustainedProfiles.presentedMode(mode.root,other.id(),true));
            }
        }
    }

    @Test void ordinarySourcesCannotAcquireARefinementFromPresentation(){
        assertEquals(SansSustainedProfiles.Mode.NONE,SansSustainedProfiles.presentedMode("gaster_blaster","authority",true));
        assertEquals(SansSustainedProfiles.Mode.NONE,SansSustainedProfiles.presentedMode("","authority",true));
        assertEquals(SansSustainedProfiles.Mode.NONE,SansSustainedProfiles.presentedMode("sans_authority","AUTHORITY",true));
    }
}
