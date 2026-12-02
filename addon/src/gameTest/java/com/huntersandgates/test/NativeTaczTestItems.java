package com.huntersandgates.test;

import com.huntersandgates.immersion.NativeTaczDuty;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Actual optional registry fixtures only; no production item generator. */
final class NativeTaczTestItems {
    private NativeTaczTestItems(){}
    record Pair(ItemStack weapon,ItemStack supply){}
    static Pair actualEmptyItem() throws ReflectiveOperationException {
        var api=Class.forName("com.tacz.guns.api.TimelessAPI");
        var entries=(Set<?>)api.getMethod("getAllCommonGunIndex").invoke(null);
        var builder=Class.forName("com.tacz.guns.api.item.builder.GunItemBuilder");
        var ammoBuilder=Class.forName("com.tacz.guns.api.item.builder.AmmoItemBuilder");
        var mode=Class.forName("com.tacz.guns.api.item.gun.FireMode");
        var semi=java.util.Arrays.stream(mode.getEnumConstants()).filter(value->value.toString().equals("SEMI")).findFirst().orElseThrow();
        for(var value:entries){
            if(!(value instanceof Map.Entry<?,?> entry)||!(entry.getKey() instanceof ResourceLocation id))continue;
            Object data=entry.getValue().getClass().getMethod("getGunData").invoke(entry.getValue());
            if(!((java.util.Collection<?>)data.getClass().getMethod("getFireModeSet").invoke(data)).contains(semi))continue;
            if(((Number)data.getClass().getMethod("getAmmoAmount").invoke(data)).intValue()<=0)continue;
            var ammoId=(ResourceLocation)data.getClass().getMethod("getAmmoId").invoke(data);
            if(ammoId==null)continue;
            Object gun=builder.getMethod("create").invoke(null);
            builder.getMethod("setId",ResourceLocation.class).invoke(gun,id);
            builder.getMethod("setFireMode",mode).invoke(gun,semi);
            builder.getMethod("setAmmoCount",int.class).invoke(gun,0);
            var weapon=(ItemStack)builder.getMethod("build").invoke(gun);
            Object ammo=ammoBuilder.getMethod("create").invoke(null);
            ammoBuilder.getMethod("setId",ResourceLocation.class).invoke(ammo,ammoId);
            ammoBuilder.getMethod("setCount",int.class).invoke(ammo,3);
            var supply=(ItemStack)ammoBuilder.getMethod("build").invoke(ammo);
            if(NativeTaczDuty.accepted(weapon)&&NativeTaczDuty.rounds(weapon)==0
                    &&NativeTaczDuty.acceptedSupply(supply)&&NativeTaczDuty.matchesSupply(weapon,supply))
                return new Pair(weapon,supply);
        }
        throw new AssertionError("Installed candidate has no matching native duty item and supply fixture");
    }
}
