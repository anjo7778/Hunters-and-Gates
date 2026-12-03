package com.huntersandgates.society.commerce;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.immersion.NativeTaczDuty;
import com.huntersandgates.immersion.DutyItemProjection;
import com.huntersandgates.immersion.ProfessionDutyService;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.combat.HunterVisibilityManager;
import com.nexshey.huntersociety.equipment.HunterEquipmentManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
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
    private DutyArmamentService(){}
    public static boolean accepted(ItemStack item){return !DutyItemProjection.marked(item)&&NativeTaczDuty.accepted(item);}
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
        ItemStack offered=ItemStack.parseOptional(server.registryAccess(),lot.stack);
        if(lot.dutySupply?!NativeTaczDuty.supplyAccepted(offered):!accepted(offered))return false;
        if(DutyItemProjection.marked(offered))return false;
        if(lot.dutySupply){
            boolean compatible=state.lots.values().stream().anyMatch(own->own.dutyArmament&&!own.dutySupply
                    &&own.status==LotStatus.STORED&&buyer.equals(own.owner)
                    &&NativeTaczDuty.compatibleSupply(ItemStack.parseOptional(server.registryAccess(),own.stack),offered));
            if(!compatible)return false;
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
                ||!level.dimension().equals(Level.OVERWORLD)||TournamentService.protectedEntity(body))return false;
        var server=level.getServer();var services=SocietyServices.state(server);if(services==null)return false;
        if(owner.kind()==Kind.CIVILIAN){
            var city=services.cityLife();var p=city.civilian(owner.id());
            return civilianRole(server,city,p)&&p.trip()==null
                    &&(p.routine()==CityLifeState.Routine.RESPONDING
                       ||p.routine()==CityLifeState.Routine.WORKING&&p.location().equals(p.workplace()));
        }
        var profile=SocietyServices.nativeData(server).getHunterProfile(owner.id());var person=services.life().person(owner.id());
        var journey=services.cityLife().hunterJourney(owner.id());
        var tag=body.getPersistentData();
        return profile!=null&&person!=null&&!profile.canonical&&profile.status==HunterLifeStatus.ACTIVE
                &&profile.isOperationallyIdle()&&!profile.retirementRequested&&profile.injuryDaysRemaining<=0
                &&!profile.hasIndependentWorldActivity()&&!profile.hasActivePublicContractReservation(level.getGameTime())
                &&!CommerceService.securityReserved(owner.id())&&(journey==null||journey.terminal())
                &&!HunterVisibilityManager.isConcealed(body)&&!tag.getBoolean(HunterEquipmentManager.TAG_RAID_READY)
                &&!tag.getBoolean("hs_raid_helper")&&!tag.getBoolean("hs_support_helper")
                &&!tag.getBoolean("hs_gate_staging_helper")&&!tag.getBoolean("hs_gate_break_responder")
                &&DutyArmamentPolicy.profession(person.career().name())
                &&ProfessionDutyService.publicDuty(services,owner.id())==ProfessionDutyService.Duty.SECURITY_ADVISORY;
    }

    /** The native drawer/sheather may defer only an exact current duty view.
     * Invalid authority releases its views before native equipment takes over. */
    public static boolean retainNativeHand(HunterEntity hunter,EquipmentSlot slot){
        return retainDutyHand(hunter,slot);
    }
    /** Villager trade previews are temporary hand displays, not changes of
     * ownership. They defer only while this exact civilian duty view is valid. */
    public static boolean retainNativeCivilianHand(Villager civilian){
        return retainDutyHand(civilian,EquipmentSlot.MAINHAND);
    }
    private static boolean retainDutyHand(Mob body,EquipmentSlot slot){
        if(body==null||slot!=EquipmentSlot.MAINHAND&&slot!=EquipmentSlot.OFFHAND
                ||!(body.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        if(!body.getPersistentData().hasUUID(VIEW)){
            DutySupplyService.release(body);return false;
        }
        if(level.getEntity(body.getUUID())!=body){discardStaleView(body);return false;}
        var services=SocietyServices.state(level.getServer());var owner=owner(body,level);
        if(services==null||!onDuty(body,level,owner)
                ||!NativeTaczDuty.ready()||!NativeTaczDuty.accepted(body.getMainHandItem())
                ||!DutyItemProjection.matches(body.getMainHandItem(),body.getPersistentData().getUUID(VIEW))
                ||!capture(body,level,owner,services.commerce())){
            release(body);return false;
        }
        return slot==EquipmentSlot.MAINHAND
                ||DutySupplyService.retainNativeHand(body,level,owner,services.commerce());
    }

    /** Validate the sole loaded owner before native reload can extract inventory.
     * Releasing removes the supplier's hand even for native definitions whose
     * cancelReload action does not interrupt their delayed feed. */
    public static void beforeNativeTick(Entity entity){
        if(!(entity instanceof Mob body)||!(body.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread())return;
        if(!body.getPersistentData().hasUUID(VIEW)){
            if(DutySupplyService.projected(body))DutySupplyService.release(body);
            return;
        }
        if(level.getEntity(body.getUUID())!=body){discardStaleView(body);return;}
        var services=SocietyServices.state(level.getServer());var owner=owner(body,level);
        if(services==null||!NativeTaczDuty.ready()
                ||!capture(body,level,owner,services.commerce())||!onDuty(body,level,owner)
                ||!NativeTaczDuty.accepted(body.getMainHandItem())
                ||!DutyItemProjection.matches(body.getMainHandItem(),body.getPersistentData().getUUID(VIEW))){
            release(body);return;
        }
        DutySupplyService.beforeNativeTick(body,level,owner,services.commerce());
    }

    /** Loaded projection is never allowed to overwrite unrelated native equipment. */
    public static void tick(Entity entity){
        if(!(entity instanceof Mob body)||!(body.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        boolean has=body.getPersistentData().hasUUID(VIEW);
        if(!has&&DutySupplyService.projected(body))DutySupplyService.release(body);
        if(!has&&Math.floorMod(body.tickCount+body.getId(),20)!=0)return;
        if(!has&&(!(body instanceof HunterEntity)&&!(body instanceof Villager)||!NativeTaczDuty.ready()))return;
        var services=SocietyServices.state(level.getServer());if(services==null)return;
        var owner=owner(body,level);var state=services.commerce();
        if(has){
            if(!capture(body,level,owner,state)){DutySupplyService.release(body);return;}
            if(!onDuty(body,level,owner)||!NativeTaczDuty.ready()){release(body);return;}
            DutySupplyService.tick(body,level,owner,state);
            if(Math.floorMod(body.tickCount+body.getId(),20)==0)NativeTaczDuty.defend(body);
            if(!capture(body,level,owner,state))DutySupplyService.release(body);
            return;
        }
        if(!onDuty(body,level,owner)||!body.getMainHandItem().isEmpty())return;
        for(var lot:state.lots.values()){
            if(!lot.dutyArmament||lot.dutySupply||lot.status!=LotStatus.STORED||!lot.owner.equals(owner))continue;
            var original=ItemStack.parseOptional(level.registryAccess(),lot.stack);
            if(!accepted(original))continue;
            ItemStack view=DutyItemProjection.attach(original,lot.id);
            if(view.isEmpty())continue;
            body.setItemSlot(EquipmentSlot.MAINHAND,view);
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
            DutySupplyService.release(body);discardStaleView(body);return false;
        }
        // If the optional registry is unavailable, preserve its raw saved item.
        if(!NativeTaczDuty.ready())return false;
        var original=ItemStack.parseOptional(level.registryAccess(),lot.stack);
        var held=body.getMainHandItem();
        if(original.isEmpty())return false;
        boolean same=NativeTaczDuty.sameDefinition(original,held);
        if(!NativeTaczDuty.ready())return false;
        boolean tagged=DutyItemProjection.matches(held,lot.id);
        // An unmarked legacy view may be retired only when the original
        // definition and complete native item are still identical.
        boolean legacy=!DutyItemProjection.marked(held)&&ItemStack.matches(original,held);
        if(!same||!tagged&&!legacy){
            // A replacement is not the original asset. Do not overwrite it
            // or copy its components into the original warehouse lot.
            if(tagged){
                var detached=DutyItemProjection.detach(held,lot.id);
                if(!detached.isEmpty())body.setItemSlot(EquipmentSlot.MAINHAND,detached);
            }
            lot.stack=new CompoundTag();lot.status=LotStatus.CLAIMED;
            body.getPersistentData().remove(VIEW);state.changed();SocietyServices.changed(level.getServer());return false;
        }
        var exact=tagged?DutyItemProjection.detach(held,lot.id):held.copy();
        if(exact.isEmpty())return false;
        var current=(CompoundTag)exact.save(level.registryAccess());
        if(!current.equals(lot.stack)){lot.stack=current;state.changed();SocietyServices.changed(level.getServer());}
        return true;
    }
    public static void release(Entity entity){
        if(!(entity instanceof Mob body)||!(body.level() instanceof ServerLevel level))return;
        DutySupplyService.release(body);
        if(!body.getPersistentData().hasUUID(VIEW))return;
        var services=SocietyServices.state(level.getServer());
        if(services!=null)capture(body,level,owner(body,level),services.commerce());
        discardStaleView(body);
    }
    /** Native body NBT may retain a view after rejoin. The warehouse is authoritative. */
    public static void discardStaleView(Entity entity){
        DutySupplyService.discardStaleView(entity);
        if(entity instanceof Mob body&&body.getPersistentData().hasUUID(VIEW)){
            UUID id=body.getPersistentData().getUUID(VIEW);
            ItemStack held=body.getMainHandItem();
            boolean matching=DutyItemProjection.matches(held,id);
            // Existing unreleased development saves may lack a view marker.
            // Only an exact warehouse match authorizes clearing that old hand.
            if(!matching&&!DutyItemProjection.marked(held)&&body.level() instanceof ServerLevel level){
                var services=SocietyServices.state(level.getServer());
                var lot=services==null?null:services.commerce().lots.get(id);
                if(lot!=null&&lot.dutyArmament&&lot.status==LotStatus.STORED){
                    var original=ItemStack.parseOptional(level.registryAccess(),lot.stack);
                    matching=NativeTaczDuty.sameDefinition(original,held)&&ItemStack.matches(original,held);
                }
            }
            if(matching)body.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            body.getPersistentData().remove(VIEW);
        }
    }
}
