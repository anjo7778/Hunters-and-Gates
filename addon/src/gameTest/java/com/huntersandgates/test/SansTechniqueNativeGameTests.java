package com.huntersandgates.test;

import com.huntersandgates.families.sans.SansTechniqueRules;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.integration.NativeHunterAccess;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import java.util.ArrayList;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansTechniqueNativeGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sanstechniquenativegametests_1a2ff7c7373f")
    public static void techniquesRequirePlayerNativeLevelAndEarnedMastery(GameTestHelper h){
        var gates=java.util.Map.of("sans_bone_lance",15,"sans_soul_impact",35,"sans_soul_restoration",38,
                "sans_soul_grip",41,"sans_bone_vortex",55,"sans_soul_crush",55,
                "sans_skeletal_reconstruction",80,"sans_soul_dominion",84,"sans_blastermination",81,"sans_skeletal_cataclysm",87);
        var npc=FormationGameTests.enemy(h);
        try{
            for(var entry:gates.entrySet()){
                var a=PowerCatalog.get().abilities().get(entry.getKey());int level=Math.max(40,entry.getValue());
                h.assertTrue(PowerEvolution.playerOnly(a),a.id()+" must remain player-only");
                h.assertTrue(PowerEvolution.minimumLevel(a)==entry.getValue(),a.id()+" must retain its native level gate");
                h.assertTrue(!PowerEvolution.canUse(npc,a),a.id()+" must reject non-player actors");
                var required=a.requiredMastery();
                var lower=PowerMastery.values()[Math.max(0,required.ordinal()-1)];
                try(var f=FormationGameTests.prepare(h,lower)){
                    var p=f.player;
                    if(lower==PowerMastery.BEGINNER){
                        f.qualifyJob(h,com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_MANIFESTATION);
                        f.loadEmptyArchivedJobResearch(h);
                    }
                    NativeHunterAccess.forget(p,a.name());
                    if(required!=PowerMastery.BEGINNER){
                        f.state().Level=level;f.state().prevLevel=level;PowerProfiles.ensureAwakening(p);
                        h.assertTrue(!PowerEvolution.canUse(p,a)&&!NativeHunterAccess.hasLearned(p,a.name()),
                                a.id()+" must require earned mastery even at its native level");
                    }
                    // Seed only the explicit earlier research checkpoint while
                    // the real job remains native-eligible, before testing its boundary.
                    f.state().Level=Math.max(40,level);f.state().prevLevel=f.state().Level;
                    var portfolio=PowerProgression.get(p).orElseThrow();var progress=portfolio.families().get("sans");
                    var next=portfolio.progress("sans",progress.preserveLegacy(required,progress.legacyAbilities()));
                    h.assertTrue(next.equals(portfolio)||PowerProgression.updatePlayer(p,portfolio.revision(),next),
                            "Cannot seed fixture mastery for "+a.id());
                    NativeHunterAccess.forget(p,a.name());
                    f.state().Level=level-1;f.state().prevLevel=level-1;
                    PowerProfiles.ensureAwakening(p);
                    h.assertTrue(!PowerEvolution.canUse(p,a)&&!NativeHunterAccess.hasLearned(p,a.name()),
                            a.id()+" must reject a hunter one level below its gate despite earned mastery");
                    f.state().Level=level;f.state().prevLevel=level;PowerProfiles.ensureAwakening(p);
                    h.assertTrue(PowerEvolution.canUse(p,a)&&NativeHunterAccess.hasLearned(p,a.name()),
                            a.id()+" must unlock at its exact native level with earned mastery");
                }
            }
            for(String id:new String[]{"bone_barrage","shortcut"}){
                var a=PowerCatalog.get().abilities().get(id);
                h.assertTrue(!PowerEvolution.playerOnly(a)&&PowerEvolution.minimumLevel(a)==1,
                        id+" must retain its legacy scope and level");
                h.assertTrue(!PowerEvolution.canUse(npc,a),id+" cannot let an ordinary hostile mob impersonate an actual earned Hunter job");
            }
        }finally{npc.discard();}
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sanstechniquenativegametests_d97ab1e888a6")
    public static void soulRestorationNeedsNativePaymentAndHealsActualHealth(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.INTERMEDIATE)){
            var p=f.player;var a=PowerCatalog.get().abilities().get("sans_soul_restoration");
            f.state().Level=37;f.state().prevLevel=37;PowerProfiles.ensureAwakening(p);
            h.assertTrue(!PowerEvolution.canUse(p,a)&&!NativeHunterAccess.hasLearned(p,a.name()),"Restoration has a real level gate");
            f.state().Level=38;f.state().prevLevel=38;PowerProfiles.ensureAwakening(p);
            h.assertTrue(!PowerEvolution.canUse(p,a),"The retained level38 technique cannot bypass the actual native job's level40 requirement");
            f.state().Level=40;f.state().prevLevel=40;PowerProfiles.ensureAwakening(p);
            h.assertTrue(PowerEvolution.canUse(p,a)&&NativeHunterAccess.hasLearned(p,a.name()),"The genuinely earned native level40 Soul Warden can learn Restoration");
            p.setHealth(p.getMaxHealth()*.5f);float before=p.getHealth(),expected=SansTechniqueRules.restoration(before,p.getMaxHealth());
            f.state().MP=0;
            HunterAbilityRegistry.cast(p,a.name());
            h.assertTrue(p.getHealth()==before&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",a.id()),"No mana means no heal");
            f.state().MP=HunterMana.maximum(p);
            h.assertTrue(!PowerEngine.execute(p,a)&&p.getHealth()==before,"Unfunded direct invocation must not heal");
            var receipts=new ArrayList<NativeCastCommits.Receipt>();double mana=HunterMana.current(p);
            try(var watch=NativeCastCommits.observe(p,80,receipts::add).orElseThrow()){
                HunterAbilityRegistry.cast(p,a.name());
                h.assertTrue(receipts.size()==1&&receipts.getFirst().paidAmount()>0
                        &&HunterMana.current(p)==mana-receipts.getFirst().paidAmount(),"Confirmed native payment precedes healing");
                h.assertTrue(Math.abs(p.getHealth()-before-expected)<.01f,"Actual heal is fifteen percent of maximum health");
                float healed=p.getHealth();HunterAbilityRegistry.cast(p,a.name());
                h.assertTrue(p.getHealth()==healed&&receipts.size()==1,"No duplicate healing on cooldown");
            }
            PowerCombat.clear(p);
        }
        h.succeed();
    }
}
