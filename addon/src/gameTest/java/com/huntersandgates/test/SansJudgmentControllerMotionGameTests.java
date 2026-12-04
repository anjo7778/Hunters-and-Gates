package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.SansAuthorityQualificationFixture;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import java.util.Map;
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
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** The actual paid controller owns every movement in these fixtures. Earlier
 * qualification witnesses are synthetic prerequisites, but the world, victim,
 * controller, gravity and shared control history advance only on ordinary ticks.
 * Removed goals and zero walking speed isolate voluntary AI without disabling
 * native gravity, native hurt reactions or AI outside source-owned control. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansJudgmentControllerMotionGameTests {
    private static final String ID="sans_final_judgment";
    private static final float HEALTH=1000;

    @GameTest(template="formation_arena",batch="sans_judgment_controller_gravity",setupTicks=4,timeoutTicks=90)
    public static void paidControllerLiftsLandsAndThrowsGravityOnVictimBeforeNativeDamage(GameTestHelper h){
        new Fixture(h,false).start();
    }
    @GameTest(template="formation_arena",batch="sans_judgment_controller_ceiling",setupTicks=4,timeoutTicks=65)
    public static void paidControllerBoundsInitialLiftByStaticCeilingAndRestoresNaturalLanding(GameTestHelper h){
        new Fixture(h,true).start();
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper h;final boolean ceiling;final TestHunters f;
        final Husk target;final SansGasterController source;final FamilyExecution execution;
        final Vec3 origin;final double paid,rise,ceilingY,boneBudget;
        final Consumer<EntityTickEvent.Post> sourceObserver;
        final Consumer<ServerTickEvent.Post> serverObserver;
        final Consumer<LivingFallEvent> fallObserver;
        final Consumer<LivingDamageEvent.Post> damageObserver;
        Vec3 previous,warningOrigin,warningAxis;
        int lastAge,liftSamples,flightSamples,damageEvents,firstDamageAge=-1,hitsAtCancellation;
        long lastTick=Long.MIN_VALUE,cancelledAt=-1;
        float rawFall,healthAtCancellation;
        double attributedDamage;
        boolean descended,landed,closed,completed,foreignDamage;
        Throwable failure;

        Fixture(GameTestHelper h,boolean ceiling){
            this.h=h;this.ceiling=ceiling;f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);
            Husk created=null;SansGasterController admitted=null;
            try{
                f.state().Level=100;f.state().prevLevel=100;f.state().Player=true;
                SansAuthorityQualificationFixture.qualifyAuthority(f.player);PowerProfiles.ensureAwakening(f.player);
                h.assertTrue(SansQualification.trueAuthority(f.player)&&SansQualification.newTranscendent(f.player),
                        "The actual Authority claim and native Transcendent control quote must be present");
                for(int x=1;x<31;x++)for(int z=1;z<31;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
                if(ceiling)for(int x=15;x<=17;x++)for(int z=15;z<=17;z++)h.setBlock(new BlockPos(x,5,z),Blocks.STONE);
                var at=h.absolutePos(new BlockPos(16,2,6));f.player.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
                f.player.setNoGravity(false);f.player.setOnGround(true);f.player.setYRot(0);f.player.setXRot(0);f.player.doTick();
                var patch=EpicFightCapabilities.getServerPlayerPatch(f.player);patch.toEpicFightMode(false);patch.setModelYRot(0,true);
                patch.setStamina(patch.getMaxStamina());
                net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
                f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
                created=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(16,2,16));
                created.setNoAi(false);created.setNoGravity(false);created.setOnGround(true);
                created.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
                created.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);created.setHealth(HEALTH);
                created.getAttribute(Attributes.ARMOR).setBaseValue(0);created.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
                created.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
                origin=created.position();previous=origin;ceilingY=h.absolutePos(new BlockPos(16,5,16)).getY();
                // Independent physical expectation: the ceiling's lower face,
                // actual starting body height and authored .02 contact margin.
                rise=ceiling?ceilingY-created.getBoundingBox().maxY-.02:2.4;
                h.assertTrue(!created.isBaby()&&rise>.5&&rise<=2.4,"The adult victim has a real, bounded lift clearance");
                boneBudget=3*PowerEngine.damage(f.player,12)*(1+SansPassiveRules.stage(f.player).magic())*.30/6;
                double before=HunterMana.current(f.player),price=Math.ceil(HunterMana.maximum(f.player)*.30);
                HunterAbilityRegistry.cast(f.player,PowerCatalog.get().abilities().get(ID).name());
                h.assertTrue(HunterMana.current(f.player)==before-price&&AbilityCooldowns.remainingTicks(f.player,"huntersgates",ID)==2400,
                        "The registered native cast makes one original payment and starts its actual cooldown");
                paid=before-price;
                var found=h.getLevel().getEntitiesOfClass(SansGasterController.class,f.player.getBoundingBox().inflate(8),
                        s->s.ownedBy(f.player)&&s.mode()==SansGasterController.Mode.FINAL);
                h.assertTrue(found.size()==1,"Exactly one paid captured-victim controller exists");admitted=found.getFirst();
                var retained=SansGasterController.class.getDeclaredField("retained");retained.setAccessible(true);
                execution=(FamilyExecution)retained.get(admitted); // Read-only source identity for custody assertions.
            }catch(ReflectiveOperationException failure){
                if(admitted!=null)admitted.discard();if(created!=null)created.discard();SansAuthorityQualificationFixture.releaseNativeClaim(f.player);f.close();
                throw new IllegalStateException(failure);
            }catch(RuntimeException|Error failure){
                if(admitted!=null)admitted.discard();if(created!=null)created.discard();SansAuthorityQualificationFixture.releaseNativeClaim(f.player);f.close();throw failure;
            }
            source=admitted;target=created;
            sourceObserver=event->{if(event.getEntity()==source&&!closed&&cancelledAt<0)guard(this::observeSource);};
            serverObserver=event->{if(!closed&&event.getServer()==h.getLevel().getServer())guard(this::observeReleasedPhysics);};
            fallObserver=event->{if(event.getEntity()==target)rawFall=Math.max(rawFall,event.getDistance());};
            damageObserver=event->{
                if(event.getEntity()!=target||event.getNewDamage()<=0)return;
                damageEvents++;if(firstDamageAge<0)firstDamageAge=source.controllerAge();
                if(event.getSource().getEntity()==f.player&&!source.isRemoved())attributedDamage+=event.getNewDamage();
                else foreignDamage=true;
            };
        }

        void start(){
            NeoForge.EVENT_BUS.addListener(EntityTickEvent.Post.class,sourceObserver);
            // Native control expiry runs at normal ServerTick.Post priority.
            // Observe its restoration after that handler, including ages13/48.
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,ServerTickEvent.Post.class,serverObserver);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGH,false,LivingFallEvent.class,fallObserver);
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,damageObserver);
            h.onEachTick(()->{
                // Event callbacks record outcomes. GameTest's own tick must
                // deliver completion so its batch listeners also run.
                if(completed){
                    if(failure instanceof RuntimeException error)throw error;
                    if(failure!=null)throw new IllegalStateException("Paid controller motion observation failed: "+failure,failure);
                    h.succeed();return;
                }
                if(!closed)guard(()->{
                    f.player.doTick();
                    if(cancelledAt>=0){
                        assertRetired();
                        if(h.getLevel().getGameTime()-cancelledAt>=8)finish();
                    }else h.assertTrue(!source.isRemoved(),"The paid source remains live throughout its observed native sequence");
                });
            });
        }

        void observeSource(){
            int age=source.controllerAge();long tick=h.getLevel().getGameTime();Vec3 now=target.position();
            h.assertTrue(age==lastAge+1&&(lastAge==0||tick==lastTick+1),"The controller is observed once per ordinary server tick");
            h.assertTrue(!target.isNoGravity()&&!target.noPhysics,"The native victim keeps gravity and collision enabled");
            h.assertTrue(source.ownedBy(f.player)&&execution.paidSource(),"Every observed movement belongs to the same live paid native source");
            if(age<=48){
                h.assertTrue(Math.abs(now.z-origin.z)<.001,"Authored movement stays on the original victim plane");
                h.assertTrue(now.distanceTo(previous)<=3.001,"Each real movement tick retains the three-block whole-body bound");
                h.assertTrue(PowerCombat.loadedClearance(h.getLevel(),target,target.getBoundingBox())==PowerCombat.LoadedClearance.CLEAR,
                        "The actual complete victim body remains clear of native collision shapes");
            }
            if(age<8)near(now,origin,"The opening commitment does not move or hold the victim early");
            if(age>=8&&age<=12){
                liftSamples++;near(now,origin.add(0,rise*(age-7)/5,0),"The paid controller performs each of five actual lift steps");
                h.assertTrue(PowerOperations.controlledBy(f.player,target,"interrupt",execution.lease())&&target.isNoAi(),
                        "Only the admitted native episode owns AI during its lift");
                if(ceiling)h.assertTrue(target.getBoundingBox().maxY<=ceilingY-.019,
                        "The whole lifted body keeps the authored clearance below the static ceiling");
            }
            if(age>12&&age<37){
                if(now.y<previous.y-.0001)descended=true;
                if(descended&&target.onGround()&&Math.abs(now.y-origin.y)<.001)landed=true;
            }
            if(age<=48)h.assertTrue(target.getHealth()==HEALTH&&damageEvents==0,
                    "Lift, natural landing, warning and travel add no early or fall damage");
            if(age==30){
                h.assertTrue(liftSamples==5&&descended&&landed&&rawFall>0&&Math.abs(now.y-origin.y)<.001,
                        "Native gravity produces a real descent and landing after the finite lift");
                h.assertTrue(!tracksFallAllowance(),"The real landing retires the source's finite fall allowance");
                if(ceiling)cancel();
            }
            if(!ceiling){
                if(age>=30&&age<=44)near(now,origin,"The released, grounded victim remains at the published warning start");
                if(age>=37&&age<=51){
                    var bones=source.visualNodes().stream().filter(n->n.kind()==PowerConstructEntity.BONE).toList();
                    h.assertTrue(bones.size()==1,"The first actual bone warning remains one finite native stage");
                    var bone=bones.getFirst();
                    if(age==37){
                        warningOrigin=bone.position();warningAxis=bone.direction();
                        h.assertTrue(bone.age()==0&&bone.charge()==12&&warningAxis.x>.999&&Math.abs(warningAxis.y)<.001&&Math.abs(warningAxis.z)<.001,
                                "The left command publishes its real twelve-tick, inward-facing bone warning");
                        h.assertTrue(SansJudgmentBones.touches(warningOrigin,warningAxis,target.getBoundingBox().move(-4.8,0,0))
                                        &&!SansJudgmentBones.touches(warningOrigin,warningAxis,target.getBoundingBox()),
                                "The fixed warning covers the 3/5 resistance-scaled destination, not an unresisted eight-block throw");
                    }
                    h.assertTrue(bone.position().equals(warningOrigin)&&bone.direction().equals(warningAxis),
                            "The published warning stays fixed through native travel and impact");
                }
                if(age>=45&&age<=47){
                    flightSamples++;near(now,origin.add(-1.6*(age-44),0,0),
                            "After the initial lift, shared native resistance permits exactly three leftward ticks at 1.6 blocks each");
                    h.assertTrue(PowerOperations.controlledBy(f.player,target,"interrupt",execution.lease())&&target.isNoAi(),
                            "The resisted throw owns exactly its admitted native movement episode");
                }
                if(age==48){
                    h.assertTrue(flightSamples==3,"All three admitted leftward steps occurred on ordinary ticks");
                    near(now,origin.add(-4.8,0,0),"The first left throw stops at 60 percent of its clear-space plan");
                }
                if(age==51){
                    h.assertTrue(firstDamageAge==49&&damageEvents==1&&!foreignDamage&&attributedDamage>0
                                    &&attributedDamage<=boneBudget+.05&&target.getHealth()<HEALTH,
                            "The real fixed bone applies one attributed native hit at impact, within its original stage share: "
                                    +firstDamageAge+" / "+damageEvents+" / "+attributedDamage+" / "+boneBudget);
                    // Native hurt/knockback is free to move the victim after49;
                    // this fixture never recenters it to manufacture later throws.
                    cancel();
                }
            }
            previous=now;lastAge=age;lastTick=tick;
        }

        void observeReleasedPhysics(){
            h.assertTrue(!target.isNoGravity()&&!target.noPhysics,"Native gravity and collision stay enabled after tick cleanup");
            if(source.controllerAge()<=48||cancelledAt>=0){
                boolean owned=PowerOperations.controlledBy(f.player,target,"interrupt",execution.lease());
                h.assertTrue(target.isNoAi()==owned,"Native tick cleanup restores AI outside the exact source-owned control interval");
            }
        }
        boolean tracksFallAllowance(){
            try{
                var tracked=SansJudgmentFalls.class.getDeclaredField("TRACKED");tracked.setAccessible(true);
                return ((Map<?,?>)tracked.get(null)).containsKey(target);
            }catch(ReflectiveOperationException error){throw new IllegalStateException(error);}
        }
        void near(Vec3 actual,Vec3 expected,String message){
            h.assertTrue(actual.distanceToSqr(expected)<.000001,message+": actual="+actual+", expected="+expected);
        }
        void cancel(){
            healthAtCancellation=target.getHealth();hitsAtCancellation=damageEvents;
            cancelledAt=h.getLevel().getGameTime();source.discard();assertRetired();
        }
        void assertRetired(){
            h.assertTrue(source.isRemoved()&&source.visualNodes().isEmpty()&&SansCastMotions.cue(f.player).isEmpty(),
                    "Retiring the exact paid source clears its controller, warning and caster cue");
            h.assertTrue(!PowerOperations.controlledBy(f.player,target,"interrupt",execution.lease())&&!target.isNoAi()
                            &&!target.isNoGravity()&&!target.noPhysics,
                    "Cleanup leaves native victim physics and AI free of source custody");
            h.assertTrue(target.getHealth()==healthAtCancellation&&damageEvents==hitsAtCancellation,
                    "Eight ordinary ticks after cancellation contain no delayed stage damage");
            h.assertTrue(HunterMana.current(f.player)==paid&&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ID),
                    "Movement and cleanup retain the one paid native cost and original cooldown");
        }
        void finish(){close();completed=true;}
        void guard(Runnable action){
            try{action.run();}catch(RuntimeException|Error error){
                failure=error;completed=true;
                try{close();}catch(RuntimeException|Error cleanup){error.addSuppressed(cleanup);}
            }
        }
        @Override public void close(){
            if(closed)return;closed=true;
            NeoForge.EVENT_BUS.unregister(sourceObserver);NeoForge.EVENT_BUS.unregister(serverObserver);
            NeoForge.EVENT_BUS.unregister(fallObserver);NeoForge.EVENT_BUS.unregister(damageObserver);
            source.discard();target.discard();PowerCombat.clear(f.player);
            SansAuthorityQualificationFixture.releaseNativeClaim(f.player);f.close();
        }
    }
}
