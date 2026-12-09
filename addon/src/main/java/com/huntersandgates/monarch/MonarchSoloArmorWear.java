package com.huntersandgates.monarch;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.society.commerce.OwnedArmor;
import java.util.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.entity.HunterEntity;

/** Mob armor has no player durability owner. Actual personal guardian wounds
 * wear authenticated owned NPC armor; canceled hits and existing native wear
 * do not receive a second debit. No repair or Authority evidence is granted. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class MonarchSoloArmorWear {
    private record Piece(ItemStack original,int wear){}
    private record Hit(DamageSource source,long tick,Map<EquipmentSlot,Piece> armor){}
    private static final Map<HunterEntity,Hit> HITS=new WeakHashMap<>();
    private MonarchSoloArmorWear(){}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void incoming(LivingIncomingDamageEvent event){
        if(!(event.getEntity() instanceof HunterEntity hunter))return;
        HITS.remove(hunter);
        if(!MonarchSoloTrials.originalOpponentDamage(hunter,event.getSource())
                ||event.getSource().is(DamageTypeTags.BYPASSES_ARMOR))return;
        var armor=new EnumMap<EquipmentSlot,Piece>(EquipmentSlot.class);
        for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET)){
            var stack=hunter.getItemBySlot(slot);
            if(OwnedArmor.hasViewToken(stack)&&stack.isDamageableItem())armor.put(slot,new Piece(stack,stack.getDamageValue()));
        }
        if(!armor.isEmpty())HITS.put(hunter,new Hit(event.getSource(),hunter.level().getGameTime(),armor));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void damaged(LivingDamageEvent.Post event){
        if(!(event.getEntity() instanceof HunterEntity hunter))return;
        var hit=HITS.remove(hunter);
        if(hit==null||hit.source()!=event.getSource()||hit.tick()!=hunter.level().getGameTime()
                ||!Float.isFinite(event.getNewDamage())||event.getNewDamage()<=0
                ||!MonarchSoloTrials.originalOpponentDamage(hunter,event.getSource()))return;
        int wear=Math.max(1,(int)(Math.min(1024,event.getNewDamage())/4));
        for(var entry:hit.armor().entrySet()){
            var stack=hunter.getItemBySlot(entry.getKey());var original=entry.getValue();
            if(stack==original.original()&&stack.getDamageValue()==original.wear()
                    &&OwnedArmor.interceptNative(hunter,entry.getKey()))stack.hurtAndBreak(wear,hunter,entry.getKey());
        }
        OwnedArmor.captureAll(hunter);
    }
    @SubscribeEvent public static void clear(ServerTickEvent.Post event){
        HITS.keySet().removeIf(hunter->hunter.getServer()==event.getServer());
    }
}
