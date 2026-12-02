package com.huntersandgates.immersion;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** Optional Minecraft-only native item factory and operator. Never links TaCZ when absent. */
public final class OptionalTaczServiceItems {
    private static Api api;
    private static boolean disabled;
    private OptionalTaczServiceItems(){}

    private record Api(Class<?> gun,Class<?> operator,Class<?> mode,Class<?> builder,Class<?> timeless,
                       Method id,Method inventory,Method dummy,Method rounds,Method chamber,Method setRounds,
                       Method getIndex,Method checkAmmo,Method consume,Method draw,Method shoot){
        static Api load() throws ReflectiveOperationException{
            Class<?> gun=Class.forName("com.tacz.guns.api.item.IGun");
            Class<?> op=Class.forName("com.tacz.guns.api.entity.IGunOperator");
            Class<?> mode=Class.forName("com.tacz.guns.api.item.gun.FireMode");
            Class<?> builder=Class.forName("com.tacz.guns.api.item.builder.GunItemBuilder");
            Class<?> timeless=Class.forName("com.tacz.guns.api.TimelessAPI");
            return new Api(gun,op,mode,builder,timeless,gun.getMethod("getGunId",ItemStack.class),
                    gun.getMethod("useInventoryAmmo",ItemStack.class),gun.getMethod("useDummyAmmo",ItemStack.class),
                    gun.getMethod("getCurrentAmmoCount",ItemStack.class),gun.getMethod("hasBulletInBarrel",ItemStack.class),
                    gun.getMethod("setCurrentAmmoCount",ItemStack.class,int.class),
                    timeless.getMethod("getCommonGunIndex",ResourceLocation.class),
                    op.getMethod("needCheckAmmo"),op.getMethod("consumesAmmoOrNot"),
                    op.getMethod("draw",Supplier.class),op.getMethod("shoot",Supplier.class,Supplier.class));
        }
    }
    private static Api runtime(){
        if(disabled||!ModList.get().isLoaded("tacz")||!OptionalTaczImmunity.registered())return null;
        try{if(api==null)api=Api.load();return api;}
        catch(ReflectiveOperationException|LinkageError|RuntimeException invalid){disable(invalid);return null;}
    }
    private static void disable(Throwable failure){
        if(!disabled)LogUtils.getLogger().warn("Optional Minecraft service equipment paused: native API mismatch",failure);
        disabled=true;
    }
    private static Object call(Object target,String method,Class<?>[] parameters,Object... args)throws ReflectiveOperationException{
        return target.getClass().getMethod(method,parameters).invoke(target,args);
    }
    private static Object call(Object target,String method)throws ReflectiveOperationException{
        return call(target,method,new Class<?>[0]);
    }
    private static Object semi(Api a){
        return Arrays.stream(a.mode.getEnumConstants()).filter(e->((Enum<?>)e).name().equals("SEMI")).findFirst().orElseThrow();
    }
    /** Native gameplay data is the authority; decline special projectile, charge,
     * unsupported ammunition and scripted nonstandard operator configurations. */
    private static int capacity(Api a,ResourceLocation id)throws ReflectiveOperationException{
        if(id==null||!id.getNamespace().equals("tacz"))return 0;
        Object index=((Optional<?>)a.getIndex.invoke(null,id)).orElse(null);
        if(index==null)return 0;
        Object gun=call(index,"getGunData"),mode=semi(a);
        if(!((List<?>)call(gun,"getFireModeSet")).contains(mode)
                ||((Enum<?>)call(gun,"getBolt")).name().equals("MANUAL_ACTION")
                ||call(gun,"getChargeData",new Class<?>[]{a.mode},mode)!=null)return 0;
        Object bullet=call(gun,"getBulletData"),explosion=call(bullet,"getExplosionData");
        if(explosion!=null&&(Boolean)call(explosion,"isExplode"))return 0;
        if(((Number)call(bullet,"getBulletAmount")).intValue()!=1)return 0;
        return Math.clamp(((Number)call(gun,"getAmmoAmount")).intValue(),0,8);
    }
    private static ResourceLocation id(Api a,ItemStack stack)throws ReflectiveOperationException{
        return (ResourceLocation)a.id.invoke(stack.getItem(),stack);
    }
    private static boolean valid(Api a,ItemStack stack)throws ReflectiveOperationException{
        return !stack.isEmpty()&&stack.getCount()==1&&a.gun.isInstance(stack.getItem())
                &&!(Boolean)a.inventory.invoke(stack.getItem(),stack)
                &&!(Boolean)a.dummy.invoke(stack.getItem(),stack)
                &&capacity(a,id(a,stack))>0;
    }
    public static boolean valid(ItemStack stack){
        Api a=runtime();if(a==null)return false;
        try{return valid(a,stack);}catch(ReflectiveOperationException|RuntimeException invalid){disable(invalid);return false;}
    }
    /** One actual native loaded item from the live game index, no hard-coded donor model. */
    public static ItemStack create(){
        Api a=runtime();if(a==null)return ItemStack.EMPTY;
        try{
            Set<?> entries=(Set<?>)a.timeless.getMethod("getAllCommonGunIndex").invoke(null);
            var ids=entries.stream().filter(Map.Entry.class::isInstance).map(Map.Entry.class::cast)
                    .map(Map.Entry::getKey).filter(ResourceLocation.class::isInstance).map(ResourceLocation.class::cast)
                    .sorted(Comparator.comparing(ResourceLocation::toString)).limit(512).toList();
            for(var id:ids){
                int count=capacity(a,id);if(count<=0)continue;
                Object builder=a.builder.getMethod("create").invoke(null);
                call(builder,"setId",new Class<?>[]{ResourceLocation.class},id);
                call(builder,"setFireMode",new Class<?>[]{a.mode},semi(a));
                call(builder,"setAmmoCount",new Class<?>[]{int.class},count);
                ItemStack item=(ItemStack)call(builder,"build");
                if(valid(a,item)&&rounds(a,item)==count)return item;
            }
        }catch(ReflectiveOperationException|LinkageError|RuntimeException invalid){disable(invalid);}
        return ItemStack.EMPTY;
    }
    private static int rounds(Api a,ItemStack stack)throws ReflectiveOperationException{
        int n=(Integer)a.rounds.invoke(stack.getItem(),stack);
        if(n<0||n>1024)return -1;
        return n+((Boolean)a.chamber.invoke(stack.getItem(),stack)?1:0);
    }
    public static int rounds(ItemStack stack){
        Api a=runtime();if(a==null)return -1;
        try{return valid(a,stack)?rounds(a,stack):-1;}
        catch(ReflectiveOperationException|RuntimeException invalid){disable(invalid);return -1;}
    }
    public static boolean sameIssuedItem(ItemStack before,ItemStack after){
        Api a=runtime();if(a==null)return false;
        try{return valid(a,before)&&valid(a,after)&&before.is(after.getItem())&&id(a,before).equals(id(a,after));}
        catch(ReflectiveOperationException|RuntimeException invalid){disable(invalid);return false;}
    }
    /** Paid station supply only, caller commits the city transaction before publishing the item. */
    public static ItemStack replenish(ItemStack item){
        Api a=runtime();if(a==null)return ItemStack.EMPTY;
        try{
            if(!valid(a,item)||rounds(a,item)!=0)return ItemStack.EMPTY;
            ItemStack copy=item.copy();a.setRounds.invoke(copy.getItem(),copy,capacity(a,id(a,copy)));
            return rounds(a,copy)>0?copy:ItemStack.EMPTY;
        }catch(ReflectiveOperationException|RuntimeException invalid){disable(invalid);return ItemStack.EMPTY;}
    }
    public static boolean nativeOperatorConsumes(LivingEntity actor){
        Api a=runtime();if(a==null||!a.operator.isInstance(actor))return false;
        try{return (Boolean)a.checkAmmo.invoke(actor)&&(Boolean)a.consume.invoke(actor);}
        catch(ReflectiveOperationException|RuntimeException invalid){disable(invalid);return false;}
    }
    public static boolean draw(LivingEntity actor){
        Api a=runtime();if(a==null||!nativeOperatorConsumes(actor)||!valid(actor.getMainHandItem()))return false;
        try{a.draw.invoke(actor,(Supplier<ItemStack>)actor::getMainHandItem);return true;}
        catch(ReflectiveOperationException|RuntimeException invalid){disable(invalid);return false;}
    }
    /** Use the native Minecraft living-entity action and its own ammunition/cooldown logic. */
    public static void defend(LivingEntity actor,LivingEntity hostile){
        Api a=runtime();
        if(a==null||actor.level().isClientSide||!nativeOperatorConsumes(actor)
                ||!valid(actor.getMainHandItem())||rounds(actor.getMainHandItem())<=0)return;
        try{
            actor.lookAt(EntityAnchorArgument.Anchor.EYES,hostile.getEyePosition());
            a.shoot.invoke(actor,(Supplier<Float>)actor::getXRot,(Supplier<Float>)actor::getYRot);
        }catch(ReflectiveOperationException|RuntimeException invalid){disable(invalid);}
    }
}
