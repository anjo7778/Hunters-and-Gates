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
    @GameTest(template="empty",timeoutTicks=40) public static void transformationRevertsAndDuplicateBuffCannotLeak(GameTestHelper h){
        try(var f=player(h)){double scale=f.player.getAttributeValue(Attributes.SCALE);var spec=step(PowerCatalog.Operator.TRANSFORMATION,"radius",1.5,"movement_speed",.2,"duration_ticks",20);
            h.assertTrue(PowerRuntime.activate(f.player,"test_form",spec),"Transform activates");h.assertTrue(f.player.getAttributeValue(Attributes.SCALE)>scale,"Real scale attribute changes");
            h.assertTrue(!PowerRuntime.activate(f.player,"test_form",spec),"Duplicate cannot prematurely clean another modifier");PowerRuntime.clear(f.player);h.assertTrue(f.player.getAttributeValue(Attributes.SCALE)==scale,"Clear restores scale");}h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void barrierReducesActualIncomingDamageAndCleanupRestoresIt(GameTestHelper h) {
        try(var fixture=player(h)) {
            var actor=fixture.player;
            for(int i=0;i<61;i++)actor.tick();
            actor.removeAllEffects();actor.setAbsorptionAmount(0);actor.invulnerableTime=0;
            actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);actor.setHealth(20);
            float before=actor.getHealth();
            try {
                h.assertTrue(PowerRuntime.activate(actor,"test_barrier",step(PowerCatalog.Operator.BARRIER,
                        "capacity",3,"duration_ticks",20)),"Assigned survival hunter activates the test barrier");
                // This real damage type bypasses unrelated armor/resistance, isolating the barrier's amount.
                actor.hurt(actor.damageSources().genericKill(),5);float protectedHealth=actor.getHealth();
                h.assertTrue(protectedHealth==before-2,"Barrier blocks three damage from a real event: "+protectedHealth);
                PowerRuntime.clear(actor);actor.invulnerableTime=0;
                actor.hurt(actor.damageSources().genericKill(),5);
                h.assertTrue(actor.getHealth()==protectedHealth-5,"Cleanup removes defense");
            } finally {PowerCombat.clear(actor);}
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40) public static void nativeDebuffAndAreaUseRealEffectsAndTargetLimits(GameTestHelper h){
        try(var f=player(h)){var a=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4));var b=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(4,2,4));a.setNoGravity(true);b.setNoGravity(true);
            h.assertTrue(PowerRuntime.activate(f.player,"test_slow",step(PowerCatalog.Operator.DEBUFF,"effect","minecraft:slowness","range",6)),"Native-valid target accepts debuff");h.assertTrue(a.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)||b.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"Real native potion effect attached");
            PowerRuntime.activate(f.player,"test_area",step(PowerCatalog.Operator.AREA_ATTACK,"radius",6,"damage",2,"target_limit",1));h.assertTrue((a.getHealth()<20)^(b.getHealth()<20),"Exactly one target damaged");PowerRuntime.clear(f.player);}h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40) public static void summonsAreTemporaryAndSavedCopiesCannotReturn(GameTestHelper h){
        try(var f=player(h)){h.assertTrue(PowerRuntime.activate(f.player,"test_summon",step(PowerCatalog.Operator.SUMMON,"entity","minecraft:wolf","count",1)),"Bounded summon created");
            var pets=h.getLevel().getEntitiesOfClass(TamableAnimal.class,f.player.getBoundingBox().inflate(8),e->e.getPersistentData().getBoolean("huntersgates_temporary_summon"));h.assertTrue(pets.size()==1,"One managed pet");
            var copy=EntityType.WOLF.create(h.getLevel());copy.load(pets.getFirst().saveWithoutId(new CompoundTag()));var event=new EntityJoinLevelEvent(copy,h.getLevel(),true);PowerRuntime.join(event);h.assertTrue(event.isCanceled()&&copy.isRemoved(),"Saved temporary mob rejected");
            PowerRuntime.clear(f.player);h.assertTrue(pets.getFirst().isRemoved(),"Owner cleanup discards pet");}h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=80) public static void auraDomainAndAutomaticDefenseExpire(GameTestHelper h){
        var f=player(h);f.player.setHealth(10);var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4));target.setNoGravity(true);
        PowerRuntime.activate(f.player,"test_aura",step(PowerCatalog.Operator.AURA,"heal",2,"pulse_ticks",10,"duration_ticks",20));PowerRuntime.activate(f.player,"test_domain",step(PowerCatalog.Operator.DOMAIN,"damage",2,"radius",6,"pulse_ticks",10,"duration_ticks",20));PowerRuntime.activate(f.player,"test_auto",step(PowerCatalog.Operator.AUTOMATIC_DEFENSE,"capacity",2,"duration_ticks",20));
        h.runAfterDelay(15,()->{h.assertTrue(f.player.getHealth()>10,"Aura heals on server pulse");h.assertTrue(target.getHealth()<20,"Domain damages on server pulse");});
        h.runAfterDelay(25,()->{h.assertTrue(PowerRuntime.activeCount(f.player)==0,"Timed effects must actually expire without manual cleanup");h.assertTrue(!PowerRuntime.activate(f.player,"test_invalid",step(PowerCatalog.Operator.BEAM)),"Unrouted operation fails closed");PowerRuntime.clear(f.player);f.close();h.succeed();});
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
