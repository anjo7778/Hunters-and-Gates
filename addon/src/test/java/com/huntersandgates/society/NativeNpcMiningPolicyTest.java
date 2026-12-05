package com.huntersandgates.society;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

class NativeNpcMiningPolicyTest {
    @Test void defaultAndExistingSchemaPathsNeverAdoptMiningByObservation() {
        var original=new SocietyServicesState(); original.autonomousMining(false);
        assertFalse(original.autonomousMining()); assertFalse(original.miningPolicyAdopted()); assertEquals(0,original.policyRevision());
        var current=encode(original); var currentService=current.getCompound(SocietyServicesStorage.TAG_KEY);
        assertEquals(3,currentService.getInt("schema")); assertFalse(currentService.contains("npc_mining"));
        for(int schema=1;schema<=3;schema++) {
            var input=current.copy(); var tag=input.getCompound(SocietyServicesStorage.TAG_KEY); tag.putInt("schema",schema);
            if(schema==1){tag.remove("citylife");tag.remove("transport");}
            var owner=read(input); assertNull(owner.raw); assertNotNull(owner.state);
            assertFalse(owner.state.autonomousMining()); assertFalse(owner.state.miningPolicyAdopted());
            assertEquals(3,encode(owner.state).getCompound(SocietyServicesStorage.TAG_KEY).getInt("schema"));
        }
    }
    @Test void explicitPolicyRevisionIsIndependentOfOtherOriginalSettingsAndCannotBankDisableTime() {
        var state=new SocietyServicesState(); state.autonomousMining(true);
        assertEquals(1,state.policyRevision()); assertEquals(1,state.miningPolicyRevision());
        var saved=encode(state); assertEquals(4,saved.getCompound(SocietyServicesStorage.TAG_KEY).getInt("schema"));
        state.autonomousSummits(true); assertEquals(2,state.policyRevision()); assertEquals(1,state.miningPolicyRevision());
        state.autonomousMining(false); assertEquals(3,state.policyRevision()); assertEquals(3,state.miningPolicyRevision());
        state.autonomousMining(false); assertEquals(3,state.policyRevision());
        var reloaded=read(encode(state)); assertNull(reloaded.raw); assertTrue(reloaded.state.miningPolicyAdopted()); assertFalse(reloaded.state.autonomousMining());
        reloaded.state.autonomousMining(true); assertEquals(4,reloaded.state.miningPolicyRevision());
        assertNotEquals(1,reloaded.state.miningPolicyRevision(),"An earlier admission cannot resume under a new policy revision");
    }
    @Test void strictAdoptedEnvelopeRejectsFutureMissingMislabeledAndWrongTypeFieldsAsWholeRawOwner() {
        var state=new SocietyServicesState();state.autonomousMining(true);var valid=encode(state);
        var cases=new ArrayList<CompoundTag>();
        var future=valid.copy();policy(future).putInt("schema",2);cases.add(future);
        var wrongType=valid.copy();policy(wrongType).putInt("enabled",1);cases.add(wrongType);
        var bool=valid.copy();policy(bool).putByte("enabled",(byte)2);cases.add(bool);
        var revision=valid.copy();policy(revision).putLong("revision",2);cases.add(revision);
        var zero=valid.copy();policy(zero).putLong("revision",0);cases.add(zero);
        var missing=valid.copy();missing.getCompound(SocietyServicesStorage.TAG_KEY).remove("npc_mining");cases.add(missing);
        var extra=valid.copy();policy(extra).putInt("paid_credit",1);cases.add(extra);
        var mislabeled=valid.copy();mislabeled.getCompound(SocietyServicesStorage.TAG_KEY).putInt("schema",3);cases.add(mislabeled);
        for(var input:cases){
            var expected=input.get(SocietyServicesStorage.TAG_KEY).copy();var owner=read(input);
            assertNull(owner.state);assertEquals(expected,owner.raw);
            input.getCompound(SocietyServicesStorage.TAG_KEY).putString("changed","outside");
            var output=new CompoundTag();SocietyServicesStorage.write(owner,output);
            assertEquals(expected,output.get(SocietyServicesStorage.TAG_KEY));
        }
    }
    @Test void exhaustedOriginalRevisionCannotPartiallyAdoptPermission() {
        var state=new SocietyServicesState(new com.huntersandgates.society.life.LifeState(),
                new com.huntersandgates.society.commerce.CommerceState(),new com.huntersandgates.society.civic.CivicState(),Long.MAX_VALUE);
        assertThrows(IllegalStateException.class,()->state.autonomousMining(true));
        assertFalse(state.miningPolicyAdopted()); assertFalse(state.autonomousMining()); assertEquals(Long.MAX_VALUE,state.policyRevision());
    }
    private static CompoundTag policy(CompoundTag root){return root.getCompound(SocietyServicesStorage.TAG_KEY).getCompound("npc_mining");}
    private static CompoundTag encode(SocietyServicesState state){var owner=new Carrier();owner.state=state;var tag=new CompoundTag();SocietyServicesStorage.write(owner,tag);return tag;}
    private static Carrier read(CompoundTag tag){var owner=new Carrier();SocietyServicesStorage.read(owner,tag,0);return owner;}
    private static final class Carrier implements SocietyServicesCarrier {
        SocietyServicesState state; Tag raw;
        public SocietyServicesState hg$getServices(){return state;} public void hg$setServices(SocietyServicesState value){state=value;}
        public Tag hg$getQuarantinedServices(){return raw;} public void hg$setQuarantinedServices(Tag value){raw=value;}
    }
}
