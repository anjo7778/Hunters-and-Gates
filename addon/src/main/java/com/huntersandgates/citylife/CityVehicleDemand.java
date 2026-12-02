package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.VehicleOwnershipService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;

/** Finite acquisition decisions run inside existing household and native gate-assignment work. */
public final class CityVehicleDemand {
    private CityVehicleDemand(){}
    private static TransportState.Actor civilian(CityLifeState.Civilian person){return new TransportState.Actor(TransportState.ActorKind.CIVILIAN,person.id());}
    private static boolean ownsAny(TransportState state,TransportState.Actor owner){return state.vehicles().stream().anyMatch(v->v.owner().equals(owner));}
    static String shoppingDestination(MinecraftServer server,CityLifeState state,CityLifeState.Civilian person,InfrastructurePlan plan){
        var transport=TransportService.state(server);
        if(transport==null||person.health<16||person.recoveryUntil>=0||person.job==CityLifeState.Job.STUDENT||person.job==CityLifeState.Job.RETIRED
                ||person.gold<1_600||person.lastNeedsCycle<CityLifeService.cycle(server)||ownsAny(transport,civilian(person)))return "";
        return plan.facilities().stream().filter(f->f.countryId()==person.country&&f.cityId()==person.city&&f.kind()==FacilityKind.DEALERSHIP
                        &&InfrastructureServer.isReady(server.overworld(),f.id())&&parking(server,state,plan,f)!=null)
                .sorted(Comparator.comparing(InfrastructurePlan.Facility::id)).map(InfrastructurePlan.Facility::id).findFirst().orElse("");
    }
    static boolean purchaseAtDealer(MinecraftServer server,CityLifeState state,CityLifeState.Civilian person,InfrastructurePlan plan){
        String wanted=shoppingDestination(server,state,person,plan);
        if(wanted.isEmpty()||!wanted.equals(person.location)||person.trip!=null)return false;
        var dealer=plan.facility(wanted).orElseThrow();var parking=parking(server,state,plan,dealer);
        if(parking==null)return false;
        var body=server.overworld().getEntity(person.id());
        if(body!=null&&body.distanceToSqr(Vec3.atBottomCenterOf(dealer.entrance()))>24*24)return false;
        return VehicleOwnershipService.purchaseFor(server,civilian(person),dealer.id(),parking.id(),"huntersgates:city_car").ok();
    }
    /** Existing native guilds order equipment for real travel needs; player-owned treasuries require their owner UI. */
    public static void considerHunter(MinecraftServer server,SocietyHunterProfile hunter,InfrastructurePlan.Facility origin){
        var transport=TransportService.state(server);var state=CityLifeService.state(server);var plan=InfrastructureServer.planFor(server.overworld()).orElse(null);
        if(transport==null||state==null||plan==null||hunter.status!=HunterLifeStatus.ACTIVE)return;
        var dealer=plan.bySite(origin.site()).stream().filter(f->f.kind()==FacilityKind.DEALERSHIP&&InfrastructureServer.isReady(server.overworld(),f.id()))
                .sorted(Comparator.comparing(InfrastructurePlan.Facility::id)).findFirst().orElse(null);
        if(dealer==null)return;var parking=parking(server,state,plan,dealer);if(parking==null)return;
        var data=SocietyServices.nativeData(server);var guild=hunter.slrGuildId==null?null:net.solocraft.guild.GuildSavedData.get(server.overworld()).getGuild(hunter.slrGuildId);
        if(guild!=null&&!GuildTreasuryManager.isPlayerOwned(guild.id,data)){
            var actor=new TransportState.Actor(TransportState.ActorKind.GUILD,guild.id);
            List<SocietyHunterProfile> crew=guild.hunters.stream().limit(64).map(member->data.getHunterProfile(member.id))
                    .filter(p->p!=null&&p.status==HunterLifeStatus.ACTIVE&&guild.id.equals(p.slrGuildId)).toList();
            long payroll=crew.stream().mapToLong(p->Math.clamp(p.dailySalary,0,100_000)).sum();
            if(crew.size()>=3&&!ownsAny(transport,actor)&&TransportService.balance(server,actor)>=6_400+20_000+payroll*7)
                VehicleOwnershipService.purchaseFor(server,actor,dealer.id(),parking.id(),"huntersgates:city_bus");
            if(ownsAny(transport,actor))return;
        }
        var actor=new TransportState.Actor(TransportState.ActorKind.HUNTER,hunter.hunterId);
        if(ownsAny(transport,actor)||hunter.marketGold<3_200)return;
        Vec3 presence=hunter.presenceAnchored?new Vec3(hunter.presenceX,hunter.presenceY,hunter.presenceZ):Vec3.atBottomCenterOf(origin.entrance());
        if(HunterCityTravel.nearPlayer(server.overworld(),presence,96))return;
        VehicleOwnershipService.purchaseFor(server,actor,dealer.id(),parking.id(),"huntersgates:city_car");
    }
    private static InfrastructurePlan.Facility parking(MinecraftServer server,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility dealer){
        return plan.bySite(dealer.site()).stream().filter(f->f.kind()==FacilityKind.PARKING&&InfrastructureServer.isReady(server.overworld(),f.id()))
                .filter(f->{var property=state.property(f.id());return property!=null&&property.owner().kind()==CityLifeState.OwnerKind.PUBLIC&&property.renter()==null;})
                .min(Comparator.comparingLong((InfrastructurePlan.Facility f)->(long)f.entrance().distSqr(dealer.entrance())).thenComparing(InfrastructurePlan.Facility::id)).orElse(null);
    }
}
