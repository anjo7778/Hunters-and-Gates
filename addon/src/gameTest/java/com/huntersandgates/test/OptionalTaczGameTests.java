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
    public static void exactOptionalDutyItemIdentityAndWarehouseViewRoundTrip(GameTestHelper helper)throws Exception{
        var projectionId=UUID.randomUUID();
        var ordinary=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER,3);
        ordinary.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Original test item"));
        var view=com.huntersandgates.immersion.DutyItemProjection.attach(ordinary,projectionId);
        helper.assertTrue(!view.isEmpty()&&!com.huntersandgates.immersion.DutyItemProjection.marked(ordinary)
                &&com.huntersandgates.immersion.DutyItemProjection.matches(view,projectionId)
                &&com.huntersandgates.immersion.DutyItemProjection.detach(view,UUID.randomUUID()).isEmpty(),
                "Temporary view requires its exact lot identity and never modifies the original");
        helper.assertTrue(net.minecraft.world.item.ItemStack.matches(ordinary,
                com.huntersandgates.immersion.DutyItemProjection.detach(view,projectionId)),
                "Detaching a view preserves native count and custom components");
        if(!ModList.get().isLoaded("tacz")){
            helper.assertTrue(!Boolean.getBoolean("huntersgates.requireTacz")
                    &&!com.huntersandgates.immersion.NativeTaczDuty.ready(),
                    "Optional absence leaves the native adapter unavailable");
            helper.succeed();return;
        }
        helper.assertTrue(com.huntersandgates.immersion.NativeTaczDuty.ready(),"Actual pinned duty item ABI links");
        var api=Class.forName("com.tacz.guns.api.TimelessAPI");
        var builder=Class.forName("com.tacz.guns.api.item.builder.GunItemBuilder");
        var index=(java.util.Set<?>)api.getMethod("getAllCommonGunIndex").invoke(null);
        var ids=new java.util.ArrayList<ResourceLocation>();
        for(Object value:index)if(value instanceof java.util.Map.Entry<?,?> row&&row.getKey() instanceof ResourceLocation id)ids.add(id);
        ids.sort(java.util.Comparator.comparing(ResourceLocation::toString));
        var firstByItem=new java.util.HashMap<net.minecraft.world.item.Item,net.minecraft.world.item.ItemStack>();
        net.minecraft.world.item.ItemStack first=null,second=null;
        for(var id:ids){
            Object instance=builder.getMethod("create").invoke(null);
            builder.getMethod("setId",ResourceLocation.class).invoke(instance,id);
            var item=(net.minecraft.world.item.ItemStack)builder.getMethod("build").invoke(instance);
            if(!com.huntersandgates.immersion.NativeTaczDuty.accepted(item))continue;
            var previous=firstByItem.putIfAbsent(item.getItem(),item);
            if(previous!=null&&!com.huntersandgates.immersion.NativeTaczDuty.sameDefinition(previous,item)){
                first=previous;second=item;break;
            }
        }
        helper.assertTrue(first!=null&&second!=null,"Pinned mod has distinct actual native definitions sharing one item registry identity");
        helper.assertTrue(first.is(second.getItem())&&!com.huntersandgates.immersion.NativeTaczDuty.sameDefinition(first,second),
                "Native definition identity prevents unrelated replacement entering the same lot");
        var nativeView=com.huntersandgates.immersion.DutyItemProjection.attach(first,projectionId);
        var saved=(net.minecraft.nbt.CompoundTag)nativeView.save(helper.getLevel().registryAccess());
        var restored=net.minecraft.world.item.ItemStack.parseOptional(helper.getLevel().registryAccess(),saved);
        helper.assertTrue(com.huntersandgates.immersion.NativeTaczDuty.sameDefinition(first,restored)
                &&com.huntersandgates.immersion.DutyItemProjection.matches(restored,projectionId)
                &&net.minecraft.world.item.ItemStack.matches(first,com.huntersandgates.immersion.DutyItemProjection.detach(restored,projectionId)),
                "Native view keeps its exact source through NBT and never leaks its temporary marker into the warehouse");
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_manhwa_immersion",timeoutTicks=60)
    public static void exactPaidSupplyUsesFiniteNativeEntityInventory(GameTestHelper helper)throws Exception{
        if(!ModList.get().isLoaded("tacz")){
            helper.assertTrue(!Boolean.getBoolean("huntersgates.requireTacz")
                    &&!com.huntersandgates.immersion.NativeTaczDuty.supplyReady(),
                    "Optional absence supplies no native inventory adapter");
            helper.succeed();return;
        }
        helper.assertTrue(com.huntersandgates.immersion.NativeTaczDuty.supplyReady(),
                "The actual optional inventory item ABI is available");
        var api=Class.forName("com.tacz.guns.api.TimelessAPI");
        var builder=Class.forName("com.tacz.guns.api.item.builder.AmmoItemBuilder");
        var indexes=(java.util.Set<?>)api.getMethod("getAllCommonAmmoIndex").invoke(null);
        net.minecraft.world.item.ItemStack original=net.minecraft.world.item.ItemStack.EMPTY;
        for(Object value:indexes){
            if(!(value instanceof java.util.Map.Entry<?,?> row)||!(row.getKey() instanceof ResourceLocation id))continue;
            Object instance=builder.getMethod("create").invoke(null);
            builder.getMethod("setId",ResourceLocation.class).invoke(instance,id);
            var candidate=(net.minecraft.world.item.ItemStack)builder.getMethod("build").invoke(instance);
            if(candidate.getMaxStackSize()>=3&&com.huntersandgates.immersion.NativeTaczDuty.supplyAccepted(candidate)){
                original=candidate.copyWithCount(3);break;
            }
        }
        helper.assertTrue(!original.isEmpty(),"An actual optional native supply item supports a finite test stack");
        var lotId=UUID.randomUUID();
        var view=com.huntersandgates.immersion.DutyItemProjection.attach(original,lotId);
        var civilian=EntityType.VILLAGER.create(helper.getLevel());
        var hunter=SololevelingModEntities.HUNTER.get().create(helper.getLevel());
        try{
            for(var body:new LivingEntity[]{civilian,hunter}){
                helper.assertTrue(body!=null&&body.getOffhandItem().isEmpty(),"Disposable native entity starts with an unused inventory slot");
                body.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND,view.copy());
                helper.assertTrue(com.huntersandgates.immersion.NativeTaczDuty.nativeInventoryOwnsView(body,body.getOffhandItem()),
                        "Native entity inventory exposes exactly one marked paid stack");
                var inventory=body.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.ENTITY,null);
                int slot=-1;
                for(int i=0;i<inventory.getSlots();i++)
                    if(net.minecraft.world.item.ItemStack.matches(inventory.getStackInSlot(i),body.getOffhandItem())){slot=i;break;}
                helper.assertTrue(slot>=0,"Original native inventory owns the observed slot");
                helper.assertTrue(inventory.extractItem(slot,1,true).getCount()==1&&body.getOffhandItem().getCount()==3,
                        "Native simulation is read-only");
                var extracted=inventory.extractItem(slot,1,false);
                var remaining=com.huntersandgates.immersion.DutyItemProjection.detach(body.getOffhandItem(),lotId);
                helper.assertTrue(extracted.getCount()==1&&remaining.getCount()==2
                        &&net.minecraft.world.item.ItemStack.isSameItemSameComponents(original,remaining)
                        &&original.getCount()==3,
                        "Native extraction removes exactly one original unit; warehouse reconciliation retains only two");
                inventory.extractItem(slot,2,false);
                helper.assertTrue(body.getOffhandItem().isEmpty()&&inventory.extractItem(slot,1,false).isEmpty(),
                        "Exhausted native finite inventory cannot produce another unit");
            }
        }finally{
            if(civilian!=null)civilian.discard();
            if(hunter!=null)hunter.discard();
        }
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
