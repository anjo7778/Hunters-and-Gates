package com.huntersandgates.society.commerce;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityFreightService;
import com.huntersandgates.society.SocietyServices;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import static com.huntersandgates.society.commerce.CommerceState.*;
import static com.huntersandgates.society.commerce.RegionalFreightRouting.*;

/** Regional custody of the existing unique auction stack. No new item or payment owner. */
public final class RegionalFreightService {
    record BidCheck(boolean allowed, boolean regional) {}
    private RegionalFreightService() {}

    static boolean physicalPolicy(MinecraftServer server){
        return InfrastructureServer.planFor(server.overworld()).filter(p->!p.nativePlan())
                .flatMap(p->p.repairSupplier()).filter(f->f.municipalRegionalFreight()).isPresent();
    }

    /** Read-only check of the next lawful existing regional leg. The native
     * shipment owner additionally authenticates the exact lot and endpoints. */
    public static boolean roadLegAllowed(MinecraftServer server,Lot lot,int from,int to){
        if(lot==null||lot.roadFreight==null||lot.freight!=null||lot.status!=LotStatus.IN_TRANSIT
                ||lot.stockCountry!=from||!physicalPolicy(server))return false;
        var countries=countries(server);int destination=residence(countries,lot.owner);
        return valid(countries,from)&&destination>=0&&nextLeg(regions(countries),from,destination,
                (a,b)->permits(countries,a,b)).filter(l->l.from()==from&&l.to()==to).isPresent();
    }

    private static CountryState countries(MinecraftServer server) {
        var saved = CountryServer.data(server);
        return saved.healthy() ? saved.state() : null;
    }

    private static boolean valid(CountryState state, int id) {
        return state != null && id >= 0 && id < state.config().countryCount();
    }

    static int residence(MinecraftServer server, Owner owner) {
        return residence(countries(server), owner);
    }

    private static int residence(CountryState state, Owner owner) {
        if (state == null || owner == null) return -1;
        if (owner.kind() == Kind.GUILD) {
            Integer id = state.guildCountry(owner.id());
            return id != null && valid(state, id) ? id : -1;
        }
        var citizen = state.citizen(owner.id());
        return citizen != null && valid(state, citizen.residence()) ? citizen.residence() : -1;
    }

    private static List<Region> regions(CountryState state) {
        return state.countries().stream().map(country -> {
            var b = country.bounds();
            var capital = country.cities().getFirst();
            return new Region(country.id(), b.minX(), b.minZ(), b.maxX(), b.maxZ(), capital.x(), capital.z());
        }).toList();
    }

    private static boolean permits(CountryState state, int a, int b) {
        return valid(state, a) && valid(state, b) && state.allowsCrossing(a, b, false)
                && state.allowsCrossing(b, a, false);
    }

    /** Preserve player/global and legacy unlocated listings; new located NPC purchases need a lawful route. */
    static BidCheck checkBid(MinecraftServer server, Lot lot, Owner buyer) {
        if (buyer.kind() != Kind.HUNTER || lot.stockCountry < 0) return new BidCheck(true, false);
        CountryState state = countries(server);
        if (!valid(state, lot.stockCountry)) return new BidCheck(false, false);
        int destination = residence(state, buyer);
        if (destination < 0) {
            // Never erase a previously funded regional commitment on a later increase.
            return new BidCheck(!lot.regionalBid || !buyer.equals(lot.bidder), false);
        }
        return new BidCheck(lot.stockCountry == destination || nextLeg(regions(state), lot.stockCountry, destination,
                (a, b) -> permits(state, a, b)).isPresent(), true);
    }

    /** Called after the native money/item settlement and only for its existing funded winning bid. */
    static void receive(MinecraftServer server, Lot lot, boolean regional, long cycle) {
        lot.regionalBid = false;
        lot.freight = null;
        lot.roadFreight = null;
        if (!regional) {
            lot.stockCountry = -1;
            lot.status = LotStatus.STORED;
            lot.lastActionCycle = -1;
            return;
        }
        int destination = residence(server, lot.owner);
        lot.status = destination >= 0 && destination == lot.stockCountry ? LotStatus.STORED : LotStatus.IN_TRANSIT;
        lot.lastActionCycle = cycle;
        if(lot.status==LotStatus.IN_TRANSIT&&physicalPolicy(server))lot.roadFreight=new RoadFreight(null,-1,"");
    }

    /** One observed native day per owned lot. Reroute at a stop, never teleport a partially traveled leg. */
    static void advance(MinecraftServer server, CommerceState state, Lot lot, long cycle) {
        if(lot.status==LotStatus.IN_TRANSIT&&(lot.roadFreight!=null||physicalPolicy(server))){
            // Never grant the abstract day clock as a fallback for a physical
            // shipment, an unavailable native carrier, or a mixed checkpoint.
            if(lot.roadFreight!=null)advancePhysical(server,state,lot,cycle);
            return;
        }
        if (lot.status != LotStatus.IN_TRANSIT || cycle <= lot.lastActionCycle) return;
        lot.lastActionCycle = cycle;
        state.changed();
        CountryState countries = countries(server);
        if (cycle <= 0 || !valid(countries, lot.stockCountry)) return;
        int destination = residence(countries, lot.owner);
        if (lot.freight == null) {
            if (destination < 0) return;
            if (lot.stockCountry == destination) {
                lot.status=LotStatus.STORED;
                lot.ownedSinceCycle=Math.max(lot.ownedSinceCycle,cycle);
                return;
            }
            var leg = nextLeg(regions(countries), lot.stockCountry, destination, (a, b) -> permits(countries, a, b));
            if (leg.isEmpty()) return;
            // A newly planned leg may consume this observed day. A saved leg's own
            // checkpoint and the outer lot cursor prevent duplicate advancement.
            lot.freight = new Transit(leg.get(), 0, cycle - 1);
        }
        var leg = lot.freight.leg();
        var map = regions(countries);
        boolean lawful = permits(countries, leg.from(), leg.to()) && map.stream()
                .filter(a -> a.id() == leg.from()).anyMatch(a -> map.stream()
                        .anyMatch(b -> b.id() == leg.to() && a.adjacent(b)));
        lot.freight = lot.freight.observe(cycle, lawful);
        if (lot.freight.arrived()) {
            lot.stockCountry = leg.to();
            lot.freight = null;
            if(destination==lot.stockCountry){
                lot.status=LotStatus.STORED;
                lot.ownedSinceCycle=Math.max(lot.ownedSinceCycle,cycle);
            }
        }
    }

    private static void advancePhysical(MinecraftServer server,CommerceState state,Lot lot,long cycle){
        if(lot.roadFreight.parcel()!=null){CityFreightService.completeCommerceShipment(server,state,lot,cycle);return;}
        if(!physicalPolicy(server)||lot.freight!=null)return;
        long now=server.overworld().getGameTime(),previous=lot.roadFreight.lastAttemptTick();
        if(previous>=0&&(now<previous||now-previous<200))return;
        lot.roadFreight=new RoadFreight(null,now,lot.roadFreight.origin());state.changed();
        var countries=countries(server);int destination=residence(countries,lot.owner);
        if(!valid(countries,lot.stockCountry)||destination<0)return;
        if(destination==lot.stockCountry){lot.status=LotStatus.STORED;lot.roadFreight=null;lot.ownedSinceCycle=Math.max(lot.ownedSinceCycle,cycle);state.changed();return;}
        var leg=nextLeg(regions(countries),lot.stockCountry,destination,(a,b)->permits(countries,a,b)).orElse(null);
        var plan=InfrastructureServer.planFor(server.overworld()).orElse(null);
        if(leg==null||plan==null)return;
        var source=lot.roadFreight.origin().isEmpty()?plan.facilities().stream()
                .filter(f->f.countryId()==lot.stockCountry&&f.kind()==FacilityKind.AUCTION_HOUSE)
                .sorted(java.util.Comparator.comparing(f->f.id())).findFirst().orElse(null):plan.facility(lot.roadFreight.origin()).orElse(null);
        var target=plan.facilities().stream().filter(f->f.countryId()==leg.to()&&f.kind()==FacilityKind.AUCTION_HOUSE)
                .sorted(java.util.Comparator.comparing(f->f.id())).findFirst().orElse(null);
        var profile=SocietyServices.nativeData(server).getHunterProfile(lot.owner.id());
        if(source==null||target==null||profile==null)return;
        CityFreightService.dispatchCommerceLot(server,state,lot,source.id(),target.id(),Math.max(0L,profile.marketGold-100L));
    }
}
