package com.huntersandgates.test;

import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.families.sans.SansQualification;
import com.huntersandgates.monarch.MonarchNativeAccess;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.release.Alpha1Profile;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.solocraft.api.HunterMana;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;
import net.solocraft.util.VesselManager;

/** Controlled interruption of a native Shadow presentation. Leaves the
 * original admission regression and all other selection tests independent.
 * A successful reload does not certify the Igris campaign. */
@GameTestHolder("huntersgates")
public final class Alpha21ShadowRejoinGameTests {
    private static final String PROPERTY=Alpha2ConfiguredMonarchAdmissionGameTests.PROPERTY;
    @GameTestGenerator public static Collection<TestFunction> presentation() {
        if(!Boolean.getBoolean(PROPERTY))return List.of();
        return List.of(new TestFunction("alpha21_shadow_rejoin","huntersgates:alpha21_shadow_rejoin",
                "huntersgates:formation_arena",100,4,true,Alpha21ShadowRejoinGameTests::shadow));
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
            var uuid=player.getUUID();
            var file=server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(uuid+".dat");
            helper.assertTrue(java.nio.file.Files.notExists(file)&&ledger.count(definition.key())==0,
                    "Start with a new native owner and an available Shadow claim");
            try{
                JobChangeQuestManager.selectVessel(player,"ruler","ashborn");
                helper.assertTrue(VesselRegistry.of(player).map(v->v.id().toString().equals("sololeveling:ashborn")).orElse(false)
                                &&MonarchNativeAccess.holdsClaim(server,player.getUUID(),definition.key())
                                &&fixture.state().Level==40&&fixture.state().jobtimer==JobChangeQuestManager.STATE_SHADOW_PRESENTATION
                                &&HunterClassAccess.role(player).equals(ordinaryClass)&&HunterMana.current(player)==mana,
                        "Shadow keeps the native configured first-Job level, ruler claim and original special presentation path");
                // Save while the native presentation is still pending. No
                // completion callback, second grant or assignment on reload.
                var claims=Alpha2NativeMonarchClaimsGameTests.claims(helper);
                var owner=VesselRegistry.of(player).orElseThrow();
                var raw=fixture.state().Plist;
                var expected=fixture.state().serializeNBT(player.registryAccess()).copy();
                net.solocraft.procedures.ClassProgressionHelper.reconcileAliases(player);
                var normalized=fixture.state().Plist;
                helper.assertTrue(normalized.equals(raw)||(!raw.startsWith(".")&&normalized.equals("."+raw)),
                        "Native class sentinel must preserve all learned skills in order");
                expected.putString("Plist",normalized);
                Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,expected,claims,
                        "Only the class sentinel can change before saving Shadow");
                // The native capacity owner runs on a staggered 40-tick
                // cadence. A same-tick logout can otherwise snapshot the
                // unselected 10 slots. Reconcile on the first body only.
                var initial=fixture.state().shadowstorage;
                helper.assertTrue(initial==10||initial==20,"Known fresh or reconciled native capacity");
                net.solocraft.procedures.ShadowStorageTiersProcedure.execute(player);
                helper.assertTrue(fixture.state().shadowstorage==20&&fixture.state().shadowstorageusage==0,
                        "Actual level 40 capacity without any stored army");
                var reconciled=expected.copy();
                reconciled.putDouble("shadowstorage",20); // comparison only
                Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,reconciled,claims,
                        "Only the pinned Shadow tier may change during capacity reconciliation");
                var snapshot=fixture.state().serializeNBT(player.registryAccess()).copy();
                fixture.close();
                helper.assertTrue(player.isRemoved()&&server.getPlayerList().getPlayer(uuid)==null
                                &&java.nio.file.Files.isRegularFile(file)&&java.nio.file.Files.size(file)>0
                                &&java.nio.file.Files.size(file)<=16*1024*1024,
                        "The original player must fully detach and save before the next login");
                var digest=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                        .digest(java.nio.file.Files.readAllBytes(file)));
                try(var second=TestHunters.reopenIdentity(helper,player.getGameProfile())){
                    var live=second.player;
                    helper.assertTrue(live!=player&&live.getUUID().equals(uuid)&&VesselRegistry.of(live).isEmpty(),
                            "Fresh body with original profile starts without a copied job");
                    second.observeNativePresences();
                    Alpha2NativeMonarchClaimsGameTests.unchanged(helper,live,snapshot,claims,
                            "Native Shadow presentation must survive disk login");
                    helper.assertTrue(server.getPlayerList().getPlayer(uuid)==live
                                    &&live.gameMode.getGameModeForPlayer()==net.minecraft.world.level.GameType.SURVIVAL
                                    &&HunterClassAccess.role(live).equals(ordinaryClass)&&HunterMana.current(live)==mana
                                    &&VesselRegistry.of(live).orElse(null)==owner&&ledger.count(definition.key())==1
                                    &&MonarchNativeAccess.holdsClaim(server,uuid,definition.key())
                                    &&second.state().shadowstorage==20&&second.state().shadowstorageusage==0
                                    &&second.state().jobtimer==JobChangeQuestManager.STATE_SHADOW_PRESENTATION
                                    &&!JobChangeQuestManager.isSelectionPending(live)&&!SansQualification.trueAuthority(live),
                            "One living Shadow claim retains its class and unfinished presentation without Judgment");
                    JobChangeQuestManager.selectVessel(live,"ruler","ashborn");
                    Alpha2NativeMonarchClaimsGameTests.unchanged(helper,live,snapshot,claims,
                            "Replayed Shadow selection cannot pay or reset progress");
                    System.out.println("HG_SHADOW_PRESENTATION_REJOIN owner="+uuid+" sha256="+digest
                            +" capacity="+second.state().shadowstorage+" initial="+initial+" usage="+second.state().shadowstorageusage
                            +" state="+second.state().jobtimer+" claims="+ledger.count(definition.key()));
                }
            }catch(java.io.IOException|java.security.NoSuchAlgorithmException failure){
                throw new AssertionError("Cannot identify the native Shadow save",failure);
            }finally{ledger.release(player.getUUID());}
        }finally{rules.getRule(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL).set(oldLevel,server);}
        helper.assertTrue(before.equals(Alpha2NativeMonarchClaimsGameTests.claims(helper)),"Original Shadow fixture leaves the native claim ledger intact");helper.succeed();
    }
}
