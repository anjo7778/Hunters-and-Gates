package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.entity.PowerFormationEntity;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.JudgmentAuthorityGameTests;
import com.huntersandgates.integration.NativeActionCastGate;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Positive later-effect qualification only after the actual native attunement/Partial/full Hall journey.
 * Opponent positions are controlled fixtures; payments, source clocks, movement, hits and expiry are native.
 * The earned owner's mana is never reassigned; the new traveller receives one initial pool. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class JudgmentAuthorityEffectsGameTests {
    @GameTest(template="formation_arena",batch=PvpBatchFixture.ENABLED_BATCH,setupTicks=4,timeoutTicks=18000)
    public static void genuinelyEarnedAuthorityOwnsPaidFiniteFieldsRoutesFinisherAndSelectedStance(GameTestHelper h){
        var scene=new Effects(h);scene.registration=PvpBatchFixture.observe(h,true,scene::close);
        // Install the sole effects driver before the journey starts. Its actual
        // earned handoff must not append scheduled work during a tick callback.
        h.onEachTick(()->{if(!scene.closed&&scene.owner!=null)scene.guard(scene::tick);});
        JudgmentAuthorityGameTests.earnThen(h,scene::start);
    }
    private static final class Effects implements AutoCloseable {
        final GameTestHelper h;ServerPlayer owner;Runnable journeyClose;TestHunters traveller;PvpBatchFixture.Registration registration;
        Husk target,resistant;SansGasterController finisher;PowerFormationEntity stance;PowerConstructEntity blaster;
        SansSpatialFieldController field;SansCorridorController corridor;ColossusBody body;
        boolean closed,watching,denialChecked,resistanceChecked,consentChecked,bodyStaged,bodyMoved,blasterCast,blasterLanded;
        int phase;long started,phaseStarted,firstFinalAt,blasterAt,bodyStageAt;Vec3 origin,entry,exit,bodyExit,bodyBefore;
        double finalSubmitted,finalBudget,initialSpeed,interruptedBefore;float targetBefore,interruptTargetBefore;
        final Consumer<LivingDamageEvent.Post> damage=e->{if(owner!=null&&e.getEntity()==target&&e.getSource().getEntity()==owner&&phase==1)finalSubmitted+=e.getOriginalDamage();};
        Effects(GameTestHelper h){this.h=h;}
        void start(ServerPlayer owner,Runnable cleanup){guard(()->{
            this.owner=owner;journeyClose=cleanup;started=phaseStarted=owner.level().getGameTime();origin=owner.position();
            h.assertTrue(SansQualification.trueAuthority(owner)&&!SansQualification.godQualified(owner),"This component qualification starts with the genuinely completed original chain");
            h.assertTrue(owner.serverLevel()==h.getLevel()&&h.getBounds().contains(origin),"The actual completed Hall returns its owner to this reserved native arena");
            // Match the one real return support's elevation across the bounded
            // fixture scene. Both corridor endpoints and the full native body
            // must pass production standability/collision checks on this floor.
            for(int x=3;x<=28;x++)for(int z=3;z<=28;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
            PowerProfiles.ensureAwakening(owner);
            for(String id:List.of("sans_absolute_dominion","sans_final_judgment","sans_infinite_corridor","sans_authority","gaster_blaster","sans_gaster_colossus"))
                NativeHunterAccess.learn(owner,PowerCatalog.get().abilities().get(id).name());
            SansAutomaticControls.configure(owner,0,false);SansAutomaticControls.configureBones(owner,false);
            SansBlasterProfiles.preferred(owner,SansBlasterProfiles.Profile.STANDARD);SansBlasterProfiles.extended(owner,false);
            traveller=TestHunters.opposing(h);traveller.observeNativePresences();traveller.acknowledgeNativeTeleports();PowerProfiles.assignForTest(traveller.player,PowerFamily.SANS);
            traveller.state().Level=traveller.state().prevLevel=100;traveller.state().Intelligence=100;PowerProfiles.ensureAwakening(traveller.player);
            NativeHunterAccess.learn(traveller.player,PowerCatalog.get().abilities().get("shortcut").name());
            traveller.state().Mana=HunterMana.maximum(traveller.player);traveller.state().MP=traveller.state().Mana;
            traveller.player.connection.teleport(origin.x+12,origin.y,origin.z,0,0);traveller.acknowledgeNativeTeleports();traveller.player.setNoGravity(true);
            target=enemy(origin.add(0,0,5));target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,damage);watching=true;
        });}
        void tick(){
            owner.doTick();owner.setOnGround(true);traveller.acknowledgeNativeKeepAlives();traveller.acknowledgeNativeTeleports();traveller.player.doTick();
            long now=owner.level().getGameTime(),age=now-phaseStarted;
            h.assertTrue(owner.isAlive()&&SansQualification.trueAuthority(owner),"The earned owner and exact native qualification remain live through phase "+phase);
            if(now-started>7500)throw new AssertionError("Native Authority effect qualification timed out in phase "+phase+"; mana="+HunterMana.current(owner));
            switch(phase){
                case 0->{
                    if(age<25||!ready(30))return;
                    var modifier=owner.getAttribute(Attributes.MAX_HEALTH).getModifier(ResourceLocation.fromNamespaceAndPath("huntersgates","sans_job_stage"));
                    var stamina=owner.getAttribute(yesman.epicfight.registry.entries.EpicFightAttributes.MAX_STAMINA).getModifier(ResourceLocation.fromNamespaceAndPath("huntersgates","sans_job_stage"));
                    h.assertTrue(modifier!=null&&modifier.amount()==.30&&stamina!=null&&stamina.amount()==.20
                            &&SansPassiveRules.stage(owner).mana()==.25&&SansPassiveRules.stage(owner).magic()==.20
                            &&SansBlasterProfiles.generalRange(owner)==256&&SansBlasterProfiles.variantRange(owner,SansBlasterProfiles.Profile.JUDGMENT)==384,
                            "Actual Absolute native modifiers replace the Sovereign stage; finite observed blaster ranges use the earned stage");
                    aim(target);paid(owner,"sans_final_judgment",30);firstFinalAt=now;
                    finisher=only(SansGasterController.class,s->s.ownedBy(owner)&&s.mode()==SansGasterController.Mode.FINAL);
                    h.assertTrue(finisher.fundedActive()&&finisher.renderAdmitted()&&finisher.mode().nodes==12,
                            "One actual paid Finisher controller owns the twelve-node allocation");next();
                }
                case 1->{
                    if(finisher.controllerAge()>1&&finalBudget==0){
                        var allocation=(FamilyExecution.Exposure)read(finisher,"packageExposure");
                        h.assertTrue(allocation!=null,"The exact paid source claims one native entry exposure");finalBudget=allocation.nativeBudget()*(1+SansPassiveRules.stage(owner).magic());
                    }
                    h.assertTrue(finisher.visualNodes().size()<=12,"Rendered logical nodes remain within the original twelve-node reservation");
                    if(!finisher.isRemoved())return;
                    h.assertTrue(age>=240&&finalSubmitted>0&&finalSubmitted<=finalBudget+.1&&AbilityCooldowns.isOnCooldown(owner,"huntersgates","sans_final_judgment"),
                            "Actual finisher hits share one finite exposure and naturally expire with the native clock retained: submitted="+finalSubmitted+", budget="+finalBudget);next();
                }
                case 2->{
                    if(!ready(18)||HunterMana.current(owner)<Math.ceil(HunterMana.maximum(owner)*.18)+
                            SansBlasterProfiles.weightedPrice(HunterMana.cost(owner,PowerAbilities.byId("gaster_blaster").cost()),1.60))return;
                    target.discard();target=enemy(origin.add(0,0,5));target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                    h.assertTrue(SansSustainedProfiles.select(owner,SansSustainedProfiles.Mode.AUTHORITY,true),"The genuinely earned selected stance is available");
                    targetBefore=target.getHealth();paid(owner,"sans_authority",18);
                    stance=only(PowerFormationEntity.class,s->s.ownedBy(owner)&&s.refinementMode()==SansSustainedProfiles.Mode.AUTHORITY);
                    h.assertTrue(stance.fundedActive()&&stance.nodeCount()==4&&AbilityCooldowns.remainingTicks(owner,"huntersgates","sans_authority")>=1800,
                            "The selected original root admits four presentation nodes, eighteen-percent payment and its real ninety-second clock");next();
                }
                case 3->{
                    if(age<20){h.assertTrue(target.getHealth()==targetBefore,"Selected Authority creates no autonomous free offense");return;}
                    if(!blasterCast){
                        if(NativeActionCastGate.reason(owner)!=null)return;
                        h.assertTrue(SansCombatStates.authority(owner)&&SansBlasterProfiles.preferred(owner,SansBlasterProfiles.Profile.JUDGMENT)
                                &&SansBlasterProfiles.extended(owner,true),"The exact paid stance and separately selected Judgment profile are live");
                        aim(target);int price=SansBlasterProfiles.weightedPrice(HunterMana.cost(owner,PowerAbilities.byId("gaster_blaster").cost()),1.60);
                        paidExact(owner,"gaster_blaster",price);blasterAt=now;blasterCast=true;
                        blaster=only(PowerConstructEntity.class,s->s.ownedBy(owner)&&s.sourceAbility().equals("gaster_blaster"));
                        h.assertTrue(blaster.blasterProfile()==SansBlasterProfiles.Profile.JUDGMENT&&blaster.visualChargeTicks()==29,
                                "The immutable paid Judgment blaster uses the actual profile and longer native tell");
                    }
                    if(blasterCast&&!blasterLanded&&now-blasterAt>=40){
                        h.assertTrue(target.getHealth()<targetBefore&&blaster.isRemoved(),"The charged actual Judgment ray damages its hostile, then retires");blasterLanded=true;
                    }
                    if(!stance.isRemoved())return;
                    h.assertTrue(age>=400&&blasterLanded&&!SansCombatStates.authority(owner)
                            &&AbilityCooldowns.isOnCooldown(owner,"huntersgates","sans_authority"),"The original four-hundred-tick stance naturally ends without resetting its native clock");
                    SansSustainedProfiles.select(owner,SansSustainedProfiles.Mode.AUTHORITY,false);SansBlasterProfiles.preferred(owner,SansBlasterProfiles.Profile.STANDARD);
                    SansBlasterProfiles.extended(owner,false);target.discard();next();
                }
                case 4->{
                    if(!ready(30))return;
                    traveller.player.setPos(origin.add(0,0,4));traveller.player.setYRot(0);traveller.player.setXRot(0);
                    h.assertTrue(NativeHunterAccess.isValidTarget(owner,traveller.player),"The native PvP policy and actual login grace admit this hostile traveller");
                    resistant=enemy(origin.add(2,0,4));resistant.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                    initialSpeed=traveller.player.getAttributeValue(Attributes.MOVEMENT_SPEED);aim(traveller.player);paid(owner,"sans_absolute_dominion",30);
                    field=only(SansSpatialFieldController.class,s->s.ownedBy(owner)&&s.mode()==SansSpatialFieldController.Mode.ABSOLUTE);
                    h.assertTrue(!field.active(),"The actual paid Absolute Dominion retains its whole charge");next();
                }
                case 5->{
                    if(field.controllerAge()<20){h.assertTrue(!field.active(),"No active interdiction before the complete native charge");return;}
                    if(!denialChecked&&field.controllerAge()>=30){
                        h.assertTrue(field.active()&&traveller.player.getAttributeValue(Attributes.MOVEMENT_SPEED)<initialSpeed
                                &&resistant.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(ResourceLocation.fromNamespaceAndPath("huntersgates","sans_spatial_field_slow"))==null,
                                "The active field really slows a hostile; full native resistance remains unaffected");
                        var before=traveller.player.position();double mana=HunterMana.current(traveller.player);
                        HunterAbilityRegistry.cast(traveller.player,PowerAbilities.byId("shortcut").name());
                        h.assertTrue(traveller.player.position().equals(before)&&HunterMana.current(traveller.player)==mana
                                &&!AbilityCooldowns.isOnCooldown(traveller.player,"huntersgates","shortcut"),"Actual hostile ability departure is refused before payment or cooldown");denialChecked=true;
                    }
                    if(denialChecked&&!resistanceChecked&&field.controllerAge()>=42){
                        traveller.player.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                        var before=traveller.player.position();double mana=HunterMana.current(traveller.player);
                        HunterAbilityRegistry.cast(traveller.player,PowerAbilities.byId("shortcut").name());
                        h.assertTrue(!traveller.player.position().equals(before)&&HunterMana.current(traveller.player)<mana
                                &&AbilityCooldowns.isOnCooldown(traveller.player,"huntersgates","shortcut"),"Full native resistance permits the original paid teleport through the field");resistanceChecked=true;
                        traveller.player.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
                    }
                    if(!field.isRemoved())return;
                    h.assertTrue(age>=220&&denialChecked&&resistanceChecked
                            &&traveller.player.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(ResourceLocation.fromNamespaceAndPath("huntersgates","sans_spatial_field_slow"))==null,
                            "Natural source expiry removes the exact slow and interdiction, preserving the original teleport path");
                    resistant.discard();next();
                }
                case 6->{
                    if(!ready(32)||AbilityCooldowns.isOnCooldown(owner,"huntersgates","sans_gaster_colossus"))return;
                    owner.setPos(origin);owner.setYRot(0);owner.setXRot(0);entry=origin;exit=origin.add(8,0,0);
                    h.assertTrue(SansCorridorController.select(owner,0,true),"First actual observed loaded endpoint is selected");
                    owner.setPos(exit);h.assertTrue(SansCorridorController.select(owner,1,true)&&!SansCorridorController.select(owner,2,true),
                            "Second observed endpoint completes one pair; a second pair remains God-gated");owner.setPos(entry);
                    paid(owner,"sans_infinite_corridor",10);corridor=only(SansCorridorController.class,s->s.ownedBy(owner));
                    traveller.state().party=owner.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow().party="authority_route_test";
                    traveller.player.setPos(entry);SansCorridorController.consent(traveller.player,false);next();
                }
                case 7->{
                    if(corridor.controllerAge()<2)return;
                    h.assertTrue(corridor.visualEndpoints().size()==2&&corridor.visualRemaining()<=400,"The real paid route publishes exactly two finite original endpoints");
                    if(!consentChecked){
                        var before=traveller.player.position();h.assertTrue(!SansCorridorController.useClosest(traveller.player)&&traveller.player.position().equals(before),
                                "An actual native party ally without consent is not transported");SansCorridorController.consent(traveller.player,true);
                        h.assertTrue(SansCorridorController.useClosest(traveller.player)&&traveller.player.position().distanceToSqr(exit)<4,
                                "Explicit ally consent permits real native connection teleport through the owned pair");
                        // Finish the actual route ACK before staging the ally
                        // elsewhere. A pending arrival must not put them back
                        // inside the later Colossus destination on the next tick.
                        traveller.acknowledgeNativeTeleports();
                        traveller.player.connection.teleport(origin.x+14,origin.y,origin.z,0,0);traveller.acknowledgeNativeTeleports();consentChecked=true;
                        paid(owner,"sans_gaster_colossus",18);return;
                    }
                    var bodies=owner.serverLevel().getEntitiesOfClass(ColossusBody.class,owner.getBoundingBox().inflate(40),b->b.getPersistentData().getString("huntersgates_summoner").equals(owner.getUUID().toString()));
                    if(bodies.isEmpty())return;body=bodies.getFirst();if(body.visualFrame().getString("phase").equals("assemble"))return;
                    if(!bodyStaged){command("huntercolossus repair false");command("huntercolossus beam disabled");command("huntercolossus hold");
                        var entrance=corridor.visualEndpoints().getFirst();var destination=corridor.visualEndpoints().get(1);
                        bodyExit=SansCorridorGeometry.exitPoint(entrance.feet().add(0,body.getBbHeight()/2,0),entrance,destination)
                                .add(destination.normal().scale(body.getBbWidth()/2+.15)).add(0,-body.getBbHeight()/2,0);
                        owner.setPos(entry.add(-4,0,0));body.setPos(entrance.feet().add(entrance.normal().scale(1.8)));
                        h.assertTrue(PowerTargets.standable(body,bodyExit)&&owner.serverLevel().getEntitiesOfClass(LivingEntity.class,
                                        ColossusBody.boundsAt(bodyExit),e->e.isAlive()&&e!=body).isEmpty(),
                                "The actual complete Colossus arrival volume is supported and clear after the ally's acknowledged departure");
                        bodyStaged=true;bodyStageAt=now;return;}
                    if(!bodyMoved&&now>bodyStageAt+1){
                        var entrance=corridor.visualEndpoints().getFirst();bodyBefore=body.position();
                        body.move(MoverType.SELF,entrance.normal().scale(-2.2));var actual=body.position().subtract(bodyBefore);
                        h.assertTrue(actual.lengthSqr()>0&&SansCorridorGeometry.crossing(entrance,bodyBefore.add(0,body.getBbHeight()/2,0),
                                        actual.normalize(),actual.length(),body.getBbWidth()/2)>=0,
                                "The actual native body movement crosses the live aperture with its complete physical radius: "+bodyBefore+" -> "+body.position());
                        bodyMoved=true;bodyStageAt=now;return;}
                    if(!bodyMoved||now<=bodyStageAt+2)return;
                    h.assertTrue(body.position().distanceToSqr(bodyExit)<.01,
                            "The actual owned funded unmounted Colossus body reached its exact native exit; actual="+body.position()+"; expected="+bodyExit
                                    +"; before="+bodyBefore+"; owner="+owner.position()+"; ally="+traveller.player.position()
                                    +"; route removed/funded/leased="+corridor.isRemoved()+"/"+corridor.fundedActive()+"/"+corridor.leaseValid());
                    PowerCombat.clear(owner);
                    h.assertTrue(corridor.isRemoved()&&body.isRemoved()&&!SansCorridorController.useClosest(traveller.player),
                            "Exact source cleanup retires both the corridor and its owned body; no stale route remains");
                    target=enemy(origin.add(0,0,5));target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);next();
                }
                case 8->{
                    if(AbilityCooldowns.isOnCooldown(owner,"huntersgates","sans_final_judgment")||!ready(30))return;
                    h.assertTrue(now-firstFinalAt>=2400,"A second finisher waits the original native cooldown without clearing it");
                    owner.setPos(origin);aim(target);interruptedBefore=HunterMana.current(owner);interruptTargetBefore=target.getHealth();paid(owner,"sans_final_judgment",30);
                    finisher=only(SansGasterController.class,s->s.ownedBy(owner)&&s.mode()==SansGasterController.Mode.FINAL);next();
                }
                case 9->{
                    if(age==4)owner.move(MoverType.SELF,new Vec3(.8,0,0));
                    if(age<8)return;
                    h.assertTrue(finisher.isRemoved()&&target.getHealth()==interruptTargetBefore&&HunterMana.current(owner)<interruptedBefore
                            &&AbilityCooldowns.isOnCooldown(owner,"huntersgates","sans_final_judgment"),
                            "Real movement interrupts the paid sixteen-tick commitment before offense, with no native cooldown reset or payment refund");
                    close();h.succeed();
                }
                default->throw new AssertionError("Unexpected Authority effect phase");
            }
        }
        boolean ready(double percent){return NativeActionCastGate.reason(owner)==null&&HunterMana.current(owner)>=Math.ceil(HunterMana.maximum(owner)*percent/100);}
        void next(){phase++;phaseStarted=owner.level().getGameTime();}
        Husk enemy(Vec3 at){var mob=EntityType.HUSK.create(owner.serverLevel());if(mob==null)throw new AssertionError("No native hostile");mob.setPos(at);mob.setNoAi(true);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);mob.setHealth(mob.getMaxHealth());h.assertTrue(owner.serverLevel().addFreshEntity(mob),"Actual hostile fixture admitted");return mob;}
        void aim(LivingEntity target){owner.lookAt(EntityAnchorArgument.Anchor.EYES,target.getEyePosition());owner.setYHeadRot(owner.getYRot());}
        void paid(ServerPlayer actor,String id,int percent){paidExact(actor,id,(int)Math.ceil(HunterMana.maximum(actor)*percent/100.0));}
        void paidExact(ServerPlayer actor,String id,int expected){
            var receipts=new ArrayList<NativeCastCommits.Receipt>();double before=HunterMana.current(actor);
            try(var watch=NativeCastCommits.observe(actor,1,receipts::add).orElseThrow()){HunterAbilityRegistry.cast(actor,PowerAbilities.byId(id).name());}
            h.assertTrue(receipts.size()==1&&receipts.getFirst().paidAmount()==expected&&HunterMana.current(actor)==before-expected
                    &&AbilityCooldowns.isOnCooldown(actor,"huntersgates",id),"One actual native commit, exact original payment and cooldown for "+id+"; expected="+expected+", actual="+(before-HunterMana.current(actor)));
        }
        <T extends net.minecraft.world.entity.Entity>T only(Class<T> type,java.util.function.Predicate<T> predicate){var sources=owner.serverLevel().getEntitiesOfClass(type,owner.getBoundingBox().inflate(48),predicate);
            h.assertTrue(sources.size()==1,"One exact live source "+type.getSimpleName()+", found="+sources.size());return sources.getFirst();}
        Object read(Object object,String field){try{var f=object.getClass().getDeclaredField(field);f.setAccessible(true);return f.get(object);}catch(ReflectiveOperationException unavailable){throw new AssertionError(unavailable);}}
        void command(String text){try{h.assertTrue(owner.server.getCommands().getDispatcher().execute(text,owner.createCommandSourceStack().withPermission(0))==1,"Actual owner input "+text);}
            catch(com.mojang.brigadier.exceptions.CommandSyntaxException invalid){throw new IllegalStateException(invalid);}}
        void guard(Runnable action){try{action.run();}catch(RuntimeException|Error failure){int failed=phase;
            try{close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}
            var reported=new GameTestAssertException(failure.getMessage()+"; earned Authority effect phase="+failed);reported.initCause(failure);throw reported;}}
        @Override public void close(){if(closed)return;closed=true;try{
            if(watching)NeoForge.EVENT_BUS.unregister(damage);if(target!=null)target.discard();if(resistant!=null)resistant.discard();
            if(owner!=null)PowerCombat.clear(owner);if(traveller!=null){PowerCombat.clear(traveller.player);traveller.close();}if(journeyClose!=null)journeyClose.run();
        }finally{if(registration!=null)registration.close();}}
    }
}
