package com.huntersandgates.test;

import com.google.gson.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.entity.HunterEntity;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class FamilySafetyGameTests {
    private static final List<TestHunters> PLAYERS=new ArrayList<>();
    private static boolean cleanupRegistered;
    private static PowerCatalog.Step spec(PowerCatalog.Operator type,Object... pairs){
        Map<String,JsonElement> values=new HashMap<>();for(int i=0;i<pairs.length;i+=2)values.put((String)pairs[i],pairs[i+1] instanceof Number n?new JsonPrimitive(n):new JsonPrimitive(pairs[i+1].toString()));return new PowerCatalog.Step(type,Map.copyOf(values));
    }
    private static LivingEntity actor(GameTestHelper h){
        if(!cleanupRegistered){net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.server.ServerStoppedEvent.class,e->{PLAYERS.forEach(TestHunters::close);PLAYERS.clear();});cleanupRegistered=true;}
        var fixture=TestHunters.awakened(h);PLAYERS.add(fixture);var actor=fixture.player;
        h.assertTrue(com.huntersandgates.classes.HunterClassAccess.role(actor).orElseThrow()==com.huntersandgates.classes.HunterRole.FIGHTER,
                "Anonymous server-helper safety uses its actual native Fighter without independent acquisition");
        var pos=h.absolutePos(new BlockPos(3,2,2));actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);actor.setNoGravity(true);h.getLevel().addNewPlayer(actor);
        for(int i=0;i<61;i++)actor.tick();actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);actor.setHealth(20);return actor;
    }
    /** Complete cleanup also runs after a failed assertion or an asynchronous timeout. */
    private static void afterTest(GameTestHelper helper,Runnable cleanup) {
        helper.testInfo.addListener(new GameTestListener() {
            private boolean closed;
            private void close(){if(!closed){closed=true;cleanup.run();}}
            @Override public void testStructureLoaded(GameTestInfo test) {}
            @Override public void testPassed(GameTestInfo test,GameTestRunner runner){close();}
            @Override public void testFailed(GameTestInfo test,GameTestRunner runner){close();}
            @Override public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){close();}
        });
    }
    private static HunterEntity npcActor(GameTestHelper h) {
        var type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse("sololeveling:hunter"));
        var actor=(HunterEntity)type.create(h.getLevel());
        afterTest(h,()->{PowerCombat.clear(actor);actor.discard();});
        var pos=h.absolutePos(new BlockPos(3,2,2));
        actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        actor.setNoAi(true);actor.setNoGravity(true);
        actor.getEntityData().set(HunterEntity.DATA_HunterClass,"Tanker");
        actor.getPersistentData().putString("huntersgates_family_v1","vector_manipulation");
        NpcPowerProfiles.ensure(actor);h.getLevel().addFreshEntity(actor);
        actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);actor.setHealth(20);
        return actor;
    }
    // Synthetic durations/limits belong to the trusted server-side player helper
    // API. Separate tests below verify that NPCs cannot use that generic path.
    private static TestHunters helperActor(GameTestHelper h) {
        var fixture=TestHunters.awakened(h);
        var actor=fixture.player;
        afterTest(h,()->{try{PowerCombat.clear(actor);}finally{fixture.close();}});
        var pos=h.absolutePos(new BlockPos(3,2,2));
        actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        actor.setNoGravity(true);h.getLevel().addNewPlayer(actor);
        // Expire vanilla's actual spawn grace; never grant creative/invulnerable abilities.
        for(int i=0;i<61;i++)actor.tick();
        h.assertTrue(com.huntersandgates.classes.HunterClassAccess.role(actor).orElseThrow()==com.huntersandgates.classes.HunterRole.FIGHTER,
                "Anonymous server-helper safety uses its actual native Fighter without independent acquisition");
        actor.removeAllEffects();actor.setAbsorptionAmount(0);actor.clearFire();
        actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);actor.setHealth(20);
        actor.invulnerableTime=0;actor.setDeltaMovement(Vec3.ZERO);
        actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        return fixture;
    }
    private static net.minecraft.world.entity.monster.Husk controlTarget(GameTestHelper h,BlockPos pos) {
        var target=h.spawnWithNoFreeWill(EntityType.HUSK,pos);
        target.setNoGravity(true);target.setNoAi(false);
        // Preserve a real NoAI=false baseline without unrelated attacks or wandering
        // obscuring restoration of the target's movement/AI state.
        target.goalSelector.removeAllGoals(goal->true);
        target.targetSelector.removeAllGoals(goal->true);
        afterTest(h,target::discard);
        return target;
    }
    @GameTest(template="empty")
    public static void anonymousPlayerHitKeepsNativeDamageWithoutSansRefinement(GameTestHelper h) {
        var fixture=helperActor(h);var owner=fixture.player;
        var target=controlTarget(h,new BlockPos(3,2,5));
        var step=spec(PowerCatalog.Operator.PROJECTILE,"damage",4,"range",12);
        h.assertTrue(PowerCombat.abilityForStep(owner,step)==null&&NativeHunterAccess.isValidTarget(owner,target),
                "The trusted player helper supplies a native-valid target and an anonymous step");
        target.setHealth(1);
        h.assertTrue(PowerTargets.hit(owner,target,4,step),"The original anonymous helper still applies real native damage");
        h.assertTrue(!target.isAlive(),"An unrelated hit does not inherit Karma's one-health floor");
        h.assertTrue(com.huntersandgates.families.sans.SansSoulRefinements.stacks(target)==0,
                "An anonymous hit cannot earn a canonical Soul Shatter outcome");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=50)
    public static void finalArtifactsProtectNativeHealthAndRequireLiveSummonOwnership(GameTestHelper h){
        var fixture=helperActor(h);var player=fixture.player;
        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
        var anchor=com.huntersandgates.equipment.CatalogArtifactContent.find("soul_anchor").orElseThrow();
        player.setItemInHand(hand,new net.minecraft.world.item.ItemStack(anchor.item()));
        anchor.item().use(h.getLevel(),player,hand);
        h.assertTrue(com.huntersandgates.equipment.SoulAnchorWard.armed(player)
            &&anchor.remaining(player.getMainHandItem())==1,"A real finite charge arms the Soul Anchor");
        player.hurt(player.damageSources().generic(),2);
        h.assertTrue(com.huntersandgates.equipment.SoulAnchorWard.armed(player)&&player.isAlive(),
            "Nonlethal native health damage preserves the paid ward");
        player.invulnerableTime=0;player.hurt(player.damageSources().generic(),10000);
        h.assertTrue(player.isAlive()&&Math.abs(player.getHealth()-1)<.001
            &&!com.huntersandgates.equipment.SoulAnchorWard.armed(player),
            "Real lethal native damage spends the one ward before death");
        player.setHealth(player.getMaxHealth());
        var crown=com.huntersandgates.equipment.CatalogArtifactContent.find("monarchs_crown").orElseThrow();
        player.setItemInHand(hand,new net.minecraft.world.item.ItemStack(crown.item()));
        crown.item().use(h.getLevel(),player,hand);
        h.assertTrue(crown.remaining(player.getMainHandItem())==3,"No owned live summons means no charge spent");
        var pos=h.absolutePos(new BlockPos(3,2,2));player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);player.setYRot(0);player.setXRot(0);
        h.assertTrue(PowerRuntime.activate(player,"crown_test_summon",spec(PowerCatalog.Operator.SUMMON,
            "entity","minecraft:skeleton","count",1,"duration_ticks",100)),"Actual native-runtime summon allocated");
        var summon=PowerRuntime.liveOwnedSummons(player).getFirst();
        summon.setHealth(Math.max(1,summon.getMaxHealth()-10));float before=summon.getHealth();
        crown.item().use(h.getLevel(),player,hand);
        h.assertTrue(Math.abs(summon.getHealth()-Math.min(summon.getMaxHealth(),before+8))<.001
            &&crown.remaining(player.getMainHandItem())==2,"Paid crown restores only real live owned summon health");
        PowerRuntime.clear(player);
        h.assertTrue(PowerRuntime.liveOwnedSummons(player).isEmpty()&&summon.isRemoved(),
            "Crown does not prolong the original source lease or preserve a revoked summon");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=50)
    public static void nullstoneOnlyDispelsReviewedTemporaryHostileBuffs(GameTestHelper h){
        var fixture=helperActor(h);var player=fixture.player;
        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
        var relic=com.huntersandgates.equipment.CatalogArtifactContent.find("nullstone_relic").orElseThrow();
        var foe=controlTarget(h,new BlockPos(3,2,5));player.setYRot(0);player.setXRot(0);
        player.setItemInHand(hand,new net.minecraft.world.item.ItemStack(relic.item()));
        relic.item().use(h.getLevel(),player,hand);
        h.assertTrue(relic.remaining(player.getMainHandItem())==3,"No reviewed buff means no payment");
        var effects=net.minecraft.world.effect.MobEffects.DAMAGE_BOOST;
        var speed=net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED;
        var resistance=net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE;
        foe.addEffect(new net.minecraft.world.effect.MobEffectInstance(effects,100,0));
        foe.addEffect(new net.minecraft.world.effect.MobEffectInstance(speed,80,0));
        foe.addEffect(new net.minecraft.world.effect.MobEffectInstance(resistance,2000,0));
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(effects,100,0));
        relic.item().use(h.getLevel(),player,hand);
        h.assertTrue(!foe.hasEffect(effects)&&!foe.hasEffect(speed)&&foe.hasEffect(resistance)
            &&player.hasEffect(effects)&&relic.remaining(player.getMainHandItem())==2,
            "Only two reviewed temporary enemy buffs removed; long effect and owner preserved");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=50)
    public static void bindingAndStasisRestoreRealMovementAndAi(GameTestHelper h) {
        var fixture=helperActor(h);var owner=fixture.player;
        var target=controlTarget(h,new BlockPos(3,2,5));
        double base=target.getAttributeValue(Attributes.MOVEMENT_SPEED);
        h.assertTrue(base>0&&NativeHunterAccess.isValidTarget(owner,target),"Fixture has native-valid movable target");
        PowerOperations.applyControl(owner,target,"root",10);
        h.assertTrue(target.getAttributeValue(Attributes.MOVEMENT_SPEED)==0,"Root binds the actual movement attribute");
        h.runAfterDelay(12,()->{
            h.assertTrue(target.getAttributeValue(Attributes.MOVEMENT_SPEED)==base,"Expired root restores native movement");
            PowerOperations.applyControl(owner,target,"stasis",10);
            h.assertTrue(target.isNoAi(),"Stasis suspends native AI");
        });
        h.runAfterDelay(25,()->{
            h.assertTrue(!target.isNoAi()&&target.getAttributeValue(Attributes.MOVEMENT_SPEED)==base,
                    "Expired stasis restores both original AI and movement");
            h.succeed();
        });
    }
    @GameTest(template="empty")
    public static void savedStasisCannotLeavePermanentNoAi(GameTestHelper h) {
        var fixture=helperActor(h);var owner=fixture.player;
        var target=controlTarget(h,new BlockPos(3,2,5));
        PowerOperations.applyControl(owner,target,"stasis",100);
        var loaded=EntityType.HUSK.create(h.getLevel());afterTest(h,loaded::discard);
        loaded.load(target.saveWithoutId(new CompoundTag()));
        h.assertTrue(loaded.isNoAi(),"Fixture retains the actual saved NoAI state");
        PowerOperations.joined(new EntityJoinLevelEvent(loaded,h.getLevel(),true));
        h.assertTrue(!loaded.isNoAi(),"Disk load recovers original AI before joining");
        PowerRuntime.clear(owner);
        h.assertTrue(!target.isNoAi(),"Explicit cleanup also restores the original live target");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=70)
    public static void temporalFieldBindsMultipleTargetsAndRestoresThem(GameTestHelper h) {
        var fixture=helperActor(h);var owner=fixture.player;
        var a=controlTarget(h,new BlockPos(3,2,4));var b=controlTarget(h,new BlockPos(4,2,4));
        h.assertTrue(PowerRuntime.activate(owner,"temporal_field",spec(PowerCatalog.Operator.DOMAIN,
                "mode","stasis","radius",6,"damage",0,"pulse_ticks",10,"duration_ticks",20,"target_limit",2)),
                "Temporal field must actually allocate");
        h.runAfterDelay(12,()->h.assertTrue(a.isNoAi()&&b.isNoAi()
                &&a.getAttributeValue(Attributes.MOVEMENT_SPEED)==0&&b.getAttributeValue(Attributes.MOVEMENT_SPEED)==0,
                "The real field freezes multiple native targets"));
        h.runAfterDelay(45,()->{
            h.assertTrue(!a.isNoAi()&&!b.isNoAi()&&a.getAttributeValue(Attributes.MOVEMENT_SPEED)>0
                    &&b.getAttributeValue(Attributes.MOVEMENT_SPEED)>0,"Expired field restores both native targets");
            h.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=30)
    public static void reversalReflectsAnActualHostileArrow(GameTestHelper h) {
        var fixture=helperActor(h);var owner=fixture.player;
        var enemy=controlTarget(h,new BlockPos(3,2,6));
        h.assertTrue(PowerOperations.reactive(owner,"arrow_reversal",spec(PowerCatalog.Operator.AUTOMATIC_DEFENSE,
                "mode","reflect_projectiles","duration_ticks",20)),"Reversal allocates its live reaction");
        Arrow arrow=EntityType.ARROW.create(h.getLevel());afterTest(h,arrow::discard);
        arrow.setOwner(enemy);arrow.setNoGravity(true);arrow.setPos(owner.getEyePosition().add(0,0,2.8));
        arrow.setDeltaMovement(0,0,-.3);h.getLevel().addFreshEntity(arrow);
        h.runAfterDelay(5,()->{
            h.assertTrue(arrow.getOwner()==owner&&arrow.getDeltaMovement().z>0,"Real arrow owner and velocity must reverse");
            h.succeed();
        });
    }
    @GameTest(template="empty")
    public static void infinityStopsProjectileDamageButAllowsMelee(GameTestHelper h) {
        var fixture=helperActor(h);var owner=fixture.player;
        var enemy=controlTarget(h,new BlockPos(3,2,6));
        Arrow arrow=EntityType.ARROW.create(h.getLevel());afterTest(h,arrow::discard);arrow.setOwner(enemy);
        float health=owner.getHealth();
        h.assertTrue(owner.hurt(owner.damageSources().arrow(arrow,enemy),8)&&owner.getHealth()<health,
                "The real survival player takes an unprotected projectile hit after native spawn grace");
        owner.setHealth(health);owner.invulnerableTime=0;owner.setDeltaMovement(Vec3.ZERO);
        h.assertTrue(PowerOperations.reactive(owner,"infinity",spec(PowerCatalog.Operator.AUTOMATIC_DEFENSE,
                "mode","infinity","duration_ticks",20)),"Infinity allocates its live reaction");
        owner.hurt(owner.damageSources().arrow(arrow,enemy),8);
        h.assertTrue(owner.getHealth()==health,"Infinity cancels the same real projectile damage event");
        owner.invulnerableTime=0;owner.hurt(owner.damageSources().mobAttack(enemy),8);
        h.assertTrue(owner.getHealth()<health,"Infinity still permits actual melee damage");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void phoenixRebirthIsSingleUse(GameTestHelper h) {
        var fixture=helperActor(h);var owner=fixture.player;
        h.assertTrue(PowerOperations.execute(owner,"rebirth",spec(PowerCatalog.Operator.REVIVE,
                "duration_ticks",100,"heal",8)),"Rebirth allocates its single-use covenant");
        owner.hurt(owner.damageSources().genericKill(),10000);
        h.assertTrue(owner.isAlive()&&owner.getHealth()==8,"First real lethal hit triggers rebirth");
        owner.invulnerableTime=0;owner.hurt(owner.damageSources().genericKill(),10000);
        h.assertTrue(!owner.isAlive(),"The same covenant cannot repeatedly resurrect");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void phaseExpiryEscapesWallAndRestoresCollision(GameTestHelper h) {
        h.setBlock(new BlockPos(3,1,2),Blocks.STONE);
        var fixture=helperActor(h);var owner=fixture.player;Vec3 safe=owner.position();
        owner.setNoGravity(false);
        h.setBlock(new BlockPos(4,2,2),Blocks.STONE);h.setBlock(new BlockPos(4,3,2),Blocks.STONE);
        h.assertTrue(!owner.noPhysics&&PowerTargets.standable(owner,safe),"Fixture starts collidable on actual support");
        h.assertTrue(PowerOperations.execute(owner,"phase",spec(PowerCatalog.Operator.PHASE,"duration_ticks",10))
                &&owner.noPhysics&&owner.isNoGravity(),"Phase temporarily changes collision and gravity");
        owner.move(MoverType.SELF,new Vec3(1,0,0));
        h.assertTrue(owner.position().distanceToSqr(safe.add(1,0,0))<.01,
                "The real phased player moves through the solid wall");
        h.runAfterDelay(15,()->{
            h.assertTrue(!owner.noPhysics&&!owner.isNoGravity()&&owner.position().distanceToSqr(safe)<.01,
                    "Expiry restores collision/gravity and returns from solid blocks to the last safe position");
            h.succeed();
        });
    }
    @GameTest(template="empty")
    public static void sharedEffectBudgetRejectsPortalBeforeMoving(GameTestHelper h) {
        var fixture=helperActor(h);var owner=fixture.player;
        for(int i=0;i<3;i++)h.assertTrue(PowerRuntime.activate(owner,"ward_"+i,
                spec(PowerCatalog.Operator.BARRIER,"duration_ticks",100)),"Ward fits shared budget");
        h.assertTrue(PowerOperations.reactive(owner,"reactive",spec(PowerCatalog.Operator.AUTOMATIC_DEFENSE,
                "mode","chance","duration_ticks",100)),"Fourth state fits");
        Vec3 start=owner.position();
        h.assertTrue(!PowerOperations.execute(owner,"portal_over_budget",spec(PowerCatalog.Operator.PORTAL,
                "range",5,"duration_ticks",100))&&start.equals(owner.position()),"Rejected portal cannot move the actor for free");
        PowerRuntime.clear(owner);
        h.assertTrue(PowerRuntime.activeCount(owner)+PowerOperations.activeCount(owner)==0,"Cleanup clears both state stores");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void npcOperationHelpersRejectFabricatedForeignAndAuthoritySteps(GameTestHelper h) {
        var actor=npcActor(h);var target=controlTarget(h,new BlockPos(3,2,5));actor.setTarget(target);
        h.assertTrue(NativeHunterAccess.isValidTarget(actor,target),"Rejection fixture has an actual native-valid target");
        var ability=PowerCatalog.get().abilities().get("vector_manipulation_1");var original=ability.steps().getFirst();
        var clone=new PowerCatalog.Step(original.type(),original.parameters());
        var foreign=PowerCatalog.get().abilities().get("limitless_1");
        var authority=PowerCatalog.get().abilities().get("vector_manipulation_authority");
        actor.setHealth(4);float health=actor.getHealth(),targetHealth=target.getHealth();
        Vec3 position=actor.position();double speed=target.getAttributeValue(Attributes.MOVEMENT_SPEED);
        h.assertTrue(clone.equals(original)&&clone!=original,"Fixture uses an equal-valued fabricated definition");
        h.assertTrue(!PowerOperations.reactive(actor,ability.id(),clone),"A copied step is not the canonical owned definition");
        h.assertTrue(!PowerOperations.reactive(actor,"fabricated_reversal",original),"An arbitrary ID cannot authorize a real step");
        h.assertTrue(!PowerOperations.reactive(actor,"vector_manipulation_2",original),"A same-family sibling cannot authorize another step");
        h.assertTrue(!PowerOperations.reactive(actor,foreign.id(),foreign.steps().getFirst()),"A canonical foreign-family reaction is denied");
        h.assertTrue(!PowerOperations.reactive(actor,authority.id(),authority.steps().getFirst()),"NPC helpers cannot activate player-only Authority");
        h.assertTrue(!PowerRuntime.activate(actor,authority.id(),authority.steps().get(1)),"Authority's secondary operation cannot bypass admission");
        h.assertTrue(!PowerOperations.execute(actor,ability.id(),spec(PowerCatalog.Operator.HEAL,"heal",8)),
                "An owned ability ID cannot authorize an invented heal operation");
        var phase=PowerCatalog.get().abilities().get("intangibility_1");
        h.assertTrue(!PowerOperations.execute(actor,phase.id(),phase.steps().getFirst()),"Foreign collision-changing operations are denied");
        var control=PowerCatalog.get().abilities().get("teleportation_1").steps().getFirst();
        h.assertTrue(!PowerOperations.control(actor,control),"The ID-free helper still rejects a foreign canonical control");
        h.assertTrue(!PowerOperations.control(actor,spec(PowerCatalog.Operator.CONTROL,"mode","stasis","duration_ticks",100)),
                "The ID-free helper rejects an invented stasis definition");
        PowerOperations.applyControl(actor,target,"stasis",100);
        h.assertTrue(PowerOperations.activeCount(actor)==0&&PowerRuntime.activeCount(actor)==0
                        &&actor.getHealth()==health&&target.getHealth()==targetHealth&&actor.position().equals(position)
                        &&!actor.noPhysics&&!target.isNoAi()&&target.getAttributeValue(Attributes.MOVEMENT_SPEED)==speed,
                "Rejected helpers allocate no state and change neither health, movement, collision nor target AI");
        h.assertTrue(!PowerOperations.reactive(actor,ability.id(),original),
                "The archived Vector tag cannot reactivate its retired catalog reaction");
        var barrier=PowerCatalog.get().abilities().get("barriers_1");
        h.assertTrue(PowerRuntime.activate(actor,barrier.id(),barrier.steps().getFirst())&&PowerRuntime.activeCount(actor)==1,
                "The same actual native Tank admits its canonical class barrier");
        PowerRuntime.clear(actor);
        h.assertTrue(PowerOperations.activeCount(actor)==0&&PowerRuntime.activeCount(actor)==0,
                "Unified cleanup removes the admitted native class barrier and all reaction state");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=100) public static void nativeNpcAutonomouslyCastsWithoutPlayerMana(GameTestHelper h){
        if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society")){h.succeed();return;}
        var fixture=new ManagedFamilyFixture(h,com.huntersandgates.power.PowerFamily.fromId("fire").orElseThrow());
        fixture.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);fixture.target.setHealth(500);fixture.allowNativeDecisions();
        h.runAfterDelay(50,()->{try{h.assertTrue(fixture.cooldown("fire_1")&&fixture.target.getHealth()<500&&fixture.fatigue()>0,"Native target AI drives real family damage, saved deadlines and native fatigue");h.succeed();}finally{fixture.close();}});
    }
    @GameTest(template="empty",timeoutTicks=100) public static void injuredNativeNpcRecoversWithoutAnEnemy(GameTestHelper h){
        if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society")){h.succeed();return;}
        var fixture=new ManagedFamilyFixture(h,com.huntersandgates.power.PowerFamily.fromId("healing").orElseThrow());var hunter=fixture.hunter;
        fixture.target.discard();hunter.setTarget(null);hunter.setHealth(4);
        h.runAfterDelay(45,()->{try{h.assertTrue(fixture.cooldown("healing_1")&&hunter.getHealth()>4&&fixture.fatigue()>0,"Injured managed hunter uses real healing and native fatigue outside combat");h.succeed();}finally{fixture.close();}});
    }
    @GameTest(template="empty") public static void defeatedSummonCannotFarmNativeProgression(GameTestHelper h){
        try(var fixture=TestHunters.awakened(h)){
            h.assertTrue(com.huntersandgates.classes.HunterClassAccess.role(fixture.player).isPresent(),"Temporary reward safety retains the actual native class");
            afterTest(h,()->PowerCombat.clear(fixture.player));
            fixture.state().Player=true;double xp=fixture.state().Xp,level=fixture.state().Level;int vanillaXp=fixture.player.totalExperience;
            var pos=h.absolutePos(new BlockPos(3,2,2));fixture.player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            h.assertTrue(PowerRuntime.activate(fixture.player,"reward_safe_summon",spec(PowerCatalog.Operator.SUMMON,"entity","minecraft:skeleton","count",1,"duration_ticks",100)),"Actual native skeleton summon created");
            var summoned=h.getLevel().getEntitiesOfClass(LivingEntity.class,fixture.player.getBoundingBox().inflate(10),e->e.getPersistentData().getBoolean("huntersgates_temporary_summon")).getFirst();
            summoned.hurt(fixture.player.damageSources().playerAttack(fixture.player),10000);
            h.assertTrue(summoned.isRemoved()&&fixture.state().Xp==xp&&fixture.state().Level==level&&fixture.player.totalExperience==vanillaXp,"A defeated temporary construct must disappear without native XP or level rewards");
            var real=h.spawnWithNoFreeWill(EntityType.SKELETON,new BlockPos(3,2,5));real.hurt(fixture.player.damageSources().playerAttack(fixture.player),10000);
            h.assertTrue(real.isDeadOrDying()&&!real.isRemoved(),"Ordinary native mobs must retain their normal death pipeline");PowerRuntime.clear(fixture.player);
        }h.succeed();
    }
}
