package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.monarch.input.MonarchInputArbiter;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyDamageObservations;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.JudgmentCompletion;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.skill.HunterSkills;

/** Final Verdict mechanism, only after the same actor actually earned Complete
 * through the original Last Judge and native dungeon continuation. The new
 * ordinary hostile target is explicitly supplied here; no progression, marks,
 * HP, MP, AI, damage override or entitlement is supplied. */
final class NativeLastJudgmentVerdictProbe implements NativeLastJudgmentGameTests.Continuation {
    private static final String GASTER=RangedLegacyRoutes.Destination.GASTER_DOMINION.canonicalRoot;
    private static final String VERDICT=RangedLegacyRoutes.Destination.FINAL_VERDICT.canonicalRoot;
    private final GameTestHelper h;
    private final NativeLastJudgmentFixtures f;
    private final ServerLevel world;
    private final UUID session;
    private final JudgmentCompletion completion;
    private final List<FamilyExecution.PaidDamage> damage=new ArrayList<>();
    private FamilyDamageObservations.Subscription observation;
    private Ravager target;
    private NativeCastCommits.Receipt gasterReceipt,verdictReceipt;
    private RangedVerdictController verdictSource;
    private FamilyExecution.PaidDamage gasterHit,verdictHit;
    private int age,step,verdictAt,quietAt,cooldown;
    private long gesture;
    private double marksBefore;
    private float healthAfterVerdict;
    private boolean closed,done,emptyMarksRejected;

    NativeLastJudgmentVerdictProbe(GameTestHelper helper,NativeLastJudgmentFixtures fixture){
        h=helper;f=fixture;world=f.player.serverLevel();session=PowerCombat.castSession(f.player);
        completion=PowerPolicyServer.judgmentCompletion(f.player.server,f.player.getUUID()).orElseThrow();
        h.assertTrue(completion.completed()&&completion.portfolioReady()&&completion.victory().isPresent()
                        &&RangedLastJudgmentQualification.earnedStage(f.player).orElse(null)==AuthorityLedger.Stage.COMPLETE,
                "Only this same actual completed portfolio and native saved receipt authorize the positive Verdict mechanism");
        h.assertTrue(RangedManifestationController.observedIntensity(f.player).isEmpty(),
                "Complete entitlement alone never starts a free Full Manifestation or adds untracked damage");
    }
    @Override public boolean tick(){
        if(done)return true;
        h.assertTrue(!closed&&++age<=1600&&f.player.isAlive()&&!f.player.isRemoved()&&f.player.serverLevel()==world
                        &&PowerCombat.isCurrentSession(f.player,session),
                "The same actual earned actor/session must survive and pay for Verdict; no refill or skipped positive assertion, phase="+step+", mana="+HunterMana.current(f.player));
        h.assertTrue(PowerPolicyServer.judgmentCompletion(f.player.server,f.player.getUUID()).orElse(null)==completion
                        &&RangedLastJudgmentQualification.earnedStage(f.player).orElse(null)==AuthorityLedger.Stage.COMPLETE,
                "Combat marks and Verdict do not replace or advance the original Complete qualification");
        var original=PowerCatalog.get().abilities().get(VERDICT);
        if(step==0){
            if(!HunterSkills.hasLearned(f.player,original.name()))return false;
            h.assertTrue(RangedVerdictEligibility.available(f.player,original),"Original owner automatically learns the genuinely earned native Verdict");
            if(!world.getEntitiesOfClass(RangedGasterController.class,f.player.getBoundingBox().inflate(64),s->s.ownedBy(f.player)).isEmpty())return false;
            choose();prepareTarget();
            observation=FamilyDamageObservations.open(f.player,()->!closed&&PowerCombat.isCurrentSession(f.player,session),body->body==target,fact->{
                h.assertTrue(damage.size()<4&&fact.current()&&fact.actor()==f.player&&fact.originalTarget()==target
                                &&fact.entryManaPaid()>0&&fact.actualHealthAndAbsorptionLost()>0,
                        "Only the original currently paid native source can publish positive damage on this exact body");
                damage.add(fact);
            }).orElseThrow();step=1;return false;
        }
        h.assertTrue(target!=null&&world.getEntity(target.getUUID())==target&&target.isAlive()
                        &&!target.isNoAi()&&!target.noPhysics&&!target.isInvulnerable(),
                "The explicitly supplied ordinary hostile keeps real AI, health, physics and vulnerability throughout the mechanism");
        face();focus();
        if(step==1){
            if(!emptyMarksRejected){
                h.assertTrue(RangedKarma.observe(f.player,target).isEmpty(),"An ordinary new body starts with no copied Karma");
                float health=target.getHealth();
                h.assertTrue(attempt(VERDICT)==null&&target.getHealth()==health&&AbilityCooldowns.remainingTicks(f.player,"huntersgates",VERDICT)==0,
                        "Real Complete and learned Verdict still cannot cast without original useful paid combat marks");
                emptyMarksRejected=true;
            }
            if(AbilityCooldowns.remainingTicks(f.player,"huntersgates",GASTER)>0)return false;
            gasterReceipt=attempt(GASTER);if(gasterReceipt!=null)step=2;return false;
        }
        if(step==2){
            if(gasterHit==null)gasterHit=damage.stream().filter(p->p.abilityId().equals(GASTER)&&p.nativeInvocation().equals(gasterReceipt.eventId())).findFirst().orElse(null);
            if(gasterHit==null)return false;
            var mark=RangedKarma.observe(f.player,target).orElse(null);if(mark==null)return false;
            h.assertTrue(mark.marks()>0&&mark.marks()<=mark.maximum()&&mark.marks()<=target.getMaxHealth()*RangedKarmaRules.WINDOW_FRACTION,
                    "One actual positive Gaster outcome creates a bounded original combat mark, without a setter or replay");
            marksBefore=mark.marks();verdictReceipt=attempt(VERDICT);if(verdictReceipt==null)return false;
            verdictAt=f.player.server.getTickCount();cooldown=AbilityCooldowns.remainingTicks(f.player,"huntersgates",VERDICT);
            h.assertTrue(original.cooldown()>=1200&&cooldown==original.cooldown(),"The actual paid Verdict retains its original high native cooldown");
            var sources=world.getEntitiesOfClass(RangedVerdictController.class,f.player.getBoundingBox().inflate(64),s->s.ownedBy(f.player));
            h.assertTrue(sources.size()==1&&sources.getFirst().fundedActive(),"Exactly one real funded Verdict source enters its readable native charge");
            verdictSource=sources.getFirst();
            h.assertTrue(RangedKarma.observe(f.player,target).orElseThrow().marks()==marksBefore,
                    "Native entry payment does not prematurely consume marks before the authored charge");
            h.assertTrue(attempt(VERDICT)==null&&RangedKarma.observe(f.player,target).orElseThrow().marks()==marksBefore
                            &&AbilityCooldowns.remainingTicks(f.player,"huntersgates",VERDICT)==cooldown,
                    "Repeated same-tick native input cannot pay twice, spawn another source or consume marks early");
            step=3;return false;
        }
        if(step==3){
            int elapsed=f.player.server.getTickCount()-verdictAt;
            verdictHit=damage.stream().filter(p->p.abilityId().equals(VERDICT)&&p.nativeInvocation().equals(verdictReceipt.eventId())).findFirst().orElse(null);
            if(verdictHit==null){
                h.assertTrue(elapsed<=RangedVerdictPlanning.LIFETIME_TICKS+2,
                        "A paid positive Verdict must actually consume its marks and produce native damage, not merely prepare or time out");
                if(elapsed<RangedVerdictPlanning.CHARGE_TICKS)h.assertTrue(RangedKarma.observe(f.player,target).isPresent(),
                        "Original marks remain available during the readable paid charge");return false;
            }
            h.assertTrue(verdictHit.actor()==f.player&&verdictHit.originalTarget()==target
                            &&verdictHit.controller().equals(verdictSource.getUUID())
                            &&verdictHit.entryManaPaid()==verdictReceipt.paidAmount()&&verdictHit.actualHealthAndAbsorptionLost()>0
                            &&verdictHit.actualHealthAndAbsorptionLost()<=verdictHit.submittedNativeDamageMaximum()+.0001
                            &&verdictHit.submittedNativeDamageMaximum()<=marksBefore+.0001&&verdictHit.manifestation().isEmpty()
                            &&verdictHit.nativeServerTick()-verdictAt>=RangedVerdictPlanning.CHARGE_TICKS,
                    "The exact paid native Verdict source applies one real resisted, bounded hit after its charge, with original caster and invocation attribution");
            h.assertTrue(verdictSource.isRemoved()&&RangedKarma.observe(f.player,target).isEmpty()
                            &&damage.stream().filter(p->p.abilityId().equals(VERDICT)).count()==1,
                    "The real consumer spends the original marks once, retires its source and does not add new marks from its own damage");
            healthAfterVerdict=target.getHealth();
            h.assertTrue(attempt(VERDICT)==null&&target.getHealth()==healthAfterVerdict
                            &&RangedKarma.observe(f.player,target).isEmpty(),
                    "Repeated ordinary input after consumption cannot replay the prior marks or damage");
            quietAt=f.player.server.getTickCount();step=4;return false;
        }
        if(step==4){
            h.assertTrue(RangedKarma.observe(f.player,target).isEmpty()&&damage.size()==2&&target.getHealth()>=healthAfterVerdict
                            &&world.getEntitiesOfClass(RangedVerdictController.class,f.player.getBoundingBox().inflate(64),s->s.ownedBy(f.player)).isEmpty()
                            &&AbilityCooldowns.remainingTicks(f.player,"huntersgates",VERDICT)>0,
                    "Retired Verdict produces no repeated hit or mark and retains the original spent native cooldown");
            if(f.player.server.getTickCount()-quietAt<20)return false;
            System.out.println("HG_LAST_JUDGMENT_VERDICT_RESULT "+new com.google.gson.Gson().toJson(Map.ofEntries(
                    Map.entry("scope","actual_earned_complete_then_paid_verdict_mechanism_on_supplied_ordinary_hostile"),
                    Map.entry("owner",f.player.getStringUUID()),Map.entry("completion_receipt",completion.completion().orElseThrow().receipt().toString()),
                    Map.entry("target",target.getStringUUID()),Map.entry("target_setup","ordinary_native_ravager_after_gallery_clear_no_stat_or_ai_changes"),
                    Map.entry("karma_paid_event",gasterHit.event().toString()),Map.entry("karma_before",marksBefore),
                    Map.entry("verdict_invocation",verdictReceipt.eventId().toString()),Map.entry("verdict_controller",verdictSource.getStringUUID()),
                    Map.entry("verdict_paid_event",verdictHit.event().toString()),Map.entry("native_mana",verdictReceipt.paidAmount()),
                    Map.entry("native_cooldown_ticks",cooldown),Map.entry("actual_native_damage",verdictHit.actualHealthAndAbsorptionLost()),
                    Map.entry("charged_ticks",verdictHit.nativeServerTick()-verdictAt),Map.entry("marks_consumed_once",true),
                    Map.entry("session_preserved",true),Map.entry("stage","COMPLETE"),Map.entry("earned_first_job_campaign",false))));
            done=true;return true;
        }
        return false;
    }

    private NativeCastCommits.Receipt attempt(String root){
        var ability=PowerCatalog.get().abilities().get(root);
        h.assertTrue(ability!=null&&HunterSkills.hasLearned(f.player,ability.name()),"Only actual original owner-learned roots may be requested");
        double before=HunterMana.current(f.player);var receipts=new ArrayList<NativeCastCommits.Receipt>();
        try(var watch=NativeCastCommits.observe(f.player,1,()->!closed,receipts::add).orElseThrow()){
            HunterAbilityRegistry.cast(f.player,ability.name());
        }
        if(receipts.isEmpty()){
            h.assertTrue(before==HunterMana.current(f.player),"A refused native request cannot debit or create payment evidence");return null;
        }
        h.assertTrue(receipts.size()==1&&receipts.getFirst().ability()==ability&&receipts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                        &&receipts.getFirst().paidAmount()>0&&before-HunterMana.current(f.player)==receipts.getFirst().paidAmount()
                        &&receipts.getFirst().castSession().equals(session),
                "Exactly one original native receipt and matching real bank debit belong to the unchanged earned actor");
        return receipts.getFirst();
    }
    private void choose(){
        var old=RangedPreferencesStore.read(f.player).preferences().orElseThrow();
        var selected=new RangedPreferences(old.revision(),new RangedPreferences.Gaster(RangedPreferences.Formation.WING,
                RangedPreferences.Firing.SINGLE,RangedPreferences.BlasterType.STANDARD,1,.02,RangedPreferences.Targeting.AUTO,
                RangedPreferences.Persistence.FOLLOW),old.bones(),old.gravity(),old.utility(),RangedPreferences.Authority.FINAL_VERDICT,
                old.spending(),old.reserveMana(),old.automaticDodge());
        h.assertTrue(RangedPreferencesStore.update(f.player,old.revision(),selected).status()==RangedPreferencesStore.Status.SAVED,
                "Only ordinary stored output and Authority choices are selected; no damage, resource or mark value is installed");
    }
    private void prepareTarget(){
        target=EntityType.RAVAGER.create(world);h.assertTrue(target!=null,"Native hostile factory exists");
        boolean placed=false;
        for(int radius:new int[]{7,6,8,5}){
            for(int direction=0;direction<8;direction++){
                double angle=direction*Math.PI/4;Vec3 position=f.player.position().add(Math.cos(angle)*radius,0,Math.sin(angle)*radius);
                target.setPos(position);
                if(world.getWorldBorder().isWithinBounds(target.getBoundingBox())&&PowerCombat.hasLoadedBlockSupport(world,target)
                        &&world.noCollision(target,target.getBoundingBox())&&PowerCombat.hasLoadedLineOfSight(f.player,target)){
                    placed=true;break;
                }
            }
            if(placed)break;
        }
        h.assertTrue(placed,"The actual cleared room has a bounded loaded, supported and visible site for the ordinary hostile mechanism target");
        target.setPersistenceRequired();
        h.assertTrue(world.addFreshEntity(target)&&!target.isNoAi()&&!target.noPhysics&&!target.isInvulnerable()
                        &&target.getHealth()==target.getMaxHealth(),
                "The supplied ordinary Ravager keeps its factory health, native AI, armor, collision and vulnerability");face();focus();
    }
    private void face(){
        var direction=target.getEyePosition().subtract(f.player.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-direction.x,direction.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(direction.y,Math.sqrt(direction.x*direction.x+direction.z*direction.z)));
        f.player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(yaw,pitch,f.player.onGround()));
    }
    private void focus(){
        var runtime=RangedCombatRuntime.current(f.player).orElseThrow();
        if(runtime.focus().filter(target.getUUID()::equals).isPresent())return;
        if(runtime.focus().isPresent())RangedPlayerControls.intent(f.player,new MonarchInputArbiter.Intent(MonarchInputArbiter.Action.FOCUS,MonarchInputArbiter.Kind.PRESS,++gesture));
        RangedPlayerControls.intent(f.player,new MonarchInputArbiter.Intent(MonarchInputArbiter.Action.FOCUS,MonarchInputArbiter.Kind.PRESS,++gesture));
    }
    @Override public void close(){
        if(closed)return;closed=true;if(observation!=null)observation.close();
        if(verdictSource!=null&&!verdictSource.isRemoved())verdictSource.discard();
        if(target!=null&&!target.isRemoved())target.discard();
    }
}
