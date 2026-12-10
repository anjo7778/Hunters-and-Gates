package com.huntersandgates.test;

import com.huntersandgates.families.sans.SansBranchMastery;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** A synthetic prior Master owner exercises the actual missing outcome seams.
 * No evidence, branch certificate, encounter identity or clock is injected. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansCertificateWitnessGameTests {
    @GameTest(template="formation_arena",batch="sans_certificate_completion",setupTicks=4,timeoutTicks=4000)
    public static void boneCertificateCompletesFromTwelvePaidHitsAcrossFourRealEncountersAndNativeSave(GameTestHelper h){
        new BoneCertificate(h).start();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_sanscertificatewitnessgametests_693a72d3393c")
    public static void branchCertificatesReceiveActualPaidBoneSoulTravelDefenseAndWoundHealing(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.MASTER);
        f.state().Level=100;f.state().prevLevel=100;
        com.huntersandgates.power.PowerProfiles.ensureAwakening(f.player);
        var p=f.player;var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,12));
        target.setNoGravity(true);target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);target.setHealth(1000);
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        for(int x=3;x<=13;x++)for(int z=3;z<=15;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
        p.setNoGravity(false);p.setOnGround(true);
        f.state().Mana=HunterMana.maximum(p);f.state().MP=f.state().Mana;
        net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
        try{
            h.assertTrue(SansBranchMastery.mask(progress(f))==0,"The prior Master fixture has no branch certificates");
            cast(h,f,"bone_barrage");
            h.runAfterDelay(18,()->{
                try{
                    h.assertTrue(target.getHealth()<1000,"Actual paid native bone projectiles must hit the hostile");
                    goal(h,f,"sans_cert_bone",target);
                    cast(h,f,"sans_blue_soul");
                    h.runAfterDelay(3,()->{
                        try{
                            goal(h,f,"sans_cert_soul",target);
                            float before=p.getHealth();p.invulnerableTime=0;
                            p.hurt(p.damageSources().mobAttack(target),4);
                            h.assertTrue(p.getHealth()<before-1,"Only actual hostile health loss establishes the restoration wound");
                            cast(h,f,"sans_soul_restoration");
                            goal(h,f,"sans_cert_vitality",p);
                            // Preserve the shared one-outcome-per-family-per-tick
                            // guard. Separate real actions must use later server ticks.
                            h.runAfterDelay(2,()->travel(h,f,target));
                        }catch(RuntimeException|Error failure){PowerCombat.clear(p);target.discard();f.close();throw failure;}
                    });
                }catch(RuntimeException|Error failure){PowerCombat.clear(p);target.discard();f.close();throw failure;}
            });
        }catch(RuntimeException|Error failure){PowerCombat.clear(p);target.discard();f.close();throw failure;}
    }
    private static void travel(GameTestHelper h,TestHunters f,LivingEntity target){
        var p=f.player;
        try{
            var origin=p.position();cast(h,f,"shortcut");
            h.assertTrue(p.position().distanceToSqr(origin)>=4,"The real paid shortcut changes supported native position");
            goal(h,f,"sans_cert_spatial_travel",target);
            h.runAfterDelay(2,()->defend(h,f,target));
        }catch(RuntimeException|Error failure){PowerCombat.clear(p);target.discard();f.close();throw failure;}
    }
    private static void defend(GameTestHelper h,TestHunters f,LivingEntity target){
        var p=f.player;
        try{
            target.setPos(p.getX(),p.getY(),p.getZ()-3);
            cast(h,f,"sans_instinctive_dodge");
            var dodgeFrom=p.position();float hp=p.getHealth();p.invulnerableTime=0;
            p.hurt(p.damageSources().mobAttack(target),4);
            h.assertTrue(p.position().distanceToSqr(dodgeFrom)>1&&p.getHealth()==hp,
                    "The original paid defense moves safely and prevents actual incoming hostile damage");
            goal(h,f,"sans_cert_spatial_defense",target);
            var earned=PowerProgression.get(p).orElseThrow();
            h.assertTrue(PowerPortfolioNbt.read(PowerPortfolioNbt.write(earned)).equals(earned),
                    "These real native witnesses survive the actual portfolio NBT codec");
            h.assertTrue(SansBranchMastery.mask(progress(f))==0&&progress(f).earned()==PowerMastery.MASTER,
                    "One useful witness per goal does not fabricate a completed certificate or Transcendent mastery");
            PowerCombat.clear(p);target.discard();f.close();h.succeed();
        }catch(RuntimeException|Error failure){PowerCombat.clear(p);target.discard();f.close();throw failure;}
    }
    private static FamilyProgress progress(TestHunters f){return PowerProgression.get(f.player).orElseThrow().families().get("sans");}
    private static void goal(GameTestHelper h,TestHunters f,String id,LivingEntity target){
        var value=progress(f).evidence().get(id);
        h.assertTrue(value!=null&&value.outcomes()>=1&&value.targets().contains(target.getUUID())&&!value.encounters().isEmpty(),
                "Real native outcome must reach "+id+" with its actual target and encounter: "+value);
    }
    private static void cast(GameTestHelper h,TestHunters f,String id){
        double mana=HunterMana.current(f.player);
        h.assertTrue(HunterAbilityRegistry.cast(f.player,PowerCatalog.get().abilities().get(id).name())
                &&HunterMana.current(f.player)<mana&&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",id),
                "Actual registry payment and native cooldown must commit for "+id);
    }
    /** The shared completed-certificate path is exercised with actual outcomes,
     * including naturally expired encounter windows, rather than seeded proof. */
    private static final class BoneCertificate implements AutoCloseable {
        final GameTestHelper h;final TestHunters f;LivingEntity target;int hits;long started;boolean closed;
        BoneCertificate(GameTestHelper h){this.h=h;f=FormationGameTests.prepare(h,PowerMastery.MASTER);}
        void start(){run(()->{
            var p=f.player;f.state().Level=f.state().prevLevel=100;
            com.huntersandgates.power.PowerProfiles.ensureAwakening(p);
            f.state().Mana=HunterMana.maximum(p);f.state().MP=f.state().Mana;
            net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
            for(int x=3;x<=13;x++)for(int z=3;z<=15;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
            p.setNoGravity(false);p.setOnGround(true);
            h.assertTrue(SansBranchMastery.mask(progress(f))==0&&progress(f).evidence().isEmpty(),
                    "Synthetic prior Master has no seeded certificate outcomes or completion");
            started=p.level().getGameTime();h.onEachTick(()->{if(!closed)p.doTick();});shoot();
        });}
        void shoot(){
            var p=f.player;var origin=h.absolutePos(new BlockPos(8,2,8));
            p.setPos(origin.getX()+.5,origin.getY(),origin.getZ()+.5);p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            p.setYRot(0);p.setXRot(0);p.setYHeadRot(0);
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,12));
            target.setNoGravity(true);target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);target.setHealth(1000);
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            cast(h,f,"bone_barrage");later(18,()->observe(18));
        }
        void observe(int elapsed){
            if(target.getHealth()==1000){h.assertTrue(elapsed<35,"Each paid original bone barrage must actually hit its distinct native hostile");later(2,()->observe(elapsed+2));return;}
            hits++;var p=f.player;var earned=progress(f);
            PowerCombat.clear(p);target.discard();target=null;
            if(hits<12){
                var proof=earned.evidence().get("sans_cert_bone");
                h.assertTrue(proof!=null&&proof.outcomes()==hits&&proof.targets().size()==hits&&proof.encounters().size()==(hits-1)/3+1
                                &&SansBranchMastery.mask(earned)==0&&!earned.completed().contains("sans_cert_bone"),
                        "Every real paid hit adds exactly one new target; only natural >600-tick idle periods create encounters: "+proof);
                // No native cooldown, encounter state or clock is reset. Each
                // group of three hits shares one ordinary combat encounter.
                later(hits%3==0?650:110,this::shoot);return;
            }
            h.assertTrue(p.level().getGameTime()-started>=2830&&earned.completed().contains("sans_cert_bone")
                            &&!earned.evidence().containsKey("sans_cert_bone")
                            &&SansBranchMastery.mask(earned)==SansBranchMastery.Branch.BONE.bit()&&earned.earned()==PowerMastery.MASTER,
                    "Twelve actual paid hits across four naturally separated encounters complete only the real Bone Master certificate");
            var nativeSave=p.saveWithoutId(new net.minecraft.nbt.CompoundTag());p.load(nativeSave);
            h.assertTrue(progress(f).equals(earned)&&SansBranchMastery.mask(progress(f))==SansBranchMastery.Branch.BONE.bit(),
                    "Original native player save/load preserves the earned certificate without replaying or reseeding its consumed proof");
            close();h.succeed();
        }
        void later(int delay,Runnable action){h.runAfterDelay(delay,()->run(action));}
        void run(Runnable action){try{action.run();}catch(RuntimeException|Error failure){close();h.fail(failure.getMessage());}}
        @Override public void close(){if(closed)return;closed=true;PowerCombat.clear(f.player);if(target!=null)target.discard();f.close();}
    }
}
