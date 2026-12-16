package com.huntersandgates.society.civic;

import com.google.gson.JsonParser;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import com.huntersandgates.society.civic.SoloSClearance.*;
import com.huntersandgates.society.raid.GateRaidRoster.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;

class SoloSaveTransitionTest {
    static UUID id(int n) {return new UUID(1,n);}
    @Test void authorityDataSurvivesBothSchemaTransitionsAndCantBeStripped(){
        var state=new CivicState();
        state.observe(id(1),true,"Player",0,"S",CivicState.LicenseStatus.ACTIVE,0);
        var id=id(77);
        assertTrue(state.discloseAuthorityDiscovery(id,PowerHolder.player(id(1)),0,1));
        String four=state.toJson();
        assertEquals(4,JsonParser.parseString(four).getAsJsonObject().get("schema").getAsInt());
        state=CivicState.fromJson(four);
        assertEquals(four,state.toJson());
        var outcome=new Outcome(id(1),id(88),new GateKey(id(7),"minecraft:overworld"),6,List.of(id(1)),true,true,true);
        assertTrue(state.recordSoloS(outcome));
        var five=state.toJson();
        var root=JsonParser.parseString(five).getAsJsonObject();
        assertEquals(5,root.get("schema").getAsInt());
        var again=CivicState.fromJson(five);
        assertEquals(five,again.toJson());
        assertFalse(again.recordSoloS(outcome));
        assertFalse(again.discloseAuthorityDiscovery(id,PowerHolder.player(id(1)),0,2));
        for(String field:List.of("authorityDisclosures","soloS")) {
            var bad=root.deepCopy();bad.remove(field);
            assertThrows(IllegalArgumentException.class,()->CivicState.fromJson(bad.toString()));
        }
    }
}
