package com.huntersandgates.test;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.families.sans.SansQualification;
import com.huntersandgates.monarch.MonarchNativeAccess;
import com.huntersandgates.monarch.MonarchRoster;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.policy.PowerPolicySavedData;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.release.Alpha1Profile;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.solocraft.api.HunterMana;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;
import net.solocraft.util.VesselManager;

/** Runs only in the explicit new Alpha 2 startup fixture. All character/quest
 * starting records here are controlled components. The process must really
 * freeze the configured profile; no activeProfile or allowlist replacement. */
@GameTestHolder("huntersgates")
public final class Alpha2ConfiguredMonarchAdmissionGameTests {
    public static final String PROPERTY="huntersgates.alpha2MonarchAdmissionTests";
    private static final Set<String> CLOSED=Set.of("destruction","frost","evolution","iron_body","plague","creation","void");
    @GameTestGenerator public static Collection<TestFunction> configuredProfileOnly(){
        if(!Boolean.getBoolean(PROPERTY))return List.of();
        return List.of(
                new TestFunction("alpha2_monarch_profile","huntersgates:alpha2_monarch_fresh_profile_and_saved_default","huntersgates:formation_arena",100,4,true,
                        Alpha2ConfiguredMonarchAdmissionGameTests::freshProfile),
                new TestFunction("alpha2_monarch_closed_routes","huntersgates:alpha2_monarch_seven_routes_remain_closed","huntersgates:formation_arena",100,4,true,
                        Alpha2ConfiguredMonarchAdmissionGameTests::closedRoutes),
                new TestFunction("alpha2_monarch_existing_owners","huntersgates:alpha2_monarch_existing_native_owner_wiring","huntersgates:formation_arena",100,4,true,
                        Alpha2ConfiguredMonarchAdmissionGameTests::existingOwners),
                new TestFunction("alpha2_shadow_first_job","huntersgates:alpha2_shadow_original_first_job_preserved","huntersgates:formation_arena",100,4,true,
                        Alpha2ConfiguredMonarchAdmissionGameTests::shadow));
    }
    private static void configured(GameTestHelper helper){
        var server=helper.getLevel().getServer();
        helper.assertTrue(Boolean.getBoolean(PROPERTY)&&Alpha1Profile.monarchsDevelopment()&&!Alpha1Profile.enabled()
                        &&Alpha1Profile.newMonarchsWorld()&&PowerPolicyServer.healthy(server)
                        &&PowerPolicyServer.sharedProgressionVersion(server)==1&&PowerPolicyServer.sansRangedVersion(server)==1,
                "A genuinely new configured Alpha 2 startup and its actual original policy owner are required");
        helper.assertTrue(helper.getLevel().getSeed()==9L&&helper.getLevel().getChunkSource().getGenerator().getClass()
                        ==net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator.class,
                "The configured native fixture uses the original normal seed9 world and all real settlement admission checks");
    }
    private static void freshProfile(GameTestHelper helper){
        configured(helper);var server=helper.getLevel().getServer();
        helper.assertTrue(PowerPolicyServer.policy(server).monarchs().equals(MonarchRules.recommended()),
                "Only authenticated absent-file new Alpha 2 creation selects the revised default");
        helper.assertTrue(CLOSED.stream().noneMatch(Alpha1Profile::permitsNewAdvancement)
                        &&MonarchRoster.definitions().stream().noneMatch(entry->Alpha1Profile.permitsNewNpcAdvancement(entry.id())),
                "Default mode activation is not release admission or an NPC ascension award");
        helper.assertTrue(PowerPolicyServer.authorityLedger(server).progress().isEmpty()
                        &&PowerPolicyServer.authorityLedger(server).fragments().isEmpty(),
                "Fresh mode selects no Authority progress or physical fragment");
        helper.assertTrue(PowerPolicyServer.checkpointAuthority(server),"The original native policy owner completes its own durable checkpoint");
        try{
            var path=server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(PowerPolicySavedData.NAME+".dat");
            var raw=NbtIo.readCompressed(path,NbtAccounter.create(64L*1024*1024)).getCompound("data");
            var loaded=PowerPolicySavedData.load(raw.copy(),server.registryAccess());
            helper.assertTrue(loaded.healthy()&&loaded.sharedProgressionVersion()==1&&loaded.sansRangedVersion()==1
                            &&loaded.policy().equals(PowerPolicyServer.policy(server))
                            &&raw.equals(loaded.save(new CompoundTag(),server.registryAccess())),
                    "Actual native saved default/metadata reload exactly without creating later awards");
        }catch(java.io.IOException failure){throw new AssertionError("Original native saved policy could not be observed",failure);}
        com.mojang.logging.LogUtils.getLogger().info(
                "HG_ALPHA2_MONARCH_ADMISSION_PROFILE alpha2={} fresh={} shared={} ranged={} mode={}",
                Alpha1Profile.monarchsDevelopment(),Alpha1Profile.newMonarchsWorld(),PowerPolicyServer.sharedProgressionVersion(server),
                PowerPolicyServer.sansRangedVersion(server),PowerPolicyServer.policy(server).monarchs().mode().name());
        helper.succeed();
    }
    private static void closedRoutes(GameTestHelper helper){
        configured(helper);var before=Alpha2NativeMonarchClaimsGameTests.claims(helper);
        for(var entry:MonarchRoster.definitions())if(CLOSED.contains(entry.id()))try(var fixture=TestHunters.unawakened(helper)){
            Alpha2NativeMonarchClaimsGameTests.prepare(helper,fixture);var player=fixture.player;
            var vessel=MonarchNativeAccess.vessel(entry).orElseThrow();
            helper.assertTrue(!HunterAdvancements.permitsNewVessel(vessel),"The exact new native identity remains outside released scope: "+entry.id());
            var nativeBefore=fixture.state().serializeNBT(player.registryAccess()).copy();
            JobChangeQuestManager.selectVessel(player,vessel.kind().legacyType(),VesselRegistry.storedIdentity(vessel));
            helper.assertTrue(!VesselRegistry.assign(player,vessel),"Direct Registry assignment cannot open closed release scope: "+entry.id());
            if(vessel.hasLegacyJobId()){
                var definition=VesselManager.definitionForJob(vessel.legacyJobId());
                for(boolean enforce:new boolean[]{false,true})for(boolean grant:new boolean[]{false,true})
                    helper.assertTrue(VesselManager.assignPlayer(player,definition,enforce,grant)==VesselManager.AssignmentResult.INVALID,
                            "No public built-in flag combination opens closed acquisition: "+entry.id());
            }
            Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,nativeBefore,before,
                    "Configured closed release selection preserves the whole original character and claims: "+entry.id());
            helper.assertTrue(!SansQualification.trueAuthority(player)&&!SansQualification.godQualified(player),
                    "Closed acquisition creates no later Authority/God award");
        }
        helper.assertTrue(before.equals(Alpha2NativeMonarchClaimsGameTests.claims(helper)),"All seven configured refusals leave the original native ledger intact");
        helper.succeed();
    }
    private static void existingOwners(GameTestHelper helper){
        configured(helper);var before=Alpha2NativeMonarchClaimsGameTests.claims(helper);
        for(String identity:Alpha2NativeMonarchClaimsGameTests.BUILT_INS)try(var fixture=TestHunters.unawakened(helper)){
            Alpha2NativeMonarchClaimsGameTests.prepare(helper,fixture);var player=fixture.player;
            var definition=Alpha2NativeMonarchClaimsGameTests.definition(identity);var ledger=VesselClaimSavedData.get(player.serverLevel());
            var foreign=UUID.randomUUID();
            try{
                // Explicit historical native-owner fixture. This is not a new
                // acquisition, quest victory or a release allowlist bypass.
                fixture.state().JOB=definition.jobId();fixture.state().vesselIdentity=definition.identity();fixture.state().vesselType=definition.type();
                JobChangeQuestManager.finish(player);ledger.claimExisting(definition.key(),player.getUUID());
                net.solocraft.util.VesselProgressionManager.reconcileEntitlements(player);
                helper.assertTrue(!SansQualification.trueAuthority(player)&&!SansQualification.godQualified(player),
                        "The original historical-owner skill projection does not create addon Authority or God qualification");
                helper.assertTrue(HunterAdvancements.permitsAssignment(player,VesselRegistry.of(player).orElseThrow()),
                        "Existing-holder scope permits this exact saved identity before the new lower guard is tested");
                var nativeBefore=fixture.state().serializeNBT(player.registryAccess()).copy();var claimed=Alpha2NativeMonarchClaimsGameTests.claims(helper);
                for(boolean enforce:new boolean[]{false,true})for(boolean grant:new boolean[]{false,true})
                    helper.assertTrue(VesselManager.assignPlayer(player,definition,enforce,grant)==VesselManager.AssignmentResult.INVALID,
                            "A saved identity cannot turn a direct public assignment into lifecycle authorization");
                helper.assertTrue(!VesselRegistry.assign(player,VesselRegistry.byStoredIdentity(identity).orElseThrow()),
                        "Actual Alpha 2 Registry guard is reached for an identity accepted by existing-holder release scope");
                Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,nativeBefore,claimed,"Direct existing-holder calls cannot rewrite the native record");
                VesselManager.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player));
                VesselManager.onPlayerRespawn(new PlayerEvent.PlayerRespawnEvent(player,false));
                Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,nativeBefore,claimed,
                        "Actual configured-profile login/respawn enters its exact original restoration owner: "+identity);
                for(int variant=0;variant<6;variant++){
                    fixture.state().deserializeNBT(player.registryAccess(),nativeBefore.copy());
                    if(variant==0)fixture.state().JOB=definition.jobId()+.25;
                    if(variant==1)fixture.state().JOB=Double.NaN;
                    if(variant==2)fixture.state().vesselIdentity="unknown_saved_identity";
                    if(variant==3)fixture.state().vesselType="ruler";
                    if(variant==4){fixture.state().vesselIdentity="unknown_saved_identity";fixture.state().JOB=Double.NaN;}
                    if(variant==5){fixture.state().vesselIdentity="";fixture.state().vesselType="";fixture.state().JOB=0;}
                    var malformed=fixture.state().serializeNBT(player.registryAccess()).copy();
                    VesselManager.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player));
                    Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,malformed,claimed,
                            "Configured native lifecycle preserves ambiguous records without normalizing ownership");
                }
                fixture.state().deserializeNBT(player.registryAccess(),nativeBefore.copy());ledger.release(player.getUUID());
                helper.assertTrue(ledger.tryClaim(definition.key(),foreign,0),"Explicit other native owner fixture");
                var foreignClaims=Alpha2NativeMonarchClaimsGameTests.claims(helper);
                VesselManager.onPlayerRespawn(new PlayerEvent.PlayerRespawnEvent(player,false));
                Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,nativeBefore,foreignClaims,
                        "Actual lifecycle cannot reconstruct an absent claim or steal a foreign one");
            }finally{ledger.release(player.getUUID());ledger.release(foreign);}
        }
        helper.assertTrue(before.equals(Alpha2NativeMonarchClaimsGameTests.claims(helper)),"Configured historical fixtures restore original native claims");helper.succeed();
    }
    private static void shadow(GameTestHelper helper){
        configured(helper);var server=helper.getLevel().getServer();var before=Alpha2NativeMonarchClaimsGameTests.claims(helper);
        var rules=helper.getLevel().getGameRules();int oldLevel=rules.getInt(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL);
        try(var fixture=TestHunters.unawakened(helper)){
            Alpha2NativeMonarchClaimsGameTests.prepare(helper,fixture);var player=fixture.player;
            rules.getRule(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL).set(40,server);
            fixture.state().Level=40;fixture.state().prevLevel=40;
            fixture.state().jobadvpoint=JobChangeQuestManager.requiredPoints(player);
            var ordinaryClass=HunterClassAccess.role(player);double mana=HunterMana.current(player);
            var definition=VesselManager.definition("ruler","ashborn");var ledger=VesselClaimSavedData.get(player.serverLevel());
            try{
                JobChangeQuestManager.selectVessel(player,"ruler","ashborn");
                helper.assertTrue(VesselRegistry.of(player).map(v->v.id().toString().equals("sololeveling:ashborn")).orElse(false)
                                &&MonarchNativeAccess.holdsClaim(server,player.getUUID(),definition.key())
                                &&fixture.state().Level==40&&fixture.state().jobtimer==JobChangeQuestManager.STATE_SHADOW_PRESENTATION
                                &&HunterClassAccess.role(player).equals(ordinaryClass)&&HunterMana.current(player)==mana,
                        "Shadow keeps the native configured first-Job level, ruler claim and original special presentation path");
            }finally{ledger.release(player.getUUID());}
        }finally{rules.getRule(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL).set(oldLevel,server);}
        helper.assertTrue(before.equals(Alpha2NativeMonarchClaimsGameTests.claims(helper)),"Original Shadow fixture leaves the native claim ledger intact");helper.succeed();
    }
}
