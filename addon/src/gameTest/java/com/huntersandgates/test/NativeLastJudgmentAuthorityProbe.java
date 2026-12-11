package com.huntersandgates.test;

import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyDamageObservations;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.skill.HunterSkills;

/** Continues only the actual native victory actor. No fixture can install the
 * required certificate, grant the newly available roots or fund their sources. */
final class NativeLastJudgmentAuthorityProbe implements AutoCloseable {
    private final GameTestHelper helper;
    private final NativeLastJudgmentFixtures fixture;
    private final List<Zombie> targets=new ArrayList<>();
    private final List<FamilyExecution.PaidDamage> damage=new ArrayList<>();
    private final List<NativeCastCommits.Receipt> children=new ArrayList<>();
    private FamilyDamageObservations.Subscription observation;
    private NativeCastCommits.Subscription childWatch;
    private Vec3 anchor,domainAnchor,gateAnchor;
    private UUID gateSource,manifestationSource;
    private RangedAuthorityController.Observation domain,gate;
    private RangedManifestationController.Observation manifestation;
    private int age,step,gateAt;
    private double domainEntry,gateEntry,manifestationEntry;
    private boolean closed,completed;

    NativeLastJudgmentAuthorityProbe(GameTestHelper helper,NativeLastJudgmentFixtures fixture){
        this.helper=helper;this.fixture=fixture;
        helper.assertTrue(fixture.returned()&&RangedLastJudgmentQualification.earnedStage(fixture.player)
                        .filter(stage->stage==AuthorityLedger.Stage.PARTIAL).isPresent(),
                "Only the original paid native victory and durable returned Partial actor may enter the positive Authority component");
        helper.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo info){}
            public void testPassed(GameTestInfo info,GameTestRunner runner){close();}
            public void testFailed(GameTestInfo info,GameTestRunner runner){close();}
            public void testAddedForRerun(GameTestInfo before,GameTestInfo after,GameTestRunner runner){close();}
        });
    }

    boolean tick(){
        if(completed)return true;
        helper.assertTrue(!closed&&++age<=600&&fixture.player.isAlive(),
                "Actual returned player must remain alive and finish bounded native Authority controls; step="+step);
        var player=fixture.player;
        helper.assertTrue(RangedLastJudgmentQualification.earnedStage(player).orElse(null)==AuthorityLedger.Stage.PARTIAL,
                "Paid territory does not promote Partial inheritance to Complete or God");
        HunterClassAccess.ensurePlayer(player);
        if(step==0){
            if(!learned(RangedLegacyRoutes.Destination.JUDGMENT_HALL.canonicalRoot)
                    ||!learned(RangedLegacyRoutes.Destination.GATE_OF_JUDGMENT.canonicalRoot)
                    ||!learned(RangedManifestationRules.ROOT))return false;
            anchor=player.position();
            // A declared disposable Overworld combat floor, outside the trial.
            // Production Authority itself must never write terrain.
            var origin=BlockPos.containing(anchor);
            for(int x=-2;x<=2;x++)for(int z=-1;z<=8;z++){
                var floor=origin.offset(x,-1,z);player.serverLevel().setBlockAndUpdate(floor,Blocks.STONE.defaultBlockState());
                for(int y=0;y<3;y++)player.serverLevel().setBlockAndUpdate(origin.offset(x,y,z),Blocks.AIR.defaultBlockState());
            }
            for(int i=0;i<2;i++){
                var enemy=new Husk(EntityType.HUSK,player.serverLevel());enemy.setPos(anchor.add(i==0?-.7:.7,0,6+i));
                enemy.setTarget(player);enemy.setPersistenceRequired();
                helper.assertTrue(player.serverLevel().addFreshEntity(enemy)&&!enemy.isNoAi()&&!enemy.noPhysics&&!enemy.isInvulnerable(),
                        "Actual positive territory target keeps native hostile AI, physics and vulnerability");targets.add(enemy);
            }
            faceTargets();
            observation=FamilyDamageObservations.open(player,
                    ()->!closed&&RangedLastJudgmentQualification.hasInitialAuthority(player),targets::contains,damage::add).orElseThrow();
            manifestationEntry=cast(RangedManifestationRules.ROOT);step=1;return false;
        }
        if(step==1){
            manifestation=RangedManifestationController.observe(player).orElse(null);if(manifestation==null)return false;
            manifestationSource=manifestation.source();
            helper.assertTrue(manifestation.active()&&manifestation.entryPaid()==manifestationEntry
                            &&RangedManifestationController.observedIntensity(player).orElse(null)==RangedManifestationRules.Intensity.MEDIUM,
                    "Actual returned Partial pays for Medium; no Complete or Full source is fabricated");
            domainAnchor=player.position();domainEntry=cast(RangedLegacyRoutes.Destination.JUDGMENT_HALL.canonicalRoot);step=2;return false;
        }
        if(step==2){
            domain=RangedAuthorityController.observe(player,RangedAuthorityRules.Mode.DOMAIN).orElse(null);
            if(domain==null||domain.upkeepPayments()<1)return false;
            helper.assertTrue(domain.active()&&domain.anchor().equals(domainAnchor)&&domain.radius()==16&&domain.entryMana()==domainEntry
                            &&domain.upkeepMana()>0&&domain.paidWaves()==0,
                    "Anchored Partial Judgment Hall retains its actual entry and continuing native payments, without passive attacks");
            manifestation=RangedManifestationController.observe(player).orElseThrow();
            helper.assertTrue(manifestation.active()&&manifestation.source().equals(manifestationSource)
                            &&manifestation.continuingPayments()>0&&manifestation.continuingMana()>0
                            &&RangedManifestationController.observedIntensity(player).orElse(null)==RangedManifestationRules.Intensity.MEDIUM,
                    "The original Medium source has actually renewed through native payment before territory work");
            helper.assertTrue(targets.stream().allMatch(t->t.getHealth()==t.getMaxHealth())&&damage.isEmpty(),
                    "Manifestation and Domain alone cannot deal unavoidable passive damage");
            var target=targets.stream().filter(t->RangedAuthorityController.gravityMultiplier(player,t)>1).findFirst().orElse(null);
            helper.assertTrue(target!=null&&RangedAuthorityController.gravityMultiplier(player,target)<=1.5,
                    "A real paid perceived hostile receives one bounded additive gravity contribution");
            faceTargets();gateAnchor=player.position();gateEntry=cast(RangedLegacyRoutes.Destination.GATE_OF_JUDGMENT.canonicalRoot);
            childWatch=NativeCastCommits.observe(player,200,()->!closed&&RangedAuthorityController.observe(player,RangedAuthorityRules.Mode.GATE)
                    .filter(source->source.active()&&(gateSource==null||source.source().equals(gateSource))).isPresent(),receipt->{
                var route=RangedLegacyRoutes.route(receipt.ability().id()).orElse(null);
                if(route!=null&&(route.destination()==RangedLegacyRoutes.Destination.GASTER_DOMINION
                        ||route.destination()==RangedLegacyRoutes.Destination.BONE_DOMINION))children.add(receipt);
            }).orElseThrow();
            gateAt=age;step=3;return false;
        }
        if(step==3){
            gate=RangedAuthorityController.observe(player,RangedAuthorityRules.Mode.GATE).orElse(null);
            if(gate!=null&&gateSource==null)gateSource=gate.source();
            if(gate!=null)helper.assertTrue(gate.source().equals(gateSource)&&gate.anchor().equals(gateAnchor)&&gate.radius()==32&&gate.entryMana()==gateEntry
                            &&gate.paidWaves()<=10,"The finite actual Gate keeps its bounded anchor and original entry debit");
            if(gate==null||!gate.active()||gate.paidWaves()<1||damage.isEmpty())return false;
            helper.assertTrue(children.size()==gate.paidWaves()&&children.stream().allMatch(receipt->
                            receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&receipt.paidAmount()>0
                                    &&gate.nativeWaveInvocations().contains(receipt.eventId()))
                            &&children.stream().mapToLong(NativeCastCommits.Receipt::paidAmount).sum()==gate.waveMana(),
                    "Every new observed child receipt belongs to this exact currently active Gate's original native invocation list");
            var invocations=children.stream().map(NativeCastCommits.Receipt::eventId).collect(java.util.stream.Collectors.toSet());
            helper.assertTrue(gate.waveMana()>0&&damage.stream().allMatch(fact->fact.actor()==player&&targets.contains(fact.originalTarget())
                            &&fact.entryManaPaid()>0&&fact.actualHealthAndAbsorptionLost()>0
                            &&invocations.contains(fact.nativeInvocation())
                            &&fact.manifestation().filter(boost->boost.source().equals(manifestationSource)
                                    &&boost.maximumNativeDamage()==RangedManifestationRules.enhancedDamage(fact.originalAllocatedDamage(),RangedManifestationRules.Intensity.MEDIUM)).isPresent()
                            &&RangedLegacyRoutes.route(fact.abilityId()).filter(route->route.destination()==RangedLegacyRoutes.Destination.GASTER_DOMINION
                                    ||route.destination()==RangedLegacyRoutes.Destination.BONE_DOMINION).isPresent())
                            &&damage.stream().map(FamilyExecution.PaidDamage::event).distinct().count()==damage.size(),
                    "A Gate child actually pays through an original learned attack and deals distinct native attributed damage");
            // Existing finite attacks may finish; their paid source is never
            // converted to a free continuing Gate after ordinary dismissal.
            helper.assertTrue(RangedAuthorityController.dismiss(player,RangedAuthorityRules.Mode.GATE)
                            &&RangedAuthorityController.dismiss(player,RangedAuthorityRules.Mode.DOMAIN)
                            &&RangedManifestationController.dismiss(player),"Original player dismisses the exact active paid sources");
            helper.assertTrue(RangedAuthorityController.observe(player,RangedAuthorityRules.Mode.GATE).isEmpty()
                            &&RangedAuthorityController.observe(player,RangedAuthorityRules.Mode.DOMAIN).isEmpty()
                            &&RangedManifestationController.observedIntensity(player).isEmpty()
                            &&RangedAuthorityController.gravityMultiplier(player,targets.getFirst())==1,
                    "Dismissed original sources retain no Authority assist, capacity bonus or autonomous wave permission");
            System.out.println("HG_LAST_JUDGMENT_AUTHORITY_RESULT "+new com.google.gson.Gson().toJson(Map.of(
                    "owner",player.getStringUUID(),"stage","PARTIAL","manifestation","MEDIUM",
                    "manifestation_entry_mana",manifestationEntry,"domain_entry_mana",domainEntry,"domain_upkeep_mana",domain.upkeepMana(),
                    "gate_entry_mana",gateEntry,"gate_wave_mana",gate.waveMana(),"actual_paid_hits",damage.size(),
                    "observed_gate_ticks",age-gateAt)));
            completed=true;close();return true;
        }
        return false;
    }
    private boolean learned(String root){return HunterSkills.hasLearned(fixture.player,PowerCatalog.get().abilities().get(root).name());}
    private void faceTargets(){
        var player=fixture.player;var target=targets.stream().filter(Zombie::isAlive).findFirst().orElseThrow();
        var direction=target.getEyePosition().subtract(player.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-direction.x,direction.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(direction.y,Math.sqrt(direction.x*direction.x+direction.z*direction.z)));
        player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(yaw,pitch,player.onGround()));
    }
    private int cast(String root){
        var player=fixture.player;var ability=PowerCatalog.get().abilities().get(root);
        helper.assertTrue(ability!=null&&HunterSkills.hasLearned(player,ability.name()),"Only the original owner-learned root can be invoked: "+root);
        var paid=new ArrayList<NativeCastCommits.Receipt>();double before=HunterMana.current(player);
        var watch=NativeCastCommits.observe(player,1,()->RangedLastJudgmentQualification.hasInitialAuthority(player),paid::add).orElseThrow();
        try{HunterAbilityRegistry.cast(player,ability.name());}finally{watch.close();}
        helper.assertTrue(paid.size()==1&&paid.getFirst().ability()==ability&&paid.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                        &&paid.getFirst().paidAmount()>0&&before-HunterMana.current(player)==paid.getFirst().paidAmount(),
                "Recognized input is insufficient; actual exact native debit and original paid receipt required for "+root);
        return paid.getFirst().paidAmount();
    }
    @Override public void close(){
        if(closed)return;closed=true;
        if(childWatch!=null)childWatch.close();
        if(observation!=null)observation.close();
        for(var mode:RangedAuthorityRules.Mode.values())RangedAuthorityController.dismiss(fixture.player,mode);
        RangedManifestationController.dismiss(fixture.player);targets.forEach(Zombie::discard);
    }
}
