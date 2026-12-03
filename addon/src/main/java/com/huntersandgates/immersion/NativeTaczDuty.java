package com.huntersandgates.immersion;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.solocraft.entity.HunterEntity;

/** Optional native Minecraft item behavior. TaCZ owns all ammunition and firing state.
 * No donor classes are linked when the optional mod is absent. */
public final class NativeTaczDuty {
    private static final String PROVENANCE="huntersgates:duty_conventional_actor";
    private static Api api;
    private static boolean failed;
    private static boolean supplyFailed;
    private static SupplyApi supplyApi;
    private record SupplyApi(Class<?> item,Class<?> box,Method id,Method index,Method compatible,
                             Method compatibleBox,Method reload,Method cancelReload,Method dataHolder,
                             Field reloadState,Method isReloading,Method isReloadFinishing){}
    private record Api(Class<?> gun,Class<?> operator,Method id,Method index,Method data,
                       Method reloadData,Method infinite,Method dummy,Method inventory,Method amount,
                       Method chamber,Method draw,Method shoot,Method bolt,Object needBolt,
                       Method checkAmmo,Method consumeAmmo){}
    private NativeTaczDuty(){}
    private static Api api(){
        if(failed||!ModList.get().isLoaded("tacz")||!OptionalTaczImmunity.registered())return null;
        if(api!=null)return api;
        try{
            Class<?> gun=Class.forName("com.tacz.guns.api.item.IGun");
            Class<?> operator=Class.forName("com.tacz.guns.api.entity.IGunOperator");
            Class<?> timeless=Class.forName("com.tacz.guns.api.TimelessAPI");
            Class<?> index=Class.forName("com.tacz.guns.resource.index.CommonGunIndex");
            Class<?> data=Class.forName("com.tacz.guns.resource.pojo.data.gun.GunData");
            Class<?> reloadData=Class.forName("com.tacz.guns.resource.pojo.data.gun.GunReloadData");
            Class<?> result=Class.forName("com.tacz.guns.api.entity.ShootResult");
            api=new Api(gun,operator,gun.getMethod("getGunId",ItemStack.class),
                    timeless.getMethod("getCommonGunIndex",ResourceLocation.class),
                    index.getMethod("getGunData"),data.getMethod("getReloadData"),reloadData.getMethod("isInfinite"),
                    gun.getMethod("useDummyAmmo",ItemStack.class),gun.getMethod("useInventoryAmmo",ItemStack.class),
                    gun.getMethod("getCurrentAmmoCount",ItemStack.class),gun.getMethod("hasBulletInBarrel",ItemStack.class),
                    operator.getMethod("draw",Supplier.class),operator.getMethod("shoot",Supplier.class,Supplier.class),
                    operator.getMethod("bolt"),result.getField("NEED_BOLT").get(null),
                    operator.getMethod("needCheckAmmo"),operator.getMethod("consumesAmmoOrNot"));
            return api;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException error){disable(error);return null;}
    }
    private static void disable(Throwable error){
        if(!failed)LogUtils.getLogger().warn("Optional native duty equipment ABI unavailable; preserving owned items and deferring use",error);
        failed=true;
    }
    public static boolean ready(){return api()!=null;}
    private static SupplyApi supplyApi(){
        var a=api();
        if(a==null||supplyFailed)return null;
        if(supplyApi!=null)return supplyApi;
        try{
            Class<?> item=Class.forName("com.tacz.guns.api.item.IAmmo");
            Class<?> box=Class.forName("com.tacz.guns.api.item.IAmmoBox");
            Class<?> timeless=Class.forName("com.tacz.guns.api.TimelessAPI");
            Class<?> dataHolder=Class.forName("com.tacz.guns.entity.shooter.ShooterDataHolder");
            Class<?> reloadState=Class.forName("com.tacz.guns.api.entity.ReloadState$StateType");
            return supplyApi=new SupplyApi(item,box,item.getMethod("getAmmoId",ItemStack.class),
                    timeless.getMethod("getCommonAmmoIndex",ResourceLocation.class),
                    item.getMethod("isAmmoOfGun",ItemStack.class,ItemStack.class),
                    box.getMethod("isAmmoBoxOfGun",ItemStack.class,ItemStack.class),
                    a.operator().getMethod("reload"),a.operator().getMethod("cancelReload"),
                    a.operator().getMethod("getDataHolder"),dataHolder.getField("reloadStateType"),
                    reloadState.getMethod("isReloading"),reloadState.getMethod("isReloadFinishing"));
        }catch(ReflectiveOperationException|LinkageError|RuntimeException error){disableSupply(error);return null;}
    }
    private static void disableSupply(Throwable error){
        if(!supplyFailed)LogUtils.getLogger().warn("Optional native duty supply ABI unavailable; preserving existing stock",error);
        supplyFailed=true;
    }
    public static boolean supplyReady(){return supplyApi()!=null;}
    public static boolean supplyAccepted(ItemStack stack){
        var a=supplyApi();
        if(a==null||stack==null||stack.isEmpty()||stack.getCount()>stack.getMaxStackSize()
                ||stack.getCount()>64||!a.item().isInstance(stack.getItem()))return false;
        try{
            return a.id().invoke(stack.getItem(),stack) instanceof ResourceLocation id
                    &&a.index().invoke(null,id) instanceof Optional<?> index&&index.isPresent();
        }catch(ReflectiveOperationException|RuntimeException error){disableSupply(error);return false;}
    }
    public static boolean compatibleSupply(ItemStack equipment,ItemStack supply){
        var a=supplyApi();
        if(a==null||!accepted(equipment)||!supplyAccepted(supply))return false;
        try{return Boolean.TRUE.equals(a.compatible().invoke(supply.getItem(),equipment,supply));}
        catch(ReflectiveOperationException|RuntimeException error){disableSupply(error);return false;}
    }
    /** Uses only the existing NeoForge entity inventory and the optional mod's own
     * reload implementation. An unsupported inventory never receives fabricated stock. */
    public static boolean nativeInventoryOwnsView(LivingEntity body,ItemStack view){
        if(!supplyReady()||body==null||view==null||view.isEmpty())return false;
        var cap=body.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.ENTITY,null);
        if(cap==null||cap.getSlots()>64)return false;
        int matches=0;
        for(int i=0;i<cap.getSlots();i++)if(ItemStack.matches(cap.getStackInSlot(i),view))matches++;
        return matches==1;
    }
    private static boolean exclusiveNativeSupply(LivingEntity body,ItemStack view,SupplyApi s)
            throws ReflectiveOperationException{
        return nativeInventoryOwnsView(body,view)&&noOtherNativeSupply(body,view,s);
    }
    private static boolean noOtherNativeSupply(LivingEntity body,ItemStack view,SupplyApi s)
            throws ReflectiveOperationException{
        var cap=body.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.ENTITY,null);
        if(cap==null||cap.getSlots()>64)return false;
        var hand=body.getMainHandItem();
        for(int i=0;i<cap.getSlots();i++){
            var stack=cap.getStackInSlot(i);
            if(stack.isEmpty()||ItemStack.matches(stack,view))continue;
            Object source=stack.getItem();
            // Native reload scans both loose ammunition and ammunition boxes.
            // A competing source need not satisfy our market admission policy.
            if(s.item().isInstance(source)
                    &&!Boolean.FALSE.equals(s.compatible().invoke(source,hand,stack)))return false;
            if(s.box().isInstance(source)
                    &&!Boolean.FALSE.equals(s.compatibleBox().invoke(source,hand,stack)))return false;
        }
        return true;
    }
    /** Revalidate delayed native extraction before the living entity ticks.
     * Read the authoritative native state: the synchronized state can lag a
     * reload started during the preceding post-tick. False requires releasing
     * the duty view; native cancelReload alone may not interrupt every definition. */
    public static boolean permitsNativeReplenishmentTick(LivingEntity body,ItemStack view){
        var a=api();var s=supplyApi();
        if(a==null||s==null||!managed(body)||!a.operator().isInstance(body))return false;
        try{
            Object state=s.reloadState().get(s.dataHolder().invoke(body));
            if(Boolean.FALSE.equals(s.isReloading().invoke(state)))return true;
            if(!Boolean.TRUE.equals(a.checkAmmo().invoke(body))
                    ||!Boolean.TRUE.equals(a.consumeAmmo().invoke(body)))return false;
            if(compatibleSupply(body.getMainHandItem(),view)&&exclusiveNativeSupply(body,view,s))return true;
            // Native default reload consumes on the feeding -> finishing
            // transition. Let its finishing phase complete after the paid stack
            // is exhausted, while still rejecting every unowned native source.
            return view.isEmpty()&&Boolean.TRUE.equals(s.isReloadFinishing().invoke(state))
                    &&noOtherNativeSupply(body,ItemStack.EMPTY,s);
        }catch(ReflectiveOperationException|RuntimeException error){disableSupply(error);return false;}
    }
    public static void replenishFromNativeInventory(LivingEntity body,ItemStack view){
        var a=api();var s=supplyApi();
        if(a==null||s==null||!managed(body)||!a.operator().isInstance(body)
                ||!compatibleSupply(body.getMainHandItem(),view))return;
        // Refuse another matching native inventory source; the paid view is the
        // only supply this integration is allowed to ask the optional mod to use.
        try{
            var hand=body.getMainHandItem();
            if(!exclusiveNativeSupply(body,view,s))return;
            if(!Boolean.TRUE.equals(a.checkAmmo().invoke(body))||!Boolean.TRUE.equals(a.consumeAmmo().invoke(body))
                    ||((Number)a.amount().invoke(hand.getItem(),hand)).intValue()>0
                    ||Boolean.TRUE.equals(a.chamber().invoke(hand.getItem(),hand)))return;
            s.reload().invoke(body);
        }catch(ReflectiveOperationException|RuntimeException error){disableSupply(error);}
    }
    public static void cancelNativeReplenishment(LivingEntity body){
        var a=api();var s=supplyApi();
        if(a==null||s==null||!managed(body)||!a.operator().isInstance(body))return;
        try{s.cancelReload().invoke(body);}
        catch(ReflectiveOperationException|RuntimeException error){disableSupply(error);}
    }
    public static boolean accepted(ItemStack item){
        var a=api();
        if(a==null||item==null||item.isEmpty()||item.getCount()!=1||!a.gun().isInstance(item.getItem()))return false;
        try{
            Object gun=item.getItem();
            if(!(a.id().invoke(gun,item) instanceof ResourceLocation id)
                    ||!(a.index().invoke(null,id) instanceof Optional<?> found)||found.isEmpty())return false;
            Object data=a.data().invoke(found.get());
            Object reloadData=a.reloadData().invoke(data);
            return Boolean.FALSE.equals(a.infinite().invoke(reloadData))
                    &&!Boolean.TRUE.equals(a.dummy().invoke(gun,item))
                    &&!Boolean.TRUE.equals(a.inventory().invoke(gun,item));
        }catch(ReflectiveOperationException|RuntimeException error){disable(error);return false;}
    }
    /** The native item registry alone does not distinguish definitions in TaCZ. */
    public static boolean sameDefinition(ItemStack original,ItemStack actual){
        var a=api();
        if(a==null||original==null||actual==null||original.isEmpty()||actual.isEmpty()
                ||original.getCount()!=1||actual.getCount()!=1||!actual.is(original.getItem())
                ||!a.gun().isInstance(original.getItem()))return false;
        try{
            return a.id().invoke(original.getItem(),original) instanceof ResourceLocation id
                    &&id.equals(a.id().invoke(actual.getItem(),actual));
        }catch(ReflectiveOperationException|RuntimeException error){disable(error);return false;}
    }
    public static boolean managed(Entity actor){return actor!=null&&actor.getPersistentData().getBoolean(PROVENANCE);}
    public static boolean permitsImpact(Entity actor,Entity target){
        if(!managed(actor))return true;
        return actor instanceof LivingEntity living&&target instanceof Mob&&target instanceof Enemy
                &&!(target instanceof HunterEntity)&&living.getLastHurtByMob()==target
                &&!MagicalBeastImmunity.isMagicalBeast(target);
    }
    public static boolean draw(LivingEntity body){
        var a=api();
        if(a==null||!a.operator().isInstance(body)||!accepted(body.getMainHandItem()))return false;
        try{
            a.draw().invoke(body,(Supplier<ItemStack>)body::getMainHandItem);
            body.getPersistentData().putBoolean(PROVENANCE,true);
            return true;
        }catch(ReflectiveOperationException|RuntimeException error){disable(error);return false;}
    }
    /** Respond only to an actual ordinary hostile mob which recently damaged this game NPC.
     * No human targets, magical beasts, invented damage or replenishment. */
    public static void defend(Mob body){
        var a=api();var target=body.getLastHurtByMob();var item=body.getMainHandItem();
        if(a==null||target==null||!managed(body)||!target.isAlive()||!permitsImpact(body,target)
                ||target.level()!=body.level()||body.tickCount-body.getLastHurtByMobTimestamp()>100
                ||body.distanceToSqr(target)>64||!body.hasLineOfSight(target)
                ||!accepted(item)||!a.operator().isInstance(body))return;
        try{
            Object gun=item.getItem();
            if(!Boolean.TRUE.equals(a.checkAmmo().invoke(body))||!Boolean.TRUE.equals(a.consumeAmmo().invoke(body)))return;
            if(((Number)a.amount().invoke(gun,item)).intValue()<=0&&!Boolean.TRUE.equals(a.chamber().invoke(gun,item)))return;
            body.lookAt(EntityAnchorArgument.Anchor.EYES,target.getEyePosition());
            Object result=a.shoot().invoke(body,(Supplier<Float>)body::getXRot,(Supplier<Float>)body::getYRot);
            if(result==a.needBolt())a.bolt().invoke(body);
        }catch(ReflectiveOperationException|RuntimeException error){disable(error);}
    }
}
