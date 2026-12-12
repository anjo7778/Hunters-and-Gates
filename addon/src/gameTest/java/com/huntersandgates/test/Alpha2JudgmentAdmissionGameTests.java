package com.huntersandgates.test;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.JudgmentSelectionFixture;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentStoreTestAccess;
import com.huntersandgates.families.sans.ranged.RangedJobTrial;
import com.huntersandgates.monarch.*;
import com.huntersandgates.policy.PowerPolicySavedData;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.release.Alpha1Policy;
import com.huntersandgates.release.Alpha1Profile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;

/** Native admission component only. Quest/certificate starting records below
 * are explicitly synthetic; no combat campaign, real Alpha2 preflight or
 * later Authority/God qualification is inferred from this fixture. The actual
 * configured release profile is observed, never replaced while the server runs. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class Alpha2JudgmentAdmissionGameTests {
    /** Synthetic version-boundary component. Both branches execute regardless
     * of the runner's release profile. The original SavedData object is retained
     * and its metadata/quarantine fields are restored synchronously before the
     * server can tick or save. This is not installed-profile or earned-campaign evidence. */
    @GameTest(template="formation_arena",batch="alpha2_judgment_adoption_certificate",setupTicks=4,timeoutTicks=100)
    public static void adoptedWorldCannotUseLegacyOrCopiedCertificateForANewNativeJob(GameTestHelper helper) throws Exception {
        var server=helper.getLevel().getServer();
        helper.assertTrue(server.isSameThread()&&PowerPolicyServer.healthy(server),"Original healthy native world-power owner");
        var dataMethod=PowerPolicyServer.class.getDeclaredMethod("data",net.minecraft.server.MinecraftServer.class);
        dataMethod.setAccessible(true);
        var owner=(PowerPolicySavedData)dataMethod.invoke(null,server);
        var sharedField=PowerPolicySavedData.class.getDeclaredField("sharedProgressionVersion");
        var rangedField=PowerPolicySavedData.class.getDeclaredField("sansRangedVersion");
        var quarantineField=PowerPolicySavedData.class.getDeclaredField("quarantined");
        sharedField.setAccessible(true);rangedField.setAccessible(true);quarantineField.setAccessible(true);
        int originalShared=sharedField.getInt(owner),originalRanged=rangedField.getInt(owner);
        Object originalQuarantine=quarantineField.get(owner);
        try(var fixture=TestHunters.unawakened(helper)){
            fixture.observeNativePresences();var player=fixture.player;
            player.setGameMode(GameType.SURVIVAL);GameType.SURVIVAL.updatePlayerAbilities(player.getAbilities());
            player.onUpdateAbilities();
            helper.assertTrue(HunterClassRegistry.assign(player,HunterClassRegistry.FIGHTER),"Actual native ordinary class supplies the fixture's class prerequisite");
            int required=Math.max(40,player.level().getGameRules().getInt(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL));
            fixture.state().Player=true;fixture.state().Level=required;fixture.state().prevLevel=required;
            fixture.state().jobtimer=JobChangeQuestManager.STATE_SELECTION;
            fixture.state().jobadvpoint=JobChangeQuestManager.requiredPoints(player);
            JudgmentSelectionFixture.certify(player);
            var originalPolicy=owner.save(new CompoundTag(),server.registryAccess()).copy();
            var claims=VesselClaimSavedData.get(server.overworld());
            var originalClaims=claims.save(new CompoundTag(),server.registryAccess()).copy();
            String certificate=player.getData(JudgmentStoreTestAccess.state().get());
            double level=fixture.state().Level,mana=HunterMana.current(player);
            try{
                sharedField.setInt(owner,0);rangedField.setInt(owner,0);
                helper.assertTrue(!RangedJobTrial.adopted(player)&&JudgmentTrialStore.canRequestNativeJob(player),
                        "Unadopted original admission still accepts its explicitly supplied owned legacy certificate");
                sharedField.setInt(owner,1);rangedField.setInt(owner,1);
                helper.assertTrue(PowerPolicyServer.sharedProgressionVersion(server)==1
                                &&PowerPolicyServer.sansRangedVersion(server)==1&&RangedJobTrial.adopted(player),
                        "The rejection branch really reads version1 from the same native world-power owner");
                helper.assertTrue(!RangedJobTrial.certified(player)&&!JudgmentTrialStore.canRequestNativeJob(player)
                                &&!JudgmentVesselClaim.ready(player),
                        "An owned legacy certificate cannot substitute for the actual returned six-chamber ranged journal");
                player.setData(JudgmentStoreTestAccess.state().get(),new JudgmentTrialProgress(UUID.randomUUID(),1,null,0).encode());
                helper.assertTrue(JudgmentTrialStore.read(player).isEmpty()&&!JudgmentTrialStore.canRequestNativeJob(player)
                                &&!JudgmentVesselClaim.ready(player),
                        "A copied other-owner legacy certificate also cannot admit an adopted candidate");
                player.setData(JudgmentStoreTestAccess.state().get(),certificate);
                rangedField.setInt(owner,2);
                helper.assertTrue(PowerPolicyServer.healthy(server)&&PowerPolicyServer.sansRangedVersion(server)==2
                                &&!JudgmentTrialStore.canRequestNativeJob(player)&&!JudgmentVesselClaim.ready(player),
                        "An unsupported ranged version never falls back to a valid legacy certificate");
                sharedField.setInt(owner,0);rangedField.setInt(owner,0);
                helper.assertTrue(JudgmentTrialStore.canRequestNativeJob(player),
                        "The unchanged owned legacy certificate is valid immediately before controlled quarantine");
                var unreadableFixture=new CompoundTag();unreadableFixture.putString("controlled_test","quarantined_world_power_record");
                quarantineField.set(owner,unreadableFixture);
                helper.assertTrue(!PowerPolicyServer.healthy(server)&&!RangedJobTrial.adopted(player)&&!JudgmentTrialStore.canRequestNativeJob(player)
                                &&!JudgmentVesselClaim.ready(player),
                        "A quarantined native world-power owner cannot reinterpret a valid legacy certificate as permission");
                quarantineField.set(owner,originalQuarantine);
                sharedField.setInt(owner,1);rangedField.setInt(owner,1);
                JobChangeQuestManager.selectVessel(player,Vessel.Kind.MONARCH.legacyType(),JudgmentNativeAccess.SOUL_WARDEN.toString());
                helper.assertTrue(VesselRegistry.of(player).isEmpty()&&fixture.state().JOB==0
                                &&!JobChangeQuestManager.isFinished(player)&&JobChangeQuestManager.isSelectionPending(player)
                                &&originalClaims.equals(claims.save(new CompoundTag(),server.registryAccess())),
                        "Actual original selection rejects the legacy certificate without granting or stealing a native claim");
                helper.assertTrue(fixture.state().Level==level&&HunterMana.current(player)==mana
                                &&certificate.equals(player.getData(JudgmentStoreTestAccess.state().get()))
                                &&!SansQualification.trueAuthority(player)&&!SansQualification.godQualified(player),
                        "Version admission and rejection award no level, refill, replacement certificate or later qualification");
            }finally{
                quarantineField.set(owner,originalQuarantine);
                sharedField.setInt(owner,originalShared);rangedField.setInt(owner,originalRanged);
            }
            helper.assertTrue(dataMethod.invoke(null,server)==owner
                            &&originalPolicy.equals(owner.save(new CompoundTag(),server.registryAccess()))
                            &&originalClaims.equals(claims.save(new CompoundTag(),server.registryAccess())),
                    "Controlled version fixture restores the complete original owner record and native claims");
        }finally{
            quarantineField.set(owner,originalQuarantine);
            sharedField.setInt(owner,originalShared);rangedField.setInt(owner,originalRanged);
        }
        helper.succeed();
    }

    @GameTest(template="formation_arena",batch="alpha2_judgment_admission_owner",setupTicks=4,timeoutTicks=100)
    public static void releaseScopeStillRequiresTheOriginalJudgmentClassTrialAndClaim(GameTestHelper helper){
        var server=helper.getLevel().getServer();var previousPolicy=PowerPolicyServer.policy(server);
        var claims=VesselClaimSavedData.get(server.overworld());var foreign=UUID.randomUUID();
        var vessel=JudgmentNativeAccess.definition();String identity=vessel.id().toString(),key="vessel:"+identity;
        var originalClaims=claims.save(new CompoundTag(),helper.getLevel().registryAccess()).copy();
        helper.assertTrue(Alpha1Policy.permitsNewAdvancement(Alpha1Policy.MONARCHS,"judgment")
                        &&!Alpha1Policy.permitsNewAdvancement(Alpha1Policy.AWAKENING,"judgment"),
                "The exact Alpha2 release scope adds Judgment while Alpha1 still excludes it");
        try(var fixture=TestHunters.unawakened(helper)){
            fixture.observeNativePresences();var player=fixture.player;
            player.setGameMode(GameType.SURVIVAL);player.getAbilities().instabuild=false;player.getAbilities().invulnerable=false;
            try{
                PowerPolicyServer.update(server,PowerPolicyServer.revision(server),previousPolicy.withMonarchs(
                        new MonarchRules(MonarchRules.Mode.UNIQUE,false,1_000)));
                int required=Math.max(40,player.level().getGameRules().getInt(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL));
                fixture.state().Player=true;fixture.state().Level=required;fixture.state().prevLevel=required;
                fixture.state().jobtimer=JobChangeQuestManager.STATE_SELECTION;
                fixture.state().jobadvpoint=JobChangeQuestManager.requiredPoints(player);
                JudgmentSelectionFixture.certify(player);
                helper.assertTrue(HunterClassAccess.role(player).isEmpty()&&!JudgmentVesselClaim.ready(player),
                        "A supplied certificate and native selection history cannot manufacture a native Hunter class");
                helper.assertTrue(HunterClassRegistry.assign(player,HunterClassRegistry.FIGHTER),"Original native class owner assigns the fixture's ordinary class");
                helper.assertTrue(HunterClassAccess.role(player).isPresent(),"The native class is genuinely observable");
                fixture.state().Player=false;
                helper.assertTrue(!JudgmentVesselClaim.ready(player),"Release scope cannot supply native System status");
                fixture.state().Player=true;fixture.state().Level=required-1;
                helper.assertTrue(!JudgmentVesselClaim.ready(player),"The unchanged native Judgment level requirement still applies");
                fixture.state().Level=required;fixture.state().jobadvpoint=JobChangeQuestManager.requiredPoints(player)-1;
                helper.assertTrue(!JudgmentVesselClaim.ready(player),"A certificate cannot replace original native advancement points");
                fixture.state().jobadvpoint=JobChangeQuestManager.requiredPoints(player);
                player.setData(JudgmentStoreTestAccess.state().get(),JudgmentTrialProgress.initial(player.getUUID()).encode());
                helper.assertTrue(!JudgmentVesselClaim.ready(player),"Native Job eligibility alone cannot replace the completed Judgment trial");
                player.setData(JudgmentStoreTestAccess.state().get(),new JudgmentTrialProgress(UUID.randomUUID(),1,null,0).encode());
                helper.assertTrue(!JudgmentVesselClaim.ready(player),"A copied other-owner certificate cannot authorize this actor");
                JudgmentSelectionFixture.certify(player);
                helper.assertTrue(!VesselRegistry.assign(player,vessel),"Even complete synthetic prerequisites cannot bypass the one-use native selection owner");
                if(Alpha1Profile.enabled()){
                    helper.assertTrue(!HunterAdvancements.permitsNewVessel(vessel)&&!JudgmentVesselClaim.ready(player),
                            "The actual Alpha1 profile still refuses a certified new Judgment acquisition");
                    JobChangeQuestManager.selectVessel(player,Vessel.Kind.MONARCH.legacyType(),identity);
                    helper.assertTrue(VesselRegistry.of(player).isEmpty()&&fixture.state().JOB==0
                                    &&originalClaims.equals(claims.save(new CompoundTag(),player.registryAccess())),
                            "Actual Alpha1 release refusal preserves job and complete native claim ledger");
                }else if(RangedJobTrial.adopted(player)){
                    helper.assertTrue(HunterAdvancements.permitsNewVessel(vessel)
                                    &&!RangedJobTrial.certified(player)&&!JudgmentTrialStore.canRequestNativeJob(player)
                                    &&!JudgmentVesselClaim.ready(player),
                            "Adopted profile scope cannot replace the actual returned ranged journal with a legacy certificate tag");
                    JobChangeQuestManager.selectVessel(player,Vessel.Kind.MONARCH.legacyType(),identity);
                    helper.assertTrue(VesselRegistry.of(player).isEmpty()&&fixture.state().JOB==0
                                    &&originalClaims.equals(claims.save(new CompoundTag(),player.registryAccess()))
                                    &&!SansQualification.trueAuthority(player)&&!SansQualification.godQualified(player),
                            "Fresh adopted admission remains closed without genuine six-chamber proof and changes no native claim or later award");
                }else{
                    helper.assertTrue(HunterAdvancements.permitsNewVessel(vessel)&&JudgmentVesselClaim.ready(player),
                            "Unadopted legacy native-owner component accepts its explicitly supplied original certificate; this is not Alpha2 campaign evidence");
                    player.getPersistentData().putBoolean("slr_command_vessel_selection_authorized",true);
                    JobChangeQuestManager.selectVessel(player,Vessel.Kind.MONARCH.legacyType(),identity);
                    player.getPersistentData().remove("slr_command_vessel_selection_authorized");
                    JobChangeQuestManager.selectVessel(player,"ruler",identity);
                    helper.assertTrue(VesselRegistry.of(player).isEmpty()&&fixture.state().JOB==0
                                    &&originalClaims.equals(claims.save(new CompoundTag(),player.registryAccess())),
                            "Operator-opened or wrong-category requests cannot create a native identity or claim");
                    claims.tryClaim(key,foreign,0);
                    JobChangeQuestManager.selectVessel(player,Vessel.Kind.MONARCH.legacyType(),identity);
                    helper.assertTrue(VesselRegistry.of(player).isEmpty()&&MonarchNativeAccess.holdsClaim(server,foreign,key)
                                    &&!MonarchNativeAccess.hasAnyClaim(server,player.getUUID()),
                            "An occupied unique native claim is neither stolen nor replaced");
                    claims.release(foreign);
                    double level=fixture.state().Level,mana=HunterMana.current(player);String skills=fixture.state().abilities;
                    JobChangeQuestManager.selectVessel(player,Vessel.Kind.MONARCH.legacyType(),identity);
                    helper.assertTrue(VesselRegistry.of(player).orElse(null)==vessel&&JobChangeQuestManager.isFinished(player)
                                    &&!JobChangeQuestManager.isSelectionPending(player)&&MonarchNativeAccess.holdsClaim(server,player.getUUID(),key),
                            "Only the actual original selection commits stable native identity, quest finish and its own claim");
                    helper.assertTrue(fixture.state().Level==level&&HunterMana.current(player)==mana
                                    &&java.util.Objects.equals(fixture.state().abilities,skills),
                            "Release admission supplies no levels, refill or unrelated native skill awards");
                    helper.assertTrue(!SansQualification.trueAuthority(player)&&!SansQualification.godQualified(player),
                            "The native Job and release allowlist cannot manufacture Last Judgment Authority or God qualification");
                    var committed=claims.save(new CompoundTag(),player.registryAccess()).copy();
                    JobChangeQuestManager.selectVessel(player,Vessel.Kind.MONARCH.legacyType(),identity);
                    helper.assertTrue(committed.equals(claims.save(new CompoundTag(),player.registryAccess()))
                                    &&VesselRegistry.of(player).orElse(null)==vessel,
                            "Replayed selection keeps the same single original native owner");
                }
            }finally{claims.release(player.getUUID());claims.release(foreign);}
        }finally{
            PowerPolicyServer.update(server,PowerPolicyServer.revision(server),previousPolicy);
        }
        helper.assertTrue(originalClaims.equals(claims.save(new CompoundTag(),helper.getLevel().registryAccess())),
                "The scoped component fixture leaves the original native claim ledger intact");
        helper.succeed();
    }
}
