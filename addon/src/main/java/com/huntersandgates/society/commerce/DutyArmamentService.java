package com.huntersandgates.society.commerce;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.ui.CityInstitutionService;
import com.huntersandgates.citylife.TrainingService;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.immersion.NativeTaczDuty;
import com.huntersandgates.immersion.ProfessionDutyService;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** Existing civilian wallets and the exact native warehouse own these items.
 * A loaded hand is only a view, never a second saved inventory or free supply. */
public final class DutyArmamentService {
    private static final String VIEW="huntersgates:duty_armament_view";
    private static final String STACK_VIEW="huntersgates_duty_view_lot";
    private DutyArmamentService(){}
    private static UUID viewId(ItemStack stack){
        if(stack.isEmpty())return null;
        CompoundTag tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        return tag.hasUUID(STACK_VIEW)?tag.getUUID(STACK_VIEW):null;
    }
    public static boolean isViewStack(ItemStack item){return viewId(item)!=null;}
    private static ItemStack projection(ItemStack original,UUID lot){
        ItemStack copy=original.copy();
        var tag=copy.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        tag.putUUID(STACK_VIEW,lot);copy.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));return copy;
    }
    private static ItemStack originalFromView(ItemStack view){
        ItemStack copy=view.copy();
        var tag=copy.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        tag.remove(STACK_VIEW);
        if(tag.isEmpty())copy.remove(DataComponents.CUSTOM_DATA);
        else copy.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
        return copy;
    }
    public static boolean accepted(ItemStack item){return !isViewStack(item)&&NativeTaczDuty.accepted(item);}
    public static boolean acceptedSupply(ItemStack item){return !isViewStack(item)&&NativeTaczDuty.acceptedSupply(item);}
    private static Lot ownedGun(CommerceState state,Owner owner){
        return state.lots.values().stream().filter(l->l.dutyArmament&&!l.dutySupply
                &&l.status==LotStatus.STORED&&owner.equals(l.owner)).findFirst().orElse(null);
    }
    private static boolean civilianRole(MinecraftServer server,CityLifeState city,CityLifeState.Civilian person){
        if(person==null||person.health()<=0||!DutyArmamentPolicy.profession(person.job().name()))return false;
        var workplace=city.property(person.workplace());var business=city.business(person.workplace());
        return workplace!=null&&business!=null&&workplace.owner().kind()==CityLifeState.OwnerKind.PUBLIC
                &&workplace.renter()==null&&business.employees().contains(person.id())
                &&InfrastructureServer.isReady(server.overworld(),workplace.id())
                &&("POLICE".equals(workplace.kind())&&person.job()==CityLifeState.Job.POLICE
                    ||"MILITARY_BASE".equals(workplace.kind())&&person.job()==CityLifeState.Job.SOLDIER);
    }

    static boolean eligibleBid(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                               Lot lot,Owner buyer,long amount,long cycle){
        if(!NativeTaczDuty.ready()||cycle<0||cycle!=data.getSimulationCycle()||!lot.dutyArmament
                ||lot.status!=LotStatus.AUCTION||buyer.equals(lot.owner)||buyer.equals(lot.bidder))return false;
        var offered=ItemStack.parseOptional(server.registryAccess(),lot.stack);
        if(lot.dutySupply?!acceptedSupply(offered):!accepted(offered))return false;
        if(lot.dutySupply){
            Lot gun=ownedGun(state,buyer);
            if(gun==null||!NativeTaczDuty.matchesSupply(ItemStack.parseOptional(server.registryAccess(),gun.stack),offered))return false;
        }
        var services=SocietyServices.state(server);
        if(services==null||services.commerce()!=state)return false;
        boolean role=false,available=false;long wallet=0;
        if(buyer.kind()==Kind.CIVILIAN){
            var city=services.cityLife();var person=city.civilian(buyer.id());
            role=civilianRole(server,city,person);
            if(person!=null){wallet=person.gold();available=person.trip()==null
                    &&person.routine()==CityLifeState.Routine.WORKING&&person.location().equals(person.workplace());}
        }else if(buyer.kind()==Kind.HUNTER){
            var profile=data.getHunterProfile(buyer.id());var person=services.life().person(buyer.id());
            role=person!=null&&DutyArmamentPolicy.profession(person.career().name())
                    &&ProfessionDutyService.publicDuty(services,buyer.id())==ProfessionDutyService.Duty.SECURITY_ADVISORY;
            if(profile!=null){
                wallet=profile.marketGold;available=!profile.canonical&&profile.status==HunterLifeStatus.ACTIVE
                        &&!profile.retirementRequested&&profile.injuryDaysRemaining<=0&&profile.isOperationallyIdle()
                        &&!profile.hasIndependentWorldActivity()
                        &&!profile.hasActivePublicContractReservation(server.overworld().getGameTime())
                        &&!CommerceService.securityReserved(buyer.id());
            }
        }
        boolean already=state.lots.values().stream().anyMatch(l->l.dutyArmament&&l.dutySupply==lot.dutySupply
                &&l.status!=LotStatus.CLAIMED&&(buyer.equals(l.owner)||buyer.equals(l.bidder)));
        return DutyArmamentPolicy.eligible(role,available,already,wallet,amount);
    }

    /** Called only when an existing city employee actually receives daily pay. */
    public static void procureCivilian(MinecraftServer server,UUID person,long cycle){
        if(!NativeTaczDuty.ready()||!server.isSameThread())return;
        var services=SocietyServices.state(server);if(services==null)return;
        var city=services.cityLife();var civilian=city.civilian(person);
        if(!civilianRole(server,city,civilian))return;
        var state=services.commerce();var data=SocietyServices.nativeData(server);
        var owner=Owner.civilian(person);
        for(var lot:state.lots.values()){
            if(!lot.dutyArmament||lot.status!=LotStatus.AUCTION||cycle>=lot.endsCycle)continue;
            long bid=CommerceRules.nextBid(lot.reserve,lot.bid);
            if(bid>0&&eligibleBid(server,data,state,lot,owner,bid,cycle)
                    &&CommerceService.placeBid(server,data,state,lot,owner,bid,cycle).ok())return;
        }
    }

    private static Owner owner(Mob body,ServerLevel level){
        var server=level.getServer();
        if(body instanceof Villager&&body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG))
            return Owner.civilian(body.getUUID());
        if(body instanceof HunterEntity hunter&&HunterPresenceManager.isSocietyCombatant(hunter)){
            var profile=HunterPresenceManager.profileFor(SocietyServices.nativeData(server),hunter);
            if(profile!=null&&body.getUUID().equals(profile.presenceEntityId))return Owner.hunter(profile.hunterId);
        }
        return null;
    }
    private static boolean onDuty(Mob body,ServerLevel level,Owner owner){
        if(owner==null||!body.isAlive()||body.isNoAi()||body.isPassenger()||body.isOnFire()
                ||!level.dimension().equals(Level.OVERWORLD)||TournamentService.protectedEntity(body)
                ||TrainingService.active(body))return false;
        var server=level.getServer();var services=SocietyServices.state(server);if(services==null)return false;
        if(owner.kind()==Kind.CIVILIAN){
            var city=services.cityLife();var p=city.civilian(owner.id());
            return civilianRole(server,city,p)&&p.trip()==null
                    &&(p.routine()==CityLifeState.Routine.RESPONDING
                       ||p.routine()==CityLifeState.Routine.WORKING&&p.location().equals(p.workplace()));
        }
        var profile=SocietyServices.nativeData(server).getHunterProfile(owner.id());var person=services.life().person(owner.id());
        var journey=services.cityLife().hunterJourney(owner.id());
        return profile!=null&&person!=null&&!profile.canonical&&profile.status==HunterLifeStatus.ACTIVE
                &&profile.isOperationallyIdle()&&!profile.retirementRequested&&profile.injuryDaysRemaining<=0
                &&!profile.hasIndependentWorldActivity()&&!profile.hasActivePublicContractReservation(level.getGameTime())
                &&!CommerceService.securityReserved(owner.id())&&(journey==null||journey.terminal())
                &&DutyArmamentPolicy.profession(person.career().name())
                &&ProfessionDutyService.publicDuty(services,owner.id())==ProfessionDutyService.Duty.SECURITY_ADVISORY;
    }

    /** Only the actual ready, public assigned station may consume owned supply. */
    private static boolean atStation(Mob body,ServerLevel level,Owner owner){
        if(body.getLastDamageSource()!=null)return false;
        var services=SocietyServices.state(level.getServer());if(services==null)return false;
        var city=services.cityLife();InfrastructurePlan.Facility station;
        if(owner.kind()==Kind.CIVILIAN){
            var person=city.civilian(owner.id());
            if(person==null||person.routine()!=CityLifeState.Routine.WORKING
                    ||!person.location().equals(person.workplace()))return false;
            station=InfrastructureServer.facility(level,person.workplace()).orElse(null);
        }else{
            var person=services.life().person(owner.id());var registration=services.civic().registration(owner.id());
            var plan=InfrastructureServer.planFor(level).orElse(null);
            if(person==null||registration==null||plan==null)return false;
            station=CityInstitutionService.workplace(plan,owner.id(),registration.country(),person.career().name()).orElse(null);
        }
        if(station==null||!InfrastructureServer.isReady(level,station.id())||!station.usableBounds().contains(body.position()))return false;
        var property=city.property(station.id());
        return property!=null&&property.owner().kind()==CityLifeState.OwnerKind.PUBLIC&&property.renter()==null;
    }
    private static boolean refillAtStation(Mob body,ServerLevel level,Owner owner,CommerceState state){
        Lot gun=ownedGun(state,owner);
        if(gun==null)return false;
        var original=ItemStack.parseOptional(level.registryAccess(),gun.stack);
        if(NativeTaczDuty.rounds(original)!=0||!atStation(body,level,owner))return false;
        for(var ammo:state.lots.values()){
            if(!ammo.dutyArmament||!ammo.dutySupply||ammo.status!=LotStatus.STORED||!owner.equals(ammo.owner))continue;
            var originalAmmo=ItemStack.parseOptional(level.registryAccess(),ammo.stack);
            var prepared=NativeTaczDuty.prepareRefill(original,originalAmmo).orElse(null);
            if(prepared==null)continue;
            var result=(CompoundTag)prepared.weapon().save(level.registryAccess());
            var remainder=prepared.remainder().isEmpty()?new CompoundTag()
                    :(CompoundTag)prepared.remainder().save(level.registryAccess());
            // Native item components and actual remaining supply are prepared
            // before touching either original warehouse record.
            if(result.isEmpty()||result.toString().length()>65_536||remainder.toString().length()>65_536)return false;
            gun.stack=result;ammo.stack=remainder;
            if(remainder.isEmpty())ammo.status=LotStatus.CLAIMED;
            discardStaleView(body);
            state.changed();SocietyServices.changed(level.getServer());return true;
        }
        return false;
    }

    /** Loaded projection is never allowed to overwrite unrelated native equipment. */
    public static void tick(Entity entity){
        if(!(entity instanceof Mob body)||!(body.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        boolean has=body.getPersistentData().hasUUID(VIEW);
        if(!has&&Math.floorMod(body.tickCount+body.getId(),20)!=0)return;
        if(!has&&(!(body instanceof HunterEntity)&&!(body instanceof Villager)||!NativeTaczDuty.ready()))return;
        var owner=owner(body,level);
        if(owner==null||level.getEntity(body.getUUID())!=body){if(has)discardStaleView(body);return;}
        var services=SocietyServices.state(level.getServer());if(services==null){if(has)discardStaleView(body);return;}
        var state=services.commerce();
        if(has){
            if(!capture(body,level,owner,state))return;
            if(!onDuty(body,level,owner)||!NativeTaczDuty.ready()){release(body);return;}
            if(refillAtStation(body,level,owner,state))return;
            if(Math.floorMod(body.tickCount+body.getId(),20)==0)NativeTaczDuty.defend(body);
            capture(body,level,owner,state);
            return;
        }
        if(!onDuty(body,level,owner)||!body.getMainHandItem().isEmpty())return;
        refillAtStation(body,level,owner,state);
        for(var lot:state.lots.values()){
            if(!lot.dutyArmament||lot.dutySupply||lot.status!=LotStatus.STORED||!lot.owner.equals(owner))continue;
            var original=ItemStack.parseOptional(level.registryAccess(),lot.stack);
            if(!accepted(original))continue;
            body.setItemSlot(EquipmentSlot.MAINHAND,projection(original,lot.id));
            body.setDropChance(EquipmentSlot.MAINHAND,0f);
            body.getPersistentData().putUUID(VIEW,lot.id);
            if(!NativeTaczDuty.draw(body))release(body);
            return;
        }
    }
    private static boolean capture(Mob body,ServerLevel level,Owner owner,CommerceState state){
        if(!body.getPersistentData().hasUUID(VIEW))return false;
        var lot=state.lots.get(body.getPersistentData().getUUID(VIEW));
        if(lot==null||!lot.dutyArmament||lot.dutySupply||lot.status!=LotStatus.STORED||owner==null||!lot.owner.equals(owner)){
            discardStaleView(body);return false;
        }
        // If the optional registry is unavailable, preserve its raw saved item.
        if(!NativeTaczDuty.ready()){discardStaleView(body);return false;}
        var original=ItemStack.parseOptional(level.registryAccess(),lot.stack);
        var held=body.getMainHandItem();
        if(original.isEmpty()){discardStaleView(body);return false;}
        if(!lot.id.equals(viewId(held))){
            // A genuinely lost native view must not manufacture another copy;
            // an unrelated replacement in the hand remains untouched.
            lot.stack=new CompoundTag();lot.status=LotStatus.CLAIMED;
            body.getPersistentData().remove(VIEW);state.changed();SocietyServices.changed(level.getServer());return false;
        }
        var canonical=originalFromView(held);
        if(!NativeTaczDuty.sameNativeItem(original,canonical)||NativeTaczDuty.rounds(canonical)<0
                ||NativeTaczDuty.rounds(canonical)>NativeTaczDuty.rounds(original)){
            discardStaleView(body);return false;
        }
        var current=(CompoundTag)canonical.save(level.registryAccess());
        if(current.toString().length()>65_536){discardStaleView(body);return false;}
        if(!current.equals(lot.stack)){lot.stack=current;state.changed();SocietyServices.changed(level.getServer());}
        return true;
    }
    public static void release(Entity entity){
        if(!(entity instanceof Mob body)||!(body.level() instanceof ServerLevel level)
                ||!body.getPersistentData().hasUUID(VIEW))return;
        var services=SocietyServices.state(level.getServer());
        if(services!=null)capture(body,level,owner(body,level),services.commerce());
        discardStaleView(body);
    }
    /** Native body NBT may retain a view after rejoin. The warehouse is authoritative. */
    public static void discardStaleView(Entity entity){
        if(entity instanceof Mob body&&body.getPersistentData().hasUUID(VIEW)){
            if(body.getPersistentData().getUUID(VIEW).equals(viewId(body.getMainHandItem())))
                body.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            body.getPersistentData().remove(VIEW);
        }
    }
}
