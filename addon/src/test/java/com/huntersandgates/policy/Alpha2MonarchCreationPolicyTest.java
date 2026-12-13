package com.huntersandgates.policy;

import com.huntersandgates.monarch.MonarchRules;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class Alpha2MonarchCreationPolicyTest {
    @org.junit.jupiter.api.Test void independentEventsRemainBoundToOneWorldActorAndRegistration(){
        var policy=PowerPolicySavedData.newAlpha2Policy(PowerPolicy.defaults());
        var original=policy.save(new net.minecraft.nbt.CompoundTag(),null);
        var tag="independent_monarch_evidence_v1";
        assertFalse(original.contains(tag));
        policy.registerPath(OWNER,"void");
        var registration=policy.encounters(OWNER,"void").registration();
        var gate=new UUID(84,5);
        for(int i=0;i<2;i++)policy.recordEncounter(OWNER,"void",com.huntersandgates.monarch.MonarchEncounters.Event.GATE,gate);
        var saved=policy.save(new net.minecraft.nbt.CompoundTag(),null);
        var replay=PowerPolicySavedData.load(saved,null);
        assertTrue(replay.healthy());
        replay.registerPath(OWNER,"void");
        assertEquals(registration,replay.encounters(OWNER,"void").registration());
        assertEquals(java.util.List.of(gate),replay.encounters(OWNER,"void").gates());
        assertNull(replay.encounters(OWNER,"creation"));
        assertNull(replay.encounters(gate,"void"));
        var bad=saved.copy();
        bad.getCompound(tag).getCompound(OWNER+"/void").putUUID("owner",gate);
        var quarantined=PowerPolicySavedData.load(bad,null);
        assertFalse(quarantined.healthy());
        assertEquals(bad,quarantined.save(new net.minecraft.nbt.CompoundTag(),null));
        var plain=PowerPolicySavedData.load(original,null);
        assertTrue(plain.healthy());
        assertFalse(plain.save(new net.minecraft.nbt.CompoundTag(),null).contains(tag));
    }

    private static final Path WORLD=Path.of("controlled-alpha2-creation","world");
    private static final UUID OWNER=new UUID(71,22);
    @AfterEach void clearHandoff(){NewWorldPolicyHandoff.cancel();}

    @Test void onlyAuthenticatedFreshAbsentPolicyUsesRecommendedMonarchDefaults(){
        for(boolean fresh:new boolean[]{false,true})for(boolean authenticated:new boolean[]{false,true}){
            var state=PowerPolicySavedData.newWorldPolicy(fresh,authenticated,Optional.empty());
            boolean active=fresh&&authenticated;
            assertEquals(active?MonarchRules.recommended():MonarchRules.legacy(),state.policy().monarchs());
            assertEquals(active?1:0,state.sharedProgressionVersion());
            assertEquals(active?1:0,state.sansRangedVersion());
            assertEquals(!fresh,state.legacyUniqueBlocked());
            assertEquals(PowerPolicy.defaults().families(),state.policy().families());
            assertEquals(PowerPolicy.defaults().playerPools(),state.policy().playerPools());
            assertEquals(PowerPolicy.defaults().npcPools(),state.policy().npcPools());
            assertTrue(state.ownership().snapshot().isEmpty());
            assertTrue(state.authority().progress().isEmpty());
            assertTrue(state.authority().fragments().isEmpty());
        }
    }

    @Test void exactCreationHandoffPreservesExplicitLegacyAndCustomRestrictions(){
        var defaults=PowerPolicy.defaults();
        var families=new LinkedHashMap<>(defaults.families());
        var previous=families.get("destruction");
        families.put("destruction",new PowerPolicy.FamilyRule(PowerPolicy.Availability.DISABLED,
                previous.rarity(),0,0,false,false,previous.npcMastery()));
        var restricted=new PowerPolicy(families,defaults.playerPools(),defaults.npcPools(),defaults.npcMastery(),
                defaults.playerStart(),new MonarchRules(MonarchRules.Mode.UNIQUE,false,0));
        for(var selected:new PowerPolicy[]{defaults,restricted}){
            NewWorldPolicyHandoff.stage(WORLD,OWNER,selected);
            var actual=PowerPolicySavedData.newWorldPolicy(true,true,NewWorldPolicyHandoff.consume(WORLD,OWNER));
            assertEquals(selected,actual.policy());
            assertEquals(1,actual.sansRangedVersion());
            assertTrue(NewWorldPolicyHandoff.consume(WORLD,OWNER).isEmpty());
            var saved=actual.save(new CompoundTag(),null);
            assertEquals(saved,PowerPolicySavedData.load(saved.copy(),null).save(new CompoundTag(),null));
        }
    }

    @Test void oldSavedPolicyAndUnknownExtensionsNeverReceiveCreationDefaults(){
        var original=new PowerPolicySavedData(PowerPolicy.defaults(),true).save(new CompoundTag(),null);
        original.putString("unrelated_native_extension","preserve original");
        var loaded=PowerPolicySavedData.load(original.copy(),null);
        assertEquals(MonarchRules.legacy(),loaded.policy().monarchs());
        assertEquals(0,loaded.sharedProgressionVersion());
        assertEquals(0,loaded.sansRangedVersion());
        assertEquals(original,loaded.save(new CompoundTag(),null));
        original.putInt("schema",999);
        var quarantined=PowerPolicySavedData.load(original.copy(),null);
        assertFalse(quarantined.healthy());
        assertEquals(original,quarantined.save(new CompoundTag(),null));
    }

    @Test void anOldWorldCannotConsumeAStagedCreationChoiceAsNewDefaults(){
        var selected=PowerPolicy.defaults().withMonarchs(MonarchRules.recommended());
        NewWorldPolicyHandoff.stage(WORLD,OWNER,selected);
        var old=PowerPolicySavedData.newWorldPolicy(false,true,NewWorldPolicyHandoff.consume(WORLD,OWNER));
        assertEquals(PowerPolicy.defaults(),old.policy());
        assertEquals(0,old.sharedProgressionVersion());
        assertEquals(0,old.sansRangedVersion());
        assertTrue(old.legacyUniqueBlocked());
    }
}
