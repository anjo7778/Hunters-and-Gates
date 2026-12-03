package com.huntersandgates.immersion;

import com.mojang.logging.LogUtils;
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
    private record Api(Class<?> gun,Class<?> operator,Method id,Method index,Method dummy,
                       Method inventory,Method amount,Method chamber,Method draw,Method shoot,
                       Method checkAmmo,Method consumeAmmo){}
    private NativeTaczDuty(){}
    private static Api api(){
        if(failed||!ModList.get().isLoaded("tacz")||!OptionalTaczImmunity.registered())return null;
        if(api!=null)return api;
        try{
            Class<?> gun=Class.forName("com.tacz.guns.api.item.IGun");
            Class<?> operator=Class.forName("com.tacz.guns.api.entity.IGunOperator");
            Class<?> timeless=Class.forName("com.tacz.guns.api.TimelessAPI");
            api=new Api(gun,operator,gun.getMethod("getGunId",ItemStack.class),
                    timeless.getMethod("getCommonGunIndex",ResourceLocation.class),
                    gun.getMethod("useDummyAmmo",ItemStack.class),gun.getMethod("useInventoryAmmo",ItemStack.class),
                    gun.getMethod("getCurrentAmmoCount",ItemStack.class),gun.getMethod("hasBulletInBarrel",ItemStack.class),
                    operator.getMethod("draw",Supplier.class),operator.getMethod("shoot",Supplier.class,Supplier.class),
                    operator.getMethod("needCheckAmmo"),operator.getMethod("consumesAmmoOrNot"));
            return api;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException error){disable(error);return null;}
    }
    private static void disable(Throwable error){
        if(!failed)LogUtils.getLogger().warn("Optional native duty equipment ABI unavailable; preserving owned items and deferring use",error);
        failed=true;
    }
    public static boolean ready(){return api()!=null;}
    public static boolean accepted(ItemStack item){
        var a=api();
        if(a==null||item==null||item.isEmpty()||item.getCount()!=1||!a.gun().isInstance(item.getItem()))return false;
        try{
            Object gun=item.getItem();
            return a.id().invoke(gun,item) instanceof ResourceLocation id
                    &&a.index().invoke(null,id) instanceof Optional<?> found&&found.isPresent()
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
            a.shoot().invoke(body,(Supplier<Float>)body::getXRot,(Supplier<Float>)body::getYRot);
        }catch(ReflectiveOperationException|RuntimeException error){disable(error);}
    }
}
