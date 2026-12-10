package com.huntersandgates.city.ui;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.city.ui.CityTerminalNetwork.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.PrivateAirService;
import com.huntersandgates.transport.service.PrivateAircraftService;
import com.huntersandgates.transport.service.VehicleOwnershipService;
import com.huntersandgates.transport.service.VehicleRecoveryService;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;

/** One authenticated boundary for the physical terminals; commands and menus call the same services. */
public final class CityTerminalPortal {
    private static final Map<ServerPlayer,TravelChoice> TRAVEL_CHOICES=new WeakHashMap<>();
    private static final Map<ServerPlayer,UUID> VEHICLE_OWNERS=new WeakHashMap<>();
    private static final Map<ServerPlayer,CityServiceDirectory.Category> DIRECTORY_CHOICES=new WeakHashMap<>();
    private enum TravelChoice {
        ALL("All services",EnumSet.of(Mode.TAXI,Mode.BUS,Mode.METRO,Mode.REGIONAL_RAIL,Mode.INTERCITY_RAIL,Mode.INTERNATIONAL_RAIL,Mode.FERRY,Mode.FLIGHT)),
        BUS("Bus",EnumSet.of(Mode.BUS)),TAXI("Taxi",EnumSet.of(Mode.TAXI)),
        RAIL("Rail",EnumSet.of(Mode.REGIONAL_RAIL,Mode.INTERCITY_RAIL,Mode.INTERNATIONAL_RAIL)),
        METRO("Metro",EnumSet.of(Mode.METRO)),FERRY("Ferry",EnumSet.of(Mode.FERRY)),FLIGHT("Flight",EnumSet.of(Mode.FLIGHT)),
        CHARTER("Private charter",EnumSet.of(Mode.FLIGHT));
        final String label;final Set<Mode> modes;
        TravelChoice(String label,Set<Mode> modes){this.label=label;this.modes=Set.copyOf(modes);}
        boolean destination(FacilityKind kind){return switch(this){case ALL->kind==FacilityKind.ISLAND_ESTATE||kind.transit()&&kind!=FacilityKind.RAIL_DEPOT;case TAXI->kind.transit()&&kind!=FacilityKind.RAIL_DEPOT;case BUS->kind==FacilityKind.BUS_STOP||kind==FacilityKind.BUS_TERMINAL;case RAIL->kind==FacilityKind.RAIL_STATION;case METRO->kind==FacilityKind.METRO_STATION;case FERRY->kind==FacilityKind.PORT||kind==FacilityKind.ISLAND_ESTATE;case FLIGHT,CHARTER->kind==FacilityKind.AIRPORT;};}
    }
    private CityTerminalPortal(){}
    public static Snapshot handle(ServerPlayer player,Request request){
        var plan=InfrastructureServer.planFor(player.serverLevel()).orElseThrow();var facility=plan.facility(request.facility()).orElseThrow();
        var state=CityLifeService.state(player.server);String message="";
        if(state==null||!state.bind(plan.fingerprint()))return new Snapshot(facility.id(),facility.kind().label(),facility.address(),request.section(),"Saved city-service data is unavailable and has been preserved.",0,0,0,0,List.of());
        state.registerFacility(facility.id(),facility.kind().name(),facility.countryId(),facility.cityId(),facility.address());SocietyServices.changed(player.server);
        try{if(!request.verb().equals("read"))message=action(player,request,facility,state);}catch(IllegalArgumentException invalid){message="That selection is no longer valid. Refresh this terminal.";}
        var property=state.property(facility.id());List<Row> rows=switch(request.section()){
            case OVERVIEW -> overview(player,facility,state);
            case TRAVEL -> travel(player,facility,plan,request.offset());
            case PROPERTY -> property(player,facility,property);
            case TRAINING -> training(player,facility,property);
            case GARAGE -> garage(player,facility,plan);
            case SERVICES -> services(player,facility,state);
            case DIRECTORY -> directory(player,facility,plan,state);
        };
        if(rows.size()>16384)rows=rows.subList(0,16384);
        int offset=Math.min(request.section()==Section.DIRECTORY&&request.verb().equals("directory_filter")?0:request.offset(),Math.max(0,rows.size()-1));if(rows.isEmpty())offset=0;
        return new Snapshot(facility.id(),facility.kind().label(),facility.address(),request.section(),message,
                Math.max(0,PlayerGuildFunds.balance(player)),property==null?0:property.version(),offset,rows.size(),rows.subList(offset,Math.min(rows.size(),offset+CityTerminalNetwork.PAGE_SIZE)));
    }
    private static String action(ServerPlayer player,Request r,InfrastructurePlan.Facility f,CityLifeState state){
        return switch(r.verb()){
            case "buy_property" -> CityLifeService.purchase(player,f.id(),r.revision()).message();
            case "sell_property" -> CityLifeService.sell(player,f.id(),r.revision()).message();
            case "rent_property" -> CityLifeService.rent(player,f.id(),Integer.parseInt(r.value()),r.revision()).message();
            case "grant_guest" -> CityLifeService.access(player,f.id(),UUID.fromString(r.target()),Boolean.parseBoolean(r.value())).message();
            case "train" -> TrainingService.start(player,f.id(),Equipment.valueOf(r.target()),Grade.valueOf(r.value())).message();
            case "replay" -> TrainingService.replay(player,f.id(),r.target(),Grade.valueOf(r.value())).message();
            case "stop_training" -> TrainingService.stop(player,false,"Participant ended the session at the terminal").message();
            case "install" -> CityLifeService.install(player,f.id(),Equipment.valueOf(r.target()),Grade.valueOf(r.value())).message();
            case "travel_mode" -> {TravelChoice choice=TravelChoice.valueOf(r.value());TRAVEL_CHOICES.put(player,choice);yield "Showing "+choice.label.toLowerCase(Locale.ROOT)+" departures.";}
            case "ticket" -> ticket(player,f,r);
            case "charter_buy" -> charter(player,f,r);
            case "charter_guest" -> PrivateAirService.guest(player,UUID.fromString(r.target()),UUID.fromString(r.value())).message();
            case "board" -> TransportService.board(player,UUID.fromString(r.target())).message();
            case "cancel_ticket" -> TransportService.cancelTrip(player.server,player.getUUID(),UUID.fromString(r.target())).message();
            case "vehicle_owner" -> selectVehicleOwner(player,r.target());
            case "vehicle_buy" -> buyVehicle(player,f,r);
            case "vehicle_used_buy" -> buyUsedVehicle(player,f,r);
            case "vehicle_used_sell" -> VehicleOwnershipService.sellUsed(player,f.id(),UUID.fromString(r.target()),Long.parseLong(r.value())).message();
            case "aircraft_buy" -> buyAircraft(player,f,r);
            case "aircraft_repair" -> net.neoforged.fml.ModList.get().isLoaded("simpleplanes")?PrivateAircraftService.repair(player,UUID.fromString(r.target())).message():"The native private aircraft service is unavailable.";
            case "vehicle_collect" -> collectVehicle(player,UUID.fromString(r.target()));
            case "vehicle_store" -> storeVehicle(player,UUID.fromString(r.target()),f.id());
            case "vehicle_recover" -> recoverVehicle(player,r);
            case "vehicle_rent" -> TransportService.rentVehicle(player,f.id(),r.target(),1).message();
            case "vehicle_return" -> TransportService.returnRental(player,UUID.fromString(r.target())).message();
            case "vehicle_lock" -> TransportService.vehicleKeys(player,UUID.fromString(r.target()),Boolean.parseBoolean(r.value()),null,false).message();
            case "vehicle_guest" -> vehicleGuest(player,r);
            case "vehicle_repair" -> TransportService.repairVehicle(player,UUID.fromString(r.target())).message();
            case "shop_buy" -> CityLifeService.buyGoods(player,f.id(),r.target(),Integer.parseInt(r.value())).message();
            case "supply_sell" -> {
                String[] quote=r.value().split(":",-1);
                if(quote.length!=2)yield "Refresh the original municipal intake quote.";
                yield com.huntersandgates.citylife.MunicipalSupplyIntake.sell(player,f.id(),r.target(),Integer.parseInt(quote[0]),Long.parseLong(quote[1])).message();
            }
            case "press_buy" -> com.huntersandgates.society.commerce.CityPressService.buy(player,f.id(),UUID.fromString(r.target())).message();
            case "medical_care" -> CityLifeService.medicalCare(player,f.id()).message();
            case "directory_filter" -> {
                if(r.section()!=Section.DIRECTORY)yield "Use the city directory to select a service category.";
                var choice=CityServiceDirectory.Category.valueOf(r.value());DIRECTORY_CHOICES.put(player,choice);
                yield "Directory · "+choice.label;
            }
            case "navigate" -> CityNavigationService.start(player,f.id(),r.target());
            case "stop_navigation" -> CityNavigationService.stop(player);
            case "freight_send" -> CityFreightService.send(player,f.id(),r.target(),r.value().isBlank()?player.getUUID():UUID.fromString(r.value()),PlayerGuildFunds.balance(player)).message();
            case "freight_claim" -> CityFreightService.claim(player,UUID.fromString(r.target())).message();
            case "freight_cancel" -> CityFreightService.cancel(player,UUID.fromString(r.target())).message();
            case "traffic_density" -> TransportService.configure(player,Integer.parseInt(r.value()),TransportService.state(player.server).options().internationalTravel()).message();
            case "international_travel" -> TransportService.configure(player,TransportService.state(player.server).options().trafficDensity(),Boolean.parseBoolean(r.value())).message();
            default -> "Unknown terminal action.";
        };
    }
    private static String ticket(ServerPlayer player,InfrastructurePlan.Facility facility,Request request){
        String[] quote=request.value().split(":",-1);
        if(quote.length!=2)return "Refresh the departure list before buying this ticket.";
        TravelChoice choice=TravelChoice.valueOf(quote[0]);long fare=Long.parseLong(quote[1]);
        if(choice==TravelChoice.CHARTER)return "Choose the displayed aircraft charter offer.";
        if(fare<0||fare>TransportState.MAX_MONEY)return "The quoted fare is no longer valid.";
        return TransportService.requestPassengerTrip(player,facility.id(),request.target(),choice.modes,Math.min(fare,PlayerGuildFunds.balance(player))).message();
    }
    private static String charter(ServerPlayer player,InfrastructurePlan.Facility facility,Request request){
        String[] quote=request.value().split(":",-1);if(quote.length!=2)return "Refresh the private departure list.";
        long aircraft=Long.parseLong(quote[0]),fare=Long.parseLong(quote[1]);
        if(aircraft==0||fare<0||fare>TransportState.MAX_MONEY)return "The aircraft charter quote is no longer valid.";
        return PrivateAirService.reserve(player,facility.id(),request.target(),aircraft,Math.min(fare,PlayerGuildFunds.balance(player))).message();
    }
    private static String vehicleGuest(ServerPlayer player,Request request){
        var state=TransportService.state(player.server);var vehicle=state==null?null:state.vehicle(UUID.fromString(request.target()));
        if(vehicle==null)return "Vehicle registration is unavailable.";
        UUID guest=UUID.fromString(request.value());return TransportService.vehicleKeys(player,vehicle.id(),vehicle.locked(),guest,!vehicle.keys().contains(guest)).message();
    }
    private static List<Row> overview(ServerPlayer player,InfrastructurePlan.Facility f,CityLifeState state){
        List<Row> rows=new ArrayList<>();rows.add(row("Welcome",List.of("Country "+f.countryId()+" · city "+f.cityId(),"Entrance "+coordinates(f.entrance())+" · construction complete")));
        rows.addAll(institutions(f));
        var property=state.property(f.id());rows.add(row("Property and access",List.of(property.listed()?"Listed for "+property.price()+money(player, " Credits"):"Owner: "+property.owner().kind().name().toLowerCase(Locale.ROOT),"Access: "+(property.mayEnter(player.getUUID(),CityLifeService.cycle(player.server))?"permitted":"keycard required"))));
        long people=state.civilians().stream().filter(c->c.country()==f.countryId()&&c.city()==f.cityId()).count();
        rows.add(row("Local services",List.of(people+" registered civilian residents",money(player, "Transport, property and training use your existing Credits account."))));
        if(f.kind().training())rows.add(row("Training safety",List.of("Containment grade "+property.grade()+" · "+property.equipment().size()+" installed systems","Sessions protect civilians and possessions; simulated targets do not drop gate rewards.")));
        return rows;
    }
    private static List<Row> institutions(InfrastructurePlan.Facility facility){
        if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society"))return List.of();
        var pages=CityInstitutionService.pages(facility.kind());List<Row> rows=new ArrayList<>();
        String choices=String.join(",",pages.stream().map(Enum::name).toList());
        for(int first=0;first<pages.size();first+=3){
            List<Action> actions=new ArrayList<>();
            for(int index=first;index<Math.min(first+3,pages.size());index++){
                var page=pages.get(index);actions.add(new Action(page.label(),"institution_open",page.name(),choices));
            }
            rows.add(new Row("Hunter institution · "+facility.kind().label(),List.of("Meet the staff assigned to this physical institution.",
                    "Services retain your existing items, contracts and public account."),actions));
        }
        return rows;
    }
    private static List<Row> property(ServerPlayer player,InfrastructurePlan.Facility f,Property p){
        List<Row> rows=new ArrayList<>();List<Action> actions=new ArrayList<>();
        if(p.listed())actions.add(new Action("Buy · "+p.price()+money(player, " Credits"),"buy_property","",""));
        if(p.mayManage(player.getUUID()))actions.add(new Action("Sell property","sell_property","",""));
        if(p.owner().kind()==OwnerKind.PUBLIC&&p.nightlyRent()>0&&p.renter()==null)actions.add(new Action("Rent one day · "+p.nightlyRent(),"rent_property","","1"));
        rows.add(new Row(f.kind().label(),List.of(p.address(),"Price "+p.price()+money(player, " Credits · daily rent ")+p.nightlyRent(),"Owner "+p.owner().kind().name().toLowerCase(Locale.ROOT)+" · "+(p.locked()?"controlled access":"public entrance")),actions));
        if(p.mayManage(player.getUUID()))for(var other:player.server.getPlayerList().getPlayers())if(!other.getUUID().equals(player.getUUID())){
            boolean allowed=p.guests().contains(other.getUUID());rows.add(new Row(other.getGameProfile().getName(),List.of(allowed?"Guest access enabled":"Guest access disabled"),List.of(new Action(allowed?"Revoke access":"Grant access","grant_guest",other.getUUID().toString(),Boolean.toString(!allowed)))));
        }
        rows.add(row("Personal belongings",List.of("Furnished rooms include personal storage and working household blocks.","Selling or ending a rental never deletes stored belongings.")));return rows;
    }
    private static List<Row> training(ServerPlayer player,InfrastructurePlan.Facility f,Property p){
        if(!f.kind().training())return List.of(row("Training facilities",List.of("Use the city directory to find a training center or academy.")));
        List<Row> rows=new ArrayList<>();if(TrainingService.active(player))rows.add(new Row("Active session",List.of("The emergency stop safely removes simulation targets and restores your session state."),List.of(new Action("Stop session","stop_training","",""))));
        for(Equipment equipment:Equipment.values()){
            boolean installed=p.equipment().contains(equipment);List<Action> installation=new ArrayList<>();
            if(p.mayManage(player.getUUID())){Grade upgrade=installed?Grade.values()[Math.min(Grade.values().length-1,p.grade().ordinal()+1)]:p.grade();installation.add(new Action(installed?"Upgrade containment":"Install system","install",equipment.name(),upgrade.name()));}
            rows.add(new Row(label(equipment.name()),List.of(installed?"Installed · containment "+p.grade():"Professional installation required",description(equipment)),installation));
            if(installed&&equipment!=Equipment.SIMULATION)for(int first=0;first<=p.grade().ordinal();first+=3){
                List<Action> choices=new ArrayList<>();for(int index=first;index<=Math.min(first+2,p.grade().ordinal());index++){Grade grade=Grade.values()[index];choices.add(new Action("Practice · "+grade,"train",equipment.name(),grade.name()));}
                rows.add(new Row(label(equipment.name())+" · choose difficulty",List.of("Training stays within this facility's containment grade."),choices));
            }
            if(installed&&equipment==Equipment.SIMULATION){
                var encounters=TrainingService.discoveredEncounters(player);
                if(encounters.isEmpty())rows.add(row("Discover enemy scenarios",List.of("Actual encounters and personal combat records unlock replays.","Simulations award no gate loot or raid rewards.")));
                for(var encounter:encounters)for(int first=encounter.minimum().ordinal();first<=p.grade().ordinal();first+=3){
                    List<Action> choices=new ArrayList<>();for(int index=first;index<=Math.min(first+2,p.grade().ordinal());index++){Grade grade=Grade.values()[index];choices.add(new Action("Replay · "+grade,"replay",encounter.id(),grade.name()));}
                    rows.add(new Row(encounter.label(),List.of("Discovered scenario · minimum containment "+encounter.minimum()),choices));
                }
            }
        }return rows;
    }
    private static List<Row> travel(ServerPlayer player,InfrastructurePlan.Facility f,InfrastructurePlan plan,int offset){
        List<Row> rows=new ArrayList<>();var state=TransportService.state(player.server);
        if(state!=null)for(var trip:state.trips())if(trip.actor().equals(new Actor(ActorKind.PLAYER,player.getUUID()))&&!trip.terminal()){
            rows.add(new Row("Your ticket · "+label(trip.status().name()),List.of("Destination "+plan.facility(trip.destination()).map(v->v.kind().label()+" · city "+v.cityId()).orElse(trip.destination()),"Paid "+trip.paid()+money(player, " Credits · unused fare ")+trip.refundable()),List.of(new Action("Board service","board",trip.id().toString(),""),new Action("Cancel ticket","cancel_ticket",trip.id().toString(),""))));
            long aircraft=PrivateAirService.charteredAircraft(state.route(trip.currentRoute()));
            var reserved=aircraft==0?null:state.vehicle(PrivateAirService.recordId(player.serverLevel(),aircraft));
            if(reserved!=null&&player.getUUID().equals(reserved.renter()))for(var guest:player.server.getPlayerList().getPlayers())if(!guest.getUUID().equals(player.getUUID())){
                boolean invited=reserved.keys().contains(guest.getUUID());
                rows.add(new Row("Charter guest · "+guest.getGameProfile().getName(),List.of(invited?"Invited to this aircraft":"Boarding invitation required","Guests use tickets for this flight's destination."),List.of(new Action(invited?"Revoke invitation":"Invite guest","charter_guest",reserved.id().toString(),guest.getUUID().toString()))));
            }
        }
        TravelChoice selected=TRAVEL_CHOICES.getOrDefault(player,TravelChoice.ALL);
        for(int first=0;first<TravelChoice.values().length;first+=3){
            List<Action> choices=new ArrayList<>();for(int i=first;i<Math.min(first+3,TravelChoice.values().length);i++){var choice=TravelChoice.values()[i];choices.add(new Action((choice==selected?"Selected: ":"")+choice.label,"travel_mode","",choice.name()));}
            rows.add(new Row(first==0?"Choose your transport":"More transport choices",List.of(first==0?"Showing "+selected.label.toLowerCase(Locale.ROOT)+money(player, " · fares use your Credits account."):"Services open when their routes and departure stops are ready."),choices));
        }
        // One row per relevant destination; the network sends only a five-row page.
        for(var destination:plan.facilities())if(!destination.id().equals(f.id())&&selected.destination(destination.kind())){
            if(rows.size()<offset||rows.size()>=offset+CityTerminalNetwork.PAGE_SIZE){rows.add(row(destination.kind().label(),List.of()));continue;}
            if(selected==TravelChoice.CHARTER){
                var offer=PrivateAirService.offer(player,f.id(),destination.id());
                rows.add(new Row("Private flight · country "+destination.countryId()+", city "+destination.cityId(),
                        offer.available()?List.of(offer.fare()+money(player, " Credits · exclusive aircraft"),offer.message(),"Uses the scheduled flight and its normal airport gates."):List.of(offer.message()),
                        offer.available()?List.of(new Action("Charter · "+offer.fare()+money(player, " Credits"),"charter_buy",destination.id(),offer.aircraft()+":"+offer.fare())):List.of()));
                continue;
            }
            var quote=TransportService.quote(player.server,f.id(),destination.id(),PlayerGuildFunds.balance(player),selected.modes);
            var actions=new ArrayList<Action>();
            if(quote.available())actions.add(new Action("Buy · "+quote.fare()+money(player, " Credits"),"ticket",destination.id(),selected.name()+":"+quote.fare()));
            if(destination.kind()!=FacilityKind.ISLAND_ESTATE&&f.kind()!=FacilityKind.ISLAND_ESTATE)actions.add(new Action("Road directions","navigate",destination.id(),""));
            rows.add(new Row(destination.kind().label()+" · country "+destination.countryId()+", city "+destination.cityId(),
                    quote.available()?List.of(quote.fare()+money(player, " Credits · ")+quote.message(),quote.legs().stream().map(leg->label(leg.mode().name())).distinct().collect(java.util.stream.Collectors.joining(" → ")),"Departure "+quote.departure()+" · arrival "+quote.arrival()):List.of(quote.message()),
                    actions));
        }
        return rows.isEmpty()?List.of(row("Departures",List.of("No passenger destinations are registered yet."))):rows;
    }
    private static UUID vehicleOwner(ServerPlayer player){
        UUID guild=VEHICLE_OWNERS.get(player);if(guild!=null&&!VehicleOwnershipService.managedGuilds(player).contains(guild)){VEHICLE_OWNERS.remove(player);guild=null;}return guild;
    }
    private static String selectVehicleOwner(ServerPlayer player,String target){
        if(target.isEmpty()){VEHICLE_OWNERS.remove(player);return money(player, "Vehicle purchases now use your own Credits account.");}
        UUID guild=UUID.fromString(target);if(!VehicleOwnershipService.managedGuilds(player).contains(guild))return "Only a native guild owner may select its treasury.";
        VEHICLE_OWNERS.put(player,guild);return "Vehicle purchases now use the selected native guild treasury and register to that guild.";
    }
    private static String buyVehicle(ServerPlayer player,InfrastructurePlan.Facility f,Request r){
        UUID guild=vehicleOwner(player);return guild==null?TransportService.purchaseVehicle(player,f.id(),r.value(),r.target()).message()
                :VehicleOwnershipService.buyGuild(player,f.id(),r.value(),r.target(),guild).message();
    }
    private static String buyUsedVehicle(ServerPlayer player,InfrastructurePlan.Facility f,Request r){
        UUID guild=vehicleOwner(player);return guild==null?VehicleOwnershipService.buyUsed(player,f.id(),UUID.fromString(r.target()),Long.parseLong(r.value())).message()
                :VehicleOwnershipService.buyUsedGuild(player,f.id(),UUID.fromString(r.target()),Long.parseLong(r.value()),guild).message();
    }
    private static String buyAircraft(ServerPlayer player,InfrastructurePlan.Facility f,Request r){
        if(!net.neoforged.fml.ModList.get().isLoaded("simpleplanes"))return "The native private aircraft service is unavailable.";
        UUID guild=vehicleOwner(player);return guild==null?PrivateAircraftService.purchase(player,f.id(),r.target(),Long.parseLong(r.value())).message()
                :PrivateAircraftService.purchaseGuild(player,guild,f.id(),r.target(),Long.parseLong(r.value())).message();
    }
    private static boolean roadVehicle(String model){return TransportService.OFFERS.stream().anyMatch(o->o.model().equals(model));}
    private static String collectVehicle(ServerPlayer player,UUID id){
        var state=TransportService.state(player.server);var vehicle=state==null?null:state.vehicle(id);if(vehicle==null)return "That vehicle registration is unavailable.";
        if(roadVehicle(vehicle.model()))return net.neoforged.fml.ModList.get().isLoaded("automobility")
                ?RoadTrafficServer.collect(player,id).message():"The native road vehicle engine is unavailable.";
        if(net.neoforged.fml.ModList.get().isLoaded("simpleplanes")&&PrivateAircraftService.supported(vehicle.model()))return PrivateAircraftService.collect(player,id).message();
        return "Collect this vehicle through its native service.";
    }
    private static String storeVehicle(ServerPlayer player,UUID id,String facility){
        var state=TransportService.state(player.server);var vehicle=state==null?null:state.vehicle(id);if(vehicle==null)return "That vehicle registration is unavailable.";
        if(roadVehicle(vehicle.model()))return net.neoforged.fml.ModList.get().isLoaded("automobility")
                ?RoadTrafficServer.store(player,id).message():"The native road vehicle engine is unavailable.";
        if(net.neoforged.fml.ModList.get().isLoaded("simpleplanes")&&PrivateAircraftService.supported(vehicle.model()))return PrivateAircraftService.store(player,id,facility).message();
        return "Store this vehicle through its native service.";
    }
    private static String recoverVehicle(ServerPlayer player,Request request){
        String[] quote=request.value().split("\\|",-1);if(quote.length!=2)return "Refresh the recovery quote before paying.";
        return VehicleRecoveryService.request(player,UUID.fromString(request.target()),quote[0],Long.parseLong(quote[1])).message();
    }
    private static List<Row> garage(ServerPlayer player,InfrastructurePlan.Facility f,InfrastructurePlan plan){
        List<Row> rows=new ArrayList<>();var state=TransportService.state(player.server);UUID selected=vehicleOwner(player);
        boolean aircraft=net.neoforged.fml.ModList.get().isLoaded("simpleplanes");
        if(f.kind()==FacilityKind.DEALERSHIP||f.kind()==FacilityKind.HANGAR||f.kind()==FacilityKind.HELIPAD||f.kind()==FacilityKind.ISLAND_ESTATE||f.kind()==FacilityKind.AIRPORT){
            rows.add(new Row("Purchase account",List.of(selected==null?money(player, "Personal ownership · your Credits"):"Guild ownership · selected native treasury"),List.of(new Action("Use personal account","vehicle_owner","",""))));
            for(UUID guild:VehicleOwnershipService.managedGuilds(player).stream().limit(32).toList()){
                var nativeGuild=net.solocraft.guild.GuildSavedData.get(player.serverLevel()).getGuild(guild);
                rows.add(new Row("Guild fleet · "+nativeGuild.name,List.of(TransportService.balance(player.server,new Actor(ActorKind.GUILD,guild))+money(player, " treasury Credits"),guild.equals(selected)?"Selected for new and used vehicle purchases":"Purchases belong to this native guild"),
                        List.of(new Action("Use guild treasury","vehicle_owner",guild.toString(),""))));
            }
        }
        if(f.kind()==FacilityKind.DEALERSHIP){
            var storage=plan.bySite(f.site()).stream().filter(v->(v.kind()==FacilityKind.GARAGE||v.kind()==FacilityKind.PARKING)&&InfrastructureServer.isReady(player.serverLevel(),v.id())&&CityLifeService.canUseGarage(player,v.id())).sorted(Comparator.comparing(v->v.kind()!=FacilityKind.PARKING)).findFirst();
            for(var offer:TransportService.OFFERS)rows.add(new Row(offer.name(),List.of(offer.price()+money(player, " Credits · ")+offer.seats()+" seat(s)",storage.map(v->"Collection: "+v.address()).orElse("The local garage is still under construction")),storage.map(v->List.of(new Action("Buy vehicle","vehicle_buy",offer.model(),v.id()))).orElse(List.of())));
            for(var used:VehicleOwnershipService.used(player,f.id())){
                var parking=plan.facility(used.garage()).orElseThrow();
                rows.add(new Row("Used · "+used.model(),List.of(used.price()+money(player, " Credits · condition ")+used.condition()+"% · "+used.odometer()+" m","Collection: "+parking.address(),"Includes this vehicle's existing installed parts"),List.of(new Action("Buy used · "+used.price(),"vehicle_used_buy",used.registration().toString(),Long.toString(used.price())))));
            }
            if(state!=null)for(var vehicle:state.vehicles()){
                long price=VehicleOwnershipService.buybackQuote(player,f.id(),vehicle.id());if(price<1)continue;
                rows.add(new Row("Sell · "+vehicle.model(),List.of("Buyback: "+price+money(player, " Credits to the registered owner"), "Includes installed parts; all cargo must be removed", "Registration "+vehicle.id()),List.of(new Action("Sell · "+price+money(player, " Credits"),"vehicle_used_sell",vehicle.id().toString(),Long.toString(price)))));
            }
        }
        if(aircraft)for(var offer:PrivateAircraftService.offers())if(PrivateAircraftService.supports(offer.model(),f)&&PrivateAircraftService.mayUseFacility(player,f))
            rows.add(new Row(offer.label(),List.of(offer.price()+money(player, " Credits · ")+offer.seats()+" seats","Native engine, starting fuel, storage and seats installed", "Collect at this facility and fly with the native controls"),List.of(new Action("Buy aircraft","aircraft_buy",offer.model(),Long.toString(offer.price())))));
        if((f.kind()==FacilityKind.GARAGE||f.kind()==FacilityKind.PARKING)&&CityLifeService.canUseGarage(player,f.id()))
            for(var offer:TransportService.OFFERS)rows.add(new Row("Rent "+offer.name(),List.of(Math.max(20,offer.price()/20)+money(player, " Credits per society day"),"Collect and return at this garage; cargo remains yours."),List.of(new Action("Rent one day","vehicle_rent",offer.model(),"1"))));
        if(state!=null)for(var vehicle:state.vehicles())if((roadVehicle(vehicle.model())||aircraft&&PrivateAircraftService.supported(vehicle.model()))&&VehicleOwnershipService.mayManage(player,vehicle)){
            boolean air=!roadVehicle(vehicle.model());List<Action> actions=new ArrayList<>();
            if(vehicle.garage().equals(f.id())&&vehicle.status()==VehicleStatus.STORED)actions.add(new Action("Collect vehicle","vehicle_collect",vehicle.id().toString(),""));
            if(vehicle.status()!=VehicleStatus.STORED&&(air?PrivateAircraftService.supports(vehicle.model(),f):f.kind()==FacilityKind.GARAGE||f.kind()==FacilityKind.PARKING))actions.add(new Action("Store vehicle","vehicle_store",vehicle.id().toString(),""));
            rows.add(new Row(vehicle.model(),List.of(label(vehicle.status().name())+" · condition "+vehicle.condition()+"%",(vehicle.owner().kind()==ActorKind.GUILD?"Native guild fleet · ":"Registration ")+vehicle.id(),"Storage: "+plan.facility(vehicle.garage()).map(InfrastructurePlan.Facility::address).orElse(vehicle.garage())),actions));
            if(air){var status=PrivateAircraftService.status(player,vehicle.id());rows.add(row("Aircraft status",List.of(status.message(),"Engine: "+status.engine()+" · fuel items "+status.fuelItems()+" · burn ticks "+status.burnTicks())));}
            if(player.getUUID().equals(vehicle.renter()))rows.add(new Row("Rental return",List.of("Paid through society day "+vehicle.rentalUntil()),List.of(new Action("Return rental","vehicle_return",vehicle.id().toString(),""))));
            else{
                List<Action> security=new ArrayList<>();security.add(new Action(vehicle.locked()?"Unlock":"Lock","vehicle_lock",vehicle.id().toString(),Boolean.toString(!vehicle.locked())));
                security.add(new Action("Repair",air?"aircraft_repair":"vehicle_repair",vehicle.id().toString(),""));
                rows.add(new Row("Vehicle security and repair",List.of(vehicle.locked()?"Locked for the owner, guild crew and named keys":"Unlocked for public use"),security));
                for(var guest:player.server.getPlayerList().getPlayers())if(!guest.getUUID().equals(player.getUUID()))rows.add(new Row("Key · "+guest.getGameProfile().getName(),List.of(vehicle.keys().contains(guest.getUUID())?"Authorized driver":"No vehicle key"),List.of(new Action(vehicle.keys().contains(guest.getUUID())?"Revoke key":"Grant key","vehicle_guest",vehicle.id().toString(),guest.getUUID().toString()))));
            }
        }
        for(var vehicle:VehicleRecoveryService.nearby(player).stream().filter(v->roadVehicle(v.model())).limit(4).toList())
            for(var destination:VehicleRecoveryService.destinations(player,vehicle.id()).stream().limit(4).toList()){
                var quote=VehicleRecoveryService.quote(player,vehicle.id(),destination.id());if(!quote.available())continue;
                rows.add(new Row("Roadside recovery · "+vehicle.model(),List.of("To "+destination.address(),quote.fare()+money(player, " Credits · ")+quote.seconds()+" game seconds", "Keeps the original vehicle, installed parts and cargo"),List.of(new Action("Recover · "+quote.fare(),"vehicle_recover",vehicle.id().toString(),destination.id()+"|"+quote.fare()))));
            }
        for(var vehicle:VehicleRecoveryService.recoveries(player)){
            var status=VehicleRecoveryService.status(player.serverLevel(),vehicle.id());
            rows.add(row("Vehicle recovery",List.of(status.message(),"Progress "+status.elapsed()+" / "+status.duration()+" game seconds")));
        }
        return rows.isEmpty()?List.of(row("Vehicle services",List.of("Visit a dealership to buy a road vehicle, or an authorized airfield for a private aircraft."))):rows;
    }
    private static List<Row> services(ServerPlayer player,InfrastructurePlan.Facility f,CityLifeState state){
        List<Row> rows=new ArrayList<>(institutions(f));var business=state.businesses().stream().filter(b->b.facility().equals(f.id())).findFirst();
        var development=com.huntersandgates.citylife.CityDevelopment.status(player.serverLevel(),state,f);
        if(!development.isEmpty())rows.add(row("Local development",development));
        if(f.kind()==FacilityKind.HOSPITAL||f.kind()==FacilityKind.CLINIC)rows.add(new Row("Medical care",List.of(money(player, "40 Credits · professional recovery of up to 8 health points"),"One funded treatment per society day; emergency and training limits apply."),List.of(new Action("Request treatment","medical_care","",""))));
        if(f.municipalPowerPilot()){
            var power=com.huntersandgates.citylife.MunicipalPowerService.reading(player.server,f.id());
            rows.add(row(f.municipalOperatingUtilities()?"Municipal electricity · fuelled generation":f.municipalEssentialPower()?"Municipal electricity · essential-service grid":"Municipal electricity · grid-feed pilot",List.of(power.status().message(),
                    power.capacity()<0?"Capacity not yet observed":power.allocated()+" / "+power.capacity()+" observed grid units allocated",
                    power.demand()>0?(f.municipalEssentialPower()?"Connection demand: ":"Ordinary retail connection demand: ")+power.demand()+" units":
                            f.municipalOperatingUtilities()?"Three native furnace banks; 2 units reserved for waterworks":"Civic feed; physical cells and logical local connections")));
            if(f.municipalOperatingUtilities()&&f.kind()==FacilityKind.GOVERNMENT){
                var plant=com.huntersandgates.citylife.MunicipalGeneration.reading(player.serverLevel(),f);
                var first=com.huntersandgates.city.infrastructure.MunicipalPlantFixtures.furnace(f,0);
                rows.add(row("Power plant operation",List.of(plant.activeBanks()+" / 3 generator banks supplying the substation.",
                        "Local engineers carry real input and fuel, collect finished output and supply charcoal filters. Exhausted banks stop supplying power.",
                        "First furnace: "+first.getX()+", "+first.getY()+", "+first.getZ()+". Other banks are 2 and 4 blocks east.")));
                rows.add(row("Plant workers",com.huntersandgates.citylife.MunicipalPlantOperations.status(player.serverLevel(),f)));
            }
        }
        if(f.municipalWaterPilot()){
            var water=com.huntersandgates.citylife.MunicipalWaterService.reading(player.server,f.id());
            rows.add(row(f.municipalOperatingUtilities()?"Municipal water · supply and sewage":"Municipal water · cistern pilot",List.of(water.status().message(),
                    water.capacity()<0?"Capacity not yet observed":water.allocated()+" / "+water.capacity()+" observed water units allocated",
                    water.demand()>0?"Connection demand: "+water.demand()+" units":"Civic cistern source; physical cells and logical connections")));
            if(f.municipalOperatingUtilities()&&f.kind()==FacilityKind.GOVERNMENT)
                rows.add(row("Water treatment",com.huntersandgates.citylife.MunicipalWaterWorks.status(player.serverLevel(),f)));
        }
        if(f.municipalMaterialRepairPilot()||f.municipalOperatingUtilities()||f.municipalOperatingSupplier()){
            var supply=com.huntersandgates.citylife.CityReconstruction.supplyStatus(player.serverLevel(),state,f);
            for(int i=0;i<supply.size();i+=2)rows.add(row("Municipal reconstruction supplies",supply.subList(i,Math.min(i+2,supply.size()))));
            if((f.municipalOperatingUtilities()||f.municipalOperatingSupplier())&&!CityLifeState.RESIDENTIAL.contains(f.kind().name())){
                var locker=com.huntersandgates.citylife.MunicipalRepairSupply.locker(f);
                rows.add(row("Utility maintenance",List.of("Local engineers use actual repair materials and receive payment after restoring damaged equipment.",
                        "Repair stock: "+locker.getX()+", "+locker.getY()+", "+locker.getZ()+". Rebuilt furnaces and barrels start empty; their old contents are not recreated.")));
            }
        }
        if(f.municipalRepairSupplier()){
            var plan=InfrastructureServer.planFor(player.serverLevel()).orElse(null);
            if(plan!=null&&(plan.powerFacilities().stream().anyMatch(InfrastructurePlan.Facility::municipalStructuralRepairPilot)
                    ||plan.allPowerFacilities().stream().anyMatch(InfrastructurePlan.Facility::municipalOperatingUtilities))){
                var quote=com.huntersandgates.citylife.MunicipalSupplyIntake.quote(player,f.id());
                rows.add(new Row("Municipal material intake",List.of(quote.message(),"Buys needed materials for repairs, construction and plant operation from the existing public funds."),
                        quote.available()?List.of(new Action("Sell "+quote.count()+" · "+quote.total()+money(player, " Credits"),"supply_sell",quote.item(),quote.count()+":"+quote.total())):List.of()));
            }
        }
        if(state.ordinaryRetailRepairPending(f.id()))rows.add(row("Ordinary retail temporarily paused",List.of("Public repair records await inspection or restoration.","Ordinary purchases resume when the existing reconstruction queue clears this facility.")));
        for(var offer:CityLifeService.shopOffers(player.server,f.id())){
            boolean retail=Set.of(FacilityKind.SHOP,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT).contains(f.kind())
                    &&Good.valueOf(offer.id().toUpperCase(Locale.ROOT)).admitted(f.kind().name());
            List<Action> purchases=retail?CityServiceDirectory.purchaseQuantities(offer.available()).stream()
                    .map(quantity->new Action("Buy "+quantity+" · "+offer.price()*quantity+money(player, " Credits"),"shop_buy",offer.id(),Integer.toString(quantity))).toList():List.of();
            rows.add(new Row(offer.label(),List.of(offer.price()+money(player, " Credits per item · ")+offer.available()+" in stock"),purchases));
        }
        if(f.kind()==FacilityKind.SHOP)for(var print:com.huntersandgates.society.commerce.CityPressService.offers(player,f.id()))
            rows.add(new Row(print.title(),List.of(print.price()+money(player, " Credits · one original consigned print"),"Historical collectible; no power or membership bonus"),
                    List.of(new Action("Buy print","press_buy",print.id().toString(),""))));
        business.ifPresent(b->rows.add(row("Business services",List.of("Staff "+b.employees().size()+" · "+label(b.job().name()),"Recorded sales "+b.totalSales()+money(player, " Credits · wages paid ")+b.totalWages()))));
        for(var report:state.reports())if(report.actor().equals(player.getUUID())&&report.facility().equals(f.id()))rows.add(row("Practice report · "+label(report.scenario().name()),List.of("Hits "+report.hits()+" · measured damage "+String.format(Locale.ROOT,"%.1f",report.damage()),report.reason())));
        for(var incident:state.incidents())if(incident.country()==f.countryId()&&incident.city()==f.cityId())rows.add(row(label(incident.kind().name()),List.of("Response "+label(incident.status().name()),"Affected residents "+incident.affected().size())));
        for(var parcel:state.parcels())if(parcel.sender().equals(player.getUUID())||parcel.recipient().equals(player.getUUID())){
            List<Action> actions=new ArrayList<>();actions.add(new Action("Collect parcel","freight_claim",parcel.id().toString(),""));
            if(parcel.sender().equals(player.getUUID()))actions.add(new Action("Cancel dispatch","freight_cancel",parcel.id().toString(),""));
            var details=new ArrayList<String>();details.add("From "+parcel.origin());details.add("To "+parcel.destination());
            if(parcel.recovering())details.add("Awaiting roadside recovery");
            else if(parcel.status()==ParcelStatus.READY||parcel.status()==ParcelStatus.RETURNED)details.add("Collect at "+parcel.collectionFacility());
            rows.add(new Row("Parcel · "+label(parcel.status().name()),details,actions));
        }
        if(f.kind()==FacilityKind.FREIGHT_TERMINAL){
            var plan=InfrastructureServer.planFor(player.serverLevel()).orElseThrow();
            for(var destination:plan.facilities())if(!destination.id().equals(f.id())&&destination.kind()==FacilityKind.FREIGHT_TERMINAL&&state.property(destination.id())!=null)
                rows.add(new Row("Delivery to "+destination.address(),List.of("Send the exact stack held in your main hand.","Collect at the destination after its paid freight journey."),List.of(new Action("Send held item","freight_send",destination.id(),""))));
        }
        if(f.kind()==FacilityKind.GOVERNMENT&&(player.hasPermissions(2)||player.server.isSingleplayerOwner(player.getGameProfile()))){
            var transport=TransportService.state(player.server);if(transport!=null){
                var options=transport.options();rows.add(new Row("Visible road traffic",List.of("Current density: "+options.trafficDensity()+" vehicles","Households and public services continue their daily schedules."),List.of(new Action("Disabled","traffic_density","","0"),new Action("Normal","traffic_density","","12"),new Action("Busy","traffic_density","","32"))));
                rows.add(new Row("International passenger services",List.of(options.internationalTravel()?"Cross-border services enabled":"Cross-border passenger services suspended","National access policies still apply."),List.of(new Action(options.internationalTravel()?"Suspend":"Enable","international_travel","",Boolean.toString(!options.internationalTravel())))));
            }
        }
        return rows.isEmpty()?List.of(row("Public services",List.of("This facility is registered in the shared city economy.","Local staff follow their work and household routines."))):rows;
    }
    private static List<Row> directory(ServerPlayer player,InfrastructurePlan.Facility f,InfrastructurePlan plan,CityLifeState state){
        var choice=DIRECTORY_CHOICES.getOrDefault(player,CityServiceDirectory.Category.ALL);
        List<Row> rows=new ArrayList<>();
        var categories=CityServiceDirectory.Category.values();
        for(int first=0;first<categories.length;first+=3){
            List<Action> actions=new ArrayList<>();
            for(int index=first;index<Math.min(first+3,categories.length);index++){
                var category=categories[index];
                if(category!=choice)actions.add(new Action(category.label,"directory_filter","",category.name()));
            }
            if(!actions.isEmpty())rows.add(new Row("Find local services · "+choice.label,
                    List.of("Registered facilities first; distance is straight-line, not a route quote."),actions));
        }
        if(CityNavigationService.active(player))rows.add(new Row("Active road directions",List.of("Guidance follows the saved road network and does not load distant chunks."),List.of(new Action("End directions","stop_navigation","",""))));
        Map<String,InfrastructurePlan.Facility> facilities=new HashMap<>();
        List<CityServiceDirectory.Entry> entries=new ArrayList<>();
        for(var v:plan.bySite(f.site())){
            facilities.put(v.id(),v);
            boolean built=InfrastructureServer.isReady(player.serverLevel(),v.id());
            var property=state.property(v.id());
            boolean registered=property!=null&&property.kind().equals(v.kind().name())&&property.country()==v.countryId()&&property.city()==v.cityId();
            long dx=(long)v.entrance().getX()-player.blockPosition().getX(),dz=(long)v.entrance().getZ()-player.blockPosition().getZ();
            entries.add(new CityServiceDirectory.Entry(v.id(),v.kind(),CityServiceDirectory.status(built,registered),dx*dx+dz*dz));
        }
        var selected=CityServiceDirectory.select(entries,choice);
        if(selected.isEmpty())rows.add(row("No matching facilities",List.of("This city has no saved site for the selected category.")));
        for(var entry:selected){
            var v=facilities.get(entry.id());
            String detail=v.kind()==FacilityKind.ISLAND_ESTATE?"Offshore estate · private helicopter apron":"Visit the physical terminal for available services.";
            if(entry.status()==CityServiceDirectory.Status.REGISTERED){
                var property=state.property(v.id());
                if(Set.of(FacilityKind.SHOP,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT).contains(v.kind())){
                    var business=state.business(v.id());
                    if(business==null)detail="No registered business account yet.";
                    else {
                        long goods=business.stock().entrySet().stream().filter(e->e.getKey().admitted(v.kind().name())&&!e.getKey().pressSupply())
                                .mapToLong(Map.Entry::getValue).sum();
                        detail=goods+" food items recorded in stock; purchase at the local counter.";
                    }
                }else if(v.kind()==FacilityKind.HOSPITAL||v.kind()==FacilityKind.CLINIC)
                    detail="Request treatment at the local counter; ordinary limits apply.";
                else if(v.kind().residential()&&property.listed())detail="Property listed; visit the local counter for the current terms.";
            }
            List<Action> actions=v.id().equals(f.id())||v.kind()==FacilityKind.ISLAND_ESTATE?List.of():
                    List.of(new Action(entry.status()==CityServiceDirectory.Status.PLANNED?"Route to planned site":"Road directions","navigate",v.id(),""));
            rows.add(new Row(v.kind().label(),List.of(v.address(),coordinates(v.entrance())+" · "+Math.round(Math.sqrt(entry.distanceSquared()))+" blocks away",
                    entry.status().label+" · "+detail),actions));
        }
        return rows;
    }
    private static String coordinates(net.minecraft.core.BlockPos p){return p.getX()+", "+p.getY()+", "+p.getZ();}
    private static Row row(String title,List<String> lines){return new Row(title,lines,List.of());}
    private static String label(String name){String s=name.toLowerCase(Locale.ROOT).replace('_',' ');return Character.toUpperCase(s.charAt(0))+s.substring(1);}
    private static String description(Equipment e){return switch(e){case DUMMY->"Adjustable rank and resistance against a contained physical target.";case BARRIER->"Containment checks for bounded attacks.";case GRAVITY->"Controlled movement resistance with emergency cleanup.";case REFLEX->"Reaction and defensive practice.";case ENDURANCE->"Measured effort and recovery.";case PRECISION->"Ranged accuracy inside the arena.";case LABORATORY->"Native experiment workstations and safe testing.";case SIMULATION->"Discovered scenarios without gate loot or raid rewards.";case RECOVERY->"Bounded recovery between practice sessions.";case MEASUREMENT->"Recorded hits, output and completed objectives.";case POWER_TEST->"Native ability evaluation within the facility's safe limits.";};}
    /** Currency-only literal fragments are formatted before names, addresses or item text are joined. */
    private static String money(ServerPlayer player, String template) {
        return com.huntersandgates.society.WorldCurrencyLabels.forCurrency(template,
                com.huntersandgates.currency.WorldCredits.displaysCredits(player));
    }

}
