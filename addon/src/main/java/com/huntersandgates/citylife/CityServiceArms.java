package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.immersion.MagicalBeastImmunity;
import com.huntersandgates.immersion.OptionalTaczServiceItems;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.tournament.TournamentService;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import static com.huntersandgates.citylife.CityLifeState.*;

/** Original city identity owns the exact issued game item. Held equipment is a
 * non-droppable view, synchronized when native TaCZ consumes ammunition. */
public final class CityServiceArms {
    private static final String OWNER="huntersgates_service_view";
    private record Bound(String saved,ItemStack snapshot,boolean drawn){}
    private static final Map<Villager,Bound> VIEWS=new WeakHashMap<>();
    private CityServiceArms(){}

    public static boolean isView(ItemStack item){
        return !item.isEmpty()&&item.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().hasUUID(OWNER);
    }
    private static boolean owns(ItemStack item,UUID id){
        var tag=item.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        return tag.hasUUID(OWNER)&&tag.getUUID(OWNER).equals(id);
    }
    private static ItemStack mark(ItemStack item,UUID id){
        var tag=item.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        tag.putUUID(OWNER,id);item.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));return item;
    }
    private static String encode(ServerLevel level,ItemStack item){return item.save(level.registryAccess()).toString();}
    private static ItemStack decode(ServerLevel level,String value){
        if(value.isEmpty())return ItemStack.EMPTY;
        try{return ItemStack.parseOptional(level.registryAccess(),TagParser.parseTag(value));}
        catch(Exception invalid){return ItemStack.EMPTY;}
    }
    private static boolean bodyMatches(ServerLevel level,Civilian c,Villager body){
        return level.dimension().equals(Level.OVERWORLD)&&level.getServer().isSameThread()
                &&body.level()==level&&body.getUUID().equals(c.id)
                &&body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG);
    }
    private static boolean onDuty(Civilian c){
        return serviceJob(c.job)&&c.health>=16&&c.trip==null
                &&(c.routine==Routine.WORKING||c.routine==Routine.RESPONDING);
    }
    private static void clearView(Villager body){
        VIEWS.remove(body);
        if(isView(body.getMainHandItem()))body.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
    }

    /** Sync only the bound original item and never increase the saved supply. */
    static void flush(ServerLevel level,CityLifeState state,Civilian c,Villager body){
        if(!bodyMatches(level,c,body)||c.serviceItem.isEmpty())return;
        ItemStack hand=body.getMainHandItem();
        if(!owns(hand,c.id))return;
        Bound bound=VIEWS.get(body);
        ItemStack saved=bound!=null&&bound.saved.equals(c.serviceItem)?bound.snapshot:decode(level,c.serviceItem);
        if(ItemStack.matches(hand,saved))return;
        int before=OptionalTaczServiceItems.rounds(saved),after=OptionalTaczServiceItems.rounds(hand);
        if(before<0||after<0||after>before||!OptionalTaczServiceItems.sameIssuedItem(saved,hand)){
            clearView(body);return;
        }
        String replacement=encode(level,hand);
        if(state.updateServiceEquipment(c.id,c.serviceItem,replacement)){
            VIEWS.put(body,new Bound(replacement,hand.copy(),bound!=null&&bound.drawn));
            SocietyServices.changed(level.getServer());
        }else clearView(body);
    }

    static void tick(ServerLevel level,CityLifeState state,Civilian c,Villager body){
        if(!bodyMatches(level,c,body)||level.getEntity(c.id)!=body||!body.isAlive())return;
        if(!serviceJob(c.job)&&c.serviceItem.isEmpty()&&!isView(body.getMainHandItem()))return;
        flush(level,state,c,body);
        if(!onDuty(c)||body.isPassenger()||TrainingService.active(body)||TournamentService.protectedEntity(body)){
            clearView(body);return;
        }
        // Keep the native renderer/foreign equipment owner intact.
        if(!body.getMainHandItem().isEmpty()&&!isView(body.getMainHandItem()))return;
        if(!OptionalTaczServiceItems.nativeOperatorConsumes(body)){clearView(body);return;}
        // Procurement and any new issued supply require the actual staffed facility,
        // existing employer budget and a new society day. No field refill.
        if(body.tickCount%20==0&&c.routine==Routine.WORKING&&c.location.equals(c.workplace)
                &&c.lastServiceSupplyCycle<CityLifeService.cycle(level.getServer())&&body.getLastDamageSource()==null){
            var station=InfrastructureServer.facility(level,c.workplace).orElse(null);
            if(station!=null&&InfrastructureServer.isReady(level,station.id())
                    &&station.usableBounds().contains(body.position())){
                ItemStack prior=decode(level,c.serviceItem);
                ItemStack supplied=c.serviceItem.isEmpty()?OptionalTaczServiceItems.create()
                        :OptionalTaczServiceItems.replenish(prior);
                if(!supplied.isEmpty()){
                    String replacement=encode(level,mark(supplied,c.id));
                    if(state.purchaseServiceEquipment(c.id,c.serviceItem,replacement,CityLifeService.cycle(level.getServer()))){
                        clearView(body);SocietyServices.changed(level.getServer());
                    }
                }
            }
        }
        if(c.serviceItem.isEmpty()){clearView(body);return;}
        Bound bound=VIEWS.get(body);
        if(bound==null||!bound.saved.equals(c.serviceItem)||!owns(body.getMainHandItem(),c.id)){
            ItemStack original=decode(level,c.serviceItem);
            if(!owns(original,c.id)||!OptionalTaczServiceItems.valid(original)){clearView(body);return;}
            body.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            body.setDropChance(EquipmentSlot.MAINHAND,0f);
            bound=new Bound(c.serviceItem,original.copy(),OptionalTaczServiceItems.draw(body));
            VIEWS.put(body,bound);
        }
        if(!bound.drawn||body.tickCount%20!=0||body.isNoAi()||OptionalTaczServiceItems.rounds(body.getMainHandItem())<=0)return;
        // Ordinary hostile Minecraft creature that actually attacked this
        // officer. Never dispatch against players, residents, or magical beasts.
        LivingEntity attacker=body.getLastHurtByMob();
        if(attacker==null||!(attacker instanceof Enemy)||!attacker.isAlive()
                ||attacker.level()!=level||body.tickCount-body.getLastHurtByMobTimestamp()>100
                ||body.distanceToSqr(attacker)>64||!body.hasLineOfSight(attacker)
                ||MagicalBeastImmunity.isMagicalBeast(attacker)||TournamentService.protectedEntity(attacker)
                ||!TrainingService.allowedTarget(body,attacker))return;
        OptionalTaczServiceItems.defend(body,attacker);
        flush(level,state,c,body);
    }
    static void stopped(MinecraftServer server){VIEWS.keySet().removeIf(body->body.getServer()==server);}
}
