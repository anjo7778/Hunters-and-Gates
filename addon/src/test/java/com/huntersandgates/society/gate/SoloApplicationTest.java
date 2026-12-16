package com.huntersandgates.society.gate;

import com.google.gson.JsonParser;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import com.huntersandgates.society.civic.SoloSClearance.*;
import com.huntersandgates.society.raid.GateRaidRoster.*;
import static com.huntersandgates.society.gate.GateClearance.*;
import static com.huntersandgates.society.gate.GateClearanceTest.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;

class SoloApplicationTest {
    private Plan solo(boolean player,int site){
        var m=new Member(new Hunter(id(1),Rank.E,true,true,true,false),player,0,0,null);
        return new Plan(id(site),"minecraft:overworld",Gate.S,id(1),GateClearance.Route.SOLO,null,"public",List.of(m));
    }
    @Test void verifiedApplicationAndRestartForPlayerAndDistantHunter() {
        for(boolean player:List.of(true,false)) {
            var state=new CivicState();
            state.observe(id(1),player,"Private",0,"E",CivicState.LicenseStatus.ACTIVE,0);
            state.conceal(id(1),true);
            var first=solo(player,5);
            var evidence=List.of(new Achievement(id(1),com.huntersandgates.society.civic.SoloSClearance.Route.SOLO_A_CLEAR,true));
            var denied=SoloApplication.decide(state,first,List.of());
            assertNull(SoloApplication.issue(first,denied));
            var initial=SoloApplication.decide(state,first,evidence);
            assertEquals(Action.ELIGIBLE_ONCE,initial.action());
            assertTrue(SoloApplication.describe(initial).contains("solo a clear"));
            assertNull(SoloApplication.issue(solo(player,6),initial));
            var failed=SoloApplication.issue(first,initial);
            assertNull(failed.consume(solo(player,6)));
            var approval=failed.consume(first);
            assertNotNull(approval);
            assertNull(failed.consume(first));
            assertFalse(state.recordSoloS(new Outcome(id(1),id(80),initial.gate(),6,List.of(id(1)),true,false,true)));
            state=CivicState.fromJson(state.toJson());
            assertEquals(Action.DENY,SoloApplication.decide(state,first,List.of()).action());
            for(int i=0;i<3;i++) {
                var current=solo(player,5+i);
                var d=SoloApplication.decide(state,current,i==0?evidence:List.of());
                assertEquals(i==0?Action.ELIGIBLE_ONCE:Action.PROVISIONAL,d.action());
                assertEquals(i,d.credited());
                var one=SoloApplication.issue(current,d).consume(current);
                assertFalse(inspect(current,1,"Owner permission missing.","",one,null).cleared());
                assertFalse(inspect(current,1,"","Exhausted.",one,null).cleared());
                assertTrue(inspect(current,1,"","",one,null).cleared());
                var result=new Outcome(id(1),id(40+i),d.gate(),6,List.of(id(1)),true,true,true);
                assertTrue(state.recordSoloS(result));
                var saved=state.toJson();
                state=CivicState.fromJson(saved);
                assertFalse(state.recordSoloS(result));
                assertEquals(saved,state.toJson());
            }
            var perm=SoloApplication.decide(state,solo(player,8),List.of());
            assertEquals(Action.PERMANENT,perm.action());
            assertEquals(3,perm.credited());
            assertTrue(state.news().isEmpty());
            assertTrue(state.registration(id(1)).concealed());
        }
    }

}
