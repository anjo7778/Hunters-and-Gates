package com.huntersandgates.test;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.SansQualificationFixture;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.policy.network.PowerPolicyNetwork;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.*;
import io.netty.buffer.Unpooled;
import java.util.HashSet;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.init.SololevelingModGameRules;

/** Actual native cap/configuration reads. Synthetic prior certificates are expressly save fixtures, not earning evidence. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansProgressionConfigurationGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_sansprogressionconfigurationgametests_dccce981d9c7")
    public static void compressedCapsExposeExactLegacyPrerequisitesWithoutChangingEarnedState(GameTestHelper h){
        var rules=h.getLevel().getGameRules();var cap=rules.getRule(SololevelingModGameRules.SOLO_LEVELING_LEVEL_CAP);
        var job=rules.getRule(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL);
        int oldCap=cap.get(),oldJob=job.get();
        try(var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);var unclaimed=TestHunters.awakened(h)){
            var p=f.player;unclaimed.state().Player=true;job.set(40,h.getLevel().getServer());
            h.assertTrue(JudgmentNativeAccess.view(unclaimed.player).orElseThrow().vacant(),"A separate actual unclaimed native class tests the reachability warning without removing the earned owner job");
            for(int configured:new int[]{1,25,38,40,49,50,100,200,0}){
                cap.set(configured,h.getLevel().getServer());f.state().Level=configured==0?100:configured;f.state().prevLevel=f.state().Level;
                unclaimed.state().Level=f.state().Level;unclaimed.state().prevLevel=f.state().Level;
                var warnings=SansQualification.transcendentConfigurationWarnings(p);
                int expected=configured>0&&configured<38?2:configured>=38&&configured<50?1:0;
                h.assertTrue(warnings.size()==expected,"Exact preserved certificate prerequisites at native cap "+configured+": "+warnings);
                if(configured>0&&configured<50)h.assertTrue(warnings.stream().anyMatch(s->s.contains("Gaster Colossus")&&s.contains("native level 50")),"Colossus retains its reviewed native level 50 requirement");
                if(configured>0&&configured<38)h.assertTrue(warnings.stream().anyMatch(s->s.contains("Soul Restoration")&&s.contains("native level 38")),"Vitality retains its actual Restoration requirement");
                h.assertTrue(warnings.stream().noneMatch(s->s.contains("Osteoforge")),"The actual earlier roadmap gate already compresses Osteoforge");
                h.assertTrue(SansQualification.configurationWarnings(unclaimed.player).stream().anyMatch(s->s.contains("Job Change"))==(configured>0&&configured<40)
                                &&SansQualification.configurationWarnings(p).stream().noneMatch(s->s.contains("Job Change")),
                        "Only the actual unclaimed class needs the distinct native Job Change reachability warning; the genuinely selected job keeps its completed history");
                if(expected>0)h.assertTrue(SansQualification.lockReason(p,JudgmentTrialProgress.Trial.TRANSCENDENCE).contains("New Transcendent is unavailable"),"Trial admission explains the actual unreachable prerequisite");
            }
            cap.set(25,h.getLevel().getServer());f.state().Level=25;f.state().prevLevel=25;
            h.assertTrue(!PowerEvolution.canUse(p,PowerCatalog.get().abilities().get("sans_gaster_colossus"))
                    &&!PowerEvolution.canUse(p,PowerCatalog.get().abilities().get("sans_soul_restoration")),"Warnings never rewrite the two original admission gates");
            h.assertTrue(PowerProgression.get(p).isEmpty(),
                    "Lowering the actual native level below Job Change does not create an active progression writer");
            // This is an explicit earlier-earned save fixture. Restore it while
            // the real job is qualified, then compress the cap again; level 25
            // must not gain permission to write native job progression.
            cap.set(100,h.getLevel().getServer());f.state().Level=100;f.state().prevLevel=100;
            var portfolio=PowerProgression.get(p).orElseThrow();var old=portfolio.families().get("sans");
            var completed=new HashSet<>(old.completed());completed.add("sans_cert_blaster_colossus");
            var next=portfolio.progress("sans",new FamilyProgress(old.earned(),completed,old.evidence(),old.legacyAbilities(),old.lastOutcomeTick()));
            h.assertTrue(PowerProgression.updatePlayer(p,portfolio.revision(),next),"Restore explicit previously earned Colossus evidence fixture");
            var stored=p.getData(PowerProfiles.CLASS_ADVANCEMENTS).copy();
            var proposed=new PowerPortfolio(next.primary(),next.families(),next.fusions(),next.controls(),next.revision()+1);
            cap.set(25,h.getLevel().getServer());f.state().Level=25;f.state().prevLevel=25;
            h.assertTrue(SansQualification.transcendentConfigurationWarnings(p).size()==1,"An already completed high-level goal is never reported as needing to be earned again");
            h.assertTrue(HunterAdvancements.savedPortfolio(p).orElseThrow().equals(next)
                            &&HunterAdvancements.definition(p).isEmpty()&&PowerProgression.get(p).isEmpty()
                            &&!HunterAdvancements.write(p,next)&&!PowerProgression.updatePlayer(p,next.revision(),proposed)
                            &&p.getData(PowerProfiles.CLASS_ADVANCEMENTS).equals(stored)
                            &&!PowerEvolution.canUse(p,PowerCatalog.get().abilities().get("sans_gaster_colossus")),
                    "Reading preserved history below the native job level neither grants casting nor reopens a progression writer");
            unclaimed.state().Level=25;unclaimed.state().prevLevel=25;
            unclaimed.player.setData(PowerProfiles.CLASS_ADVANCEMENTS,stored.copy());
            h.assertTrue(HunterAdvancements.savedPortfolio(unclaimed.player).isEmpty()
                            &&SansQualification.transcendentConfigurationWarnings(unclaimed.player).size()==2
                            &&unclaimed.player.getData(PowerProfiles.CLASS_ADVANCEMENTS).equals(stored),
                    "A copied checkpoint without the actual native Vessel and claim cannot supply completed research");
            var snapshot=PowerPolicyServer.snapshot(p);
            var reply=new PowerPolicyNetwork.Reply(1,"loaded","World settings loaded.",snapshot.revision(),snapshot.policy(),snapshot.canEdit(),
                    snapshot.legacyUniqueBlocked(),snapshot.holders(),snapshot.notice(),PowerPolicyNetwork.catalog(p));
            var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),h.getLevel().registryAccess());
            try{
                PowerPolicyNetwork.Reply.CODEC.encode(buffer,reply);
                var decoded=PowerPolicyNetwork.Reply.CODEC.decode(buffer);
                h.assertTrue(decoded.catalog().stream().filter(info->info.id().equals("sans")).findFirst().orElseThrow().progressionWarnings()
                        .equals(SansQualification.configurationWarnings(p)),"Settings receive the actual bounded server warning, not a client-inferred cap");
            }finally{buffer.release();}
            cap.set(100,h.getLevel().getServer());f.state().Level=100;f.state().prevLevel=100;
            SansQualificationFixture.newTranscendent(p);PowerProfiles.ensureAwakening(p);
            var saved=PowerProgression.get(p).orElseThrow();var trial=JudgmentTrialStore.read(p).orElseThrow();
            var learned=f.state().abilities;double savedLevel=f.state().Level,savedJob=f.state().JOB;
            for(int configured:new int[]{1,25,50,100,200,0}){
                cap.set(configured,h.getLevel().getServer());PowerProfiles.ensureAwakening(p);
                h.assertTrue(SansQualification.newTranscendent(p)&&SansQualification.transcendentConfigurationWarnings(p).isEmpty(),"Stored qualified level-100 hunter remains qualified after cap changes");
                h.assertTrue(PowerProgression.get(p).orElseThrow().equals(saved)&&JudgmentTrialStore.read(p).orElseThrow().equals(trial)
                        &&java.util.Objects.equals(learned,f.state().abilities)&&savedLevel==f.state().Level&&savedJob==f.state().JOB,
                        "Sans cap handling preserves native level/job, learned roots and completed evidence");
            }
            h.succeed();
        }finally{cap.set(oldCap,h.getLevel().getServer());job.set(oldJob,h.getLevel().getServer());}
    }
}
