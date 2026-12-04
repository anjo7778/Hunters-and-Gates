package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.SansAuthorityQualificationFixture;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Native paid-source tests of the finite movement primitive. Earlier trial
 * witnesses are fixture prerequisites; no test manually advances a world clock,
 * controller, target tick, or native resistance history. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansJudgmentMotionGameTests {
    private static final String ID="sans_final_judgment";
    private enum Case { GRAVITY, FULL_RESISTANCE, PARTIAL_RESISTANCE, OBSTACLE, REMOVAL, EXTERNAL_MOVE, FALL }

    @GameTest(template="formation_arena",batch="sans_judgment_motion_gravity",setupTicks=4,timeoutTicks=60)
    public static void gravityOnVictimTraversesFiveRealTicksAndDuplicateAdvanceDoesNothing(GameTestHelper h){run(h,Case.GRAVITY);}
    @GameTest(template="formation_arena",batch="sans_judgment_motion_full_resistance",setupTicks=4,timeoutTicks=60)
    public static void fullyResistantVictimNeverReceivesMovementCustody(GameTestHelper h){run(h,Case.FULL_RESISTANCE);}
    @GameTest(template="formation_arena",batch="sans_judgment_motion_partial_resistance",setupTicks=4,timeoutTicks=60)
    public static void partialResistanceShrinksBothTravelAndControlDuration(GameTestHelper h){run(h,Case.PARTIAL_RESISTANCE);}
    @GameTest(template="formation_arena",batch="sans_judgment_motion_obstacle",setupTicks=4,timeoutTicks=60)
    public static void newlyPlacedWallClipsTheWholeVictimAndEndsTheEpisode(GameTestHelper h){run(h,Case.OBSTACLE);}
    @GameTest(template="formation_arena",batch="sans_judgment_motion_removal",setupTicks=4,timeoutTicks=60)
    public static void sourceRemovalImmediatelyReleasesItsNativeControlAndFutureSteps(GameTestHelper h){run(h,Case.REMOVAL);}
    @GameTest(template="formation_arena",batch="sans_judgment_motion_external",setupTicks=4,timeoutTicks=60)
    public static void externalDisplacementEndsCustodyWithoutPullingTheVictimBack(GameTestHelper h){run(h,Case.EXTERNAL_MOVE);}
    @GameTest(template="formation_arena",batch="sans_judgment_motion_fall",setupTicks=4,timeoutTicks=90)
    public static void sourceRetirementPreservesOnlyItsAddedHeightAllowanceThroughActualLanding(GameTestHelper h){run(h,Case.FALL);}

    private static void run(GameTestHelper h,Case test){var fixture=new Fixture(h,test);fixture.start();}
    private static final class Fixture implements AutoCloseable {
        final GameTestHelper h;final Case test;final TestHunters f;
        final Husk target;final Vec3 origin,delta;final double paid;
        final SansGasterController source;final FamilyExecution execution;
        final Consumer<EntityTickEvent.Post> observer;
        final Consumer<LivingFallEvent> fallObserver;
        FamilyExecution.TargetMotion motion;int samples;boolean closed,waitingLanding,completed;Vec3 previous;float rawFall;Throwable failure;
        Fixture(GameTestHelper h,Case test){
            this.h=h;this.test=test;f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);
            Husk created=null;SansGasterController admitted=null;
            try{
                f.state().Level=100;f.state().prevLevel=100;f.state().Player=true;
                SansAuthorityQualificationFixture.qualifyAuthority(f.player);PowerProfiles.ensureAwakening(f.player);
                h.assertTrue(SansQualification.trueAuthority(f.player),"The fixture must obtain the actual Authority claim");
                for(int x=1;x<31;x++)for(int z=1;z<31;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
                var at=h.absolutePos(new BlockPos(8,2,8));f.player.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
                f.player.setNoGravity(false);f.player.setOnGround(true);f.player.setYRot(0);f.player.setXRot(0);f.player.doTick();
                var patch=EpicFightCapabilities.getServerPlayerPatch(f.player);patch.toEpicFightMode(false);patch.setModelYRot(0,true);
                patch.setStamina(patch.getMaxStamina());
                net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
                f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
                created=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,18));
                created.setNoAi(false);created.setNoGravity(false);created.setOnGround(true);
                created.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
                created.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);created.setHealth(1000);
                created.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(test==Case.FULL_RESISTANCE?1:test==Case.PARTIAL_RESISTANCE?.5:0);
                double before=HunterMana.current(f.player),price=Math.ceil(HunterMana.maximum(f.player)*.30);
                HunterAbilityRegistry.cast(f.player,PowerCatalog.get().abilities().get(ID).name());
                h.assertTrue(HunterMana.current(f.player)==before-price&&AbilityCooldowns.remainingTicks(f.player,"huntersgates",ID)==2400,
                        "Movement tests start from one genuinely paid registered native Final Judgment");
                paid=before-price;
                var sources=h.getLevel().getEntitiesOfClass(SansGasterController.class,f.player.getBoundingBox().inflate(8),s->s.ownedBy(f.player)&&s.mode()==SansGasterController.Mode.FINAL);
                h.assertTrue(sources.size()==1,"Exactly one captured-victim native controller exists");admitted=sources.getFirst();
                var retained=SansGasterController.class.getDeclaredField("retained");retained.setAccessible(true);
                execution=(FamilyExecution)retained.get(admitted);
            }catch(ReflectiveOperationException failure){
                if(admitted!=null)admitted.discard();if(created!=null)created.discard();SansAuthorityQualificationFixture.releaseNativeClaim(f.player);f.close();
                throw new IllegalStateException(failure);
            }catch(RuntimeException|Error failure){
                if(admitted!=null)admitted.discard();if(created!=null)created.discard();SansAuthorityQualificationFixture.releaseNativeClaim(f.player);f.close();throw failure;
            }
            source=admitted;target=created;origin=target.position();previous=origin;
            delta=test==Case.GRAVITY?new Vec3(5,2,0):test==Case.OBSTACLE?new Vec3(10,0,0):test==Case.FALL?new Vec3(0,8,0):new Vec3(6,0,0);
            observer=event->{if(event.getEntity()==source&&!closed)guard(this::observe);};
            fallObserver=event->{if(event.getEntity()==target)rawFall=Math.max(rawFall,event.getDistance());};
        }
        void start(){
            NeoForge.EVENT_BUS.addListener(EntityTickEvent.Post.class,observer);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGH,false,LivingFallEvent.class,fallObserver);
            h.onEachTick(()->{
                // GameTestInfo dispatches completion listeners only when its
                // own tick observes the transition to done. EntityTickEvent
                // therefore records outcomes; it never completes the test.
                if(completed){
                    if(failure instanceof RuntimeException error)throw error;
                    if(failure!=null)throw new IllegalStateException("Native motion observation failed: "+failure,failure);
                    h.succeed();return;
                }
                if(!closed)guard(()->{f.player.doTick();if(waitingLanding)landed();});
            });
        }
        void observe(){
            int age=source.controllerAge();if(age<2)return;
            h.assertTrue(age<=6,"The five-tick primitive must finish before the controller's independent lift stage");
            h.assertTrue(!target.isNoGravity(),"Native victim gravity remains enabled for every sample");
            if(age==2){
                if(test==Case.GRAVITY){
                    Vec3 tooShort=new Vec3(.1,0,0);
                    h.assertTrue(execution.judgmentMotionTicks(target,tooShort,5)==0
                                    &&execution.beginJudgmentMotion(target,tooShort,5)==null
                                    &&!PowerOperations.controlledBy(f.player,target,"interrupt",execution.lease())&&!target.isNoAi(),
                            "Sub-threshold per-tick travel declines before consuming native control or changing AI");
                }
                int forecast=execution.judgmentMotionTicks(target,delta,5);
                motion=execution.beginJudgmentMotion(target,delta,5);
                if(test==Case.FULL_RESISTANCE){
                    h.assertTrue(forecast==0&&motion==null&&target.position().distanceToSqr(origin)<.000001,
                            "Full native resistance declines both forecast and custody without displacement");
                    finish();return;
                }
                h.assertTrue(motion!=null&&forecast==motion.actualTicks(),"Fresh launch re-admits the exact native forecast");
                h.assertTrue(test==Case.PARTIAL_RESISTANCE?motion.actualTicks()>0&&motion.actualTicks()<5:motion.actualTicks()==5,
                        "Actual native resistance determines the finite number of movement ticks");
                h.assertTrue(PowerOperations.controlledBy(f.player,target,"interrupt",execution.lease())&&target.isNoAi(),
                        "The original native control owner, not a second AI flag, owns movement custody");
            }
            if(test==Case.EXTERNAL_MOVE&&samples==1){
                Vec3 external=target.position().add(0,0,.25);target.setPos(external);
                h.assertTrue(motion.advance()==FamilyExecution.MotionResult.DISPLACED&&target.position().equals(external),
                        "A separate displacement retires the episode without snapping back to its old path");
                finish();return;
            }
            var result=motion.advance();samples++;
            h.assertTrue(target.position().distanceTo(previous)<=3.000001,"Every real tick retains the three-block swept-body bound");
            Vec3 once=target.position();
            h.assertTrue(motion.advance()==result&&target.position().equals(once),"Duplicate advance in one native tick neither moves nor consumes another step");
            previous=once;
            if(test==Case.REMOVAL){
                source.discard();
                h.assertTrue(motion.advance()==FamilyExecution.MotionResult.REVOKED&&target.position().equals(once)
                                &&!PowerOperations.controlledBy(f.player,target,"interrupt",execution.lease())&&!target.isNoAi(),
                        "Removing the exact paid source immediately restores its original native AI and invalidates future movement");
                finish();return;
            }
            if(test==Case.OBSTACLE){
                if(samples==1){
                    h.assertTrue(result==FamilyExecution.MotionResult.ACTIVE,"The first real segment precedes the new obstacle");
                    for(int z=17;z<=19;z++)for(int y=2;y<=4;y++)h.setBlock(new BlockPos(12,y,z),Blocks.STONE);
                    return;
                }
                h.assertTrue(result==FamilyExecution.MotionResult.BLOCKED&&target.getBoundingBox().maxX<=h.absolutePos(new BlockPos(12,2,18)).getX()+.00001
                                &&PowerCombat.isLoadedAndUnobstructed(h.getLevel(),target,target.getBoundingBox())&&!target.isNoAi(),
                        "The newly inserted wall clips the complete body, ends custody, and preserves a clear actual position");
                finish();return;
            }
            if(result==FamilyExecution.MotionResult.COMPLETE){
                Vec3 expected=origin.add(delta.scale(motion.actualTicks()/5.0));
                h.assertTrue(samples==motion.actualTicks()&&target.position().distanceToSqr(expected)<.000001,
                        "The admitted real ticks finish at the resisted distance, without a free full-strength displacement");
                if(test==Case.FALL){
                    source.discard();waitingLanding=true;
                    h.assertTrue(!target.isNoAi()&&!target.isNoGravity(),"Retiring the source restores native gravity and AI before the fall");
                    return;
                }
                finish();return;
            }
            h.assertTrue(result==FamilyExecution.MotionResult.ACTIVE,"Ordinary native gravity must not unexpectedly retire an owned episode: "+result);
        }
        void landed(){
            if(!target.onGround()||Math.abs(target.getY()-origin.y)>.001)return;
            h.assertTrue(source.isRemoved()&&rawFall>7&&target.getHealth()==1000,
                    "A genuine native eight-block fall occurs after source retirement, with no extra damage from the height that source added: "+rawFall);
            finish();
        }
        void finish(){
            h.assertTrue(HunterMana.current(f.player)==paid&&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ID),
                    "Movement never charges again, refunds the source, or clears its original cooldown");
            close();completed=true;
        }
        void guard(Runnable work){
            try{work.run();}catch(RuntimeException|Error error){
                failure=error;completed=true;
                try{close();}catch(RuntimeException|Error cleanup){error.addSuppressed(cleanup);}
            }
        }
        @Override public void close(){
            if(closed)return;closed=true;NeoForge.EVENT_BUS.unregister(observer);NeoForge.EVENT_BUS.unregister(fallObserver);source.discard();target.discard();
            PowerCombat.clear(f.player);SansAuthorityQualificationFixture.releaseNativeClaim(f.player);f.close();
        }
    }
}
