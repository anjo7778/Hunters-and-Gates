package com.huntersandgates.monarch.input;

import com.huntersandgates.monarch.MonarchRoster;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.monarch.input.MonarchInputArbiter.Action.*;
import static com.huntersandgates.monarch.input.MonarchInputArbiter.Kind.*;

class MonarchControlProfilesTest {
    @Test void everyRosterIdentityHasExactlyOneNativeControlProfileAndShadowKeepsItsEmptyNativeFamily(){
        assertEquals(MonarchRoster.definitions().size(),MonarchControlProfile.all().size());
        assertEquals(9,MonarchControlProfile.all().stream().map(MonarchControlProfile::vessel).distinct().count());
        assertEquals(9,MonarchControlProfile.all().stream().map(MonarchControlProfile::family).distinct().count());
        for(var definition:MonarchRoster.definitions()){
            var profile=MonarchControlProfile.byId(definition.id()).orElseThrow();
            assertEquals(definition.nativeVesselId(),profile.vessel());
            assertEquals(profile,MonarchControlProfile.byFamily(profile.family()).orElseThrow());
            if(definition.id().equals("shadow")){
                assertEquals("",definition.familyId());assertEquals("shadow",profile.family());
                assertTrue(profile.options().stream().allMatch(o->o.owner()==MonarchControlProfile.Owner.NATIVE_JOB));
                assertFalse(profile.options().stream().anyMatch(o->o.key().startsWith("monarch_shadow_")));
            }else assertEquals(definition.familyId(),profile.family());
        }
        assertTrue(MonarchControlProfile.JUDGMENT.ranged());
        assertThrows(IllegalStateException.class,()->MonarchControlPreferences.defaults(MonarchControlProfile.JUDGMENT));
    }
    @Test void allSharedChoicesRoundTripWithStableAbilityIdentityAndNoEffectsOrProgression(){
        for(var profile:MonarchControlProfile.all())if(!profile.ranged()){
            var original=MonarchControlPreferences.defaults(profile);
            for(var field:MonarchControlProfile.Field.values())for(int index=0;index<profile.choices(field).size();index++){
                var edited=original.apply(field,index);
                assertEquals(index,edited.selected(field));assertEquals(0,edited.revision());
                assertEquals(edited,MonarchControlPreferences.decode(edited.encode()).orElseThrow());
                assertEquals(profile.choices(field).get(index),edited.option(field));
                assertEquals(1,edited.nextRevision().revision());assertEquals(0,original.revision());
                assertEquals(Set.of("schema","identity","revision","choices"),edited.encode().getAllKeys());
            }
        }
    }
    @Test void corruptFutureCrossIdentityAndNarrowedChoicesStayUnreadableWithoutChangingOriginalData(){
        var profile=MonarchControlProfile.byId("shadow").orElseThrow();
        var saved=MonarchControlPreferences.defaults(profile);
        for(String defect:List.of("schema","extra","wrong_type","identity","revision","missing","unknown","cross_identity","extra_choice")){
            var raw=saved.encode();
            switch(defect){
                case "schema"->raw.putInt("schema",2);
                case "extra"->raw.putBoolean("paid",true);
                case "wrong_type"->raw.getCompound("choices").putInt("primary",0);
                case "identity"->raw.putString("identity","new_monarch");
                case "revision"->raw.putInt("revision",0);
                case "missing"->raw.getCompound("choices").remove("primary");
                case "unknown"->raw.getCompound("choices").putString("primary","native_job:Unlearned Injected Skill");
                case "cross_identity"->raw.putString("identity","frost");
                case "extra_choice"->raw.getCompound("choices").putString("mana","free");
            }
            var original=raw.copy();assertTrue(MonarchControlPreferences.decode(raw).isEmpty(),defect);assertEquals(original,raw,defect);
        }
        for(long value:new long[]{-1,2,1L<<32,Long.MAX_VALUE})
            assertThrows(IllegalArgumentException.class,()->saved.apply(MonarchControlProfile.Field.PRIMARY,value));
        var exhausted=new MonarchControlPreferences(saved.identity(),Long.MAX_VALUE,saved.choices());
        assertThrows(IllegalStateException.class,exhausted::nextRevision);
        assertThrows(IllegalArgumentException.class,()->MonarchControlProfile.Field.fromWire(6));
    }
    @Test void perVesselCustodyRejectsMixedIdentityRecordsUnknownKeysAndFutureSchema(){
        var root=new CompoundTag();root.putInt("schema",1);var jobs=new CompoundTag();root.put("jobs",jobs);
        for(var profile:MonarchControlProfile.all())if(!profile.ranged())jobs.put(profile.vessel(),MonarchControlPreferences.defaults(profile).encode());
        var original=root.copy();assertTrue(MonarchControlPreferencesStore.valid(root));assertEquals(original,root);
        var mixed=root.copy();mixed.getCompound("jobs").put("sololeveling:ashborn",MonarchControlPreferences.defaults(MonarchControlProfile.byId("frost").orElseThrow()).encode());
        var mixedOriginal=mixed.copy();assertFalse(MonarchControlPreferencesStore.valid(mixed));assertEquals(mixedOriginal,mixed);
        var future=root.copy();future.putInt("schema",2);assertFalse(MonarchControlPreferencesStore.valid(future));
        var extra=root.copy();extra.getCompound("jobs").put("unknown:new_identity",new CompoundTag());assertFalse(MonarchControlPreferencesStore.valid(extra));
        var wrongType=root.copy();wrongType.getCompound("jobs").putString("sololeveling:ashborn","future");assertFalse(MonarchControlPreferencesStore.valid(wrongType));
    }
    @Test void wheelAndCleanupIntentsNeverBecomeACastOrCrossAnIdentity(){
        for(var profile:MonarchControlProfile.all())if(!profile.ranged()){
            var saved=MonarchControlPreferences.defaults(profile);
            for(var action:MonarchInputArbiter.Action.values())for(var kind:List.of(OPEN_WHEEL,SAVE_WHEEL,HOLD_END,HOLD_HEARTBEAT,CANCEL,BEGIN_PRECISION))
                assertTrue(profile.request(saved,new MonarchInputArbiter.Intent(action,kind,1)).isEmpty(),profile.id()+" "+action+" "+kind);
            assertEquals(saved.option(MonarchControlProfile.Field.PRIMARY),profile.request(saved,new MonarchInputArbiter.Intent(PRIMARY_CAST,HOLD_BEGIN,2)).orElseThrow());
            assertEquals(saved.option(MonarchControlProfile.Field.DEPLOYMENT),profile.request(saved,new MonarchInputArbiter.Intent(PERSISTENT,PRESS,3)).orElseThrow());
            assertTrue(MonarchControlProfile.JUDGMENT.request(saved,new MonarchInputArbiter.Intent(PRIMARY_CAST,HOLD_BEGIN,4)).isEmpty());
        }
        var shadow=MonarchControlProfile.byId("shadow").orElseThrow();var frost=MonarchControlProfile.byId("frost").orElseThrow();
        assertTrue(shadow.request(MonarchControlPreferences.defaults(frost),new MonarchInputArbiter.Intent(PRIMARY_CAST,HOLD_BEGIN,1)).isEmpty());
        var choice=shadow.request(MonarchControlPreferences.defaults(shadow),new MonarchInputArbiter.Intent(RECALL,DISMISS_ALL,1)).orElseThrow();
        assertEquals(MonarchControlProfile.Owner.NATIVE_JOB,choice.owner());assertEquals("Dismiss Shadows",choice.key());
        assertTrue(frost.request(MonarchControlPreferences.defaults(frost),new MonarchInputArbiter.Intent(RECALL,DISMISS_ALL,1)).isEmpty());
    }
}
