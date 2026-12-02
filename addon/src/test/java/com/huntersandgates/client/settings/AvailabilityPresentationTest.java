package com.huntersandgates.client.settings;

import com.huntersandgates.policy.PowerPolicy.*;
import com.huntersandgates.policy.network.PowerPolicyNetwork.FamilyInfo;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class AvailabilityPresentationTest {
    private static final FamilyInfo FAMILY=new FamilyInfo("test","Test","test",true,true,true,false);
    private static FamilyRule rule(Availability access,boolean reserve,boolean optIn,Rarity rarity){
        return new FamilyRule(access,rarity,1,1,optIn,reserve,null);
    }
    private static String claim(FamilyRule rule,boolean npc,int holders,boolean paused){
        return AvailabilityPresentation.claim(FAMILY,rule,npc,holders,paused).label();
    }
    @Test void accessAndOwnershipRemainDistinct(){
        assertEquals("Policy permits",claim(rule(Availability.SHARED,false,false,Rarity.COMMON),true,8,false));
        assertEquals("Player only",claim(rule(Availability.PLAYER_EXCLUSIVE,false,false,Rarity.COMMON),true,0,false));
        assertEquals("Disabled",claim(rule(Availability.DISABLED,false,false,Rarity.COMMON),false,0,false));
        assertEquals("Claimed",claim(rule(Availability.UNIQUE,false,false,Rarity.COMMON),false,1,false));
        assertEquals("Index pending",claim(rule(Availability.UNIQUE,false,false,Rarity.COMMON),false,0,true));
        assertEquals("Owner reserved",claim(rule(Availability.UNIQUE,true,false,Rarity.COMMON),false,0,false));
        assertEquals("Owner only",claim(rule(Availability.UNIQUE,true,false,Rarity.COMMON),true,0,false));
        assertEquals("Opt-in required",claim(rule(Availability.SHARED,false,false,Rarity.RESTRICTED),true,0,false));
        assertEquals("Policy permits",claim(rule(Availability.SHARED,false,true,Rarity.RESTRICTED),true,0,false));
    }
    @Test void unavailableKitsAreNotPresentedAsClaimable(){
        var missing=new FamilyInfo("missing","Missing","test",false,true,true,false);
        assertEquals("Kit unavailable",AvailabilityPresentation.claim(missing,rule(Availability.SHARED,false,false,Rarity.COMMON),false,0,false).label());
    }
    @Test void captionsAndStatesFitBothLayouts(){
        for(boolean dense:new boolean[]{true,false}){
            assertTrue(AvailabilityPresentation.captionY(dense)>=(dense?4:22)+20);
            assertTrue(AvailabilityPresentation.statusY(dense)>=AvailabilityPresentation.captionY(dense)+9);
            assertTrue(AvailabilityPresentation.statusY(dense)+15<=AvailabilityPresentation.itemHeight(dense)-4);
        }
    }
}
