package com.huntersandgates.test;

import com.google.gson.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.power.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.entity.HunterEntity;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class PlatformGameTests {
    private static PowerCatalog.Step step(PowerCatalog.Operator type,Object... values){
        Map<String,JsonElement> data=new HashMap<>();for(int i=0;i<values.length;i+=2){Object v=values[i+1];data.put((String)values[i],v instanceof Number n?new JsonPrimitive(n):new JsonPrimitive(v.toString()));}return new PowerCatalog.Step(type,Map.copyOf(data));
    }
    private static TestHunters player(GameTestHelper h){
        var f=TestHunters.awakened(h);var p=h.absolutePos(new BlockPos(3,2,2));f.player.setPos(p.getX()+.5,p.getY(),p.getZ()+.5);f.player.setYRot(0);f.player.setNoGravity(true);h.getLevel().addNewPlayer(f.player);PowerProfiles.ensureAwakening(f.player);h.assertTrue(!f.player.hasData(PowerProfiles.FAMILY),"Generic runtime fixture uses its actual native class without a family grant");return f;
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void transformationRevertsAndDuplicateBuffCannotLeak(GameTestHelper h){
        try(var f=player(h)){
            f.qualifyJobIdentity(h,"evolution");PowerProfiles.ensureAwakening(f.player);
            double speed=f.player.getAttributeValue(Attributes.MOVEMENT_SPEED),attack=f.player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            cast(h,f,"beast_transformation_1");
            h.assertTrue(f.player.getAttributeValue(Attributes.MOVEMENT_SPEED)>speed&&f.player.getAttributeValue(Attributes.ATTACK_DAMAGE)>attack,
                    "Actual earned Evolution transformation changes its authored native movement and attack attributes");
            var ability=PowerCatalog.get().abilities().get("beast_transformation_1");double paid=net.solocraft.api.HunterMana.current(f.player);
            h.assertTrue(!PowerRuntime.activate(f.player,ability.id(),ability.steps().getFirst())
                            &&net.solocraft.api.HunterMana.current(f.player)==paid,
                    "A duplicate exact canonical form cannot allocate another modifier or charge again");
            PowerRuntime.clear(f.player);
            h.assertTrue(f.player.getAttributeValue(Attributes.MOVEMENT_SPEED)==speed&&f.player.getAttributeValue(Attributes.ATTACK_DAMAGE)==attack,
                    "Clear restores both exact native attributes changed by this actual form");
        }h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void barrierReducesActualIncomingDamageAndCleanupRestoresIt(GameTestHelper h){
        try(var f=player(h)){
            h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(f.player,net.solocraft.api.hunter.HunterClassRegistry.TANKER),"Actual native Tank owns its finite barrier");
            PowerProfiles.ensureAwakening(f.player);var actor=f.player;
            for(int i=0;i<61;i++)actor.tick();
            actor.removeAllEffects();actor.setAbsorptionAmount(0);actor.invulnerableTime=0;
            actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);actor.setHealth(20);
            float before=actor.getHealth();cast(h,f,"reinforcement_2");
            // Exact registered six-point capacity; real native damage bypasses unrelated armor.
            actor.hurt(actor.damageSources().genericKill(),8);float protectedHealth=actor.getHealth();
            h.assertTrue(protectedHealth==before-2,"The paid native Tank barrier prevents exactly six damage: "+protectedHealth);
            PowerRuntime.clear(actor);actor.invulnerableTime=0;actor.hurt(actor.damageSources().genericKill(),8);
            h.assertTrue(actor.getHealth()==protectedHealth-8,"Cleanup removes the actual owned defense");
        }h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void nativeDebuffAndAreaUseRealEffectsAndTargetLimits(GameTestHelper h){
        var f=player(h);onResult(h,f);
        h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(f.player,net.solocraft.api.hunter.HunterClassRegistry.COMBAT_MAGE),"Actual Mage owns its native domain");
        PowerProfiles.ensureAwakening(f.player);
        var targets=new ArrayList<net.minecraft.world.entity.monster.Husk>();
        for(int i=0;i<9;i++){var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(2+i%3,2,4+i/3));target.setNoGravity(true);targets.add(target);}
        cast(h,f,"ice_2");
        h.runAfterDelay(21,()->{
            h.assertTrue(targets.stream().filter(t->t.getHealth()<t.getMaxHealth()).count()==8,
                    "The canonical Mage domain damages exactly its real eight-target cap out of nine eligible hostiles");
            h.assertTrue(targets.stream().filter(t->t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)).count()==8,
                    "The same real native hits attach their authored potions to exactly the admitted targets");
            PowerRuntime.clear(f.player);h.assertTrue(targets.stream().noneMatch(t->t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)),"Actual source cleanup removes its potions");
            targets.forEach(Entity::discard);f.close();h.succeed();
        });
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void summonsAreTemporaryAndSavedCopiesCannotReturn(GameTestHelper h){
        try(var f=player(h)){
            f.qualifyJobIdentity(h,"evolution");PowerProfiles.ensureAwakening(f.player);cast(h,f,"beast_summoning_1");
            var pets=PowerRuntime.liveOwnedSummons(f.player);
            h.assertTrue(pets.size()==3&&pets.stream().allMatch(e->e.getType()==EntityType.WOLF),"The genuinely earned Evolution job creates its exact three canonical temporary wolves");
            var copy=EntityType.WOLF.create(h.getLevel());copy.load(pets.getFirst().saveWithoutId(new CompoundTag()));
            var event=new EntityJoinLevelEvent(copy,h.getLevel(),true);PowerRuntime.join(event);
            h.assertTrue(event.isCanceled()&&copy.isRemoved(),"A saved temporary native summon is rejected on disk load");
            PowerRuntime.clear(f.player);h.assertTrue(pets.stream().allMatch(Entity::isRemoved),"Owner cleanup discards every actually owned canonical pet");
        }h.succeed();
    }

    // Canonical class effects last120/160ticks. Observe their actual lifetimes;
    // the retired arbitrary20tick helpers are explicitly refused below.
    @GameTest(template="empty",timeoutTicks=190)
    public static void auraDomainAndAutomaticDefenseExpire(GameTestHelper h){
        var healer=player(h);var mage=player(h);var tank=player(h);
        onResult(h,healer,mage,tank);
        h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(healer.player,net.solocraft.api.hunter.HunterClassRegistry.SUPPORT_MAGE)
                        &&net.solocraft.api.hunter.HunterClassRegistry.assign(mage.player,net.solocraft.api.hunter.HunterClassRegistry.COMBAT_MAGE)
                        &&net.solocraft.api.hunter.HunterClassRegistry.assign(tank.player,net.solocraft.api.hunter.HunterClassRegistry.TANKER),
                "Three distinct real native classes own their respective sources");
        for(var f:List.of(healer,mage,tank))PowerProfiles.ensureAwakening(f.player);
        healer.player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);healer.player.setHealth(10);
        healer.player.getFoodData().setFoodLevel(0);healer.player.getFoodData().setSaturation(0);
        var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4));target.setNoGravity(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);target.setHealth(1000);
        h.assertTrue(!PowerRuntime.activate(healer.player,"test_aura",step(PowerCatalog.Operator.AURA,"heal",2,"duration_ticks",20))
                        &&!PowerRuntime.activate(mage.player,"test_domain",step(PowerCatalog.Operator.DOMAIN,"damage",2,"duration_ticks",20))
                        &&!PowerRuntime.activate(tank.player,"test_auto",step(PowerCatalog.Operator.AUTOMATIC_DEFENSE,"capacity",2,"duration_ticks",20)),
                "Arbitrary unowned helper sources cannot bypass any actual native class");
        cast(h,healer,"healing_2");cast(h,mage,"ice_2");cast(h,tank,"barriers_1");
        h.runAfterDelay(21,()->{
            h.assertTrue(healer.player.getHealth()>10&&target.getHealth()<1000,"Actual paid aura heals and actual paid domain damages on real server pulses");
            h.assertTrue(PowerRuntime.activeCount(healer.player)>0&&PowerRuntime.activeCount(mage.player)>0&&PowerRuntime.activeCount(tank.player)>0,
                    "Every exact canonical source is still live before its own authored expiry");
        });
        h.runAfterDelay(165,()->{
            h.assertTrue(PowerRuntime.activeCount(healer.player)==0&&PowerRuntime.activeCount(mage.player)==0&&PowerRuntime.activeCount(tank.player)==0,
                    "Every actual class source naturally expires without explicit cleanup or a synthetic clock");
            h.assertTrue(!PowerRuntime.activate(tank.player,"test_invalid",step(PowerCatalog.Operator.BEAM)),"Unrouted operation fails closed");
            target.discard();healer.close();mage.close();tank.close();h.succeed();
        });
    }

    private static void cast(GameTestHelper h,TestHunters fixture,String id){
        var actor=fixture.player;fixture.state().MP=net.solocraft.api.HunterMana.maximum(actor);
        net.solocraft.util.CooldownManager.set(actor,"mana_refresh",12000);
        var ability=PowerCatalog.get().abilities().get(id);double before=net.solocraft.api.HunterMana.current(actor);
        int cost=NativeCastCommits.previewPlayerMana(actor,ability);
        net.solocraft.api.skill.HunterAbilityRegistry.cast(actor,PowerAbilities.byId(id).name());
        h.assertTrue(cost>0&&net.solocraft.api.HunterMana.current(actor)==before-cost
                        &&net.solocraft.api.AbilityCooldowns.isOnCooldown(actor,"huntersgates",id),
                "The actual registered native class/job cast pays nonzero mana and starts its own cooldown once: "+id);
    }
    private static void onResult(GameTestHelper h,TestHunters... fixtures){
        h.testInfo.addListener(new GameTestListener(){
            void close(){for(var f:fixtures){try{PowerCombat.clear(f.player);}finally{f.close();}}}
            public void testStructureLoaded(GameTestInfo test){}
            public void testPassed(GameTestInfo test,GameTestRunner runner){close();}
            public void testFailed(GameTestInfo test,GameTestRunner runner){close();}
            public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){close();}
        });
    }
    @GameTest(template="empty",timeoutTicks=40) public static void npcPotentialPersistsWithoutInventedMana(GameTestHelper h){
        var type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse("sololeveling:hunter"));
        var entity=type.create(h.getLevel());h.assertTrue(entity instanceof HunterEntity,"Pinned native hunter type");var hunter=(HunterEntity)entity;hunter.getEntityData().set(HunterEntity.DATA_HunterClass,"Mage");NpcPowerProfiles.ensure(hunter);var family=NpcPowerProfiles.family(hunter);var cap=NpcPowerProfiles.potential(hunter);
        var restored=(HunterEntity)type.create(h.getLevel());restored.load(hunter.saveWithoutId(new CompoundTag()));NpcPowerProfiles.ensure(restored);h.assertTrue(NpcPowerProfiles.family(restored).equals(family)&&NpcPowerProfiles.potential(restored).equals(cap),"Save/load preserves the actual native Mage kit and existing hidden ceiling without assigning another family");
        h.assertTrue(cap.orElseThrow().ceiling().ordinal()<=HumanPotential.Rank.X.ordinal(),"NPC cannot transcend X");
        var state=hunter.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
        h.assertTrue(com.huntersandgates.classes.HunterClassAccess.role(restored).filter(r->r==com.huntersandgates.classes.HunterRole.MAGE).isPresent()
                &&!hunter.getPersistentData().contains("huntersgates_family_v1")&&!restored.getPersistentData().contains("huntersgates_family_v1"),
                "Actual synced native class persists and no independent NPC family tag is created");
        h.assertTrue(!PowerEvolution.canUse(hunter,PowerCatalog.get().abilities().get(family.orElseThrow().id()+"_authority")),"Native hunters cannot use player-only Authorities");hunter.discard();restored.discard();h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40) public static void constructSpamHitsBudgetBeforeAllocatingMoreEntities(GameTestHelper h){
        try(var f=player(h)){f.qualifyJob(h,com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_MANIFESTATION);PowerProfiles.ensureAwakening(f.player);var ability=PowerCatalog.get().abilities().get("bone_barrage");for(int i=0;i<4;i++)h.assertTrue(PowerEngine.execute(f.player,ability),"First twelve constructs allowed");long started=System.nanoTime();
            for(int i=0;i<1000;i++)h.assertTrue(!PowerEngine.execute(f.player,ability),"Over-budget cast rejected");double ms=(System.nanoTime()-started)/1e6;
            var constructs=h.getLevel().getEntitiesOfClass(PowerConstructEntity.class,f.player.getBoundingBox().inflate(96),c->c.ownedBy(f.player));h.assertTrue(constructs.size()==12,"Rejected casts create no extra entities");h.assertTrue(ms<5000,"Thousand budget rejections exceed five-second safety bound");com.mojang.logging.LogUtils.getLogger().info("HUNTERS_GATES_BUDGET_BENCHMARK rejections=1000 elapsed_ms={} live_constructs={}",ms,constructs.size());constructs.forEach(Entity::discard);PowerCombat.clear(f.player);}h.succeed();
    }
}
