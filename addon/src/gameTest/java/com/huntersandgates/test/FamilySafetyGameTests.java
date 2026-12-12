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
    private static void prepareClass(GameTestHelper h,TestHunters fixture,String nativePath){
        h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(fixture.player,
                net.solocraft.api.hunter.HunterClassRegistry.byId(net.minecraft.resources.ResourceLocation.parse("sololeveling:"+nativePath)).orElseThrow()),
                "Safety regression uses the actual native class registry");
        com.huntersandgates.power.PowerProfiles.ensureAwakening(fixture.player);initialMana(fixture);
    }
    private static void prepareJob(GameTestHelper h,TestHunters fixture,String identity){
        fixture.qualifyJobIdentity(h,identity);com.huntersandgates.power.PowerProfiles.ensureAwakening(fixture.player);initialMana(fixture);
    }
    private static void initialMana(TestHunters fixture){
        fixture.state().MP=net.solocraft.api.HunterMana.maximum(fixture.player);
        net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",12000);
    }
    private static void castNative(GameTestHelper h,TestHunters fixture,String id){
        var actor=fixture.player;var ability=PowerCatalog.get().abilities().get(id);
        double mana=net.solocraft.api.HunterMana.current(actor);int cost=com.huntersandgates.power.NativeCastCommits.previewPlayerMana(actor,ability);
        net.solocraft.api.skill.HunterAbilityRegistry.cast(actor,com.huntersandgates.power.PowerAbilities.byId(id).name());
        h.assertTrue(cost>0&&net.solocraft.api.HunterMana.current(actor)==mana-cost
                        &&AbilityCooldowns.isOnCooldown(actor,"huntersgates",id),
                "Actual native class/job cast consumes its exact original nonzero quote and cooldown once without a per-cast resource refill: "+id);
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
    public static void anonymousPlayerHitKeepsNativeDamageWithoutSansRefinement(GameTestHelper h){
        var fixture=helperActor(h);var owner=fixture.player;var target=controlTarget(h,new BlockPos(3,2,5));
        var invented=spec(PowerCatalog.Operator.PROJECTILE,"damage",4,"range",12);target.setHealth(1);
        h.assertTrue(PowerCombat.abilityForStep(owner,invented)==null&&!PowerTargets.hit(owner,target,4,invented)
                        &&target.getHealth()==1,"An anonymous unowned operation cannot impersonate a native class skill");
        prepareClass(h,fixture,"fighter");castNative(h,fixture,"super_strength_1");
        h.assertTrue(!target.isAlive()&&com.huntersandgates.families.sans.SansSoulRefinements.stacks(target)==0,
                "The real paid Fighter strike deals actual lethal native damage without inheriting another job's Karma floor or refinement");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=50,batch="class_safety_evolution_crown")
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
        prepareJob(h,fixture,"evolution");castNative(h,fixture,"beast_summoning_1");
        h.assertTrue(PowerRuntime.liveOwnedSummons(player).size()==3,"The actual earned Evolution job supplies three canonical owned temporary wolves");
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

    // Actual Shadow root lasts80ticks; observe that authored lifetime instead of an invented10tick helper.
    @GameTest(template="empty",timeoutTicks=110,batch="class_safety_shadow_root")
    public static void bindingAndStasisRestoreRealMovementAndAi(GameTestHelper h){
        var fixture=helperActor(h);var owner=fixture.player;var target=controlTarget(h,new BlockPos(3,2,5));
        prepareJob(h,fixture,"shadow");double base=target.getAttributeValue(Attributes.MOVEMENT_SPEED);
        PowerOperations.applyControl(owner,target,"stasis",10);
        h.assertTrue(!target.isNoAi()&&target.getAttributeValue(Attributes.MOVEMENT_SPEED)==base,
                "An unowned retired stasis helper cannot suspend native AI or movement");
        castNative(h,fixture,"darkness_1");
        h.assertTrue(target.getAttributeValue(Attributes.MOVEMENT_SPEED)==0&&!target.isNoAi(),
                "The actual paid earned Shadow root binds movement without stealing unrelated AI ownership");
        h.runAfterDelay(85,()->{
            h.assertTrue(!target.isNoAi()&&target.getAttributeValue(Attributes.MOVEMENT_SPEED)==base
                            &&!PowerOperations.externalMotionBlocked(target),
                    "Actual source expiry restores exact original movement and AI without explicit cleanup");
            h.succeed();
        });
    }

    @GameTest(template="empty",batch="class_safety_shadow_saved_ai")
    public static void savedStasisCannotLeavePermanentNoAi(GameTestHelper h){
        var fixture=helperActor(h);var owner=fixture.player;var target=controlTarget(h,new BlockPos(3,2,5));
        prepareJob(h,fixture,"shadow");castNative(h,fixture,"darkness_2");
        h.runAfterDelay(21,()->{
            h.assertTrue(target.isNoAi(),"The actually paid earned Shadow pulse owns a real NoAI transition before saving");
            var loaded=EntityType.HUSK.create(h.getLevel());afterTest(h,loaded::discard);
            loaded.load(target.saveWithoutId(new CompoundTag()));
            h.assertTrue(loaded.isNoAi(),"The genuine native saved body retains the real owned NoAI state");
            PowerOperations.joined(new EntityJoinLevelEvent(loaded,h.getLevel(),true));
            h.assertTrue(!loaded.isNoAi(),"Disk-load recovery restores original AI before the saved source-less copy joins");
            PowerRuntime.clear(owner);h.assertTrue(!target.isNoAi(),"Actual source cleanup restores the original live body's AI as well");
            h.succeed();
        });
    }

    // Canonical Frozen Ground lasts120ticks, rather than a fabricated20tick stasis field.
    @GameTest(template="empty",timeoutTicks=150,batch="class_safety_mage_field")
    public static void temporalFieldBindsMultipleTargetsAndRestoresThem(GameTestHelper h){
        var fixture=helperActor(h);var owner=fixture.player;prepareClass(h,fixture,"combat_mage");
        var a=controlTarget(h,new BlockPos(3,2,4));var b=controlTarget(h,new BlockPos(4,2,4));
        double speedA=a.getAttributeValue(Attributes.MOVEMENT_SPEED),speedB=b.getAttributeValue(Attributes.MOVEMENT_SPEED);
        h.assertTrue(!PowerRuntime.activate(owner,"temporal_field",spec(PowerCatalog.Operator.DOMAIN,"mode","stasis","radius",6,"damage",0,"duration_ticks",20)),
                "An arbitrary retired time field cannot be acquired through a native class");
        castNative(h,fixture,"ice_2");
        h.runAfterDelay(21,()->h.assertTrue(a.getAttributeValue(Attributes.MOVEMENT_SPEED)==0&&b.getAttributeValue(Attributes.MOVEMENT_SPEED)==0
                        &&!a.isNoAi()&&!b.isNoAi(),"The real paid Mage field binds both native targets and preserves their original AI ownership"));
        h.runAfterDelay(125,()->{
            h.assertTrue(!a.isNoAi()&&!b.isNoAi()&&a.getAttributeValue(Attributes.MOVEMENT_SPEED)==speedA
                            &&b.getAttributeValue(Attributes.MOVEMENT_SPEED)==speedB
                            &&PowerRuntime.activeCount(owner)==0,"Natural canonical field expiry restores both exact native movement baselines and all owned state");
            h.succeed();
        });
    }

    @GameTest(template="empty",timeoutTicks=30)
    public static void reversalReflectsAnActualHostileArrow(GameTestHelper h){
        var fixture=helperActor(h);var owner=fixture.player;var enemy=controlTarget(h,new BlockPos(3,2,6));
        var actual=PowerCatalog.get().abilities().get("vector_manipulation_1");
        h.assertTrue(!PowerOperations.reactive(owner,"arrow_reversal",spec(PowerCatalog.Operator.AUTOMATIC_DEFENSE,"mode","reflect_projectiles","duration_ticks",20))
                        &&!PowerOperations.reactive(owner,actual.id(),actual.steps().getFirst()),
                "Neither an arbitrary ID nor the retained retired Vector definition can arm a class-external reversal");
        Arrow arrow=EntityType.ARROW.create(h.getLevel());afterTest(h,arrow::discard);
        arrow.setOwner(enemy);arrow.setNoGravity(true);arrow.setPos(owner.getEyePosition().add(0,0,2.8));
        arrow.setDeltaMovement(0,0,-.3);h.getLevel().addFreshEntity(arrow);double before=arrow.getZ();
        h.runAfterDelay(5,()->{
            h.assertTrue(arrow.getOwner()==enemy&&arrow.getDeltaMovement().z<0&&arrow.getZ()<before
                            &&PowerOperations.activeCount(owner)==0,
                    "Actual native arrow flight retains its original hostile owner and incoming velocity without an unearned reflection");
            h.succeed();
        });
    }

    @GameTest(template="empty")
    public static void infinityStopsProjectileDamageButAllowsMelee(GameTestHelper h){
        var fixture=helperActor(h);var owner=fixture.player;var enemy=controlTarget(h,new BlockPos(3,2,6));
        Arrow arrow=EntityType.ARROW.create(h.getLevel());afterTest(h,arrow::discard);arrow.setOwner(enemy);
        float health=owner.getHealth();h.assertTrue(owner.hurt(owner.damageSources().arrow(arrow,enemy),8)&&owner.getHealth()<health,
                "A genuine survival class takes native projectile damage after real spawn grace");
        owner.setHealth(health);owner.invulnerableTime=0;owner.setDeltaMovement(Vec3.ZERO);
        var retired=PowerCatalog.get().abilities().get("limitless_1");
        h.assertTrue(!PowerOperations.reactive(owner,"infinity",spec(PowerCatalog.Operator.AUTOMATIC_DEFENSE,"mode","infinity","duration_ticks",20))
                        &&!PowerOperations.reactive(owner,retired.id(),retired.steps().getFirst()),
                "A class cannot acquire retired Infinity through either copied or canonical old definitions");
        owner.hurt(owner.damageSources().arrow(arrow,enemy),8);
        h.assertTrue(owner.getHealth()<health,"The same real projectile is not canceled by a retired class-external defense");
        health=owner.getHealth();owner.invulnerableTime=0;owner.hurt(owner.damageSources().mobAttack(enemy),8);
        h.assertTrue(owner.getHealth()<health&&PowerOperations.activeCount(owner)==0,
                "Actual melee also retains its native health pipeline without an unowned infinite protection source");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void phoenixRebirthIsSingleUse(GameTestHelper h){
        var fixture=helperActor(h);var owner=fixture.player;
        h.assertTrue(!PowerOperations.execute(owner,"rebirth",spec(PowerCatalog.Operator.REVIVE,"duration_ticks",100,"heal",8)),
                "A retired arbitrary Phoenix covenant cannot grant class-external resurrection");
        var anchor=com.huntersandgates.equipment.CatalogArtifactContent.find("soul_anchor").orElseThrow();
        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;owner.setItemInHand(hand,new net.minecraft.world.item.ItemStack(anchor.item()));
        anchor.item().use(h.getLevel(),owner,hand);
        h.assertTrue(com.huntersandgates.equipment.SoulAnchorWard.armed(owner)&&anchor.remaining(owner.getMainHandItem())==1,
                "The actual finite artifact arms one genuinely charged native rescue");
        owner.hurt(owner.damageSources().generic(),10000);
        h.assertTrue(owner.isAlive()&&owner.getHealth()==1&&!com.huntersandgates.equipment.SoulAnchorWard.armed(owner),
                "The real otherwise-lethal native hit spends its single armed source and restores exactly one health");
        var charged=owner.getMainHandItem().copy();
        var drops=new ArrayList<net.minecraft.world.entity.item.ItemEntity>();
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDropsEvent> observeDrops=event->{
            if(event.getEntity()==owner)drops.addAll(event.getDrops());
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                net.neoforged.neoforge.event.entity.living.LivingDropsEvent.class,observeDrops);
        try{owner.invulnerableTime=0;owner.hurt(owner.damageSources().generic(),10000);}
        finally{net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(observeDrops);}
        // Native death empties the hand when keepInventory is false. Follow the
        // actual charged item through that death transaction instead of reading
        // an empty equipment slot as if it had consumed another artifact charge.
        var remaining=h.getLevel().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY)
                ?List.of(owner.getMainHandItem()):drops.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem)
                    .filter(stack->stack.is(anchor.item())).toList();
        h.assertTrue(!owner.isAlive()&&remaining.size()==1&&anchor.remaining(remaining.getFirst())==1
                        &&net.minecraft.world.item.ItemStack.isSameItemSameComponents(charged,remaining.getFirst()),
                "The spent source cannot automatically resurrect again or silently spend another item charge");
        drops.forEach(net.minecraft.world.entity.item.ItemEntity::discard);
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void phaseExpiryEscapesWallAndRestoresCollision(GameTestHelper h){
        h.setBlock(new BlockPos(3,1,2),Blocks.STONE);var fixture=helperActor(h);var owner=fixture.player;Vec3 safe=owner.position();
        owner.setNoGravity(false);h.setBlock(new BlockPos(4,2,2),Blocks.STONE);h.setBlock(new BlockPos(4,3,2),Blocks.STONE);
        var retired=PowerCatalog.get().abilities().get("intangibility_1");
        h.assertTrue(!owner.noPhysics&&PowerTargets.standable(owner,safe)
                        &&!PowerOperations.execute(owner,"phase",spec(PowerCatalog.Operator.PHASE,"duration_ticks",10))
                        &&!PowerOperations.execute(owner,retired.id(),retired.steps().getFirst()),
                "The actual class cannot acquire collision bypass through arbitrary or retained retired phase definitions");
        owner.move(MoverType.SELF,new Vec3(1,0,0));
        h.assertTrue(owner.position().distanceTo(safe)<.25001&&!owner.noPhysics&&!owner.isNoGravity(),
                "Real native collision blocks the class at the solid wall without changing gravity");
        h.runAfterDelay(15,()->{
            h.assertTrue(!owner.noPhysics&&!owner.isNoGravity()&&PowerCombat.isLoadedAndUnobstructed(h.getLevel(),owner,owner.getBoundingBox()),
                    "The rejected retired source leaves no delayed collision/gravity change or trapped body");
            h.succeed();
        });
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=40,batch="class_safety_void_budget")
    public static void sharedEffectBudgetRejectsPortalBeforeMoving(GameTestHelper h){
        var fixture=helperActor(h);var owner=fixture.player;
        prepareJob(h,fixture,"void");prepareClass(h,fixture,"tanker");
        for(int x=1;x<=5;x++)for(int z=1;z<=16;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
        castNative(h,fixture,"barriers_1");castNative(h,fixture,"barriers_2");castNative(h,fixture,"reinforcement_2");
        h.assertTrue(PowerRuntime.activeCount(owner)+PowerOperations.activeCount(owner)==4,
                "Three real native Tank casts occupy the exact four-source budget, including the registered multi-step reinforcement");
        h.assertTrue(PowerCombat.canUseAbility(owner,"portals_1")&&PowerTargets.standable(owner,owner.position()),
                "The same actor genuinely owns the earned native Void job and has real supported portal terrain");
        Vec3 start=owner.position();double mana=net.solocraft.api.HunterMana.current(owner);
        net.solocraft.api.skill.HunterAbilityRegistry.cast(owner,com.huntersandgates.power.PowerAbilities.byId("portals_1").name());
        h.assertTrue(start.equals(owner.position())&&net.solocraft.api.HunterMana.current(owner)==mana
                        &&!AbilityCooldowns.isOnCooldown(owner,"huntersgates","portals_1"),
                "Actual budget refusal precedes movement, payment and cooldown despite valid native job admission");
        PowerRuntime.clear(owner);
        h.assertTrue(PowerRuntime.activeCount(owner)+PowerOperations.activeCount(owner)==0,"Cleanup clears both original state stores");
        castNative(h,fixture,"portals_1");h.assertTrue(owner.position().distanceTo(start)>2,
                "The identical genuinely earned portal succeeds and pays once on the same terrain after capacity is released");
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
        fixture.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);fixture.target.setHealth(500);
        // This case observes offensive casts within fifty ticks. A random native
        // Mage can legitimately spend that window on its own support/escape;
        // use the same declared support deadlines as the existing offensive
        // decision case, leaving selection, movement and payment to native AI.
        var nativeSupport=fixture.holdNativeSupportUntil(h.getLevel().getGameTime()+51); // Includes the observation tick itself.
        fixture.allowNativeDecisions();
        h.runAfterDelay(50,()->{try{
            var state=com.huntersandgates.society.NativePowerStorage.state(fixture.hunter).orElseThrow();
            var mage=com.huntersandgates.classes.HunterClassAccess.role(fixture.hunter).orElseThrow();
            boolean paidClass=mage==com.huntersandgates.classes.HunterRole.MAGE&&mage.skills().stream()
                    .anyMatch(id->!state.ready(id,h.getLevel().getGameTime()));
            h.assertTrue(paidClass&&fixture.target.getHealth()<500&&fixture.fatigue()>0,
                    "The actual native Mage chooses its own class skill and produces real attributed damage, saved deadlines and fatigue within the original fifty ticks; "
                            +"health="+fixture.target.getHealth()+", state="+state+fixture.diagnostic("fire_1"));
            h.assertTrue(nativeSupport.entrySet().stream().allMatch(entry->
                            fixture.hunter.getPersistentData().getLong(entry.getKey())==entry.getValue()),
                    "Autonomous offensive selection preserves every declared original native support deadline");
            h.succeed();
        }finally{fixture.close();}});
    }
    @GameTest(template="empty",timeoutTicks=100) public static void injuredNativeNpcRecoversWithoutAnEnemy(GameTestHelper h){
        if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society")){h.succeed();return;}
        var fixture=new ManagedFamilyFixture(h,com.huntersandgates.power.PowerFamily.fromId("healing").orElseThrow());var hunter=fixture.hunter;
        fixture.target.discard();hunter.setTarget(null);hunter.setHealth(4);
        h.runAfterDelay(45,()->{try{h.assertTrue(fixture.cooldown("healing_1")&&hunter.getHealth()>4&&fixture.fatigue()>0,"Injured managed hunter uses real healing and native fatigue outside combat");h.succeed();}finally{fixture.close();}});
    }
    @GameTest(template="empty",batch="class_safety_evolution_rewards")
    public static void defeatedSummonCannotFarmNativeProgression(GameTestHelper h){
        try(var fixture=TestHunters.awakened(h)){
            var pos=h.absolutePos(new BlockPos(3,2,2));fixture.player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            afterTest(h,()->PowerCombat.clear(fixture.player));prepareJob(h,fixture,"evolution");
            double xp=fixture.state().Xp,level=fixture.state().Level;int vanillaXp=fixture.player.totalExperience;
            castNative(h,fixture,"beast_summoning_1");var summons=PowerRuntime.liveOwnedSummons(fixture.player);
            h.assertTrue(summons.size()==3,"The actual paid earned Evolution source creates exactly its three native temporary wolves");
            var summoned=summons.getFirst();summoned.hurt(fixture.player.damageSources().playerAttack(fixture.player),10000);
            h.assertTrue(summoned.isRemoved()&&fixture.state().Xp==xp&&fixture.state().Level==level&&fixture.player.totalExperience==vanillaXp,
                    "A defeated actually owned temporary body disappears without native, class or vanilla XP rewards");
            var real=h.spawnWithNoFreeWill(EntityType.SKELETON,new BlockPos(3,2,5));real.hurt(fixture.player.damageSources().playerAttack(fixture.player),10000);
            h.assertTrue(real.isDeadOrDying()&&!real.isRemoved(),"Ordinary native mobs retain their original death pipeline");PowerRuntime.clear(fixture.player);
        }h.succeed();
    }


}
