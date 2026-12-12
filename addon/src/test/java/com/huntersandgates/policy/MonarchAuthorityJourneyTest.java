package com.huntersandgates.policy;

import com.huntersandgates.monarch.MonarchAuthorityRules;
import com.huntersandgates.policy.MonarchAuthorityJourney.Kind;
import com.huntersandgates.policy.MonarchAuthorityJourney.State;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic records exercise only the strict persistence contract. Decoding
 * one of these examples is not an original native writer or live God proof. */
final class MonarchAuthorityJourneyTest {
    @Test void pendingDefeatedFailedAndReturnedHistoriesRoundTripWithoutPromotingProgress() {
        for(var state:State.values()){
            var saved=history(state);var before=saved.copy();var loaded=MonarchAuthorityJourney.read(saved);
            assertEquals(before,saved,"Decoding must not repair or mutate history: "+state);
            assertEquals(saved,loaded.write());assertEquals(state,loaded.state());
            assertEquals(state==State.RETURNED,loaded.returnedVictory());
            assertEquals(state!=State.RETURNED&&state!=State.FAILED_RETURNED,loaded.returnPending());
            assertEquals(state==State.RETURNED||state==State.FAILED_RETURNED,loaded.returned().isPresent());
            if(state==State.RESERVED||state==State.ARMED||state==State.FAILED_RETURN_PENDING||state==State.FAILED_RETURNED){
                assertTrue(loaded.useful().isEmpty());assertTrue(loaded.fatal().isEmpty());assertTrue(loaded.defeats().isEmpty());
            }
        }
        var reserved=base(Kind.DISCOVERY,State.RESERVED);
        assertTrue(MonarchAuthorityJourney.read(reserved).parent().isEmpty());
        assertTrue(MonarchAuthorityJourney.read(reserved).parentReceipt().isEmpty());
        var attuned=base(Kind.ATTUNEMENT,State.DEFEATED);
        assertFalse(MonarchAuthorityJourney.read(attuned).returnedVictory(),"Completed attunement still requires its own physical return");
        returnAs(attuned,State.RETURNED);
        assertTrue(MonarchAuthorityJourney.read(attuned).returnedVictory());
        assertTrue(MonarchAuthorityJourney.read(attuned).roster().isEmpty(),"Attunement must not invent a combat roster");
    }

    @Test void anIdenticalUsefulAndFatalObservationKeepsOneOriginalEventButACopyCannotChangeIt() {
        var saved=history(State.RETURNED);var original=MonarchAuthorityJourney.read(saved);
        assertEquals(original.useful().getFirst(),original.fatal().getFirst());
        assertEquals(8,original.originalEvents().size(),"Attempt, three unique paid actions, three deaths and the original return");
        assertThrows(UnsupportedOperationException.class,()->original.roster().add(id(99)));
        assertThrows(UnsupportedOperationException.class,()->original.useful().clear());
        assertThrows(UnsupportedOperationException.class,()->original.fatal().clear());
        assertThrows(UnsupportedOperationException.class,()->original.defeats().clear());
        var changed=saved.copy();entry(changed,"fatal",0).putDouble("magnitude",2);
        rejected(changed,"A shared event identity cannot acquire a different fatal payload");
    }

    @Test void theSchemaRejectsMissingUnknownAndMistypedFieldsAtEveryNestingLevel() {
        var valid=history(State.RETURNED);
        for(var key:valid.getAllKeys()){
            var missing=valid.copy();missing.remove(key);rejected(missing,"Missing original field: "+key);
        }
        List<Consumer<CompoundTag>> mutations=List.of(
                t->t.putInt("schema",MonarchAuthorityJourney.SCHEMA+1),
                t->t.putInt("baseline",MonarchAuthorityRules.BASELINE+1),
                t->t.putLong("schema",MonarchAuthorityJourney.SCHEMA),
                t->t.putInt("revision",4),
                t->t.putBoolean("god_granted",true),
                t->t.getCompound("home").putBoolean("safe",true),
                t->entry(t,"roster",0).putString("owner","copied"),
                t->entry(t,"useful",0).putBoolean("paid",true),
                t->entry(t,"fatal",0).putBoolean("trusted",true),
                t->entry(t,"defeats",0).putBoolean("confirmed",true),
                t->t.getCompound("returned").putBoolean("durable",true),
                t->t.getCompound("home").putFloat("x",.5f),
                t->t.getCompound("home").putDouble("yaw",0),
                t->entry(t,"useful",0).putLong("mana",10),
                t->entry(t,"useful",0).putByte("fatal",(byte)2),
                t->entry(t,"useful",0).putDouble("at",110),
                t->t.getCompound("returned").putInt("revision",4),
                t->t.putString("monarch","judgment"),
                t->t.putString("monarch","shadow"),
                t->t.putString("kind","BEYOND"),
                t->t.putString("state","GOD"),
                t->entry(t,"useful",0).putString("mechanic","DAMAGE_TOTAL"),
                t->t.putUUID("owner",new UUID(0,0)),
                t->t.putIntArray("attempt",new int[]{1,2,3}),
                t->{var wrong=new ListTag();wrong.add(StringTag.valueOf("untrusted"));t.put("roster",wrong);},
                t->t.putString("useful","not a list"));
        for(int i=0;i<mutations.size();i++){
            var malformed=valid.copy();mutations.get(i).accept(malformed);rejected(malformed,"Strict field mutation "+i);
        }
    }

    @Test void parentsAndReturnReceiptsCannotBeMissingForeignPrematureOrReplayed() {
        var discovery=base(Kind.DISCOVERY,State.RESERVED);discovery.putUUID("parent",id(7));discovery.putUUID("parent_receipt",id(8));
        rejected(discovery,"Discovery must not borrow a later-stage parent");
        var attunement=base(Kind.ATTUNEMENT,State.RESERVED);attunement.remove("parent");attunement.remove("parent_receipt");
        rejected(attunement,"Every later stage must retain its exact prior return");
        var partial=base(Kind.PARTIAL,State.RESERVED);partial.remove("parent_receipt");
        rejected(partial,"Half a parent identity is not a chain");
        List<Consumer<CompoundTag>> mutations=List.of(
                t->t.remove("returned"),
                t->t.getCompound("returned").putUUID("actor",id(99)),
                t->t.getCompound("returned").putUUID("attempt",id(99)),
                t->t.getCompound("returned").putUUID("receipt",t.getUUID("attempt")),
                t->t.getCompound("returned").putUUID("receipt",entry(t,"fatal",0).getUUID("event")),
                t->t.getCompound("returned").putUUID("receipt",entry(t,"defeats",0).getUUID("event")),
                t->t.getCompound("returned").putLong("at",199),
                t->t.getCompound("returned").putLong("revision",3),
                t->{t.putLong("revision",1);t.getCompound("returned").putLong("revision",1);},
                t->t.putString("state",State.DEFEATED.name()));
        for(int i=0;i<mutations.size();i++){
            var malformed=history(State.RETURNED);mutations.get(i).accept(malformed);rejected(malformed,"Original return mutation "+i);
        }
        assertThrows(IllegalArgumentException.class,()->MonarchAuthorityJourney.advance(null,null,1),
                "A decodable record cannot stand in for the private native transition capability");
    }

    @Test void aVictoryNeedsTheExactOriginalRosterUsefulSequenceAndConfirmedPaidFatalActions() {
        List<Consumer<CompoundTag>> mutations=List.of(
                t->t.put("roster",new ListTag()),
                t->t.getList("roster",Tag.TAG_COMPOUND).remove(2),
                t->entry(t,"roster",1).putUUID("body",entry(t,"roster",0).getUUID("body")),
                t->t.put("useful",new ListTag()),
                t->t.getList("fatal",Tag.TAG_COMPOUND).remove(2),
                t->t.getList("defeats",Tag.TAG_COMPOUND).remove(2),
                t->entry(t,"fatal",2).putBoolean("fatal",false),
                t->entry(t,"fatal",2).putUUID("target",id(99)),
                t->entry(t,"fatal",2).putLong("at",99),
                t->entry(t,"fatal",2).putLong("at",201),
                t->entry(t,"defeats",2).putUUID("target",id(99)),
                t->entry(t,"defeats",2).putUUID("paid_event",id(99)),
                t->entry(t,"defeats",2).putLong("at",131),
                t->entry(t,"defeats",2).putLong("confirmed_at",130),
                t->entry(t,"defeats",2).putLong("confirmed_at",201),
                t->entry(t,"useful",1).putUUID("event",entry(t,"useful",0).getUUID("event")),
                t->entry(t,"fatal",2).putUUID("event",t.getUUID("attempt")),
                t->entry(t,"defeats",2).putUUID("event",entry(t,"defeats",0).getUUID("event")),
                t->entry(t,"defeats",2).putUUID("event",entry(t,"fatal",0).getUUID("event")),
                t->entry(t,"useful",0).putString("ability","monarch_void_domain"),
                t->entry(t,"useful",0).putString("mechanic","HIT"),
                t->entry(t,"useful",1).putLong("at",109));
        for(int i=0;i<mutations.size();i++){
            var malformed=history(State.DEFEATED);mutations.get(i).accept(malformed);rejected(malformed,"Native victory mutation "+i);
        }
    }

    @Test void inactiveAndFailedHistoryCannotHideVictoryEvidenceOrUnboundedData() {
        for(var state:List.of(State.RESERVED,State.ARMED,State.FAILED_RETURN_PENDING,State.FAILED_RETURNED)){
            var premature=history(state);premature.put("useful",history(State.RETURNED).getList("useful",Tag.TAG_COMPOUND).copy());
            rejected(premature,"No award evidence in "+state);
        }
        var premature=history(State.RESERVED);premature.putLong("armed_at",100);rejected(premature,"Reservation has no armed encounter");
        var attunement=base(Kind.ATTUNEMENT,State.DEFEATED);attunement.put("roster",history(State.DEFEATED).getList("roster",Tag.TAG_COMPOUND).copy());
        rejected(attunement,"An attunement cannot impersonate a combat victory");
        for(var field:List.of("roster","useful","fatal","defeats")){
            var excessive=history(State.DEFEATED);var list=excessive.getList(field,Tag.TAG_COMPOUND);
            int limit=field.equals("useful")?MonarchAuthorityJourney.MAX_OBSERVATIONS:8;
            while(list.size()<=limit)list.add(list.getCompound(0).copy());
            rejected(excessive,"Bounded original history: "+field);
        }
        for(double invalid:new double[]{0,-1,Double.NaN,Double.POSITIVE_INFINITY,1_000_001}){
            var payment=history(State.DEFEATED);entry(payment,"useful",0).putDouble("magnitude",invalid);rejected(payment,"Invalid outcome magnitude");
        }
        var unpaid=history(State.DEFEATED);entry(unpaid,"useful",0).putInt("mana",0);rejected(unpaid,"An outcome must retain positive native payment");
        for(double invalid:new double[]{Double.NaN,Double.POSITIVE_INFINITY,30_000_000}){
            var home=history(State.RETURNED);home.getCompound("home").putDouble("x",invalid);rejected(home,"Invalid return coordinates");
        }
    }

    private static CompoundTag history(State state){
        if(state!=State.DEFEATED&&state!=State.RETURNED)return base(Kind.PARTIAL,state);
        var t=base(Kind.PARTIAL,state);t.putLong("armed_at",100);t.putLong("updated_at",200);t.putLong("revision",4);
        var roster=new ListTag();for(int i=1;i<=3;i++){var body=new CompoundTag();body.putUUID("body",id(50+i));roster.add(body);}t.put("roster",roster);
        var first=paid(1,"monarch_frost_domain","DOMAIN",1,110);
        var second=paid(2,"monarch_frost_manifestation","SUMMON_ASSIST",2,120);
        var third=paid(3,"monarch_frost_manifestation","SUMMON_ASSIST",2,130);
        var useful=new ListTag();useful.add(first.copy());useful.add(second.copy());t.put("useful",useful);
        var fatal=new ListTag();fatal.add(first);fatal.add(second);fatal.add(third);t.put("fatal",fatal);
        var deaths=new ListTag();for(int i=0;i<3;i++){var p=fatal.getCompound(i);var death=new CompoundTag();
            death.putUUID("target",p.getUUID("target"));death.putUUID("event",id(3_001+i));death.putUUID("paid_event",p.getUUID("event"));
            death.putLong("at",p.getLong("at"));death.putLong("confirmed_at",p.getLong("at")+1);deaths.add(death);}t.put("defeats",deaths);
        if(state==State.RETURNED)returnAs(t,state);return t;
    }
    private static CompoundTag base(Kind kind,State state){
        var t=new CompoundTag();t.putInt("schema",MonarchAuthorityJourney.SCHEMA);t.putInt("baseline",MonarchAuthorityRules.BASELINE);
        t.putUUID("owner",id(1));t.putUUID("attempt",id(2));t.putUUID("session",id(3));t.putString("monarch","frost");t.putString("claim","vessel:huntersgates:frost");
        t.putString("kind",kind.name());t.putUUID("fragment",id(4));t.putUUID("transaction",id(5));t.putUUID("issue_receipt",id(6));
        if(kind!=Kind.DISCOVERY){t.putUUID("parent",id(7));t.putUUID("parent_receipt",id(8));}
        t.putLong("admitted_at",100);t.putLong("armed_at",state==State.ARMED?100:-1);
        t.putLong("updated_at",state==State.RESERVED?100:200);t.putLong("reserved_revision",1);t.putLong("revision",state==State.RESERVED?1:4);
        var home=new CompoundTag();home.putDouble("x",.5);home.putDouble("y",64);home.putDouble("z",.5);home.putFloat("yaw",0);home.putFloat("pitch",0);t.put("home",home);
        t.putString("state",state.name());t.putString("dimension","huntersgates:monarch_trials");t.putUUID("instance",id(9));
        for(var field:List.of("roster","useful","fatal","defeats"))t.put(field,new ListTag());
        if(state==State.ARMED){var roster=t.getList("roster",Tag.TAG_COMPOUND);for(int i=1;i<=3;i++){var body=new CompoundTag();body.putUUID("body",id(50+i));roster.add(body);}}
        if(state==State.RETURNED||state==State.FAILED_RETURNED)returnAs(t,state);return t;
    }
    private static void returnAs(CompoundTag t,State state){
        t.putString("state",state.name());var returned=new CompoundTag();returned.putUUID("actor",t.getUUID("owner"));returned.putUUID("attempt",t.getUUID("attempt"));
        returned.putUUID("receipt",id(4_001));returned.putLong("at",t.getLong("updated_at"));returned.putLong("revision",t.getLong("revision"));t.put("returned",returned);
    }
    private static CompoundTag paid(int index,String ability,String mechanic,int cast,long at){
        var p=new CompoundTag();p.putUUID("event",id(1_000+index));p.putUUID("target",id(50+index));p.putUUID("cast",id(200+cast));p.putString("ability",ability);
        p.putString("mechanic",mechanic);p.putDouble("magnitude",1);p.putInt("mana",10);p.putLong("at",at);p.putBoolean("fatal",true);return p;
    }
    private static CompoundTag entry(CompoundTag root,String field,int index){return root.getList(field,Tag.TAG_COMPOUND).getCompound(index);}
    private static void rejected(CompoundTag malformed,String reason){
        var before=malformed.copy();assertThrows(IllegalArgumentException.class,()->MonarchAuthorityJourney.read(malformed),reason);assertEquals(before,malformed,reason);
    }
    private static UUID id(long value){return new UUID(28,value);}
}
