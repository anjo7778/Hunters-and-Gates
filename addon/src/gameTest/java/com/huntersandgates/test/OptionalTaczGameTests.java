package com.huntersandgates.test;

import com.huntersandgates.immersion.MagicalBeastImmunity;
import com.huntersandgates.immersion.OptionalTaczImmunity;
import com.huntersandgates.monster.MonsterEntities;
import java.lang.reflect.Constructor;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.fml.LogicalSide;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.init.SololevelingModEntities;

/**
 * Runs only with the optional candidate installed. Constructs the actual external
 * event/registry types, not substitutes. This is NOT a rendered shot or a native
 * projectile-flight test: the later physical compatibility trial is still needed.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class OptionalTaczGameTests {
    @GameTest(template="empty",batch="huntersgates_manhwa_immersion",timeoutTicks=60)
    public static void actualOptionalServiceItemAndNonplayerAmmoOwner(GameTestHelper helper) {
        var item=com.huntersandgates.immersion.OptionalTaczServiceItems.create();
        if(!ModList.get().isLoaded("tacz")){
            helper.assertTrue(item.isEmpty(),"Absent optional runtime never manufactures placeholder equipment");
            helper.succeed();return;
        }
        var body=EntityType.VILLAGER.create(helper.getLevel());
        try{
            helper.assertTrue(body!=null&&!item.isEmpty()
                            &&com.huntersandgates.immersion.OptionalTaczServiceItems.valid(item),
                    "Live optional native index produces an actual compatible game item");
            int ammo=com.huntersandgates.immersion.OptionalTaczServiceItems.rounds(item);
            helper.assertTrue(ammo>0&&ammo<=8
                            &&com.huntersandgates.immersion.OptionalTaczServiceItems.nativeOperatorConsumes(body),
                    "Ordinary actual NPC uses the native finite-ammunition operator");
            var encoded=item.save(helper.getLevel().registryAccess());
            var loaded=net.minecraft.world.item.ItemStack.parseOptional(helper.getLevel().registryAccess(),(net.minecraft.nbt.CompoundTag)encoded);
            helper.assertTrue(net.minecraft.world.item.ItemStack.matches(item,loaded)
                            &&com.huntersandgates.immersion.OptionalTaczServiceItems.rounds(loaded)==ammo,
                    "Native equipment retains all actual components and supply across serialization");
            helper.assertTrue(com.huntersandgates.immersion.OptionalTaczServiceItems.replenish(item).isEmpty(),
                    "Already loaded item cannot receive another supply");
        }finally{if(body!=null)body.discard();}
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_manhwa_immersion",timeoutTicks=60)
    public static void actualOptionalTaczEventAndDamageProvenance(GameTestHelper helper) throws Exception {
        boolean loaded=ModList.get().isLoaded("tacz");
        if(!loaded){
            helper.assertTrue(!Boolean.getBoolean("huntersgates.requireTacz"),
                    "Explicit TaCZ trial must load the actual optional candidate");
            helper.assertTrue(!OptionalTaczImmunity.registered(),"Absent optional mod needs no event listener");
            helper.succeed();
            return;
        }
        helper.assertTrue(OptionalTaczImmunity.registered(),"Actual native pre-hit listener registered");
        var level=helper.getLevel();
        var type=BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath("tacz","bullet"))
                .orElseThrow(()->new AssertionError("Candidate must register its actual projectile type"));
        Entity bullet=type.create(level);
        Mob goblin=SololevelingModEntities.GOBLIN_CLUB.get().create(level);
        Mob guard=MonsterEntities.GUARD.get().create(level);
        Mob escaped=EntityType.ZOMBIE.create(level);
        Mob pig=EntityType.PIG.create(level);
        Mob ordinaryHostile=EntityType.ZOMBIE.create(level);
        try(var civilian=TestHunters.unawakened(helper);var awakened=TestHunters.awakened(helper)){
            helper.assertTrue(bullet!=null&&MagicalBeastImmunity.isConventionalProjectile(bullet),
                    "Actual external projectile registry entry matches the optional provenance tag");
            escaped.getPersistentData().putUUID("hs_gate_break_id",UUID.randomUUID());
            var pre=Class.forName("com.tacz.guns.api.event.common.EntityHurtByGunEvent$Pre").asSubclass(Event.class);
            Constructor<? extends Event> ctor=pre.getConstructor(Entity.class,Entity.class,LivingEntity.class,
                    ResourceLocation.class,ResourceLocation.class,float.class,
                    Class.forName("org.apache.commons.lang3.tuple.Pair"),boolean.class,float.class,LogicalSide.class);
            // Public event fields do not require a real gun ID or loaded model for
            // this isolated contract test. No projectile is launched here.
            var fixtureId=ResourceLocation.fromNamespaceAndPath("huntersgates","test_event");
            for(var attacker: new LivingEntity[]{civilian.player,awakened.player,null}){
                for(var beast:new Mob[]{goblin,guard,escaped}){
                    Event hit=ctor.newInstance(bullet,beast,attacker,fixtureId,fixtureId,1f,null,false,1f,LogicalSide.SERVER);
                    NeoForge.EVENT_BUS.post(hit);
                    helper.assertTrue(((ICancellableEvent)hit).isCanceled(),
                            "Real TaCZ pre-event rejects conventional impact on a classified magical beast regardless of attacker");
                }
                for(var target:new Mob[]{pig,ordinaryHostile}){
                    Event hit=ctor.newInstance(bullet,target,attacker,fixtureId,fixtureId,1f,null,false,1f,LogicalSide.SERVER);
                    NeoForge.EVENT_BUS.post(hit);
                    helper.assertTrue(!((ICancellableEvent)hit).isCanceled(),
                            "The addon does not classify an ordinary target as a magical beast");
                }
            }
            Event client=ctor.newInstance(bullet,goblin,awakened.player,fixtureId,fixtureId,1f,null,false,1f,LogicalSide.CLIENT);
            NeoForge.EVENT_BUS.post(client);
            helper.assertTrue(!((ICancellableEvent)client).isCanceled(),"Client logical-side event does not mutate server hit policy");
            var damage=level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
            for(String id:new String[]{"bullet","bullet_ignore_armor","bullet_void","bullet_void_ignore_armor"}){
                var key=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath("tacz",id));
                var source=new DamageSource(damage.getHolderOrThrow(key),bullet,awakened.player);
                float before=goblin.getHealth();
                helper.assertTrue(MagicalBeastImmunity.isConventional(source)
                                &&!goblin.hurt(source,1)&&goblin.getHealth()==before,
                        "Actual TaCZ damage type is rejected before native health loss: "+id);
            }
            var disguised=new DamageSource(damage.getHolderOrThrow(DamageTypes.INDIRECT_MAGIC),bullet,awakened.player);
            helper.assertTrue(MagicalBeastImmunity.isConventional(disguised),
                    "Actual conventional projectile attribution survives a native magic-shaped damage source");
            float before=pig.getHealth();
            var ordinary=new DamageSource(damage.getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE,
                    ResourceLocation.fromNamespaceAndPath("tacz","bullet"))),bullet,civilian.player);
            helper.assertTrue(pig.hurt(ordinary,1)&&pig.getHealth()<before,
                    "Ordinary target can still take the actual external damage type");
        }finally{
            for(Entity entity:new Entity[]{bullet,goblin,guard,escaped,pig,ordinaryHostile})if(entity!=null)entity.discard();
        }
        helper.succeed();
    }
}
