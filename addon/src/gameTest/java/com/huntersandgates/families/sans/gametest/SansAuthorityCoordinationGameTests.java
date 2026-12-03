package com.huntersandgates.families.sans.gametest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentHallTestAccess;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentSessionTestAccess;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentStoreTestAccess;
import com.huntersandgates.integration.NativeActionCastGate;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.test.FamilyTestFixture;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import yesman.epicfight.registry.entries.EpicFightSkills;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** One complete native Coordination room, not a complete Authority playthrough.
 * Prior mastery/Transcendence and the two preceding Authority rooms are disclosed
 * fixture setup. Native Soul Warden selection, fragment consumption and initial
 * continuous admission are real. The tested room begins with an empty proof;
 * its witnesses, clocks, resources and health are never written by this test.
 * Authored opponents are staged without AI so exact native casts, guards,
 * Colossus damage/upkeep and guardian deaths are independently reproducible. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansAuthorityCoordinationGameTests {
    private static final org.slf4j.Logger LOGGER=org.slf4j.LoggerFactory.getLogger(SansAuthorityCoordinationGameTests.class);
    @GameTest(template="formation_arena",batch="sans_authority_coordination_native",setupTicks=4,timeoutTicks=2200)
    public static void authorityCoordinationCompletesWithActualPaidBranchesNativeGuardsAndSingleColossus(GameTestHelper h){
        new Room(h).start();
    }

    private static final class Room implements AutoCloseable {
        final GameTestHelper h;
        final FamilyTestFixture f;
        final ServerPlayer p;
        final Set<Mob> guardians=Collections.newSetFromMap(new IdentityHashMap<>());
        final Set<UUID> bodyIdentities=new HashSet<>();
        boolean closed,measuring,colossusConfigured,colossusDismissed;
        Object admittedSession,measuredProof;
        UUID attempt;
        int certificates,casts,guardHits,maxOutcomes,maxBranches,maxGuards,maxPaidSeconds;
        long started,castAt=-1000,attackAt=-1000,guardHeldAt=-1,nextReport;
        double openingMana;
        String lastStatus="before admission",lastWait="none";
        Room(GameTestHelper h){this.h=h;f=FamilyTestFixture.formationArena(h,PowerMastery.TRANSCENDENT);p=f.player;}

        void start(){
            h.testInfo.addListener(new GameTestListener(){
                @Override public void testStructureLoaded(GameTestInfo test){}
                @Override public void testPassed(GameTestInfo test,GameTestRunner runner){close();}
                @Override public void testFailed(GameTestInfo test,GameTestRunner runner){close();}
                @Override public void testAddedForRerun(GameTestInfo a,GameTestInfo b,GameTestRunner runner){close();}
            });
            checked(()->{
                var state=f.state();state.Strength=100;state.Intelligence=100;
                var ground=h.absolutePos(new BlockPos(8,1,8));h.getLevel().setBlockAndUpdate(ground,Blocks.STONE.defaultBlockState());
                p.setPos(ground.getX()+.5,ground.getY()+1,ground.getZ()+.5);p.setNoGravity(false);p.setOnGround(true);
                SansAuthorityQualificationFixture.transcendentWithPendingFragment(p);
                attuneRealFragment();
                h.assertTrue(SansAuthorityProgression.hasAttunement(p)&&!SansAuthorityProgression.hasClaimedAuthority(p),
                        "Real native lineage and consumed fragment admit an unclaimed Authority trial");
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_SWORD));
                var patch=EpicFightCapabilities.getServerPlayerPatch(p);patch.toEpicFightMode(false);
                patch.getSkill(SkillSlots.GUARD).setSkill(EpicFightSkills.GUARD.get());patch.setStamina(patch.getMaxStamina());
                PowerProfiles.ensureAwakening(p);
                for(String id:List.of("sans_bone_lance","sans_soul_impact","sans_gaster_colossus"))
                    NativeHunterAccess.learn(p,PowerCatalog.get().abilities().get(id).name());
                // Initial fixture balance only; all measured payments use the native resource owner.
                state.Mana=HunterMana.maximum(p);state.MP=state.Mana;state.syncPlayerVariables(p);
                net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
                openingMana=HunterMana.current(p);
                String entered=JudgmentHallTestAccess.enter(p,JudgmentTrialProgress.Trial.AUTHORITY);
                h.assertTrue(p.level().dimension().equals(JudgmentHall.DIMENSION),"Actual continuous Authority admission: "+entered);
                admittedSession=JudgmentHallTestAccess.sessions().get(p.getServer());
                h.assertTrue(session().chamber()==JudgmentTrialRules.Chamber.RESTRAINT,"The genuine attempt begins at its first room");
                var initial=JudgmentTrialStore.read(p).orElseThrow();attempt=initial.attempt();certificates=initial.certificateMask();
                h.assertTrue(attempt!=null&&!initial.certified(JudgmentTrialProgress.Trial.AUTHORITY),"Admission creates no completion certificate");
                installDisclosedPriorRoomPrefix();
                h.assertTrue(session().chamber()==JudgmentTrialRules.Chamber.COORDINATION&&session().enemies().size()==3,
                        "The existing Session.start creates the actual Coordination geometry and first wave");
                measuredProof=proof();
                for(var kind:JudgmentTrialRules.Kind.values())h.assertTrue(proofCount(kind)==0,"No tested-room witness is seeded: "+kind);
                for(String counter:List.of("combatTicks","rootCount","branchCount","colossusSeconds"))
                    h.assertTrue(readCounter(counter)==0,"No tested-room counter is seeded: "+counter);
                h.assertTrue(!SansQualification.trueAuthority(p)&&!SansAuthorityProgression.hasClaimedAuthority(p),
                        "Synthetic prior rooms never certify or claim Authority");
                stage(session().enemies().values());completeChunkDependencies();f.acknowledgeNativeTeleports();
                h.assertTrue(!p.isChangingDimension()&&!p.getAbilities().invulnerable&&HunterMana.current(p)==openingMana,
                        "Actual teleport acknowledgements end transition protection without adding resources");
                started=p.level().getGameTime();measuring=true;
                LOGGER.info("SANS_AUTHORITY_COORDINATION_NATIVE admitted: tick={}, mana={}, health={}, attempt={}, empty tested proof confirmed",started,openingMana,p.getHealth(),attempt);
                h.onEachTick(()->{if(!closed)checked(this::tick);});
                h.runAfterDelay(2190,()->{if(!closed)fail("Coordination did not complete inside its bounded fixture");});
            });
        }

        void tick(){
            f.acknowledgeNativeTeleports();p.doTick();p.setOnGround(true);
            h.assertTrue(p.isAlive()&&!HunterMana.isFree(p),"The entire room uses a living survival player and ordinary costs");
            var current=JudgmentHallTestAccess.sessions().get(p.getServer());
            h.assertTrue(current==admittedSession&&p.level().dimension().equals(JudgmentHall.DIMENSION),"The originally admitted continuous session remains live");
            lastStatus=JudgmentHallTestAccess.status(p);
            if(session().chamber()==JudgmentTrialRules.Chamber.COLOSSUS){complete();return;}
            h.assertTrue(session().chamber()==JudgmentTrialRules.Chamber.COORDINATION&&proof()==measuredProof,
                    "The tested proof is never replaced before the production checkpoint transition");
            maxOutcomes=Math.max(maxOutcomes,proofCount(JudgmentTrialRules.Kind.ROOT_OUTCOME));
            maxBranches=Math.max(maxBranches,readCounter("branchCount"));maxGuards=Math.max(maxGuards,session().guards());
            maxPaidSeconds=Math.max(maxPaidSeconds,readCounter("colossusSeconds"));
            var mobs=session().enemies().values().stream().filter(Mob::isAlive).toList();stage(mobs);
            if(mobs.isEmpty()||!p.serverLevel().isPositionEntityTicking(p.blockPosition())
                    ||mobs.stream().anyMatch(m->m.tickCount==0||!p.serverLevel().isPositionEntityTicking(m.blockPosition())))return;
            long now=p.level().getGameTime();var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            if(now>=nextReport){nextReport=now+200;LOGGER.info("SANS_AUTHORITY_COORDINATION_NATIVE progress: elapsed={}, {}, mana={}, health={}, body identities={}",
                    now-started,lastStatus,HunterMana.current(p),p.getHealth(),bodyIdentities);}
            if(session().guards()<2){
                var target=mobs.getFirst();line(target,1.8);
                if(!patch.isHoldingAny()){
                    if(NativeActionCastGate.reason(p)!=null)return;
                    h.assertTrue(patch.getSkill(SkillSlots.GUARD).requestHold(patch,new CompoundTag()),"Original native sword guard begins");
                    guardHeldAt=now;return;
                }
                if(now-guardHeldAt>=2&&now-attackAt>=24){
                    attackAt=now;float health=p.getHealth(),stamina=patch.getStamina();
                    p.hurt(p.damageSources().mobAttack(target),4);
                    h.assertTrue(p.getHealth()==health&&patch.getStamina()<stamina,"Actual hostile damage is blocked by native guard and consumes stamina");
                    guardHits++;
                    LOGGER.info("SANS_AUTHORITY_COORDINATION_NATIVE actual guard {}: health={} -> {}, stamina={} -> {}",guardHits,health,p.getHealth(),stamina,patch.getStamina());
                }
                return;
            }
            if(patch.isHoldingAny())patch.resetHolding();
            if(casts<2){
                if(now-castAt<40||!castReady())return;
                var target=mobs.getFirst();line(target,5);
                cast(casts==0?"sans_bone_lance":"sans_soul_impact",target);casts++;return;
            }
            if(!colossusDismissed){
                var anchors=p.serverLevel().getEntitiesOfClass(ColossusLeaseAnchor.class,p.getBoundingBox().inflate(40),a->a.ownedBy(p)&&!a.isRemoved());
                if(anchors.isEmpty()){
                    h.assertTrue(!colossusConfigured,"The same funded Colossus must survive until its required upkeep is complete");
                    if(now-castAt>=40&&castReady()){
                        command("huntercolossus repair false");command("huntercolossus reconstruct false");command("huntercolossus beam disabled");
                        cast("sans_gaster_colossus",mobs.getFirst());
                    }
                    return;
                }
                h.assertTrue(anchors.size()==1,"One real paid Colossus source is sufficient for the room");
                var bodies=p.serverLevel().getEntitiesOfClass(ColossusBody.class,p.getBoundingBox().inflate(40),
                        b->b.getPersistentData().getString("huntersgates_summoner").equals(p.getUUID().toString())&&!b.isRemoved());
                if(bodies.isEmpty())return;
                h.assertTrue(bodies.size()==1,"One actual Colossus body, without a replacement or extra slot");
                var body=bodies.getFirst();bodyIdentities.add(body.getUUID());
                h.assertTrue(bodyIdentities.size()==1,"All Colossus evidence belongs to the same body");
                if(body.visualFrame().getString("phase").equals("assemble"))return;
                if(!colossusConfigured){command("huntercolossus guard");colossusConfigured=true;}
                var frame=body.visualFrame();var facing=new Vec3(frame.getDouble("look_x"),0,frame.getDouble("look_z")).normalize();
                if(facing.lengthSqr()<.1)facing=new Vec3(0,0,1);
                for(int i=0;i<mobs.size();i++)mobs.get(i).setPos(body.position().add(facing.scale(3.7)).add((i%2)*1.2,0,(i/2)*1.2));
                if(maxPaidSeconds>=20&&maxOutcomes>=6&&maxBranches>=3){
                    LOGGER.info("SANS_AUTHORITY_COORDINATION_NATIVE funded source objectives complete: {}, mana={}",lastStatus,HunterMana.current(p));
                    command("huntercolossus dismiss");colossusDismissed=true;
                    h.assertTrue(body.isRemoved(),"Owner dismissal retires the actually funded source after its objectives");
                }
                return;
            }
            if(now-attackAt>=12){attackAt=now;var target=mobs.getFirst();line(target,1.8);p.attack(target);}
        }

        void complete(){
            var saved=JudgmentTrialStore.read(p).orElseThrow();
            h.assertTrue(saved.activeTrial()==JudgmentTrialProgress.Trial.AUTHORITY&&attempt.equals(saved.attempt())&&saved.chambers()==3,
                    "Only the real completed Coordination room advances the same continuous attempt to its boss");
            h.assertTrue(maxOutcomes>=6&&maxBranches>=3&&maxGuards>=2&&guardHits>=2&&maxPaidSeconds>=20&&bodyIdentities.size()==1,
                    "Actual branch outcomes, native defenses and one funded Colossus satisfy every Coordination objective");
            h.assertTrue(p.level().getGameTime()-started>=1200&&guardians.size()==7&&guardians.stream().noneMatch(Mob::isAlive),
                    "Sixty ordinary combat seconds and both authored waves finish through real guardian deaths");
            double minimum=ColossusSkillRules.summonCost(HunterMana.maximum(p))+20L*ColossusCombatController.cost(HunterMana.maximum(p),1);
            h.assertTrue(HunterMana.current(p)>0&&openingMana-HunterMana.current(p)>=minimum,
                    "One starting native balance funds summon and at least twenty upkeep payments, without a refill");
            h.assertTrue(saved.certificateMask()==certificates&&!SansQualification.trueAuthority(p)&&!SansAuthorityProgression.hasClaimedAuthority(p),
                    "The actual room checkpoint grants neither the final certificate nor its world claim");
            JudgmentHallTestAccess.leave(p,false);f.acknowledgeNativeTeleports();
            var interrupted=JudgmentTrialStore.read(p).orElseThrow();
            h.assertTrue(interrupted.activeTrial()==null&&interrupted.chambers()==0&&interrupted.certificateMask()==certificates,
                    "Leaving a real continuous attempt resets its partial rooms and preserves only earlier certificates");
            var snapshot=p.saveWithoutId(new CompoundTag());p.load(snapshot);
            h.assertTrue(JudgmentTrialStore.read(p).orElseThrow().equals(interrupted)&&SansAuthorityProgression.hasAttunement(p)
                            &&!SansAuthorityProgression.hasClaimedAuthority(p),
                    "Actual native save/load retains attunement without restoring partial rooms or inventing Authority");
            LOGGER.info("SANS_AUTHORITY_COORDINATION_NATIVE completed: elapsed={}, outcomes={}, branches={}, guards={}, upkeep={}, guardian deaths={}, mana={} -> {}",
                    p.level().getGameTime()-started,maxOutcomes,maxBranches,maxGuards,maxPaidSeconds,guardians.size(),openingMana,HunterMana.current(p));
            close();h.succeed();
        }

        void attuneRealFragment(){
            String delivered=SansAuthorityProgression.deliver(p);ItemStack fragment=ItemStack.EMPTY;
            for(int i=0;i<p.getInventory().getContainerSize();i++)if(SansAuthorityProgression.instance(p.getInventory().getItem(i)).isPresent()){
                fragment=p.getInventory().getItem(i);p.getInventory().setItem(i,ItemStack.EMPTY);break;
            }
            h.assertTrue(!fragment.isEmpty(),"Real prior Transcendence reward is delivered: "+delivered);
            p.setItemInHand(InteractionHand.MAIN_HAND,fragment);String attuned=SansAuthorityProgression.attune(p,fragment);
            h.assertTrue(fragment.isEmpty()&&SansAuthorityProgression.hasAttunement(p),"Actual held fragment consumption: "+attuned);
        }

        /** Fixture-only prior prefix, installed once before any measured-room action.
         * The production enter/resume gates remain unchanged, and no current-room
         * witness is injected. Its existing start method owns travel and geometry. */
        void installDisclosedPriorRoomPrefix(){
            h.assertTrue(!measuring,"Prior-room setup is forbidden after measurement starts");
            try{
                var type=Class.forName(JudgmentTrialRules.class.getName()+"$Attempt");
                var resume=type.getDeclaredMethod("resume",UUID.class,UUID.class,JudgmentTrialProgress.Trial.class,int.class);resume.setAccessible(true);
                var next=resume.invoke(null,p.getUUID(),attempt,JudgmentTrialProgress.Trial.AUTHORITY,2);
                p.setData(JudgmentStoreTestAccess.state().get(),new JudgmentTrialProgress(p.getUUID(),certificates,
                        JudgmentTrialProgress.Trial.AUTHORITY,attempt,2).encode());
                proofField().set(admittedSession,next);
                var start=admittedSession.getClass().getDeclaredMethod("start");start.setAccessible(true);
                h.assertTrue(Boolean.TRUE.equals(start.invoke(admittedSession)),"Actual Session.start admits the fixture's prior-room prefix");
            }catch(ReflectiveOperationException failure){throw new IllegalStateException("Could not install disclosed prior Coordination prerequisites",failure);}
        }
        Field proofField(){try{var field=admittedSession.getClass().getDeclaredField("proof");field.setAccessible(true);return field;}
            catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}}
        Object proof(){try{return proofField().get(admittedSession);}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}}
        int readCounter(String name){return counter(name,new Class<?>[0],new Object[0]);}
        int proofCount(JudgmentTrialRules.Kind kind){return counter("count",new Class<?>[]{JudgmentTrialRules.Kind.class},new Object[]{kind});}
        int counter(String name,Class<?>[] types,Object[] values){try{Object value=proof();Method method=value.getClass().getDeclaredMethod(name,types);method.setAccessible(true);return (Integer)method.invoke(value,values);}
            catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}}
        JudgmentSessionTestAccess session(){return (JudgmentSessionTestAccess)admittedSession;}
        void stage(Collection<Mob> mobs){for(var mob:mobs){guardians.add(mob);mob.setNoAi(true);mob.getNavigation().stop();mob.setDeltaMovement(Vec3.ZERO);}}
        void completeChunkDependencies(){
            Set<Long> chunks=new TreeSet<>();var occupied=new ArrayList<ChunkPos>();occupied.add(p.chunkPosition());
            session().enemies().values().forEach(m->occupied.add(m.chunkPosition()));
            for(var chunk:occupied)for(int x=chunk.x-2;x<=chunk.x+2;x++)for(int z=chunk.z-2;z<=chunk.z+2;z++)chunks.add(ChunkPos.asLong(x,z));
            for(long chunk:chunks)p.serverLevel().getChunk(ChunkPos.getX(chunk),ChunkPos.getZ(chunk),ChunkStatus.FULL,true);
        }
        void line(Mob target,double distance){
            int cx=JudgmentArenaLayout.center(JudgmentTrialRules.Chamber.COORDINATION.ordinal());
            p.setPos(cx+.5,JudgmentArenaLayout.FEET,-1.5);target.setPos(cx+.5,JudgmentArenaLayout.FEET,-1.5+distance);
            p.setYRot(0);p.setXRot(0);p.setYHeadRot(0);EpicFightCapabilities.getServerPlayerPatch(p).setModelYRot(0,true);
        }
        boolean castReady(){lastWait=NativeActionCastGate.reason(p);return lastWait==null;}
        void cast(String id,Mob target){
            p.lookAt(EntityAnchorArgument.Anchor.EYES,target.getEyePosition());p.setYHeadRot(p.getYRot());
            double before=HunterMana.current(p);var receipts=new ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(p,100,receipts::add).orElseThrow()){
                h.assertTrue(HunterAbilityRegistry.cast(p,PowerCatalog.get().abilities().get(id).name()),"Registered native cast handles "+id);
            }
            h.assertTrue(receipts.size()==1&&!receipts.getFirst().borrowed()&&receipts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                            &&receipts.getFirst().paidAmount()>0&&HunterMana.current(p)<before,"Real player mana and exact receipt fund "+id);
            LOGGER.info("SANS_AUTHORITY_COORDINATION_NATIVE paid cast {}: mana={} -> {}, receipt={}",id,before,HunterMana.current(p),receipts.getFirst().eventId());
            castAt=p.level().getGameTime();
        }
        void command(String value){try{h.assertTrue(p.server.getCommands().getDispatcher().execute(value,p.createCommandSourceStack().withPermission(0))==1,
                    "Actual owner command: "+value);}catch(com.mojang.brigadier.exceptions.CommandSyntaxException failure){throw new IllegalStateException(failure);}}
        void checked(Runnable action){try{action.run();}catch(RuntimeException|Error failure){fail(failure.toString());}}
        void fail(String reason){String detail=reason+"; room="+JudgmentHallTestAccess.status(p)+"; prior="+lastStatus
                    +"; outcomes="+maxOutcomes+", branches="+maxBranches+", guards="+maxGuards+", upkeep="+maxPaidSeconds
                    +"; mana="+HunterMana.current(p)+", health="+p.getHealth()+", native wait="+lastWait;
            LOGGER.error("SANS_AUTHORITY_COORDINATION_NATIVE failed: {}",detail);
            close();h.fail(detail);}
        @Override public void close(){
            if(closed)return;closed=true;
            try{JudgmentHallTestAccess.leave(p,false);f.acknowledgeNativeTeleports();}
            finally{try{SansAuthorityQualificationFixture.releaseNativeClaim(p);}finally{f.close();}}
        }
    }
}
