package com.huntersandgates.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.equipment.RangedWeaponContent;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Reuse native draw/load predicates for the newly registered item identities. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class RangedWeaponModels {
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){
        event.enqueueWork(()->{
            for(var d:RangedWeaponContent.all()){
                var item=BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,d.id()));
                boolean crossbow=d.form().equals("crossbow");
                ItemProperties.register(item,ResourceLocation.withDefaultNamespace("pull"),(stack,level,entity,seed)->{
                    if(entity==null||entity.getUseItem()!=stack||!entity.isUsingItem())return 0F;
                    if(crossbow&&CrossbowItem.isCharged(stack))return 0F;
                    int charge=crossbow?CrossbowItem.getChargeDuration(stack,entity):20;
                    return (float)(stack.getUseDuration(entity)-entity.getUseItemRemainingTicks())/Math.max(1,charge);
                });
                ItemProperties.register(item,ResourceLocation.withDefaultNamespace("pulling"),(stack,level,entity,seed)->
                    entity!=null&&entity.isUsingItem()&&entity.getUseItem()==stack&&(!crossbow||!CrossbowItem.isCharged(stack))?1F:0F);
                if(crossbow){
                    ItemProperties.register(item,ResourceLocation.withDefaultNamespace("charged"),(stack,level,entity,seed)->
                        CrossbowItem.isCharged(stack)?1F:0F);
                    ItemProperties.register(item,ResourceLocation.withDefaultNamespace("firework"),(stack,level,entity,seed)->
                        stack.getOrDefault(DataComponents.CHARGED_PROJECTILES,ChargedProjectiles.EMPTY).contains(Items.FIREWORK_ROCKET)?1F:0F);
                }
            }
        });
    }
    private RangedWeaponModels(){}
}
