package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.monarch.input.MonarchInputArbiter;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyDamageObservations;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.progression.UncappedProgressionRules;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.skill.HunterSkills;

/** Actual configured-Alpha2 Low-source components from the declared PILOT40
 * historical Job start. No later Authority, native payment, cooldown, incoming
 * damage, movement, controller lease or Manifestation benefit is injected. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeRangedManifestationBenefitGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=1400,batch="alpha2_low_actual_discounted_dodge")
    public static void originalLowManifestationPaysDiscountedNativeDodge(GameTestHelper helper){new Run(helper,Mode.DODGE).start();}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=1400,batch="alpha2_low_actual_faster_charge")
    public static void originalLowChargeUsesActualFasterServerAndClientFrame(GameTestHelper helper){new Run(helper,Mode.CHARGE).start();}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=1400,batch="alpha2_low_unfired_charge_fallback")
    public static void dismissedOriginalManifestationRestoresPaidUnfiredCharge(GameTestHelper helper){new Run(helper,Mode.CHARGE_LOST).start();}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=1400,batch="alpha2_low_postdebit_benefit_refusal")
    public static void postDebitManifestationDismissalCannotAuthorizeDiscountedMovement(GameTestHelper helper){new Run(helper,Mode.DODGE_LOST).start();}

    private enum Mode { DODGE,CHARGE,CHARGE_LOST,DODGE_LOST }
    private static final class Run implements AutoCloseable {
        final GameTestHelper helper;
        final NativeLastJudgmentFixtures fixture;
        final Mode mode;
        final Consumer<LivingIncomingDamageEvent> incoming=this::incoming;
        RangedManifestationController manifestation;
        RangedManifestationController.ActionBenefit benefit;
        RangedGasterController gaster;
        Ravager target;
        Arrow arrow;
        FamilyDamageObservations.Subscription damage;
        NativeCastCommits.Receipt attack;
        RangedCombatRuntime.MovementObservation movement;
        Throwable callbackFailure;
        Vec3 origin;
        int phase,ticks,castTick,dismissTick=-1,firstHitTick=-1,actualHits,originalIncoming;
        float originalHealth,targetHealth;
        double attackMana;
        boolean closed,dismissed,fastFrameSeen,originalFrameSeen;
        Run(GameTestHelper helper,Mode mode){this.helper=helper;this.mode=mode;fixture=NativeLastJudgmentFixtures.open(helper);}
        void start(){
            NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class,incoming);
            helper.testInfo.addListener(new GameTestListener(){
                public void testStructureLoaded(GameTestInfo info){}
                public void testPassed(GameTestInfo info,GameTestRunner runner){close();}
                public void testFailed(GameTestInfo info,GameTestRunner runner){close();}
                public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){close();}
            });
            helper.onEachTick(this::tick);
        }
        void tick(){
            if(closed)return;ticks++;if(callbackFailure!=null)helper.fail("Actual native benefit observation failed: "+callbackFailure);
            fixture.tick();var p=fixture.player;
            helper.assertTrue(p.isAlive()&&!p.isRemoved()&&!p.isCreative()&&!p.isSpectator()&&!p.getAbilities().invulnerable,
                    "The original ordinary Survival body stays alive without artificial health, resource or immunity changes");
            if(phase==0){
                if(!fixture.ready()||!learned(RangedManifestationRules.ROOT)||!learned("gaster_blaster")||!learned("sans_emergency_shortcut"))return;
                if(mode==Mode.CHARGE||mode==Mode.CHARGE_LOST){
                    var spawn=BlockPos.containing(fixture.home.add(0,0,16));
                    if(!p.serverLevel().areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(spawn).toLong())
                            ||!p.serverLevel().isPositionEntityTicking(spawn))return;
                }
                fixture.automaticDodge(false);prepareChoices();prepareFloor();
                helper.assertTrue(RangedManifestationController.actionBenefit(p).isEmpty()
                                &&RangedLastJudgmentQualification.earnedStage(p).isEmpty(),
                        "Only the supplied historical Job exists; no source or later Authority can pregrant this benefit");
                paid(RangedManifestationRules.ROOT,false);
                phase=1;return;
            }
            if(phase==1){
                var live=RangedManifestationController.observe(p).orElse(null);if(live==null||!live.active())return;
                helper.assertTrue(p.serverLevel().getEntity(live.source()) instanceof RangedManifestationController,
                        "Only the original actually paid native body supplies Manifestation");
                manifestation=(RangedManifestationController)p.serverLevel().getEntity(live.source());
                benefit=RangedManifestationController.actionBenefit(p).orElseThrow();
                helper.assertTrue(benefit.current(p)&&benefit.active(p)&&benefit.intensity()==RangedManifestationRules.Intensity.LOW,
                        "The exact live paid Low source and original interval authorize the next input");
                if(mode==Mode.CHARGE||mode==Mode.CHARGE_LOST)beginCharge();else beginDodge();
                phase=2;return;
            }
            if(mode==Mode.CHARGE||mode==Mode.CHARGE_LOST)chargeTick();else dodgeTick();
        }
        boolean learned(String id){var original=PowerCatalog.get().abilities().get(id);return original!=null&&HunterSkills.hasLearned(fixture.player,original.name());}
        void prepareChoices(){
            var p=fixture.player;var old=RangedPreferencesStore.read(p).preferences().orElseThrow();
            var next=new RangedPreferences(old.revision(),new RangedPreferences.Gaster(RangedPreferences.Formation.WING,
                    RangedPreferences.Firing.SINGLE,RangedPreferences.BlasterType.STANDARD,1,.05,
                    RangedPreferences.Targeting.AUTO,RangedPreferences.Persistence.FOLLOW),old.bones(),old.gravity(),old.utility(),
                    RangedPreferences.Authority.MANIFESTATION,RangedPreferences.Spending.BALANCED,0,false);
            helper.assertTrue(RangedPreferencesStore.update(p,old.revision(),next).status()==RangedPreferencesStore.Status.SAVED,
                    "Only original saved choices are changed; native mana, clocks and paid-source ownership remain untouched");
        }
        void prepareFloor(){
            // Disposable ordinary terrain establishes loaded support and a
            // clear native projectile corridor before either source is used.
            for(int x=0;x<=11;x++)for(int z=0;z<=24;z++){
                helper.setBlock(new BlockPos(x,2,z),Blocks.STONE);
                for(int y=3;y<=7;y++)helper.setBlock(new BlockPos(x,y,z),Blocks.AIR);
            }
        }
        NativeCastCommits.Receipt paid(String id,boolean removeDuringCommit){
            var p=fixture.player;var original=PowerCatalog.get().abilities().get(id);var receipts=new ArrayList<NativeCastCommits.Receipt>();
            double before=HunterMana.current(p);
            TestHunters.NativeCastFeedback feedback;
            try(var watch=NativeCastCommits.observe(p,1,receipt->{
                receipts.add(receipt);
                if(removeDuringCommit)observe(()->{
                    require(benefit.current(p)&&p.position().equals(origin),"Original benefit and original position must still exist at the real native commit");
                    dismiss();
                    require(!benefit.current(p)&&!benefit.active(p),"The actual original source is gone before deferred displacement");
                });
            }).orElseThrow()){
                feedback=fixture.observeOriginalCastFeedback(()->HunterAbilityRegistry.cast(p,original.name()));
            }
            if(callbackFailure!=null)helper.fail("Original native commit callback failed: "+callbackFailure);
            helper.assertTrue(receipts.size()==1&&receipts.getFirst().ability()==original
                            &&receipts.getFirst().actorId().equals(p.getUUID())&&receipts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                            &&!receipts.getFirst().borrowed()&&receipts.getFirst().paidAmount()>0
                            &&before-HunterMana.current(p)==receipts.getFirst().paidAmount()
                            &&AbilityCooldowns.remainingTicks(p,"huntersgates",id)>0,
                    "Exactly one original native positive receipt, exact bank debit and native cooldown are mandatory"
                            +" ability="+id+" receipts="+receipts.size()+" debit="+(before-HunterMana.current(p))
                            +" cooldown="+AbilityCooldowns.remainingTicks(p,"huntersgates",id)+" feedback="+feedback);
            return receipts.getFirst();
        }
        void beginCharge(){
            var p=fixture.player;target=EntityType.RAVAGER.create(p.serverLevel());helper.assertTrue(target!=null,"An actual native hostile is required");
            target.setPos(fixture.home.add(0,0,16));target.setYRot(180);target.setYHeadRot(180);target.setPersistenceRequired();
            helper.assertTrue(p.serverLevel().addFreshEntity(target)&&!target.isNoAi()&&!target.isNoGravity()&&!target.noPhysics&&!target.isInvulnerable(),
                    "The declared native hostile keeps its original AI, health, movement and collision");
            helper.assertTrue(p.serverLevel().getEntity(target.getUUID())==target
                            &&p.serverLevel().isPositionEntityTicking(target.blockPosition()),
                    "The first charge input requires an actual tracked and ticking native target");
            targetHealth=target.getHealth();
            damage=FamilyDamageObservations.open(p,()->!closed&&RangedJobTrial.completedNativeJob(p),body->body==target,outcome->observe(()->{
                require(outcome.current()&&outcome.originalTarget()==target&&outcome.abilityId().equals("gaster_blaster")
                        &&outcome.entryManaPaid()>0&&outcome.actualHealthAndAbsorptionLost()>0,"Only the original paid beam's actual native health loss is evidence");
                require(actualHits==0,"One finite single-node firing action cannot repeat its original hit");
                actualHits++;firstHitTick=outcome.nativeServerTick();
            })).orElseThrow();
            castTick=p.server.getTickCount();attackMana=HunterMana.current(p);attack=paid("gaster_blaster",false);
            var sources=p.serverLevel().getEntitiesOfClass(RangedGasterController.class,p.getBoundingBox().inflate(64),s->s.ownedBy(p));
            helper.assertTrue(sources.size()==1,"One actual original paid Gaster body owns this charge");gaster=sources.getFirst();
            helper.assertTrue(attackMana-HunterMana.current(p)==attack.paidAmount(),"Charge acceleration never refunds or replaces the attack's own price");
        }
        void chargeTick(){
            var p=fixture.player;int age=p.server.getTickCount()-castTick;
            helper.assertTrue(age<64,"Original finite charge and native collision must settle without extending the observation");
            var frame=gaster.frame().orElse(null);
            if(frame!=null&&!frame.nodes().isEmpty()){
                helper.assertTrue(frame.nodes().size()==1,"The actual synced presentation retains one paid node");var node=frame.nodes().getFirst();
                if(!dismissed){
                    helper.assertTrue(node.charge()==7,"The actual server-published Low Standard charge is seven ticks");fastFrameSeen=true;
                    if(mode==Mode.CHARGE_LOST&&node.age()<7){dismiss();return;}
                }else if(p.server.getTickCount()>dismissTick){
                    helper.assertTrue(node.charge()==8,"The exact unfired source restores its original eight-tick charge in the synced client frame");originalFrameSeen=true;
                }
                int expected=mode==Mode.CHARGE_LOST?8:7;
                if(age<expected)helper.assertTrue(actualHits==0&&node.phase()!=RangedBlasterFrame.Phase.FIRING,
                        "Neither physical damage nor the server's client frame may fire before the current original schedule");
            }
            int expected=mode==Mode.CHARGE_LOST?8:7;
            if(actualHits>0)helper.assertTrue(firstHitTick-castTick==expected&&target.getHealth()<targetHealth,
                    "The actual original paid beam hits on precisely the same native deadline advertised by its frame");
            if(!gaster.isRemoved())return;
            helper.assertTrue(fastFrameSeen&&actualHits==1&&(mode!=Mode.CHARGE_LOST||dismissed&&originalFrameSeen),
                    "The paid finite charge must really fire once; cleanup cannot substitute for faster or restored native work");
            finish();
        }
        void beginDodge(){
            var p=fixture.player;origin=p.position();originalHealth=p.getHealth();castTick=p.server.getTickCount();
            arrow=new Arrow(EntityType.ARROW,p.serverLevel());arrow.setPos(p.getEyePosition().add(p.getLookAngle().scale(4)));
            arrow.setDeltaMovement(p.getLookAngle().scale(-1));
            helper.assertTrue(p.serverLevel().addFreshEntity(arrow)&&!arrow.isNoGravity()&&!arrow.noPhysics&&!arrow.isInvisible(),
                    "One declared native orphaned/dispenser-style arrow uses original gravity, damage, collision and subsequent ticks");
            attackMana=HunterMana.current(p);attack=paid("sans_emergency_shortcut",mode==Mode.DODGE_LOST);
            movement=RangedCombatRuntime.current(p).orElseThrow().observation().lastMovement();
            helper.assertTrue(movement!=null&&movement.nativeTick()==castTick&&movement.originalThreatSources().contains(arrow.getUUID())
                            &&movement.origin().equals(origin),"Actual original native paid movement must retain its exact perceived arrow and body");
            // Reconstruct the discrete observed route length, allowing only
            // coordinate subtraction roundoff before its one price rounding.
            double actualDistance=movement.destination().distanceTo(origin),authoredDistance=Double.NaN;
            for(double candidate:new double[]{1.25,2.5,Math.min(8,RangedEarnedDevelopment.current(p).quickShortcutRange)})
                if(Math.abs(actualDistance-candidate)<1e-7){authoredDistance=candidate;break;}
            helper.assertTrue(Double.isFinite(authoredDistance),"The actual movement must retain one bounded originally prepared route length");
            int work=Math.max(1,(int)Math.ceil(authoredDistance/1.25))*(movement.kind().equals("SHORTCUT")?2:1);
            int unboosted=UncappedProgressionRules.quote(UncappedProgressionRules.Band.NOMINAL,0,0,work).orElseThrow();
            helper.assertTrue(attack.paidAmount()==RangedManifestationRules.dodgeCost(unboosted,RangedManifestationRules.Intensity.LOW)
                            &&attack.paidAmount()<unboosted&&attackMana-HunterMana.current(p)==attack.paidAmount(),
                    "The selected ordinary first dodge pays its actual positive Low-reduced native workload exactly once");
            helper.assertTrue(AbilityCooldowns.remainingTicks(p,"huntersgates","sans_emergency_shortcut")==RangedEarnedDevelopment.current(p).dodgeRecoveryTicks,
                    "A cost reduction does not reduce the original earned native recovery clock");
            if(mode==Mode.DODGE_LOST)helper.assertTrue(dismissed&&!movement.moved()&&movement.result().equals("OBSERVATION")&&p.position().equals(origin),
                    "A post-debit source retirement refuses actual movement without replay, refund or free protection");
            else helper.assertTrue(movement.moved()&&movement.result().equals("CURRENT")&&p.position().distanceToSqr(origin)>.0025&&benefit.current(p),
                    "The same original funded source permits a genuinely paid native displacement");
        }
        void dodgeTick(){
            var p=fixture.player;int age=p.server.getTickCount()-castTick;if(age<8)return;
            helper.assertTrue(age<16,"The original approaching arrow must settle within its unchanged short native path");
            if(mode==Mode.DODGE_LOST)helper.assertTrue(originalIncoming>0&&p.getHealth()<originalHealth,
                    "A vanished benefit leaves the actual undefended body exposed to the original arrow's native damage");
            else helper.assertTrue(originalIncoming==0&&p.getHealth()==originalHealth,
                    "The actual paid move must evade the real ticking native arrow without HP or immunity changes");
            finish();
        }
        void dismiss(){
            var p=fixture.player;double before=HunterMana.current(p);int clock=AbilityCooldowns.remainingTicks(p,"huntersgates",RangedManifestationRules.ROOT);
            RangedPlayerControls.intent(p,new MonarchInputArbiter.Intent(MonarchInputArbiter.Action.AUTHORITY,MonarchInputArbiter.Kind.TAP,1));
            require(manifestation.isRemoved()&&RangedManifestationController.actionBenefit(p).isEmpty()&&!benefit.active(p),
                    "Ordinary toggle must retire this exact original source and its retained benefit");
            require(HunterMana.current(p)==before&&AbilityCooldowns.remainingTicks(p,"huntersgates",RangedManifestationRules.ROOT)==clock,
                    "Source retirement cannot refund native mana or reset an original cooldown");dismissed=true;dismissTick=p.server.getTickCount();
        }
        void incoming(LivingIncomingDamageEvent event){
            if(!closed&&arrow!=null&&event.getEntity()==fixture.player&&event.getSource().getDirectEntity()==arrow&&event.getAmount()>0)originalIncoming++;
        }
        void finish(){
            helper.assertTrue(RangedJobTrial.completedNativeJob(fixture.player)
                            &&PowerPolicyServer.lastJudgmentInheritance(fixture.player.server,fixture.player.getUUID()).isEmpty(),
                    "These Low payment components never manufacture Last Judgment or later Authority");
            close();helper.succeed();
        }
        void observe(Runnable callback){try{callback.run();}catch(RuntimeException|Error failure){if(callbackFailure==null)callbackFailure=failure;}}
        static void require(boolean condition,String reason){if(!condition)throw new AssertionError(reason);}
        @Override public void close(){
            if(closed)return;closed=true;NeoForge.EVENT_BUS.unregister(incoming);
            try{if(damage!=null)damage.close();if(gaster!=null&&!gaster.isRemoved())gaster.discard();if(arrow!=null&&!arrow.isRemoved())arrow.discard();
                if(target!=null&&!target.isRemoved())target.discard();if(manifestation!=null&&!manifestation.isRemoved())manifestation.discard();}
            finally{fixture.close();}
        }
    }
}
