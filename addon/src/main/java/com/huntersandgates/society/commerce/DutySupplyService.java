package com.huntersandgates.society.commerce;

import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.immersion.DutyItemProjection;
import com.huntersandgates.immersion.NativeTaczDuty;
import com.huntersandgates.society.SocietyServices;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** A single finite paid native inventory stack; never replaces unrelated gear,
 * owns no second permanent inventory, and never creates additional stock. */
final class DutySupplyService {
    private static final String VIEW="huntersgates:duty_supply_view";
    private DutySupplyService(){}
    static boolean projected(Mob body){return body.getPersistentData().hasUUID(VIEW);}
    /** Main-hand authority has already been checked by the duty owner. Native
     * feed happens later inside the entity tick, so reject a changed source now. */
    static void beforeNativeTick(Mob body,ServerLevel level,Owner owner,CommerceState state){
        if(projected(body))capture(body,level,owner,state);
        var view=projected(body)?body.getOffhandItem():ItemStack.EMPTY;
        if(!NativeTaczDuty.permitsNativeReplenishmentTick(body,view))DutyArmamentService.release(body);
    }
    /** Called only after the main-hand duty authority has been validated. */
    static boolean retainNativeHand(Mob body,ServerLevel level,Owner owner,CommerceState state){
        if(!projected(body))return false;
        if(capture(body,level,owner,state)&&NativeTaczDuty.supplyReady()
                &&NativeTaczDuty.compatibleSupply(body.getMainHandItem(),body.getOffhandItem())
                &&NativeTaczDuty.nativeInventoryOwnsView(body,body.getOffhandItem()))return true;
        release(body);return false;
    }
    static void tick(Mob body,ServerLevel level,Owner owner,CommerceState state){
        if(projected(body)&&!capture(body,level,owner,state))return;
        if(!NativeTaczDuty.supplyReady()){release(body);return;}
        if(Math.floorMod(body.tickCount+body.getId(),20)!=0)return;
        if(projected(body)){
            NativeTaczDuty.replenishFromNativeInventory(body,body.getOffhandItem());
            return;
        }
        if(!body.getOffhandItem().isEmpty())return;
        for(var lot:state.lots.values()){
            if(!lot.dutyArmament||!lot.dutySupply||lot.status!=LotStatus.STORED||!owner.equals(lot.owner))continue;
            var original=ItemStack.parseOptional(level.registryAccess(),lot.stack);
            if(!NativeTaczDuty.compatibleSupply(body.getMainHandItem(),original))continue;
            var view=DutyItemProjection.attach(original,lot.id);
            if(view.isEmpty())continue;
            body.setItemSlot(EquipmentSlot.OFFHAND,view);
            if(!NativeTaczDuty.nativeInventoryOwnsView(body,view)){
                body.setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);return;
            }
            body.setDropChance(EquipmentSlot.OFFHAND,0f);
            body.getPersistentData().putUUID(VIEW,lot.id);
            return;
        }
    }
    private static boolean capture(Mob body,ServerLevel level,Owner owner,CommerceState state){
        if(!projected(body))return false;
        UUID id=body.getPersistentData().getUUID(VIEW);
        var lot=state.lots.get(id);
        if(lot==null||!lot.dutyArmament||!lot.dutySupply||lot.status!=LotStatus.STORED||!lot.owner.equals(owner)){
            discardStaleView(body);return false;
        }
        // Reconcile an existing exact stack even when the optional method
        // adapter is disabled. A missing registry preserves raw escrow.
        var original=ItemStack.parseOptional(level.registryAccess(),lot.stack);
        if(original.isEmpty()){discardStaleView(body);return false;}
        var held=body.getOffhandItem();
        var exact=DutyItemProjection.detach(held,id);
        if(exact.isEmpty()||!ItemStack.isSameItemSameComponents(original,exact)||exact.getCount()>original.getCount()){
            // The finite stack was consumed or replaced. Never restore it or
            // appropriate an unrelated off-hand item into this warehouse lot.
            if(DutyItemProjection.matches(held,id))body.setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);
            body.getPersistentData().remove(VIEW);
            lot.stack=new CompoundTag();lot.status=LotStatus.CLAIMED;
            state.changed();SocietyServices.changed(level.getServer());return false;
        }
        var current=(CompoundTag)exact.save(level.registryAccess());
        if(!current.equals(lot.stack)){lot.stack=current;state.changed();SocietyServices.changed(level.getServer());}
        return true;
    }
    private static Owner owner(Mob body,ServerLevel level){
        if(body instanceof Villager&&body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG))return Owner.civilian(body.getUUID());
        if(body instanceof HunterEntity hunter&&HunterPresenceManager.isSocietyCombatant(hunter)){
            var profile=HunterPresenceManager.profileFor(SocietyServices.nativeData(level.getServer()),hunter);
            if(profile!=null&&body.getUUID().equals(profile.presenceEntityId))return Owner.hunter(profile.hunterId);
        }
        return null;
    }
    static void release(Mob body){
        if(!projected(body)||!(body.level() instanceof ServerLevel level))return;
        NativeTaczDuty.cancelNativeReplenishment(body);
        var services=SocietyServices.state(level.getServer());
        if(services!=null)capture(body,level,owner(body,level),services.commerce());
        discardStaleView(body);
    }
    static void discardStaleView(Entity entity){
        if(entity instanceof Mob body&&projected(body)){
            UUID id=body.getPersistentData().getUUID(VIEW);
            if(DutyItemProjection.matches(body.getOffhandItem(),id))body.setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);
            body.getPersistentData().remove(VIEW);
        }
    }
}
