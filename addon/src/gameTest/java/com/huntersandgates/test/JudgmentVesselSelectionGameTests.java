package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerProfiles;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class JudgmentVesselSelectionGameTests {
    private static String identity(){return JudgmentNativeAccess.SOUL_WARDEN.toString();}
    private static String type(){return Vessel.Kind.MONARCH.legacyType();}
    private static void pending(TestHunters f){
        f.state().Player=true;
        f.state().Level=Math.max(40,f.player.level().getGameRules().getInt(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL));
        f.state().prevLevel=f.state().Level;
        f.state().jobtimer=JobChangeQuestManager.STATE_SELECTION;
        f.state().jobadvpoint=JobChangeQuestManager.requiredPoints(f.player);
        f.state().syncPlayerVariables(f.player);
        PowerProfiles.ensureAwakening(f.player);
    }
    @GameTest(template="formation_arena",batch="judgment_native_vessel_selection",setupTicks=4,timeoutTicks=100)
    public static void nativeSelectionRequiresCertificateAndNeverDirectlyGrantsOrReplacesJob(GameTestHelper h){
        var vessel=VesselRegistry.byId(JudgmentNativeAccess.SOUL_WARDEN).orElseThrow();
        h.assertTrue(vessel==JudgmentNativeAccess.definition()&&!vessel.hasLegacyJobId(),
                "Actual native registered stable Soul Warden definition");
        try(var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED)){
            var p=f.player;pending(f);
            var claims=VesselClaimSavedData.get(p.serverLevel());
            int before=claims.count("vessel:"+identity());
            try{
                h.assertTrue(!VesselRegistry.assign(p,vessel),"Direct native assign may not bypass trial");
                JobChangeQuestManager.selectVessel(p,type(),identity());
                h.assertTrue(VesselRegistry.of(p).isEmpty()&&f.state().JOB==0
                        &&claims.count("vessel:"+identity())==before,"Uncertified native selection changes neither ownership nor claims");
                JudgmentSelectionFixture.certify(p);
                h.assertTrue(JudgmentTrialStore.canRequestNativeJob(p)&&JudgmentVesselClaim.ready(p),
                        "Explicit synthetic certificate setup permits the actual native selection, not a trial playthrough");
                h.assertTrue(!VesselRegistry.assign(p,vessel),"Even a certificate cannot directly grant a native job");
                p.getPersistentData().putBoolean("slr_command_vessel_selection_authorized",true);
                JobChangeQuestManager.selectVessel(p,type(),identity());
                p.getPersistentData().remove("slr_command_vessel_selection_authorized");
                h.assertTrue(f.state().JOB==0,"Operator selection bypass does not issue the protected job");
                JobChangeQuestManager.selectVessel(p,"ruler",identity());
                h.assertTrue(f.state().JOB==0,"Wrong native Vessel kind is rejected");
                var skills=f.state().abilities;double level=f.state().Level;
                JobChangeQuestManager.selectVessel(p,type(),identity());
                h.assertTrue(VesselRegistry.of(p).orElse(null)==vessel
                        &&f.state().JOB==VesselRegistry.CUSTOM_VESSEL_LEGACY_MIRROR
                        &&JobChangeQuestManager.isFinished(p)&&!JobChangeQuestManager.isSelectionPending(p)
                        &&claims.count("vessel:"+identity())==before+1,
                        "Actual SLR selection owns the native claim, stable job identity and native quest finish");
                h.assertTrue(f.state().Level==level&&java.util.Objects.equals(skills,f.state().abilities),
                        "Selection does not grant other vessel powers, free levels or native Authority");
                JobChangeQuestManager.selectVessel(p,type(),identity());
                h.assertTrue(VesselRegistry.of(p).orElse(null)==vessel&&claims.count("vessel:"+identity())==before+1,
                        "Duplicate native selection is harmless");
            }finally{claims.release(p.getUUID());}
        }
        h.succeed();
    }
}
