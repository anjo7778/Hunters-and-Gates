package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.integration.NativeActionCastGate;
import com.huntersandgates.monarch.input.MonarchInputArbiter;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.extensions.FamilyDamageObservations;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterSkills;

/** Historical Job is disclosed. Karma is created only by the original useful
 * native hit; no later Authority certificate or numerical combat mark is seeded. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeLastJudgmentKarmaGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=1400,batch="alpha2_native_paid_karma")
    public static void originalPaidDamageAddsKarmaOnceAndSessionRetirementRemovesIt(GameTestHelper helper){
        new KarmaRun(helper).start();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="alpha2_native_verdict_unfunded")
    public static void copiedVerdictShapeAndUnfundedBodyCannotSpendOrKill(GameTestHelper helper){
        try(var fixture=TestHunters.unawakened(helper)){
            fixture.observeNativePresences();var owner=fixture.player;
            var original=PowerCatalog.get().abilities().get(RangedLegacyRoutes.Destination.FINAL_VERDICT.canonicalRoot);
            double before=HunterMana.current(owner);var session=PowerCombat.castSession(owner);
            var forged=new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),
                    original.cost(),original.cooldown(),original.tier(),List.of(RangedExecutionDefinitions.VERDICT),original.requiredMastery());
            helper.assertTrue(!RangedVerdictEligibility.available(owner,original)
                            &&RangedNativeAdmission.prepare(owner,original).prepared().isEmpty()&&!PowerEngine.execute(owner,forged),
                    "A copied ultimate or private shape cannot replace actual Complete Authority and paid admission");
            var body=new RangedVerdictController(RangedVerdictRegistration.TYPE.get(),helper.getLevel());body.setPos(owner.position());
            helper.assertTrue(helper.getLevel().addFreshEntity(body),"Original unfunded negative-fixture body joins the native world");
            body.tick();
            helper.assertTrue(body.isRemoved()&&!body.fundedActive()&&HunterMana.current(owner)==before
                            &&PowerCombat.isCurrentSession(owner,session),
                    "An unbound Verdict retires without native payment, target damage, Karma or session mutation");
        }
        helper.succeed();
    }

    private static final class KarmaRun implements AutoCloseable {
        final GameTestHelper helper;
        final NativeLastJudgmentFixtures fixture;
        final Consumer<EntityTickEvent.Post> afterEntity=this::afterEntity;
        final List<FamilyExecution.PaidDamage> paid=new ArrayList<>();
        FamilyDamageObservations.Subscription observation;
        RangedGasterController source;
        Ravager target;
        RuntimeException callbackFailure;
        boolean closed,replayed,inputFailureObserved;
        int phase;
        KarmaRun(GameTestHelper helper){this.helper=helper;fixture=NativeLastJudgmentFixtures.open(helper);}
        void start(){
            NeoForge.EVENT_BUS.addListener(EntityTickEvent.Post.class,afterEntity);
            helper.testInfo.addListener(new GameTestListener(){
                public void testStructureLoaded(GameTestInfo info){}
                public void testPassed(GameTestInfo info,GameTestRunner runner){close();}
                public void testFailed(GameTestInfo info,GameTestRunner runner){close();}
                public void testAddedForRerun(GameTestInfo prior,GameTestInfo next,GameTestRunner runner){close();}
            });
            helper.onEachTick(this::tick);
        }
        void tick(){
            if(closed)return;if(callbackFailure!=null)helper.fail("Original Karma observation failed: "+callbackFailure);
            fixture.tick();var owner=fixture.player;
            helper.assertTrue(owner.isAlive()&&!owner.isCreative()&&!owner.isSpectator(),"Original paid Survival actor remains live");
            if(phase==0){
                var original=PowerCatalog.get().abilities().get("gaster_blaster");
                if(!fixture.ready()||!HunterSkills.hasLearned(owner,original.name()))return;
                var choices=RangedPreferencesStore.read(owner).preferences().orElseThrow();
                var selected=new RangedPreferences(choices.revision(),new RangedPreferences.Gaster(RangedPreferences.Formation.WING,
                        RangedPreferences.Firing.SINGLE,RangedPreferences.BlasterType.STANDARD,1,.05,
                        RangedPreferences.Targeting.AUTO,RangedPreferences.Persistence.FOLLOW),choices.bones(),choices.gravity(),choices.utility(),
                        RangedPreferences.Authority.FINAL_VERDICT,choices.spending(),0,false);
                helper.assertTrue(RangedPreferencesStore.update(owner,choices.revision(),selected).status()==RangedPreferencesStore.Status.SAVED,
                        "Only original saved manual choices are changed");
                prepareTarget();
                helper.assertTrue(RangedKarma.observe(owner,target).isEmpty(),"An ordinary hostile body starts without any mark");
                double before=HunterMana.current(owner);
                var verdict=PowerCatalog.get().abilities().get(RangedLegacyRoutes.Destination.FINAL_VERDICT.canonicalRoot);
                RangedPlayerControls.intent(owner,new MonarchInputArbiter.Intent(MonarchInputArbiter.Action.AUTHORITY,MonarchInputArbiter.Kind.TAP,1));
                helper.assertTrue(!RangedVerdictEligibility.available(owner,verdict)&&HunterMana.current(owner)==before
                                &&AbilityCooldowns.remainingTicks(owner,"huntersgates",verdict.id())==0,
                        "A real historical Job and selected Verdict still cannot grant Complete Authority or spend its cast");
                observation=FamilyDamageObservations.open(owner,()->!closed&&fixture.ready(),body->body==target,fact->{
                    if(paid.size()<4)paid.add(fact);
                }).orElseThrow();
                var receipts=new ArrayList<NativeCastCommits.Receipt>();
                var clockBefore=TestHunters.observeNativeAbilityClock(owner,original.id());
                var targetBefore=observeTargetBeforeInput();var actionBefore=observeActionBeforeInput();
                TestHunters.NativeCastFeedback feedback;
                try(var watch=NativeCastCommits.observe(owner,1,receipts::add).orElseThrow()){
                    feedback=fixture.observeOriginalCastFeedback(()->{
                        RangedPlayerControls.intent(owner,new MonarchInputArbiter.Intent(MonarchInputArbiter.Action.PERSISTENT,MonarchInputArbiter.Kind.PRESS,2));
                        return true; // The void intent returned; this is not a native cast result.
                    });
                }
                boolean paidAsExpected=receipts.size()==1&&receipts.getFirst().ability()==original&&receipts.getFirst().paidAmount()>0
                                &&receipts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                                &&before-HunterMana.current(owner)==receipts.getFirst().paidAmount();
                if(!paidAsExpected)observeInputFailure(original,before,receipts,clockBefore,targetBefore,actionBefore,feedback);
                helper.assertTrue(paidAsExpected,
                        "The independent persistent-Gaster input still creates its actual paid source while the Authority wheel selects Verdict");
                var bodies=owner.serverLevel().getEntitiesOfClass(RangedGasterController.class,owner.getBoundingBox().inflate(64),s->s.ownedBy(owner));
                helper.assertTrue(bodies.size()==1&&bodies.getFirst().persistent(),"One original persistent source keeps the genuine paid hit current for replay refusal");
                source=bodies.getFirst();phase=1;return;
            }
            if(!replayed)return;
            helper.assertTrue(target.isAlive()&&!target.isNoAi()&&!target.isInvulnerable()&&!target.noPhysics,
                    "The ordinary hostile retains original health, AI, collision and damage rules");
            RangedPlayerControls.intent(owner,new MonarchInputArbiter.Intent(MonarchInputArbiter.Action.RECALL,MonarchInputArbiter.Kind.DISMISS_ALL,3));
            helper.assertTrue(source.isRemoved()&&RangedKarma.observe(owner,target).isPresent(),
                    "Existing earned combat marks can outlive a dismissed source without creating further damage");
            var before=RangedKarma.observe(owner,target).orElseThrow();double mana=HunterMana.current(owner);float health=target.getHealth();
            RangedKarma.observe(paid.getFirst());
            helper.assertTrue(RangedKarma.observe(owner,target).orElseThrow().equals(before)&&HunterMana.current(owner)==mana&&target.getHealth()==health,
                    "A retired source's old paid outcome cannot add a second mark, debit, refund or hit");
            var session=PowerCombat.castSession(owner);PowerCombat.clear(owner);
            helper.assertTrue(!PowerCombat.isCurrentSession(owner,session)&&RangedKarma.observe(owner,target).isEmpty()
                            &&HunterMana.current(owner)==mana&&target.getHealth()==health,
                    "The original source-session retirement discards marks without restoring resources or targets");
            helper.assertTrue(PowerPolicyServer.lastJudgmentInheritance(owner.server,owner.getUUID()).isEmpty()
                            &&PowerPolicyServer.judgmentCompletion(owner.server,owner.getUUID()).isEmpty(),
                    "An ordinary combat component never creates Partial or Complete Authority");
            close();helper.succeed();
        }
        /** Only current loaded lookups of the already-created original target. */
        Map<String,Object> observeTargetBeforeInput(){
            try{
                var level=fixture.player.serverLevel();var row=new LinkedHashMap<String,Object>();
                row.put("observed",true);row.put("uuid",target.getStringUUID());row.put("entity_id",target.getId());
                row.put("same_loaded_body",level.getEntity(target.getUUID())==target);row.put("same_level",target.level()==level);
                row.put("ticks",target.tickCount);row.put("alive",target.isAlive());row.put("removed",target.isRemoved());
                row.put("position",target.position().toString());row.put("health",target.getHealth());
                row.put("native_position_entity_ticking",level.isPositionEntityTicking(target.blockPosition()));
                return row;
            }catch(RuntimeException unavailable){return Map.of("observed",false,"failure",unavailable.getClass().getSimpleName());}
        }
        Map<String,Object> observeActionBeforeInput(){
            try{
                var owner=fixture.player;
                if(net.neoforged.fml.ModList.get().isLoaded("epicfight")
                        &&!owner.hasData(yesman.epicfight.registry.entries.EpicFightAttachmentTypes.ENTITY_PATCH))
                    return Map.of("observed",false,"status","missing_original_epicfight_attachment");
                if(net.neoforged.fml.ModList.get().isLoaded("parcool")
                        &&!owner.hasData(com.alrex.parcool.common.attachment.Attachments.PARKOURABILITY))
                    return Map.of("observed",false,"status","missing_original_parcool_attachment");
                String reason=NativeActionCastGate.reason(owner);
                return Map.of("observed",true,"reason",reason==null?"":reason.substring(0,Math.min(reason.length(),256)));
            }catch(RuntimeException|LinkageError unavailable){return Map.of("observed",false,"status",unavailable.getClass().getSimpleName());}
        }
        /** One failed original intent only; no target/planning/input replay. */
        void observeInputFailure(PowerCatalog.Ability ability,double before,List<NativeCastCommits.Receipt> receipts,
                TestHunters.NativeAbilityClock clockBefore,Map<String,Object> targetBefore,Map<String,Object> actionBefore,
                TestHunters.NativeCastFeedback feedback){
            if(inputFailureObserved)return;inputFailureObserved=true;
            try{
                var owner=fixture.player;var row=new LinkedHashMap<String,Object>();
                row.put("scope","single_original_persistent_intent_before_unchanged_paid_assertion");
                row.put("owner",owner.getStringUUID());row.put("native_tick",owner.server.getTickCount());row.put("root",ability.id());
                row.put("selected_authority","FINAL_VERDICT");row.put("intent","PERSISTENT:PRESS:2");
                row.put("intent_returned_normally",feedback.nativeReturned());row.put("native_cast_return_observed",false);
                double after=HunterMana.current(owner);row.put("mana_before",before);row.put("mana_after",after);row.put("observed_debit",before-after);
                row.put("receipt_count",receipts.size());var paid=new ArrayList<Map<String,Object>>();
                for(var receipt:receipts.stream().limit(4).toList())paid.add(Map.of(
                        "event",receipt.eventId().toString(),"actor",receipt.actorId().toString(),"ability",receipt.abilityId(),
                        "same_ability_object",receipt.ability()==ability,"paid",receipt.paidAmount(),"payment",receipt.paymentKind().name(),
                        "borrowed",receipt.borrowed(),"game_time",receipt.tick(),"session",receipt.castSession().toString()));
                row.put("receipts",paid);row.put("receipts_truncated",receipts.size()>4);
                row.put("clock_before",clockBefore);row.put("clock_after",TestHunters.observeNativeAbilityClock(owner,ability.id()));
                row.put("target_before",targetBefore);row.put("native_action_gate_before",actionBefore);
                row.put("original_input_feedback",feedback.messages().stream().limit(4).map(text->text.substring(0,Math.min(text.length(),256))).toList());
                row.put("feedback_truncated",feedback.truncated()||feedback.messages().size()>4||feedback.messages().stream().anyMatch(text->text.length()>256));
                row.put("bounded_outbound_before",feedback.beforePackets());row.put("bounded_outbound_after",feedback.afterPackets());
                row.put("limits",Map.of("rows",1,"receipts",4,"messages",4,"message_chars",256,"outbound_packets",128,"targets",1));
                System.out.println("HG_LAST_JUDGMENT_KARMA_INPUT_FAILURE "+new com.google.gson.Gson().toJson(row));
            }catch(RuntimeException unavailable){System.out.println("HG_LAST_JUDGMENT_KARMA_INPUT_FAILURE_UNAVAILABLE "+unavailable.getClass().getSimpleName());}
        }
        void prepareTarget(){
            for(int x=0;x<=11;x++)for(int z=0;z<=24;z++){
                helper.setBlock(new BlockPos(x,2,z),Blocks.STONE);
                for(int y=3;y<=7;y++)helper.setBlock(new BlockPos(x,y,z),Blocks.AIR);
            }
            target=EntityType.RAVAGER.create(helper.getLevel());helper.assertTrue(target!=null,"Original native hostile body");
            target.setPos(fixture.home.add(0,0,16));target.setPersistenceRequired();
            helper.assertTrue(helper.getLevel().addFreshEntity(target)&&!target.isNoAi()&&!target.noPhysics&&!target.isInvulnerable(),
                    "No HP, AI, vulnerability, armor or native damage override is installed on the target");
            var owner=fixture.player;var direction=target.getEyePosition().subtract(owner.getEyePosition());
            float yaw=(float)Math.toDegrees(Math.atan2(-direction.x,direction.z));
            float pitch=(float)-Math.toDegrees(Math.atan2(direction.y,Math.sqrt(direction.x*direction.x+direction.z*direction.z)));
            owner.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(yaw,pitch,owner.onGround()));
        }
        void afterEntity(EntityTickEvent.Post event){
            if(closed||replayed||source==null||event.getEntity()!=source||paid.isEmpty())return;
            try{
                var fact=paid.getFirst();var owner=fixture.player;
                helper.assertTrue(fact.current()&&fact.actor()==owner&&fact.originalTarget()==target&&fact.actualHealthAndAbsorptionLost()>0,
                        "Only an original still-current paid native hit is submitted to the replay control");
                var original=RangedKarma.observe(owner,target).orElse(null);
                helper.assertTrue(original!=null&&original.marks()>0
                                &&original.marks()<=target.getMaxHealth()*RangedKarmaRules.WINDOW_FRACTION,
                        "The production hit path itself must first produce bounded Karma before any diagnostic replay");
                RangedKarma.observe(fact);RangedKarma.observe(fact);
                helper.assertTrue(RangedKarma.observe(owner,target).orElseThrow().equals(original),
                        "Replaying the same live opaque outcome cannot duplicate Karma across observers");
                replayed=true;
            }catch(RuntimeException failure){callbackFailure=failure;}
        }
        @Override public void close(){
            if(closed)return;closed=true;NeoForge.EVENT_BUS.unregister(afterEntity);
            try{if(observation!=null)observation.close();if(target!=null&&!target.isRemoved())target.discard();}
            finally{fixture.close();}
        }
    }
}
