package com.huntersandgates.monarch;

import com.huntersandgates.policy.PowerHolder;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MonarchDisclosureStateTest {
    @Test void everyPlayerAndNpcIdentityStartsPrivateEvenAfterAnotherIdentityWasPublic(){
        var state=MonarchDisclosureState.empty();var witness=PowerHolder.player(UUID.randomUUID());
        for(var monarch:MonarchRoster.definitions())for(var owner:List.of(PowerHolder.player(UUID.randomUUID()),PowerHolder.nativeHunter(UUID.randomUUID()))){
            var identity=new MonarchDisclosureState.Identity(owner,monarch.id());
            assertFalse(state.entry(identity).revealed());assertFalse(state.knows(identity,witness));assertTrue(state.knows(identity,owner));
            assertSame(state,state.witness(identity,witness));
            state=state.choose(identity,true,true).witness(identity,witness);
            assertTrue(state.knows(identity,witness));
        }
    }
    @Test void hidingStopsNewDisclosureWithoutErasingWitnesses(){
        var identity=new MonarchDisclosureState.Identity(PowerHolder.nativeHunter(UUID.randomUUID()),"plague");
        var old=PowerHolder.player(UUID.randomUUID());var newcomer=PowerHolder.player(UUID.randomUUID());
        var state=MonarchDisclosureState.empty().choose(identity,true,true).witness(identity,old).choose(identity,false,true);
        assertFalse(state.entry(identity).revealed());assertTrue(state.entry(identity).manual());
        assertTrue(state.knows(identity,old));assertFalse(state.knows(identity,newcomer));assertSame(state,state.witness(identity,newcomer));
        var reloaded=new MonarchDisclosureState(state.entries());
        assertEquals(state,reloaded);assertTrue(reloaded.knows(identity,old));
    }
    @Test void playerNpcAndIdentityChangesCannotShareDisclosureByUuidAlone(){
        var id=UUID.randomUUID();var observer=PowerHolder.player(UUID.randomUUID());
        var player=new MonarchDisclosureState.Identity(PowerHolder.player(id),"void");
        var npc=new MonarchDisclosureState.Identity(PowerHolder.nativeHunter(id),"void");
        var changed=new MonarchDisclosureState.Identity(PowerHolder.player(id),"creation");
        var state=MonarchDisclosureState.empty().choose(player,true,true).witness(player,observer);
        assertFalse(state.knows(npc,observer));assertFalse(state.entry(npc).revealed());
        assertFalse(state.knows(changed,observer));assertFalse(state.entry(changed).revealed());
    }
    @Test void immutableRecordsCannotBeEditedByAViewer(){
        var identity=new MonarchDisclosureState.Identity(PowerHolder.player(UUID.randomUUID()),"shadow");
        var state=MonarchDisclosureState.empty().choose(identity,true,true);
        assertThrows(UnsupportedOperationException.class,()->state.entries().clear());
        assertThrows(UnsupportedOperationException.class,()->state.entry(identity).witnesses().add(PowerHolder.player(UUID.randomUUID())));
        assertThrows(IllegalArgumentException.class,()->new MonarchDisclosureState.Identity(identity.holder(),"unknown"));
    }
    @Test void repeatedWitnessesDoNotGrowTheRecordAndManualChoiceIsPreserved(){
        var identity=new MonarchDisclosureState.Identity(PowerHolder.nativeHunter(UUID.randomUUID()),"frost");
        var observer=PowerHolder.nativeHunter(UUID.randomUUID());
        var state=MonarchDisclosureState.empty().choose(identity,true,false).witness(identity,observer);
        assertSame(state,state.witness(identity,observer));
        state=state.choose(identity,false,true);
        assertTrue(state.entry(identity).manual());assertTrue(state.knows(identity,observer));
    }
}
