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
