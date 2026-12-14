package com.huntersandgates.monarch;
import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.policy.*;
import com.huntersandgates.policy.MonarchAuthorityJourney.Kind;
import com.huntersandgates.progression.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class MonarchEncountersTest {
    static UUID id(int n){return new UUID(44,n);}
    static MonarchEncounters start(String name){return new MonarchEncounters(id(1),name,id(2),List.of(),List.of(),List.of());}
    @Test void requiresRealMilestonesRatherThanAnImportedLevel(){
        for(var name:MonarchAuthorityRules.IDENTITIES){
            var family=MonarchRoster.byId(name).orElseThrow().familyId();
            var chain=PowerMasteryCatalog.challenges(family);
            var earned=new HashSet<String>();chain.forEach(c->earned.add(c.id()));
            var complete=new FamilyProgress(PowerMastery.TRANSCENDENT,earned,Map.of(),Set.of());
            assertTrue(NaturalMonarchProgress.completedCore(complete,chain),family);
            assertFalse(NaturalMonarchProgress.completedCore(FamilyProgress.BEGINNER.preserveLegacy(PowerMastery.TRANSCENDENT,Set.of()),chain));
            for(var missing:chain){
                var omitted=new HashSet<>(earned);omitted.remove(missing.id());
                assertFalse(NaturalMonarchProgress.completedCore(new FamilyProgress(PowerMastery.TRANSCENDENT,omitted,Map.of(),Set.of()),chain));
            }
        }
    }
    @Test void everyIndependentPathRequiresBothAxesAndDistinctEvents(){
        for(var name:MonarchAuthorityRules.IDENTITIES){
            var path=start(name);
            for(int i=0;i<8;i++)path=path.record(MonarchEncounters.Event.ELITE,id(i+3));
            assertSame(path,path.record(MonarchEncounters.Event.APEX,id(3)));
            assertSame(path,path.record(MonarchEncounters.Event.GATE,id(3)));
            assertTrue(path.stage(true).isEmpty());
            for(int i=0;i<5;i++)path=path.record(MonarchEncounters.Event.GATE,id(i+11));
            assertEquals(AuthorityLedger.Stage.PARTIAL,path.stage(true).orElseThrow());
            var partial=path;path=path.record(MonarchEncounters.Event.APEX,id(16));
            assertTrue(path.stage(false).isEmpty());
            assertEquals(AuthorityLedger.Stage.COMPLETE,path.stage(true).orElseThrow());
            assertEquals(path,MonarchEncounters.load(path.save()));
            assertTrue(path.contains(partial));assertFalse(partial.contains(path));
            var markers=new CompoundTag();
            markers.put(name+"/COMPLETE",MonarchAuthorityRewards.independentMarker(path,Kind.COMPLETE));
            assertFalse(MonarchAuthorityRewards.valid(markers,id(1)));
            markers.put(name+"/PARTIAL",MonarchAuthorityRewards.independentMarker(partial,Kind.PARTIAL));
            assertTrue(MonarchAuthorityRewards.valid(markers,id(1)));
            assertFalse(MonarchAuthorityRewards.valid(markers,id(6)));
            assertNull(MonarchAuthorityRewards.independentMarker(path,Kind.DIVINE));
            var paid=markers.getCompound(name+"/PARTIAL");
            paid.putInt("xp",1);
            assertFalse(MonarchAuthorityRewards.valid(markers,id(1)));
            paid.putInt("xp",4928);
            paid.getCompound("events").getCompound("gates").putUUID("0",id(42));
            assertFalse(MonarchAuthorityRewards.valid(markers,id(1)));
        }
    }
    private static MonarchEncounters encounters(String name,int gates,int elites,int apex){
        var path=start(name);
        for(int i=0;i<gates;i++)path=path.record(MonarchEncounters.Event.GATE,id(10+i));
        for(int i=0;i<elites;i++)path=path.record(MonarchEncounters.Event.ELITE,id(100+i));
        for(int i=0;i<apex;i++)path=path.record(MonarchEncounters.Event.APEX,id(200+i));
        return path;
    }
    @Test void commonDivineNeedsAllThreeLaterThresholds(){
        for(String name:MonarchAuthorityRules.IDENTITIES){
            assertFalse(encounters(name,17,18,6).covers(Kind.DIVINE));
            assertFalse(encounters(name,18,19,5).covers(Kind.DIVINE));
            assertFalse(encounters(name,18,17,6).covers(Kind.DIVINE));
            var exact=encounters(name,18,18,6);
            assertTrue(exact.covers(Kind.DIVINE),name);
            assertTrue(exact.stage(false).isEmpty());
            assertTrue(encounters(name,18,0,24).covers(Kind.DIVINE));
            assertEquals(exact,MonarchEncounters.load(exact.save()));
            assertSame(exact,exact.record(MonarchEncounters.Event.GATE,id(50)));
            assertSame(exact,exact.record(MonarchEncounters.Event.APEX,id(117)));
            assertTrue(exact.contains(encounters(name,5,8,1)));
        }
    }
    @Test void suffixCannotRedefineExistingRecordsOrSmuggleEvidence(){
        var old=encounters("iron_body",5,8,8);
        var original=old.save();
        assertFalse(original.contains("continuation_v1"));
        assertEquals(original,MonarchEncounters.load(original).save());
        var extra=original.copy();extra.getCompound("gates").putUUID("5",id(90));
        assertThrows(IllegalArgumentException.class,()->MonarchEncounters.load(extra));
        var extended=encounters("iron_body",18,24,24);
        assertEquals(extended,MonarchEncounters.load(extended.save()));
        assertSame(extended,extended.record(MonarchEncounters.Event.APEX,id(301)));
        assertSame(extended,extended.record(MonarchEncounters.Event.ELITE,id(302)));
        for(String field:List.of("gates","elites","apex")){
            var copy=extended.save();
            var tail=copy.getCompound("continuation_v1").getCompound(field);
            tail.putUUID("0",id(10));
            assertThrows(IllegalArgumentException.class,()->MonarchEncounters.load(copy));
            var shortHead=extended.save();
            shortHead.getCompound(field).remove(field.equals("gates")?"4":"7");
            assertThrows(IllegalArgumentException.class,()->MonarchEncounters.load(shortHead));
            var over=extended.save();
            var list=over.getCompound("continuation_v1").getCompound(field);
            list.putUUID(""+list.size(),id(700));
            assertThrows(IllegalArgumentException.class,()->MonarchEncounters.load(over));
        }
        var empty=original.copy();empty.put("continuation_v1",new CompoundTag());
        assertThrows(IllegalArgumentException.class,()->MonarchEncounters.load(empty));
    }
    @Test void independentDivineFreezesAllPriorCredits(){
        for(String name:MonarchAuthorityRules.IDENTITIES){
            var markers=new CompoundTag();
            markers.put(name+"/PARTIAL",MonarchAuthorityRewards.independentMarker(encounters(name,2,3,0),Kind.PARTIAL));
            markers.put(name+"/COMPLETE",MonarchAuthorityRewards.independentMarker(encounters(name,5,8,1),Kind.COMPLETE));
            assertTrue(MonarchAuthorityRewards.valid(markers,id(1)));
            var divine=MonarchAuthorityRewards.independentMarker(encounters(name,18,18,6),Kind.DIVINE);
            assertNotNull(divine);
            assertEquals(29952,divine.getInt("xp"));
            markers.put(name+"/DIVINE",divine);
            assertTrue(MonarchAuthorityRewards.valid(markers,id(1)));
            assertFalse(MonarchAuthorityRewards.valid(markers,id(2)));
            var bad=markers.copy();bad.remove(name+"/COMPLETE");
            assertFalse(MonarchAuthorityRewards.valid(bad,id(1)));
            var reordered=markers.copy();
            var prefix=reordered.getCompound(name+"/DIVINE").getCompound("events").getCompound("elites");
            prefix.putUUID("3",id(104));prefix.putUUID("4",id(103));
            assertFalse(MonarchAuthorityRewards.valid(reordered,id(1)));
            var altered=markers.copy();altered.getCompound(name+"/DIVINE").putInt("xp",29953);
            assertFalse(MonarchAuthorityRewards.valid(altered,id(1)));
            var forged=divine.getCompound("events").getCompound("gates");
            forged.putUUID("4",id(600));
            assertFalse(MonarchAuthorityRewards.valid(markers,id(1)));
        }
    }
    @Test void directionsReflectRealEligibilityAndIncludeApexInTotal(){
        var row=start("void");
        for(int i=3;i<=7;i++)row=row.record(MonarchEncounters.Event.GATE,id(i));
        for(int i=8;i<=15;i++)row=row.record(MonarchEncounters.Event.ELITE,id(i));
        assertTrue(row.objective(false).contains("Finish your core challenges"));
        assertTrue(row.objective(true).contains("Apex victories 0/1"));
        row=row.record(MonarchEncounters.Event.APEX,id(16));
        assertEquals("Complete Authority earned.",row.objective(true));
        assertFalse(row.objective(false).contains("earned"));
    }
    @Test void rejectCorruptCopiedOrUnsupportedData(){
        for(var name:List.of("shadow","judgment","ghost"))assertThrows(IllegalArgumentException.class,()->start(name));
        var path=start("void").record(MonarchEncounters.Event.GATE,id(3));
        var original=path.save();
        for(var field:original.getAllKeys()){
            var bad=original.copy();bad.remove(field);assertThrows(IllegalArgumentException.class,()->MonarchEncounters.load(bad));
        }
        var bad=original.copy();bad.getCompound("gates").putUUID("1",id(3));
        assertThrows(IllegalArgumentException.class,()->MonarchEncounters.load(bad));
        assertEquals(path,MonarchEncounters.load(original));
    }
}
