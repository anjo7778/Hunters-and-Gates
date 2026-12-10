package com.huntersandgates.test;

import com.huntersandgates.families.sans.SansBranchMastery;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansBranchMasteryGameTests {
    private static final String ID="sans_blaster_wall",CERT="sans_cert_blaster_beams";
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_sansbranchmasterygametests_0ed6e21de798")
    public static void paidFormationOutcomeCountsButFarmAndDuplicateTargetsDoNot(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.MASTER)){
            var p=f.player;
            var target=FormationGameTests.enemy(h);
            try{
                var initial=PowerProgression.get(p).orElseThrow().families().get("sans");
                h.assertTrue(SansBranchMastery.mask(initial)==0&&!initial.evidence().containsKey(CERT),"Master does not grant branch certifications");
                target.getPersistentData().putBoolean("huntersgates_mastery_farm",true);
                castAndHit(h,f,target);
                h.assertTrue(!PowerProgression.get(p).orElseThrow().families().get("sans").evidence().containsKey(CERT),
                        "Farm-tagged targets earn no branch progress despite actual paid damage");
                // Explicit fixture reset. This tests real paid outcomes against
                // a non-farm-tagged scripted hostile, not natural-world earning.
                PowerCombat.clear(p);target.getPersistentData().remove("huntersgates_mastery_farm");
                target.setHealth(target.getMaxHealth());target.invulnerableTime=0;
                AbilityCooldowns.clear(p,"huntersgates",ID);f.state().MP=HunterMana.maximum(p);
                var formation=castAndHit(h,f,target);
                var progress=PowerProgression.get(p).orElseThrow().families().get("sans");
                var earned=progress.evidence().get(CERT);
                h.assertTrue(earned!=null&&earned.outcomes()==1&&earned.targets().contains(target.getUUID())
                        &&earned.encounters().size()==1,"A real paid formation hit advances its specific branch certificate");
                target.invulnerableTime=0;
                for(int i=0;i<20;i++){target.tick();formation.tick();}
                var later=PowerProgression.get(p).orElseThrow().families().get("sans");
                h.assertTrue(earned.equals(later.evidence().get(CERT))&&SansBranchMastery.mask(later)==0,
                        "Repeated damage to one target in one encounter cannot complete the certificate");
                h.assertTrue(later.earned()==PowerMastery.MASTER,"Ordinary mastery remains unchanged");
            }finally{PowerCombat.clear(p);target.discard();}
        }
        h.succeed();
    }
    private static com.huntersandgates.entity.PowerFormationEntity castAndHit(GameTestHelper h,TestHunters f,
            net.minecraft.world.entity.LivingEntity target){
        float before=target.getHealth();double mana=HunterMana.current(f.player);
        HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ID).name());
        var formation=FormationGameTests.only(h,f.player);
        h.assertTrue(HunterMana.current(f.player)<mana&&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ID),
                "Branch fixture must use actual native payment and cooldown");
        for(int i=0;i<formation.chargeTicks()+5;i++)formation.tick();
        h.assertTrue(target.getHealth()<before,"Branch evidence must originate from actual formation damage");
        return formation;
    }
}
