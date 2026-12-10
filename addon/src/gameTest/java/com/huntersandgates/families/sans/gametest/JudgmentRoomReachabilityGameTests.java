package com.huntersandgates.families.sans.gametest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.mixin.*;
import com.huntersandgates.integration.NativeActionCastGate;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.*;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.util.JobChangeQuestManager;
import yesman.epicfight.registry.entries.EpicFightSkills;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Isolated room reachability: native prerequisites and earlier checkpoints are
 * explicit synthetic setup. Every objective of the room under test is earned
 * through actual registered casts, native health/guard, movement and server ticks.
 * No current-room witness, branch certificate, native job or finished trial is seeded. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class JudgmentRoomReachabilityGameTests {
    private static final org.slf4j.Logger LOGGER=com.mojang.logging.LogUtils.getLogger();
    // Arsenal alone separates asynchronous native admission from its unchanged
    // 1,000-tick combat envelope (explicit failure at 990). Match the canonical
    // NativeFixtureReadiness 30-second wall bound and setup tick backstop.
    private static final int ARSENAL_SETUP_TICK_BACKSTOP=1_000_000,ARSENAL_COMBAT_TICKS=1000;
    private static final long ARSENAL_SETUP_NANOS=java.util.concurrent.TimeUnit.SECONDS.toNanos(30);
    @GameTest(template="formation_arena",batch="judgment_reach_bones",setupTicks=4,timeoutTicks=1800)
    public static void firstTrialBonesCompletesOnlyAfterThreePaidRootsAndEightRealDefeats(GameTestHelper h){new Room(h,0).start();}
    @GameTest(template="formation_arena",batch="judgment_reach_arsenal",setupTicks=4,timeoutTicks=ARSENAL_SETUP_TICK_BACKSTOP+ARSENAL_COMBAT_TICKS)
    public static void firstTrialArsenalAcceptsTwelveNativeMeleeHitsAndThreeActualGuards(GameTestHelper h){new Room(h,1).start();}
    @GameTest(template="formation_arena",batch="judgment_reach_endurance",setupTicks=4,timeoutTicks=3000)
    public static void firstTrialEnduranceRequiresNinetyActualCombatSecondsAndThreeRealWaves(GameTestHelper h){new Room(h,2).start();}
    @GameTest(template="formation_arena",batch="judgment_reach_space",setupTicks=4,timeoutTicks=700)
    public static void firstTrialSpaceAcceptsFourRealPaidHazardEscapesAndAllSeals(GameTestHelper h){new Room(h,3).start();}
    @GameTest(template="formation_arena",batch="judgment_reach_soul",setupTicks=4,timeoutTicks=1000)
    public static void firstTrialSoulAcceptsPaidNativeOutcomesAgainstAllThreeGuardians(GameTestHelper h){new Room(h,4).start();}
    @GameTest(template="formation_arena",batch="judgment_reach_colossus",setupTicks=4,timeoutTicks=1800)
    public static void firstTrialColossusExecutesItsRealThreePhasesBeforeCertification(GameTestHelper h){new Room(h,5).start();}

    @GameTest(template="formation_arena",batch="judgment_transcendent_bones",setupTicks=4,timeoutTicks=1800)
    public static void transcendentTrialBonesNeedsSixPaidOutcomesAndThreeActualWaveEscapes(GameTestHelper h){new Room(h,0,true).start();}
    @GameTest(template="formation_arena",batch="judgment_transcendent_blasters",setupTicks=4,timeoutTicks=1600)
    public static void transcendentTrialBlastersUsesActualPaidFormationsAndPersonalCombat(GameTestHelper h){new Room(h,1,true).start();}
    @GameTest(template="formation_arena",batch="judgment_transcendent_soul",setupTicks=4,timeoutTicks=1400)
    public static void transcendentTrialSoulInterruptsTheActualAuthoredChannel(GameTestHelper h){new Room(h,2,true).start();}
    @GameTest(template="formation_arena",batch="judgment_transcendent_space",setupTicks=4,timeoutTicks=1200)
    public static void transcendentTrialSpaceRequiresNativeDefensesAndPaidHazardEscapes(GameTestHelper h){new Room(h,3,true).start();}
    @GameTest(template="formation_arena",batch="judgment_transcendent_osteoforge",setupTicks=4,timeoutTicks=2400)
    public static void transcendentTrialOsteoforgeRequiresOriginalThreeFormHitsGuardsAndSafeSwitches(GameTestHelper h){new Room(h,4,true).start();}
    @GameTest(template="formation_arena",batch="judgment_transcendent_vitality",setupTicks=4,timeoutTicks=2600)
    public static void transcendentTrialVitalityRequiresActualHostileWoundsPaidHealsAndCombatTime(GameTestHelper h){new Room(h,5,true).start();}
    @GameTest(template="formation_arena",batch="judgment_transcendent_colossus",setupTicks=4,timeoutTicks=4000)
    public static void transcendentTrialColossusRequiresFourPaidRootsThreeBranchesAndRealCombatTime(GameTestHelper h){new Room(h,6,true).start();}

    private static final class Room implements AutoCloseable {
        final GameTestHelper h;final int checkpoint;final FamilyTestFixture f;final boolean advanced;
        final JudgmentTrialProgress.Trial trial;
        long started,castAt=-1000,attackAt=-1000;boolean closed,observed;double mana;
        int boneCast,bossRoot;boolean colossusCommanded;long woundedAt=-1000;
        String lastReport="before admission";
        FirstTrialArsenalObservation arsenalObservation;
        String lastDamage="none",lastActionWait="none";boolean damageWatching,readinessReported;
        long enduranceFirstReady=-1,enduranceFirstHallReady=-1;
        int enduranceReadyTicks,enduranceWaitTicks,enduranceHallReadySamples,enduranceHallWaitSamples;
        String lastEnduranceDiagnostic="before readiness";
        long spaceFirstReady=-1;
        int roomDependencyChunks,spaceReadyTicks,spaceWaitTicks,spaceHazards,spacePaidCasts;
        boolean spaceHazardPresent;
        final Deque<String> spaceTrace=new ArrayDeque<>();
        long colossusFirstReady=-1;
        int colossusReadyTicks,colossusWaitTicks,colossusHallWaitTicks,colossusAttackAttempts,colossusDamagingAttacks;
        double colossusHealthReduction;
        Boolean colossusNativeReady;
        String lastColossusDiagnostic="before readiness";
        final Map<Integer,Long> colossusPhaseAt=new LinkedHashMap<>();
        final Deque<String> colossusTrace=new ArrayDeque<>();
        final Deque<String> soulMeleeTrace=new ArrayDeque<>();
        final Deque<String> soulCastTrace=new ArrayDeque<>();
        int soulIncomingObservations;
        String lastSoulIncoming="none";
        final java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre> damageObserver=this::observeDamage;
        final Set<Integer> phases=new HashSet<>();
        Room(GameTestHelper h,int checkpoint){this(h,checkpoint,false);}
        Room(GameTestHelper h,int checkpoint,boolean advanced){this.h=h;this.checkpoint=checkpoint;this.advanced=advanced;
            trial=advanced?JudgmentTrialProgress.Trial.TRANSCENDENCE:JudgmentTrialProgress.Trial.JOB_CHANGE;
            f=FamilyTestFixture.formationArena(h,advanced?PowerMastery.TRANSCENDENT:PowerMastery.INTERMEDIATE);}
        int room(){return advanced?new int[]{0,6,4,3,7,8,5}[checkpoint]:checkpoint;}
        void start(){guard(()->{
            var p=f.player;var state=f.state();state.Player=!advanced;state.Level=state.prevLevel=advanced?100:40;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre.class,damageObserver);damageWatching=true;
            if(!advanced){state.jobtimer=JobChangeQuestManager.STATE_SELECTION;state.jobadvpoint=JobChangeQuestManager.requiredPoints(p);}
            state.Strength=100;state.Intelligence=100;
            var ground=h.absolutePos(new BlockPos(8,1,8));h.getLevel().setBlockAndUpdate(ground,Blocks.STONE.defaultBlockState());
            p.setPos(ground.getX()+.5,ground.getY()+1,ground.getZ()+.5);p.setNoGravity(false);p.setOnGround(true);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_SWORD));
            // An ordinary obtainable combat loadout, with original armor damage
            // and survival health. The wound/heal room deliberately stays unarmored.
            if(!advanced&&Set.of(0,1,5).contains(room())||advanced&&room()==7){
                p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.DIAMOND_HELMET));
                p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.DIAMOND_CHESTPLATE));
                p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.DIAMOND_LEGGINGS));
                p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.DIAMOND_BOOTS));
            }
            PowerProfiles.ensureAwakening(p);
            if(advanced){
                SansQualificationFixture.transcendentTrialPrerequisites(p);
                h.assertTrue(SansQualification.mayEnterTranscendent(p)&&!SansQualification.newTranscendent(p),
                        "Synthetic prior prerequisites authorize only trial entry, not its completion or any native job/System ownership");
            }
            for(String id:List.of("bone_barrage","sans_bone_lance","sans_bone_spikes","shortcut","sans_soul_impact"))
                NativeHunterAccess.learn(p,PowerCatalog.get().abilities().get(id).name());
            state.Mana=HunterMana.maximum(p);state.MP=state.Mana;mana=state.MP;
            net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
            if(checkpoint>0)p.setData(JudgmentStoreTestAccess.state().get(),new JudgmentTrialProgress(p.getUUID(),0,
                    trial,UUID.randomUUID(),checkpoint).encode());
            var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            if(room()==1||advanced&&(room()==3||room()==7)){patch.toEpicFightMode(false);patch.getSkill(SkillSlots.GUARD).setSkill(EpicFightSkills.GUARD.get());patch.setStamina(patch.getMaxStamina());}
            String entered=JudgmentHallTestAccess.enter(p,trial);
            h.assertTrue(p.level().dimension().equals(JudgmentHall.DIMENSION),"Actual qualified room admission: "+entered);
            // This objective fixture already controls opponent movement below.
            // Stage those exact authored guardians before acknowledging transfer:
            // one room chunk can start AI while another awaits its first tick.
            // Readiness must not add an uncontrolled fight before the measured
            // native casts, guards, hostile wounds and real guardian defeats.
            var originalOpponents=session().enemies().values();
            stageOpponents(originalOpponents);
            if(room()==1||room()==2||room()==3||room()==4||room()==5||room()==6)completeRoomChunkDependencies();
            f.acknowledgeNativeTeleports();
            h.assertTrue(!p.isChangingDimension()&&!p.getAbilities().invulnerable,"Actual teleport acknowledgement ends native transition protection");
            h.assertTrue(HunterMana.current(p)==mana,"Room entry never adds native mana");
            if(!advanced&&checkpoint==1){startArsenalReadiness();return;}
            started=p.level().getGameTime();
            if(room()==1)arsenalObservation=FirstTrialArsenalObservation.start(h,p,originalOpponents,started,roomDependencyChunks);
            if(room()==8)LOGGER.info("JUDGMENT_VITALITY_NATIVE admission: health={}, maxHealth={}, position={}, fallDistance={}, velocity={}, readiness={}",
                    p.getHealth(),p.getMaxHealth(),p.position(),p.fallDistance,p.getDeltaMovement(),readiness());
            h.onEachTick(()->{if(!closed)guard(this::tick);});
            int deadline=(advanced?new int[]{1800,1600,1400,1200,2400,2600,4000}:new int[]{1800,1000,3000,700,1000,1800})[checkpoint];
            h.runAfterDelay(deadline-10,()->{if(!closed){String report=JudgmentHallTestAccess.status(p)
                    +"; last action wait="+lastActionWait+"; health="+p.getHealth()+"; last damage="+damageForReport()+"; "+readiness()
                    +(room()==4?"; original Soul melee="+soulMeleeTrace+"; original Soul casts="+soulCastTrace:"");
                close();h.fail("Native room did not complete within its bounded fixture: "+report);}});
        });}
        void startArsenalReadiness(){
            var original=session();var guardians=Map.copyOf(original.enemies());
            long preparationStarted=System.nanoTime();long[] gameplayStarted={-1};int[] preparationTicks={0};
            h.testInfo.addListener(new GameTestListener(){
                @Override public void testStructureLoaded(GameTestInfo test){}
                @Override public void testPassed(GameTestInfo test,GameTestRunner runner){close();}
                @Override public void testFailed(GameTestInfo test,GameTestRunner runner){close();}
                @Override public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){close();}
            });
            // One bounded native sequence, not a million scheduled callbacks.
            // Observe the existing Hall ticket and exact original actors only:
            // no chunk requests, ticket changes, actor replacement or clock writes.
            h.startSequence().thenExecuteFor(ARSENAL_SETUP_TICK_BACKSTOP+ARSENAL_COMBAT_TICKS,()->{
                if(closed||h.testInfo.isDone())return;
                guard(()->{
                    if(gameplayStarted[0]<0){
                        f.acknowledgeNativeTeleports();
                        h.assertTrue(session()==original&&f.player.level().dimension().equals(JudgmentHall.DIMENSION)
                                        &&original.enemies().size()==guardians.size()&&!guardians.isEmpty()
                                        &&guardians.entrySet().stream().allMatch(e->original.enemies().get(e.getKey())==e.getValue()),
                                "Arsenal preparation retains the original admitted session and guardians");
                        boolean ready=arsenalActorReady(f.player)&&guardians.values().stream().allMatch(m->m.tickCount>0&&arsenalActorReady(m));
                        long wallNanos=System.nanoTime()-preparationStarted;
                        if(preparationTicks[0]>=ARSENAL_SETUP_TICK_BACKSTOP||wallNanos>=ARSENAL_SETUP_NANOS)
                            h.fail("Arsenal native preparation exceeded its separate 30-second bound or setup tick backstop: setup_ticks="
                                    +preparationTicks[0]+"/wall_ms="+wallNanos/1_000_000+"/"+readiness());
                        if(!ready){preparationTicks[0]++;return;}
                        gameplayStarted[0]=h.getTick();started=f.player.level().getGameTime();
                        LOGGER.info("HG_NATIVE_FIXTURE_READY name=judgment_arsenal setup_ticks={} wall_ms={} game_tick={} combat_ticks={} explicit_failure_ticks={} {}",
                                preparationTicks[0],wallNanos/1_000_000,started,ARSENAL_COMBAT_TICKS,ARSENAL_COMBAT_TICKS-10,readiness());
                    }
                    if(h.getTick()-gameplayStarted[0]>=ARSENAL_COMBAT_TICKS-10){
                        String report=JudgmentHallTestAccess.status(f.player)+"; last action wait="+lastActionWait
                                +"; health="+f.player.getHealth()+"; last damage="+damageForReport()+"; "+readiness();
                        close();h.fail("Native room did not complete within its bounded fixture: "+report);
                    }
                    tick();
                });
            }).thenFail(()->new GameTestAssertException("Arsenal native preparation/combat sequence backstop exceeded"));
        }
        boolean arsenalActorReady(net.minecraft.world.entity.Entity actor){
            var level=f.player.serverLevel();
            return actor.level()==level&&actor.isAlive()&&!actor.isRemoved()
                    &&level.areEntitiesLoaded(actor.chunkPosition().toLong())&&level.isPositionEntityTicking(actor.blockPosition());
        }
        JudgmentSessionTestAccess session(){return (JudgmentSessionTestAccess)JudgmentHallTestAccess.sessions().get(f.player.getServer());}
        void tick(){
            var p=f.player;f.acknowledgeNativeTeleports();var saved=JudgmentTrialStore.read(p).orElseThrow();
            lastReport=JudgmentHallTestAccess.status(p);
            if(saved.certified(trial)||saved.chambers()>checkpoint){
                h.assertTrue(observed,"Room objectives require actual admitted, ticking native mobs or hazards");
                boolean last=checkpoint==JudgmentTrialRules.chamberCount(trial)-1;
                h.assertTrue(saved.certified(trial)==last,"Only the real final room can issue its unique trial certificate");
                h.assertTrue(JudgmentTrialProgress.decode(p.getUUID(),saved.encode()).orElseThrow().equals(saved),"Actual earned room checkpoint survives strict save decoding");
                h.assertTrue(f.state().JOB==0,"A completed room/trial never directly issues or replaces a native job");
                if(room()==5)h.assertTrue(phases.containsAll(Set.of(1,2,3)),"All three real boss phases must have been observed");
                if(room()==2||room()==8||advanced&&room()==5)h.assertTrue(p.level().getGameTime()-started>=(room()==2?1800:room()==8?1200:2400),"Combat time cannot be fabricated or accelerated");
                if(advanced)h.assertTrue(!stateSystem()&&SansQualification.newTranscendent(p)==last,
                        "Only completing the actual independent final room qualifies new Transcendent, without a native job or System grant");
                JudgmentHallTestAccess.leave(p,false);
                f.acknowledgeNativeTeleports();
                h.assertTrue(JudgmentTrialStore.read(p).orElseThrow().equals(saved),"Leaving the real room preserves its earned checkpoint");
                var nativeSave=p.saveWithoutId(new CompoundTag());p.load(nativeSave);
                h.assertTrue(JudgmentTrialStore.read(p).orElseThrow().equals(saved),"Original native player save/load retains the actual earned room attachment");
                if(!last){
                    String resumed=JudgmentHallTestAccess.enter(p,trial);
                    h.assertTrue(p.level().dimension().equals(JudgmentHall.DIMENSION)&&JudgmentTrialStore.read(p).orElseThrow().chambers()==checkpoint+1,
                            "Actual return and re-entry resume exactly the completed room prefix: "+resumed);
                }
                close();h.succeed();return;
            }
            var s=session();h.assertTrue(s!=null&&p.level().dimension().equals(JudgmentHall.DIMENSION),"Room remained active: "+JudgmentHallTestAccess.status(p));
            var mobs=s.enemies().values().stream().filter(Mob::isAlive).toList();
            stageOpponents(mobs);
            if(room()==8&&!readinessReported){readinessReported=true;LOGGER.info("JUDGMENT_VITALITY_NATIVE first callback: health={}, position={}, fallDistance={}, readiness={}",p.getHealth(),p.position(),p.fallDistance,readiness());}
            if(room()==3){
                if(s.hazard()!=null&&!spaceHazardPresent){spaceHazards++;traceSpace("hazard "+spaceHazards+" at "+s.hazard());}
                spaceHazardPresent=s.hazard()!=null;
            }
            boolean ownerTicking=p.serverLevel().isPositionEntityTicking(p.blockPosition());
            Boolean anyZeroTickMob=ownerTicking?mobs.stream().anyMatch(m->m.tickCount==0):null;
            if(arsenalObservation!=null)arsenalObservation.readiness(ownerTicking,anyZeroTickMob,lastReport);
            if(room()==2)observeEndurance(s,ownerTicking,anyZeroTickMob);
            if(!ownerTicking||Boolean.TRUE.equals(anyZeroTickMob)){
                if(room()==3)spaceWaitTicks++;
                if(room()==5){colossusWaitTicks++;observeColossus(s,mobs);}
                return;
            }
            if(room()==4&&!readinessReported){
                readinessReported=true;
                LOGGER.info("JUDGMENT_SOUL_NATIVE actual first readiness: elapsed={}, {}",p.level().getGameTime()-started,readiness());
            }
            if(room()==3){
                spaceReadyTicks++;
                if(spaceFirstReady<0){spaceFirstReady=p.level().getGameTime();LOGGER.info("JUDGMENT_SPACE_NATIVE actual first readiness: {}",readiness());}
            }
            if(room()==5){
                colossusReadyTicks++;
                if(colossusFirstReady<0)colossusFirstReady=p.level().getGameTime();
                observeColossus(s,mobs);
            }
            observed=true;p.doTick();p.setOnGround(true);
            // Actual native death can precede the next Hall checkpoint tick.
            // An empty room is observed, never replaced with a synthetic kill.
            if(mobs.isEmpty()&&room()!=3)return;
            long now=p.level().getGameTime();
            if(advanced){advanced(s,mobs,now);return;}
            switch(checkpoint){
                case 0 -> {
                    if(evadeBoneWave(s,now))return;
                    if(s.paidBones().size()<3){
                        String id=List.of("bone_barrage","sans_bone_lance","sans_bone_spikes").stream().filter(a->!s.paidBones().contains(a)).findFirst().orElseThrow();
                        var target=mobs.getFirst();line(target,5);
                        if(now-castAt>=35&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",id)&&nativeCastReady())cast(id,target,id.equals("sans_bone_spikes"));
                    }else attack(mobs,now);
                }
                case 1 -> {
                    var target=mobs.getFirst();line(target,1.8);var patch=EpicFightCapabilities.getServerPlayerPatch(p);
                    if(s.guards()<3){
                        var skill=patch.getSkill(SkillSlots.GUARD);if(!patch.isHoldingAny())h.assertTrue(skill.requestHold(patch,new CompoundTag()),"Original learned native sword guard begins");
                        if(now-attackAt>=24){attackAt=now;float hp=p.getHealth(),stamina=patch.getStamina();p.invulnerableTime=0;p.hurt(p.damageSources().mobAttack(target),4);
                            h.assertTrue(p.getHealth()==hp&&patch.getStamina()<stamina,"Original native guard blocks actual health damage and spends stamina: health="+hp+"->"+p.getHealth()+", stamina="+stamina+"->"+patch.getStamina()+", dimension pending="+p.isChangingDimension());}
                    }else{
                        patch.resetHolding();
                        boolean switchReady=OsteoforgeNativeSwitchWindow.ready(p);
                        if(arsenalObservation!=null)arsenalObservation.switchWindow(target,patch,switchReady);
                        if(switchReady){
                            patch.setAttackTarget(target);
                            boolean requested=patch.getSkill(SkillSlots.COMBO_ATTACKS).requestCasting(patch,new CompoundTag());
                            if(arsenalObservation!=null)arsenalObservation.comboRequest(target,patch,requested);
                        }
                    }
                }
                case 2 -> attack(mobs,now);
                case 3 -> {
                    if(s.hazard()!=null&&p.position().distanceToSqr(s.hazard())<2.56&&!AbilityCooldowns.isOnCooldown(p,"huntersgates","shortcut")&&nativeCastReady()){
                        p.setYRot(p.getX()>JudgmentArenaLayout.center(3)?90:-90);p.setXRot(0);p.setYHeadRot(p.getYRot());cast("shortcut",null,false);
                    }else if(s.hazard()==null&&s.visitedSeals().size()<4){
                        int next=java.util.stream.IntStream.range(0,4).filter(i->!s.visitedSeals().contains(i)).findFirst().orElseThrow();
                        var cell=JudgmentArenaLayout.seals(3).get(next);p.setPos(cell.x()+.5,JudgmentArenaLayout.FEET,cell.z()+.5);
                    }
                }
                case 4 -> {
                    var unproved=mobs.stream().filter(m->!s.soulTargets().contains(m.getUUID())).findFirst();
                    if(unproved.isPresent()){
                        line(unproved.get(),5);
                        if(now-castAt>=20&&!AbilityCooldowns.isOnCooldown(p,"huntersgates","sans_soul_impact"))cast("sans_soul_impact",unproved.get(),false);
                    }else attack(mobs,now);
                }
                case 5 -> {phases.add(s.phase());if(!evadeBossWarning(s,now))attack(mobs,now);}
                default -> throw new AssertionError();
            }
        }
        boolean stateSystem(){return NativeHunterAccess.isSystemPlayer(f.player);}
        void stageOpponents(Collection<? extends Mob> mobs){for(var mob:mobs){mob.setNoAi(true);mob.setDeltaMovement(Vec3.ZERO);}}
        void completeRoomChunkDependencies(){
            // The Arsenal, Endurance, Space, Soul, Colossus and Blasters fixtures use
            // the whole room during melee, waves, seals, blinks and warning escapes.
            // Complete their native radius-two FULL prerequisites before timed
            // callbacks; actual entity-ticking readiness is still required. The
            // existing Hall ticket owns this footprint; no custom ticket, entity tick,
            // hazard, receipt or objective is added by this preparation.
            int center=JudgmentArenaLayout.center(room()),radius=JudgmentArenaLayout.RADIUS;
            var required=new TreeSet<Long>();
            for(int x=Math.floorDiv(center-radius,16);x<=Math.floorDiv(center+radius,16);x++)
                for(int z=Math.floorDiv(-radius,16);z<=Math.floorDiv(radius,16);z++)
                    for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)
                        required.add(net.minecraft.world.level.ChunkPos.asLong(x+dx,z+dz));
            var level=f.player.serverLevel();
            for(long key:required)level.getChunk(net.minecraft.world.level.ChunkPos.getX(key),
                    net.minecraft.world.level.ChunkPos.getZ(key),net.minecraft.world.level.chunk.status.ChunkStatus.FULL,true);
            roomDependencyChunks=required.size();
            LOGGER.info("{} completed {} native FULL dependencies for the authored room footprint",
                    room()==1?"JUDGMENT_ARSENAL_NATIVE":room()==2?"JUDGMENT_ENDURANCE_NATIVE":room()==3?"JUDGMENT_SPACE_NATIVE":room()==4?"JUDGMENT_SOUL_NATIVE":room()==6?"JUDGMENT_BLASTERS_NATIVE":"JUDGMENT_COLOSSUS_NATIVE",roomDependencyChunks);
        }
        void observeEndurance(JudgmentSessionTestAccess s,boolean ownerTicking,Boolean anyZeroTickMob){
            long now=f.player.level().getGameTime();
            boolean fixtureReady=ownerTicking&&!Boolean.TRUE.equals(anyZeroTickMob);
            if(fixtureReady){enduranceReadyTicks++;if(enduranceFirstReady<0)enduranceFirstReady=now;}
            else enduranceWaitTicks++;
            // Sample the Hall's actual position-admission predicate separately from
            // the fixture's first-entity-tick gate. Neither observation advances it.
            boolean hallReady=ownerTicking&&s.enemies().values().stream()
                    .filter(m->!s.killed().contains(m.getUUID()))
                    .allMatch(m->f.player.serverLevel().isPositionEntityTicking(m.blockPosition()));
            if(hallReady){enduranceHallReadySamples++;if(enduranceFirstHallReady<0)enduranceFirstHallReady=now;}
            else enduranceHallWaitSamples++;
            lastEnduranceDiagnostic=enduranceDiagnostic(s);
        }
        String enduranceDiagnostic(JudgmentSessionTestAccess s){
            return "endurance FULL="+roomDependencyChunks+", worldElapsed="+(f.player.level().getGameTime()-started)
                    +", nativeElapsed="+s.elapsed()+", wave="+s.wave()+", clearedWaves="+s.clearedWaves()+", spawnedWave="+s.spawnedWave()
                    +", fixtureFirstReady="+(enduranceFirstReady<0?-1:enduranceFirstReady-started)
                    +", fixtureReady/wait="+enduranceReadyTicks+"/"+enduranceWaitTicks
                    +", HallFirstReady="+(enduranceFirstHallReady<0?-1:enduranceFirstHallReady-started)
                    +", HallAdmissionSamplesReady/wait="+enduranceHallReadySamples+"/"+enduranceHallWaitSamples
                    +", living/retained="+s.enemies().values().stream().filter(Mob::isAlive).count()+"/"+s.enemies().size();
        }
        void traceSpace(String event){
            spaceTrace.addLast("+"+(f.player.level().getGameTime()-started)+": "+event);
            while(spaceTrace.size()>12)spaceTrace.removeFirst();
        }
        String latestSpaceEvent(){
            String last=spaceTrace.peekLast();
            return last==null?"none":last.substring(0,Math.min(last.length(),160));
        }
        void traceColossus(String event){
            colossusTrace.addLast("+"+(f.player.level().getGameTime()-started)+": "+event.substring(0,Math.min(event.length(),240)));
            while(colossusTrace.size()>12)colossusTrace.removeFirst();
        }
        void observeColossus(JudgmentSessionTestAccess s,List<Mob> living){
            long elapsed=f.player.level().getGameTime()-started;
            if(colossusPhaseAt.putIfAbsent(s.phase(),elapsed)==null)traceColossus("phase "+s.phase()+" observed");
            boolean nativeReady=f.player.serverLevel().isPositionEntityTicking(f.player.blockPosition())
                    &&living.stream().allMatch(m->f.player.serverLevel().isPositionEntityTicking(m.blockPosition()));
            if(!nativeReady)colossusHallWaitTicks++;
            if(colossusNativeReady==null||colossusNativeReady!=nativeReady){
                traceColossus("Hall actors ticking="+nativeReady+", player="+f.player.blockPosition()+", living="+living.size());
                colossusNativeReady=nativeReady;
            }
            lastColossusDiagnostic=colossusDiagnostic(s);
        }
        String colossusDiagnostic(JudgmentSessionTestAccess s){
            var boss=s.enemies().values().stream().filter(JudgmentColossus.class::isInstance).findFirst().orElse(null);
            boolean addsClear=s.enemies().values().stream().filter(m->m!=boss).allMatch(m->s.killed().contains(m.getUUID()));
            return "colossus FULL="+roomDependencyChunks+", elapsed="+(f.player.level().getGameTime()-started)
                    +", firstReady="+(colossusFirstReady<0?-1:colossusFirstReady-started)
                    +", ready/wait="+colossusReadyTicks+"/"+colossusWaitTicks+", HallWait="+colossusHallWaitTicks
                    +", phase="+s.phase()+", phaseAt="+colossusPhaseAt
                    +", boss="+(boss==null?"missing":boss.getId()+":"+boss.getHealth()+"/"+boss.getMaxHealth()+",alive="+boss.isAlive())
                    +", living/retained="+s.enemies().values().stream().filter(Mob::isAlive).count()+"/"+s.enemies().size()
                    +", phaseAttackReady="+s.bossAttacked()+", sweepDone="+s.phaseThreeSweep()+", ringsDone="+s.phaseThreeRings()
                    +", addsClear="+addsClear+", phaseFloor="+(boss==null?-1:JudgmentArenaLayout.bossFloor(s.phase(),s.bossAttacked(),addsClear,boss.getMaxHealth()))
                    +", attackAt/sweepStart/eruptionAt="+s.attackAt()+"/"+s.sweepStart()+"/"+s.eruptionAt()
                    +", meleeAttempts/damaging="+colossusAttackAttempts+"/"+colossusDamagingAttacks+", meleeHealthReduction="+colossusHealthReduction;
        }
        String damageForReport(){
            return room()==5&&lastDamage.length()>160?lastDamage.substring(0,160)+" (full damage logged)":lastDamage;
        }
        String readiness(){
            var s=session();if(s==null)return "no session";
            if(room()==5)return "owner="+f.player.serverLevel().isPositionEntityTicking(f.player.blockPosition())+"; "+colossusDiagnostic(s);
            return "owner="+f.player.serverLevel().isPositionEntityTicking(f.player.blockPosition())+"; guardians="+
                    s.enemies().values().stream().map(m->m.getId()+":ticks="+m.tickCount+",ticking="+f.player.serverLevel().isPositionEntityTicking(m.blockPosition())+",noAi="+m.isNoAi()+",pos="+m.position()).toList()
                    +(room()==2?"; "+enduranceDiagnostic(s):"")
                    +(room()==3?"; space FULL="+roomDependencyChunks+", elapsed="+(f.player.level().getGameTime()-started)
                            +", firstReady="+(spaceFirstReady<0?-1:spaceFirstReady-started)+", readyTicks="+spaceReadyTicks+", waitTicks="+spaceWaitTicks
                            +", hazards="+spaceHazards+", paidCasts="+spacePaidCasts+", position="+f.player.position()+", hazard="+s.hazard()
                            +", cooldown="+AbilityCooldowns.remainingTicks(f.player,"huntersgates","shortcut")+", latest="+latestSpaceEvent():"");
        }
        void observeDamage(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre event){
            if(room()==4&&event.getSource().getEntity()==f.player&&event.getEntity() instanceof Mob target){
                var s=session();
                if(s!=null&&s.enemies().get(target.getUUID())==target){
                    soulIncomingObservations++;
                    lastSoulIncoming="target="+target.getUUID()+", source="+event.getSource().getMsgId()
                        +", actualPreDamage="+event.getNewDamage()+", hp="+target.getHealth();
                }
            }
            if(event.getEntity()!=f.player)return;
            var p=f.player;var aggressor=event.getSource().getEntity();
            lastDamage="source="+event.getSource().getMsgId()+", aggressor="+(aggressor==null?"none":aggressor.getName().getString())
                    +", damage="+event.getNewDamage()+", before="+p.getHealth()+"/"+p.getMaxHealth()+", position="+p.position()
                    +", fallDistance="+p.fallDistance+", observed="+observed+", readiness="+readiness();
            if(room()==8)LOGGER.info("JUDGMENT_VITALITY_NATIVE actual incoming damage: {}",lastDamage);
        }
        Object personalProof(){try{
            var field=Class.forName("com.huntersandgates.families.sans.JudgmentHall$Session").getDeclaredField("proof");field.setAccessible(true);return field.get(session());
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}
        @SuppressWarnings("unchecked") Set<UUID> personalTargets(){try{
            var proof=personalProof();var field=proof.getClass().getDeclaredField("personalTargets");field.setAccessible(true);return Set.copyOf((Set<UUID>)field.get(proof));
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}
        boolean personalObjectivesReady(){try{
            var proof=personalProof();var method=proof.getClass().getDeclaredMethod("objectivesBeforeDefeat");method.setAccessible(true);return (Boolean)method.invoke(proof);
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}
        int count(String prefix,int denominator){
            var matcher=java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(prefix)+"(\\d+)/"+denominator).matcher(JudgmentHallTestAccess.status(f.player));
            return matcher.find()?Integer.parseInt(matcher.group(1)):0;
        }
        void advanced(JudgmentSessionTestAccess s,List<Mob> mobs,long now){
            var p=f.player;
            switch(room()){
                case 0 -> {
                    if(evadeBoneWave(s,now))return;
                    if(count("; ",6)<6||s.boneEvasions()<3){
                        var target=mobs.getFirst();line(target,5);String id=List.of("bone_barrage","sans_bone_lance","sans_bone_spikes").get(boneCast%3);
                        if(now-castAt>=35&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",id)&&nativeCastReady()){cast(id,target,id.equals("sans_bone_spikes"));boneCast++;}
                    }else attack(mobs,now);
                }
                case 6 -> {
                    var target=mobs.stream().filter(m->!personalTargets().contains(m.getUUID())).findFirst().orElse(mobs.get(boneCast%mobs.size()));
                    if(s.formationOutcomes()<3&&now-castAt>=35&&!AbilityCooldowns.isOnCooldown(p,"huntersgates","sans_blaster_formation")&&nativeCastReady()){
                        line(target,5);cast("sans_blaster_formation",target,false);boneCast++;return;
                    }
                    if(!personalObjectivesReady()){
                        String id=List.of("bone_barrage","sans_bone_lance","sans_bone_spikes").get(boneCast%3);
                        if(now-castAt>=25&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",id)&&nativeCastReady()){
                            line(target,5);cast(id,target,id.equals("sans_bone_spikes"));boneCast++;
                        }
                    }else attack(mobs,now);
                }
                case 4 -> {
                    var channel=s.channelTarget()==null?null:s.enemies().get(s.channelTarget());
                    // Preserve the original 140-tick skill cooldown and react to
                    // the real 40-tick channel cue, instead of spending it early.
                    if(count("; ",1)<1&&channel==null)return;
                    var pending=count("; ",1)<1?channel:mobs.stream().filter(m->!s.soulTargets().contains(m.getUUID())).findFirst().orElse(null);
                    if(pending!=null){line(pending,5);if(now-castAt>=20&&!AbilityCooldowns.isOnCooldown(p,"huntersgates","sans_soul_impact"))cast("sans_soul_impact",pending,false);}
                    else attack(mobs,now);
                }
                case 3 -> {
                    var patch=EpicFightCapabilities.getServerPlayerPatch(p);
                    if(s.guards()<2){line(mobs.getFirst(),1.8);nativeGuard(mobs.getFirst(),now);return;}
                    patch.resetHolding();
                    if(s.hazard()!=null&&p.position().distanceToSqr(s.hazard())<2.56&&!AbilityCooldowns.isOnCooldown(p,"huntersgates","shortcut")&&nativeCastReady()){
                        p.setYRot(p.getX()>JudgmentArenaLayout.center(3)?90:-90);p.setXRot(0);p.setYHeadRot(p.getYRot());cast("shortcut",null,false);
                    }else if(s.hazard()==null&&s.visitedSeals().size()<4){
                        int next=java.util.stream.IntStream.range(0,4).filter(i->!s.visitedSeals().contains(i)).findFirst().orElseThrow();
                        var cell=JudgmentArenaLayout.seals(3).get(next);p.setPos(cell.x()+.5,JudgmentArenaLayout.FEET,cell.z()+.5);
                    }
                }
                case 7 -> {
                    var source=OsteoforgeManifestation.current(p).orElse(null);var target=mobs.getFirst();
                    if(source==null){
                        // Manifest while outside the real duelist's attack
                        // warning range. A hostile stagger must still interrupt
                        // preparation; no channel rule is relaxed for this test.
                        line(target,8);p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
                        cast("sans_osteoforge",null,false);return;
                    }
                    if(!source.manifested())return;
                    var patch=EpicFightCapabilities.getServerPlayerPatch(p);var form=source.form().orElseThrow();
                    // Keep the actual equipped owner where native combat moved
                    // them. Staging the opponent never moves a live source owner
                    // and then asks the old-position lease for immediate credit.
                    target.setPos(p.getX(),p.getY(),p.getZ()+1.7);
                    p.setYRot(0);p.setXRot(0);p.setYHeadRot(0);patch.setModelYRot(0,true);
                    if(count(form.name().toLowerCase(Locale.ROOT)+" ",2)<2){
                        patch.resetHolding();if(OsteoforgeNativeSwitchWindow.ready(p)&&now-attackAt>=20){attackAt=now;patch.setAttackTarget(target);
                            h.assertTrue(patch.getSkill(SkillSlots.COMBO_ATTACKS).requestCasting(patch,new CompoundTag()),"Original native "+form+" combo enters the live trial");}
                    }else if(form==OsteoforgeNativeForms.Form.ECLIPSE&&s.guards()<2)nativeGuard(target,now);
                    else if(count("spear ",2)<2||count("staff ",2)<2||count("eclipse ",2)<2){
                        patch.resetHolding();if(OsteoforgeNativeSwitchWindow.ready(p))source.cycle(p,source.getUUID(),source.generation());
                    }else{patch.resetHolding();if(OsteoforgeNativeSwitchWindow.ready(p)){patch.setAttackTarget(target);patch.getSkill(SkillSlots.COMBO_ATTACKS).requestCasting(patch,new CompoundTag());}}
                }
                case 8 -> {
                    if(s.heals()<2&&now-woundedAt>=610&&!AbilityCooldowns.isOnCooldown(p,"huntersgates","sans_soul_restoration")){
                        var aggressor=mobs.getFirst();p.invulnerableTime=0;float before=p.getHealth();
                        float wound=Math.max(4,p.getMaxHealth()*.10f);
                        LOGGER.info("JUDGMENT_VITALITY_NATIVE before hostile wound: health={}, maxHealth={}, nativeBaseHealth={}, level={}, wound={}, aggressor={}",
                                before,p.getMaxHealth(),p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).getBaseValue(),f.state().Level,wound,aggressor.getName().getString());
                        p.hurt(p.damageSources().mobAttack(aggressor),wound);
                        LOGGER.info("JUDGMENT_VITALITY_NATIVE actual hostile wound: health={} -> {}, maxHealth={}, alive={}",before,p.getHealth(),p.getMaxHealth(),p.isAlive());
                        h.assertTrue(before-p.getHealth()>=p.getMaxHealth()*.05,"Only an actual hostile wound can fund the trial heal");
                        cast("sans_soul_restoration",null,false);woundedAt=now;
                    }
                    attack(mobs,now);
                }
                case 5 -> {
                    phases.add(s.phase());
                    if(evadeBossWarning(s,now))return;
                    if(bossRoot<4){
                        var target=mobs.stream().filter(m->m instanceof JudgmentColossus).findFirst().orElseThrow();line(target,4);
                        if(now-castAt>=35){
                            String id=List.of("bone_barrage","sans_bone_lance","sans_soul_impact","shortcut").get(bossRoot++);
                            cast(id,id.equals("shortcut")?null:target,false);
                        }
                    }else attack(mobs,now);
                }
                default -> throw new AssertionError("Unsupported trial fixture room");
            }
        }
        boolean evadeBoneWave(JudgmentSessionTestAccess s,long now){
            if(s.boneStrike()<now)return false;
            f.player.setPos(JudgmentArenaLayout.center(0)+.5,JudgmentArenaLayout.FEET,s.boneLane()+(s.boneLane()>0?-4:4));return true;
        }
        boolean evadeBossWarning(JudgmentSessionTestAccess s,long now){
            if(s.attackAt()<now&&s.sweepStart()<0&&s.eruptionAt()<0)return false;
            var p=f.player;var safe=new Vec3(JudgmentArenaLayout.center(5)+8.5,JudgmentArenaLayout.FEET,-8.5);
            var delta=safe.subtract(p.position()).multiply(1,0,1);
            if(delta.lengthSqr()>.2)p.move(net.minecraft.world.entity.MoverType.SELF,delta.normalize().scale(.45));
            return true;
        }
        void nativeGuard(Mob target,long now){
            var p=f.player;var patch=EpicFightCapabilities.getServerPlayerPatch(p);var skill=patch.getSkill(SkillSlots.GUARD);
            if(!patch.isHoldingAny()&&!OsteoforgeNativeSwitchWindow.ready(p))return;
            if(!patch.isHoldingAny())h.assertTrue(skill.requestHold(patch,new CompoundTag()),"Original learned guard starts in the actual trial");
            if(now-attackAt>=24){attackAt=now;float hp=p.getHealth(),stamina=patch.getStamina();p.invulnerableTime=0;p.hurt(p.damageSources().mobAttack(target),4);
                h.assertTrue(p.getHealth()==hp&&patch.getStamina()<stamina,"The actual native guard spends stamina and prevents hostile health loss");}
        }
        void command(String command){
            try{h.assertTrue(f.player.getServer().getCommands().getDispatcher().execute(command,f.player.createCommandSourceStack().withPermission(0))==1,"Actual owner command: "+command);}
            catch(com.mojang.brigadier.exceptions.CommandSyntaxException invalid){throw new IllegalStateException(invalid);}
        }
        void line(Mob target,double distance){
            var p=f.player;int cx=JudgmentArenaLayout.center(room());
            p.setPos(cx+.5,JudgmentArenaLayout.FEET,-1.5);target.setPos(cx+.5,JudgmentArenaLayout.FEET,-1.5+distance);
            p.setYRot(0);p.setXRot(0);p.setYHeadRot(0);
            EpicFightCapabilities.getServerPlayerPatch(p).setModelYRot(0,true);
        }
        boolean nativeCastReady(){
            String reason=NativeActionCastGate.reason(f.player);
            if(reason==null)return true;
            // Normal player ticks above release native action ownership. Never
            // reset an animation, stun, traversal state or cooldown for a cast.
            lastActionWait=reason+" at "+f.player.level().getGameTime();
            return false;
        }
        String castReadiness(String id){
            var p=f.player;var ability=PowerCatalog.get().abilities().get(id);
            var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            var action=patch==null?null:patch.getEntityState();
            return "actionLock="+NativeActionCastGate.reason(p)+", learned="+NativeHunterAccess.hasLearned(p,ability.name())
                    +", eligible="+PowerCombat.eligible(p,PowerFamily.SANS)+", qualification="+PowerEvolution.canUse(p,ability)
                    +", cooldown="+AbilityCooldowns.remainingTicks(p,"huntersgates",id)+", freeMana="+HunterMana.isFree(p)
                    +", ownerRegistered="+(p.serverLevel().getEntity(p.getUUID())==p)+", onGround="+p.onGround()
                    +", hurtTime="+p.hurtTime+", playerTicks="+p.tickCount+", vanillaMode="+(patch==null?"missing":patch.isVanillaMode())
                    +", stunned="+(patch!=null&&patch.isStunned())+", nativeAction="+(action==null?"missing":
                    "attacking="+action.attacking()+", inaction="+action.inaction()+", hurt="+action.hurt()+", canUseSkill="+action.canUseSkill())
                    +", readiness="+readiness();
        }
        void cast(String id,Mob target,boolean feet){
            var p=f.player;if(target!=null){p.lookAt(EntityAnchorArgument.Anchor.EYES,feet?target.position():target.getEyePosition());p.setYHeadRot(p.getYRot());}
            double before=HunterMana.current(p);Vec3 beforePosition=p.position();String admission=castReadiness(id);
            String soulBefore=room()==4?soulCastFacts():"";
            boolean handled=HunterAbilityRegistry.cast(p,PowerCatalog.get().abilities().get(id).name());
            if(room()==4){
                soulCastTrace.addLast("+"+(p.level().getGameTime()-started)+": target="+(target==null?"none":target.getUUID())
                        +", mana="+before+"->"+HunterMana.current(p)+", before={"+soulBefore+"}, after={"+soulCastFacts()+"}");
                while(soulCastTrace.size()>12)soulCastTrace.removeFirst();
            }
            h.assertTrue(handled&&HunterMana.current(p)<before,
                    "Actual native paid room technique "+id+"; "+JudgmentHallTestAccess.status(p)
                            +"; handled="+handled+", mana="+before+"->"+HunterMana.current(p)+"; admission="+admission);castAt=p.level().getGameTime();
            if(room()==3&&id.equals("shortcut")){
                spacePaidCasts++;
                traceSpace("paid shortcut "+spacePaidCasts+" from "+beforePosition+" to "+p.position()
                        +", mana="+before+"->"+HunterMana.current(p)+", "+JudgmentHallTestAccess.status(p));
            }
        }
        String soulCastFacts(){
            var s=session();if(s==null)return "no session";
            return "paid="+s.soulTargets()+", channel="+s.channelTarget()+", player="+f.player.position()+", bodies="
                    +s.enemies().values().stream().sorted(Comparator.comparing(m->m.getUUID().toString()))
                    .map(m->m.getUUID()+":hp="+m.getHealth()+",hurt="+m.invulnerableTime+",ticks="+m.tickCount
                            +",pos="+m.position()+",nativeTarget="+NativeHunterAccess.isValidTarget(f.player,m)
                            +",loadedSight="+PowerCombat.hasLoadedLineOfSight(f.player,m)).toList();
        }
        void attack(List<Mob> mobs,long now){
            if(mobs.isEmpty()||now-attackAt<12)return;attackAt=now;
            var target=mobs.stream().filter(m->!(m instanceof JudgmentColossus)).findFirst().orElse(mobs.getFirst());
            line(target,target instanceof JudgmentColossus?3.8:1.8);float before=target.getHealth();
            float nativeCharge=f.player.getAttackStrengthScale(.5F);int incomingBefore=soulIncomingObservations;f.player.attack(target);
            if(room()==4){
                var p=f.player;var action=EpicFightCapabilities.getServerPlayerPatch(p).getEntityState();
                soulMeleeTrace.addLast("+"+(now-started)+": target="+target.getUUID()+", hp="+before+"->"+target.getHealth()
                    +", nativeHurtTicks="+target.invulnerableTime+", playerHurtTicks="+p.invulnerableTime
                    +", targetDistance="+p.distanceTo(target)+", nativeCharge="+nativeCharge
                    +", hand="+p.getMainHandItem()+", attacking="+action.attacking()+", inaction="+action.inaction()
                    +", hurt="+action.hurt()+", canUseSkill="+action.canUseSkill()
                    +", incomingPre="+incomingBefore+"->"+soulIncomingObservations+", lastIncoming="+lastSoulIncoming);
                while(soulMeleeTrace.size()>12)soulMeleeTrace.removeFirst();
            }
            if(room()==5){
                colossusAttackAttempts++;double reduction=Math.max(0,before-target.getHealth());
                if(reduction>0)colossusDamagingAttacks++;colossusHealthReduction+=reduction;
                traceColossus("attack "+colossusAttackAttempts+", target="+target.getId()+", health="+before+"->"+target.getHealth()+", alive="+target.isAlive());
                var s=session();if(s!=null)lastColossusDiagnostic=colossusDiagnostic(s);
            }
        }
        void guard(Runnable action){try{action.run();}catch(RuntimeException|Error failure){
            String status=JudgmentHallTestAccess.status(f.player),details="; last observed="+lastReport+"; health="+f.player.getHealth()
                    +"; mana="+HunterMana.current(f.player)+"; native transfer pending="+f.player.isChangingDimension()
                    +"; last action wait="+lastActionWait+"; last damage="+damageForReport();
            close();h.fail(failure.getMessage()+"; last room="+status+details);
        }}
        @Override public void close(){
            if(closed)return;closed=true;
            if(arsenalObservation!=null)arsenalObservation.close(lastReport);
            if(room()==2){
                var s=session();if(s!=null&&s.chamber()==JudgmentTrialRules.Chamber.ENDURANCE)lastEnduranceDiagnostic=enduranceDiagnostic(s);
                LOGGER.info("JUDGMENT_ENDURANCE_NATIVE final observation: {}; status={}",lastEnduranceDiagnostic,lastReport);
            }
            if(room()==3)LOGGER.info("JUDGMENT_SPACE_NATIVE bounded cue/cast trace: {}",spaceTrace);
            if(room()==5){
                var s=session();if(s!=null&&f.player.level().dimension().equals(JudgmentHall.DIMENSION))lastColossusDiagnostic=colossusDiagnostic(s);
                LOGGER.info("JUDGMENT_COLOSSUS_NATIVE final observation: {}; status={}; last damage={}",lastColossusDiagnostic,lastReport,lastDamage);
                LOGGER.info("JUDGMENT_COLOSSUS_NATIVE bounded phase/readiness/attack trace: {}",colossusTrace);
            }
            if(damageWatching){net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(damageObserver);damageWatching=false;}
            if(f.player.level().dimension().equals(JudgmentHall.DIMENSION))JudgmentHallTestAccess.leave(f.player,true);f.close();
        }
    }
}
