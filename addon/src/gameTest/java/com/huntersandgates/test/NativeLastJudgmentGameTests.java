package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.*;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.skill.HunterSkills;

/** Actual encounter mechanisms from the explicitly supplied historical native
 * Job holder in NativeLastJudgmentFixtures. This is not an earned first Job or
 * four-trial campaign. Positive combat uses ordinary learned native casts,
 * cooldowns and bounded supported movement. Only negative fault probes apply
 * deliberately unpaid native damage; no case seeds a permit, journal or stage. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeLastJudgmentGameTests {
    /** Test-only continuation of the same actually returned native actor. It
     * is reached after all original victory and paid Authority assertions. */
    // Only after the existing combat continuation has returned true can
    // this optional observer replace the connected player through PlayerList.
    interface AfterVictory extends Continuation { boolean checkRejoin(); }
    public interface Continuation extends AutoCloseable { boolean tick(); @Override void close(); }
    public static void startPaidVictoryThen(GameTestHelper h,
            java.util.function.BiFunction<GameTestHelper,NativeLastJudgmentFixtures,Continuation> continuation) {
        new Encounter(h,Mode.VICTORY,Objects.requireNonNull(continuation)).start();
    }
    /** A continuation may disclose a different historical component start;
     * all encounter combat, payment, victory and return assertions are shared. */
    public static void startPaidVictoryThen(GameTestHelper h,NativeLastJudgmentFixtures.Start start,
            java.util.function.BiFunction<GameTestHelper,NativeLastJudgmentFixtures,Continuation> continuation) {
        new Encounter(h,Mode.VICTORY,Objects.requireNonNull(start),Objects.requireNonNull(continuation)).start();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=6_000,batch="alpha2_last_judgment_paid_victory")
    public static void actualPaidNativeDefeatAndDurableReturnGrantOnlyPartialAuthority(GameTestHelper h) {
        new Encounter(h, Mode.VICTORY).start();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=2_400,batch="alpha2_last_judgment_unpaid_fatal")
    public static void earlierPaidChipCannotAuthorizeAnUnpaidPlayerFatalHit(GameTestHelper h) {
        new Encounter(h, Mode.UNPAID_FATAL).start();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=2_400,batch="alpha2_last_judgment_canceled_fatal")
    public static void canceledOriginalNativeDeathCannotGrantEncounterInheritance(GameTestHelper h) {
        new Encounter(h, Mode.CANCELED_FATAL).start();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=1_800,batch="alpha2_last_judgment_retired_actor")
    public static void retiredOriginalActorSessionReturnsWithoutRespawningOrAward(GameTestHelper h) {
        new Encounter(h, Mode.RETIRED_ACTOR).start();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=1_200,batch="alpha2_last_judgment_pre_arena_retry")
    public static void preArenaAbandonmentMayRetryWithoutResettingTheOriginalSession(GameTestHelper h) {
        new BeforeTravel(h).start();
    }

    private enum Mode { VICTORY, UNPAID_FATAL, CANCELED_FATAL, RETIRED_ACTOR }

    /** Ordinary pilot steering from the original published charge corridors.
     * It selects one small input; neither this forecast nor a cue grants a
     * dodge, damage cancellation, movement allowance or future hit result. */
    static Vec3 walkFromCues(AABB body,Vec3 preferred,Vec3 reverse,List<RangedLastJudgeBossEntity.Cue> cues,
            java.util.function.Predicate<Vec3> loadedSweep) {
        var charges=cues.stream().filter(c->c.kind()==0&&!c.active()&&c.width()<=4).toList();
        var candidates=new ArrayList<Vec3>(19);candidates.add(preferred);candidates.add(reverse);candidates.add(Vec3.ZERO);
        if(!charges.isEmpty())for(int i=0;i<16;i++){
            double angle=i*Math.PI/8;candidates.add(new Vec3(Math.cos(angle)*.25,0,Math.sin(angle)*.25));
        }
        Vec3 best=null;double bestRisk=Double.POSITIVE_INFINITY;
        for(var delta:candidates){
            if(!loadedSweep.test(delta))continue;
            if(charges.isEmpty())return delta;
            double risk=delta.distanceToSqr(preferred)*.0001;
            for(var cue:charges)for(int after=1;after<=8;after++){
                var translated=body.move(delta.scale(after));
                if(RangedBeamGeometry.intersects(cue.from(),cue.to(),cue.width(),translated))risk+=64;
                risk+=Math.max(0,cue.width()*cue.width()*.25+.36
                        -RangedBeamGeometry.distanceSquared(cue.from(),cue.to(),translated));
            }
            if(risk<bestRisk){bestRisk=risk;best=delta;}
        }
        return best;
    }
    private static final String RECEIPT = "huntersgates:last_judgment_return";
    private static final String SCOPE = "Prepared historical native Job holder; actual Last Judge admission/combat/return mechanisms only. No earned first-Job or four-trial campaign claim.";

    private static void cleanup(GameTestHelper h, Runnable action) {
        h.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { action.run(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { action.run(); }
            public void testAddedForRerun(GameTestInfo before, GameTestInfo after, GameTestRunner runner) { action.run(); }
        });
    }

    private static void emit(Map<String, Object> fields) {
        var output = new LinkedHashMap<String, Object>(); output.put("scope", SCOPE); output.putAll(fields);
        System.out.println("HG_LAST_JUDGMENT_NATIVE_RESULT " + new com.google.gson.Gson().toJson(output));
    }

    private static final class BeforeTravel implements AutoCloseable {
        final GameTestHelper h; final NativeLastJudgmentFixtures f;
        int step; boolean closed; UUID nativeSession, firstAttempt, secondAttempt; double initialMana;
        BeforeTravel(GameTestHelper h) { this.h=h; f=NativeLastJudgmentFixtures.open(h); cleanup(h,this::close); }
        void start() { h.onEachTick(() -> { if (!closed) try { tick(); } catch (RuntimeException | Error failed) { close(); throw failed; } }); }
        void tick() {
            f.tick();
            h.assertTrue(f.player.isAlive(), "The prepared actor remains alive before original travel");
            if (step==0) {
                if (!f.ready()) return;
                nativeSession=PowerCombat.castSession(f.player); initialMana=HunterMana.current(f.player); f.enter();
                var reserved=RangedLastJudgmentTrial.observe(f.player).orElseThrow(); firstAttempt=reserved.attempt();
                h.assertTrue(reserved.step().equals("BUILD")&&!reserved.originalBodyPresent()
                                &&f.player.serverLevel()==f.player.server.overworld(),
                        "Original reservation precedes arena travel and any boss body");
                f.requestReturn(); step=1; return;
            }
            if (!f.returned()) return;
            var ledger=PowerPolicyServer.authorityLedger(f.player.server);
            var first=ledger.lastJudgments().get(firstAttempt);
            h.assertTrue(first!=null&&first.state()==LastJudgmentInheritance.State.FAILED_RETURNED
                            &&first.death().isEmpty()&&first.returned().isPresent()
                            &&RangedLastJudgmentQualification.earnedStage(f.player).isEmpty()
                            &&PowerCombat.isCurrentSession(f.player,nativeSession)&&HunterMana.current(f.player)>=initialMana,
                    "A durable pre-travel abandonment grants nothing and does not clear the original native session or spend mana");
            if (step==1) {
                h.assertTrue(f.ready(), "The original unchanged actor remains ready after its native return checkpoint");
                String reply=RangedLastJudgmentTrial.enter(f.player);
                var retry=RangedLastJudgmentTrial.observe(f.player).orElse(null);
                h.assertTrue(retry!=null&&!retry.attempt().equals(firstAttempt)&&retry.step().equals("BUILD"),
                        "A distinct honest admission may reuse its unchanged native context: "+reply);
                secondAttempt=retry.attempt(); f.requestReturn(); step=2; return;
            }
            var second=ledger.lastJudgments().get(secondAttempt);
            h.assertTrue(second!=null&&second.state()==LastJudgmentInheritance.State.FAILED_RETURNED
                            &&second.session().equals(first.session())&&!second.boss().equals(first.boss())
                            &&!second.returned().orElseThrow().receipt().equals(first.returned().orElseThrow().receipt())
                            &&second.reservedRevision()>first.returned().orElseThrow().revision()
                            &&ledger.lastJudgments().values().stream().filter(v->v.owner().equals(f.player.getUUID())).count()==2,
                    "Ordered native retries retain two distinct real reservations/returns without replaying an event");
            emit(Map.of("case","pre_arena_retry","owner",f.player.getStringUUID(),"attempt",secondAttempt.toString(),
                    "return_receipt",second.returned().orElseThrow().receipt().toString(),"stage","NONE","original_session_preserved",true,
                    "declared_start",f.startingRecord()));
            close(); h.succeed();
        }
        @Override public void close() { if (!closed) { closed=true; f.close(); } }
    }

    private static final class Encounter implements AutoCloseable {
        final GameTestHelper h; final NativeLastJudgmentFixtures f; final Mode mode;
        final Set<String> phases=new LinkedHashSet<>(), actions=new LinkedHashSet<>();
        final Consumer<LivingDeathEvent> deathObserver=this::died;
        int ticks, enteredAt, combatTicks, casts, deathEvents, canceledEvents, faultAt;
        boolean entered, closed, paidSeen, fault, actualOriginalDeath;
        double committedMana; float originalBossHealth; UUID attempt;
        String lastCastObservation="none";
        RangedLastJudgeBossEntity boss; RangedLastJudgmentTrial.BossPermit permit;
        NativeLastJudgmentAuthorityProbe authorityProbe;
        Map<String,Object> victoryReport;
        final java.util.function.BiFunction<GameTestHelper,NativeLastJudgmentFixtures,Continuation> continuationFactory;
        Continuation continuation;
        AfterVictory postVictory;
        Encounter(GameTestHelper h, Mode mode) {
            this(h,mode,null);
        }
        Encounter(GameTestHelper h, Mode mode,
                java.util.function.BiFunction<GameTestHelper,NativeLastJudgmentFixtures,Continuation> continuationFactory) {
            this(h,mode,mode==Mode.RETIRED_ACTOR?NativeLastJudgmentFixtures.Start.PILOT40
                    :NativeLastJudgmentFixtures.Start.ENDGAME_COMPONENT,continuationFactory);
        }
        Encounter(GameTestHelper h, Mode mode,NativeLastJudgmentFixtures.Start start,
                java.util.function.BiFunction<GameTestHelper,NativeLastJudgmentFixtures,Continuation> continuationFactory) {
            this.h=h; this.mode=mode; f=NativeLastJudgmentFixtures.open(h,Objects.requireNonNull(start));
            this.continuationFactory=continuationFactory;
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,true,LivingDeathEvent.class,deathObserver);
            cleanup(h,this::close);
        }
        void start() { h.onEachTick(() -> { if (!closed) try { tick(); } catch (RuntimeException | Error failed) { close(); throw failed; } }); }
        void died(LivingDeathEvent event) {
            if (event.getEntity()!=boss) return;
            deathEvents++;
            if (mode==Mode.CANCELED_FATAL&&fault) { event.setCanceled(true); canceledEvents++; }
            else if (!event.isCanceled()&&event.getSource().getEntity()==f.player) actualOriginalDeath=true;
        }
        void tick() {
            if(postVictory!=null){
                if(postVictory.checkRejoin()){
                    victoryReport.put("post_partial_continuation",true);
                    victoryReport.put("native_bank_rejoined",true);
                    emit(victoryReport);close();h.succeed();
                }
                return;
            }
            ticks++; f.tick();
            h.assertTrue(f.player.isAlive()&&!f.player.isRemoved(), "The real prepared Survival actor must survive this bounded component: "+diagnostic());
            if (continuation!=null) {
                if (continuation.tick()) {
                    if(continuation instanceof AfterVictory completed){postVictory=completed;return;}
                    victoryReport.put("post_partial_continuation",true);emit(victoryReport);close();h.succeed();
                }
                return;
            }
            if (authorityProbe!=null) {
                h.assertTrue(!RangedLastJudgmentTrial.active(f.player)
                                &&RangedLastJudgmentQualification.earnedStage(f.player).orElse(null)==AuthorityLedger.Stage.PARTIAL,
                        "Later original player controls retain their already earned returned Partial qualification");
                if (authorityProbe.tick()) finishAuthorityProbe();
                return;
            }
            if (!entered) {
                if (!f.ready()) return;
                choices(); f.enter(); entered=true; enteredAt=ticks;
                attempt=RangedLastJudgmentTrial.observe(f.player).orElseThrow().attempt(); return;
            }
            if (boss==null) {
                boss=f.boss().orElse(null);
                if (boss!=null) {
                    permit=RangedLastJudgmentTrial.bossPermit(boss).orElseThrow(); originalBossHealth=boss.getHealth();
                    h.assertTrue(originalBossHealth==RangedLastJudgeRules.MAX_HEALTH&&boss.getMaxHealth()==RangedLastJudgeRules.MAX_HEALTH
                                    &&boss.remainingReserve()+boss.spentReserve()==RangedLastJudgeRules.capacity()&&permit.mayAct(),
                            "The actual unmodified fixed authored boss baseline begins behind its original permit");
                }
            }
            if (permit!=null) RangedLastJudgeBoss.observe(permit).ifPresent(o->{
                phases.add(o.phase()); o.recentPaidActions().forEach(a->actions.add(a.action()));
            });
            var observation=RangedLastJudgmentTrial.observe(f.player).orElse(null);
            if (observation!=null&&observation.paidDamage()) paidSeen=true;
            if (observation!=null&&observation.step().equals("COMBAT")) {
                if (combatTicks == 0) {
                    var arena = f.player.serverLevel();
                    h.assertTrue(boss != null && arena.getEntity(observation.boss()) == boss
                                    && arena.areEntitiesLoaded(boss.chunkPosition().toLong())
                                    && arena.isPositionEntityTicking(boss.blockPosition()),
                            "The original tracked Judge must be in an entity-ticking arena before combat: "+diagnostic());
                }
                combatTicks++;
                h.assertTrue(RangedLastJudgmentQualification.earnedStage(f.player).isEmpty(),
                        "No phase, paid hit or still-active boss encounter grants premature Authority");
                if (boss==null||!boss.isAlive()||fault) return;
                if (mode==Mode.RETIRED_ACTOR) {
                    var original=PowerCombat.castSession(f.player); PowerCombat.clear(f.player); fault=true; faultAt=ticks;
                    h.assertTrue(!PowerCombat.isCurrentSession(f.player,original)&&!permit.mayAct(),
                            "Retiring the actual native cast session immediately revokes original boss action custody");
                    return;
                }
                if ((mode==Mode.UNPAID_FATAL||mode==Mode.CANCELED_FATAL)&&paidSeen) {
                    h.assertTrue(boss.getHealth()>0&&boss.getHealth()<originalBossHealth,
                            "The negative terminal probe requires a real earlier paid nonfatal hit on this exact body");
                    fault=true; faultAt=ticks;
                    h.assertTrue(NativeHunterAccess.hurt(f.player,boss,10_000),
                            "Deliberately unpaid negative native damage must enter its ordinary original damage pipeline");
                    if (mode==Mode.UNPAID_FATAL) h.assertTrue(!boss.isAlive()&&actualOriginalDeath,
                            "The negative must contain an actual player-attributed original native death, not setHealth or discard");
                    else h.assertTrue(canceledEvents==1,
                            "The original actual native fatal event was canceled by the explicit negative listener");
                    return;
                }
                move();
                // Do not spend the entire encounter repeating an evaded single shot.
                // Keep the quarter-output chip and original time limit. After six
                // cycles, use ordinary multi-pulse pressure at beginner capacity.
                if (terminalProbe() && !paidSeen && combatTicks == 145) choices();
                if (terminalProbe() && combatTicks % 120 == 0)
                    System.out.println("HG_TERMINAL_APPROACH "+mode+" "+diagnostic());
                // Bone pressure first can consume a real opponent's evasion;
                // a later original Gaster input still honors its own cooldown.
                if (combatTicks%24==0) cast("bone_barrage");
                if (combatTicks%24==12) cast("gaster_blaster");
                return;
            }
            if (mode!=Mode.VICTORY) h.assertTrue(RangedLastJudgmentQualification.earnedStage(f.player).isEmpty(),
                    "Rejected or interrupted terminal evidence never creates Authority");
            if (!f.returned()) return;
            var original=PowerPolicyServer.authorityLedger(f.player.server).lastJudgments().get(attempt);
            h.assertTrue(original!=null&&original.returned().isPresent()&&boss!=null&&boss.isRemoved()
                            &&permit!=null&&!permit.current()&&!permit.mayAct(),
                    "The original body and capability retire before a completed real safe return: "+diagnostic());
            var retired=RangedLastJudgeBoss.observe(permit).orElseThrow();
            h.assertTrue(retired.closed()&&retired.sources()==0&&retired.blasterPoints()==0&&retired.bonePoints()==0
                            &&boss.visualCues().isEmpty(),
                    "Original paid boss sources, occupied points and cues cannot survive terminal return");
            if (mode==Mode.VICTORY) {
                if (!f.ready()) return;
                if (authorityProbe==null) {
                    victory(original,retired);
                    authorityProbe=new NativeLastJudgmentAuthorityProbe(h,f);
                }
                if (!authorityProbe.tick()) return;
                finishAuthorityProbe();return;
            } else {
                h.assertTrue(fault&&original.state()==LastJudgmentInheritance.State.FAILED_RETURNED&&original.death().isEmpty()
                                &&PowerPolicyServer.lastJudgmentInheritance(f.player.server,f.player.getUUID()).isEmpty()
                                &&RangedLastJudgmentQualification.earnedStage(f.player).isEmpty(),
                        "Actual original failed return has no paid-death certificate or inheritance: "+diagnostic());
                if (mode==Mode.UNPAID_FATAL||mode==Mode.CANCELED_FATAL)
                    h.assertTrue(paidSeen&&casts>0&&committedMana>0&&deathEvents>0,
                            "The negative preserves its genuine earlier paid hit and actual native terminal event");
                emit(Map.of("case",mode.name(),"owner",f.player.getStringUUID(),"attempt",attempt.toString(),
                        "return_receipt",original.returned().orElseThrow().receipt().toString(),"stage","NONE",
                        "actual_prior_paid_hit",paidSeen,"actual_native_death_events",deathEvents,"canceled_native_deaths",canceledEvents,
                        "declared_start",f.startingRecord()));
            }
            close(); h.succeed();
        }
        void finishAuthorityProbe() {
            victoryReport.put("original_paid_player_authority_probe",true);
            if(continuationFactory!=null)continuation=Objects.requireNonNull(continuationFactory.apply(h,f));
            else {emit(victoryReport);close();h.succeed();}
        }
        boolean terminalProbe() {
            return mode==Mode.CANCELED_FATAL || mode==Mode.UNPAID_FATAL;
        }
        void choices() {
            var old=RangedPreferencesStore.read(f.player).preferences().orElseThrow();
            double output=mode==Mode.VICTORY?1:.25;
            // The previous positive pilot ended at 15583 of its declared
            // 19000 MP after 6000 ticks while leaving the original boss alive.
            // Use actual beginner capacity: one Standard node's three paid
            // pulses and four Standard bones. No level-derived mastery,
            // additional point grant or shortened native cooldown is assumed.
            boolean pressure=mode==Mode.VICTORY || (terminalProbe() && combatTicks>=145);
            var firing=pressure?RangedPreferences.Firing.CONTINUOUS:RangedPreferences.Firing.SINGLE;
            int bones=pressure?4:1;
            var requested=new RangedPreferences(old.revision(),
                    new RangedPreferences.Gaster(RangedPreferences.Formation.AUTO,firing,
                            RangedPreferences.BlasterType.STANDARD,1,output,RangedPreferences.Targeting.AUTO,RangedPreferences.Persistence.FOLLOW),
                    new RangedPreferences.Bones(RangedPreferences.BonePattern.BARRAGE,RangedPreferences.RandomStyle.TACTICAL,
                            RangedPreferences.BoneSize.STANDARD,RangedPreferences.BoneColor.WHITE,bones,output),
                    old.gravity(),old.utility(),old.authority(),old.spending(),old.reserveMana(),old.automaticDodge());
            h.assertTrue(RangedPreferencesStore.update(f.player,old.revision(),requested).status()==RangedPreferencesStore.Status.SAVED,
                    "Ordinary owned manual output/quantity preferences never grant a cast or resource");
        }
        void cast(String id) {
            var original=PowerCatalog.get().abilities().get(id);
            if (original==null||!HunterSkills.hasLearned(f.player,original.name())
                    ||!f.player.hasLineOfSight(boss)) return;
            var proposed=RangedNativeAdmission.prepare(f.player,original);
            lastCastObservation=id+":"+proposed.denial()+":"+proposed.reason();
            if (proposed.prepared().isEmpty()) return;
            var plan=proposed.prepared().orElseThrow(); int quoted=plan.nativePrice(); plan.close();
            double before=HunterMana.current(f.player);
            var receipts=new ArrayList<NativeCastCommits.Receipt>();
            var watch=NativeCastCommits.observe(f.player,1,()->permit!=null&&permit.mayAct(),receipts::add).orElseThrow();
            // The pinned native registry's boolean means handled, including a
            // refusal. Only its actual original receipt and exact debit count.
            try { HunterAbilityRegistry.cast(f.player,original.name()); } finally { watch.close(); }
            double cost=before-HunterMana.current(f.player);
            h.assertTrue(receipts.size()==1&&receipts.getFirst().ability()==original
                            &&receipts.getFirst().actorId().equals(f.player.getUUID())&&receipts.getFirst().level()==f.player.serverLevel()
                            &&receipts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                            &&!receipts.getFirst().borrowed()&&receipts.getFirst().paidAmount()==quoted
                            &&quoted>0&&Double.isFinite(cost)&&cost==quoted,
                    "A payable read-only plan must produce its original exact paid native receipt, not a handled boolean: "+diagnostic()
                            +" quote="+quoted+" receipts="+receipts.size()+" actualDebit="+cost);
            committedMana+=cost; casts++;
        }
        void move() {
            var p=f.player;
            // A mock native connection still needs its first truthful client
            // movement packet to establish the ordinary on-ground flag.
            if (!PowerCombat.hasLoadedBlockSupport(p.serverLevel(),p)) return;
            var from=p.position(); var radial=from.subtract(.5,from.y,.5); double radius=radial.horizontalDistance();
            if (radius<.01) radial=new Vec3(0,0,-1); else radial=radial.scale(1/radius);
            var tangent=new Vec3(-radial.z,0,radial.x);
            double correct=Math.clamp((12-radius)*.04,-.09,.09);
            var step=tangent.scale(.25).add(radial.scale(correct));
            var reverse=tangent.scale(-.25).add(radial.scale(correct));var body=p.getBoundingBox();
            var selected=walkFromCues(body,step,reverse,boss.visualCues(),delta->{
                // Inspect the entire short predicted sweep, then submit only
                // its first ordinary movement packet. No chunk is loaded and
                // every later tick must observe/support its own actual input.
                var end=from.add(delta.scale(8));
                return Math.abs(end.x-.5)<=15&&Math.abs(end.z-.5)<=15
                        &&PowerCombat.isLoadedAndUnobstructed(p.serverLevel(),p,body.minmax(body.move(delta.scale(8))));
            });
            if(selected!=null)f.move(from.add(selected));
        }
        void victory(LastJudgmentInheritance original,RangedLastJudgeBoss.Observation retired) {
            var stage=RangedLastJudgmentQualification.earnedStage(f.player).orElse(null);
            h.assertTrue(paidSeen&&casts>0&&committedMana>0&&actualOriginalDeath&&deathEvents>0&&!boss.isAlive()
                            &&original.returnedVictory()&&original.death().isPresent()&&stage==AuthorityLedger.Stage.PARTIAL
                            &&RangedLastJudgmentQualification.returnedStage(f.player).orElse(null)==stage,
                    "Only the real original paid fatal defeat and durable return confer initial Partial Authority: "+diagnostic());
            var death=original.death().orElseThrow(); var returned=original.returned().orElseThrow();
            h.assertTrue(death.actor().equals(f.player.getUUID())&&death.target().equals(boss.getUUID())
                            &&death.session().equals(original.session())&&death.mana()>0&&death.damage()>0
                            &&death.paidAt()==death.diedAt()&&death.confirmedAt()>death.diedAt()&&returned.at()>=death.confirmedAt(),
                    "The actual fatal native paid sequence, later corpse confirmation and final safe return remain distinct original proofs");
            verifyOriginalDisk(original);
            var ledger=PowerPolicyServer.authorityLedger(f.player.server); var record=ledger.lastJudgments().get(attempt);
            String repeated=RangedLastJudgmentTrial.enter(f.player);
            h.assertTrue(!RangedLastJudgmentTrial.active(f.player)
                            &&PowerPolicyServer.authorityLedger(f.player.server)==ledger&&ledger.lastJudgments().get(attempt)==record,
                    "An already inherited real encounter cannot be replayed or rewritten: "+repeated);
            // Exact narrow native receipt corruption is a reversible negative
            // probe only. Neither the world history nor any resource is changed.
            var persisted=f.player.getPersistentData().getCompound("PlayerPersisted"); var saved=persisted.get(RECEIPT).copy();
            double mana=HunterMana.current(f.player); var session=PowerCombat.castSession(f.player);
            try {
                persisted.remove(RECEIPT);
                h.assertTrue(RangedLastJudgmentQualification.earnedStage(f.player).isEmpty()
                                &&RangedLastJudgmentQualification.returnedStage(f.player).isEmpty(),
                        "A decoded original world award alone cannot replace the actual native player's return receipt");
            } finally { persisted.put(RECEIPT,saved); }
            h.assertTrue(RangedLastJudgmentQualification.earnedStage(f.player).orElse(null)==AuthorityLedger.Stage.PARTIAL
                            &&HunterMana.current(f.player)==mana
                            &&RangedLastJudgmentQualification.returnedStage(f.player).orElse(null)==stage&&PowerCombat.isCurrentSession(f.player,session),
                    "Restoring only the original receipt restores no resources, session or higher stage");
            var report=new LinkedHashMap<String,Object>(); report.put("case","paid_fatal_return");
            report.put("declared_start",f.startingRecord());
            report.put("owner",f.player.getStringUUID()); report.put("attempt",attempt.toString()); report.put("boss",boss.getStringUUID());
            report.put("paid_cast",death.cast().toString()); report.put("paid_event",death.paidEvent().toString());
            report.put("death_event",death.deathEvent().toString()); report.put("return_receipt",returned.receipt().toString());
            report.put("stage",stage.name()); report.put("native_casts",casts); report.put("actual_entry_mana_spent",committedMana);
            report.put("fatal_actual_damage",death.damage()); report.put("boss_reserve_spent",retired.spent());
            report.put("boss_reserve_remaining",retired.remaining()); report.put("observed_phases",List.copyOf(phases));
            report.put("observed_paid_boss_actions",List.copyOf(actions)); report.put("native_disk_reopened",true);
            report.put("elapsed_native_ticks",ticks-enteredAt); victoryReport=report;
        }
        void verifyOriginalDisk(LastJudgmentInheritance original) {
            try {
                var path=f.player.server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(f.player.getStringUUID()+".dat");
                var player=NbtIo.readCompressed(path,NbtAccounter.create(32L*1024*1024));
                var receipt=player.getCompound("NeoForgeData").getCompound("PlayerPersisted").getCompound(RECEIPT);
                h.assertTrue(player.hasUUID("UUID")&&player.getUUID("UUID").equals(f.player.getUUID())
                                &&player.getString("Dimension").equals("minecraft:overworld")
                                &&receipt.hasUUID("owner")&&receipt.getUUID("owner").equals(f.player.getUUID())
                                &&receipt.getUUID("attempt").equals(attempt)
                                &&receipt.getUUID("receipt").equals(original.returned().orElseThrow().receipt()),
                        "Read-only reopened original native player save contains its same-body Overworld return receipt");
                var worldPath=f.player.server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(PowerPolicySavedData.NAME+".dat");
                var world=NbtIo.readCompressed(worldPath,NbtAccounter.create(512L*1024*1024)).getCompound("data");
                var saved=world.getCompound(AuthorityLedgerCodec.TAG_KEY); var reopened=AuthorityLedgerCodec.read(saved);
                h.assertTrue(saved.equals(AuthorityLedgerCodec.write(PowerPolicyServer.authorityLedger(f.player.server)))
                                &&reopened.lastJudgments().get(attempt).returned().orElseThrow().receipt().equals(original.returned().orElseThrow().receipt()),
                        "Separately reopened original world owner retains the same paid defeat and durable native return; it is not imported as a new award");
            } catch (java.io.IOException unavailable) { throw new IllegalStateException("Original native victory checkpoints must be readable",unavailable); }
        }
        String diagnostic() {
            return "mode="+mode+" ticks="+ticks+" combat="+combatTicks+" playerHP="+f.player.getHealth()
                    +" MP="+HunterMana.current(f.player)+" bossHP="+(boss==null?"absent":boss.getHealth())
                    +" casts="+casts+" paid="+paidSeen+" faultAt="+faultAt+" castObservation="+lastCastObservation
                    +" status="+RangedLastJudgmentTrial.status(f.player);
        }
        @Override public void close() {
            if (closed) return; closed=true;
            try {
                NeoForge.EVENT_BUS.unregister(deathObserver);
                if (continuation!=null) continuation.close();
                if (authorityProbe!=null) authorityProbe.close();
            } finally { f.close(); }
        }
    }
}
