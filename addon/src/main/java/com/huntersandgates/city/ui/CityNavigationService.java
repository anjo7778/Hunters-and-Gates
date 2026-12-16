package com.huntersandgates.city.ui;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.transport.service.TransportService;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Optional directions along the authoritative physical graph; never loads a destination or moves a traveler. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class CityNavigationService {
    private static final Map<ServerPlayer,Journey> ACTIVE=new WeakHashMap<>();
    private static final class Journey {
        final String planFingerprint,address;final ResourceKey<Level> dimension;final Point destination;final RoadVehicleRoute router;
        final ImportedDeskRouting.RoadOffice endpoint;
        final OfficeRoadArrival<com.huntersandgates.citylife.ImportedInstitution> arrival;
        RoadVehicleRoute.Path path;Set<String> closures;double progress;
        Journey(RoadConstructionPlan plan,RoadVehicleRoute router,RoadVehicleRoute.Path path,Point destination,String address,
                ResourceKey<Level> dimension,Set<String> closures,
                OfficeRoadArrival<com.huntersandgates.citylife.ImportedInstitution> arrival, ImportedDeskRouting.RoadOffice endpoint){
            this.arrival=arrival;
            this.endpoint=endpoint;
            planFingerprint=plan.fingerprint();this.router=router;this.path=path;this.destination=destination;this.address=address;
            this.dimension=dimension;this.closures=closures;
        }
    }
    private CityNavigationService(){}
    public static String start(ServerPlayer player,String origin,String destination){
        return start(player,origin,destination,null,null);
    }
    public static String startQuoted(ServerPlayer player,ImportedDeskRouting.RoadOffice from,
                                     ImportedDeskRouting.RoadOffice to){
        if(from==null || to==null)return "Reopen the phone for current directions.";
        return start(player,from.id(),to.id(),from,to);
    }
    private static String start(ServerPlayer player,String origin,String destination,
                                ImportedDeskRouting.RoadOffice expectedFrom,ImportedDeskRouting.RoadOffice expectedTo){
        var plan=InfrastructureServer.planFor(player.serverLevel()).orElse(null);
        var roads=RoadConstructionServer.planFor(player.serverLevel()).orElse(null);
        var transport=TransportService.state(player.server);
        if(plan==null||roads==null||transport==null||!ModernWorldServer.enabled(player.serverLevel()))return "Road navigation is unavailable in this world.";
        var from=plan.facility(origin).orElse(null);var to=plan.facility(destination).orElse(null);
        if(from==null||to==null||from.id().equals(to.id())||player.distanceToSqr(Vec3.atCenterOf(from.terminal()))>24*24)
            return "Choose another destination at a nearby city terminal.";
        var departure=ImportedDeskRouting.roadOffice(player,plan,from);
        var endpoint=ImportedDeskRouting.roadOffice(player,plan,to);
        if(departure==null || endpoint==null || expectedFrom!=null && !expectedFrom.matches(departure)
                || expectedTo!=null && !expectedTo.matches(endpoint))
            return "Office directions changed. Reopen the phone.";
        var router=new RoadVehicleRoute(roads);var target=new Point(to.entrance().getX(),to.entrance().getZ());var closures=transport.closedRoadEdges();
        ACTIVE.remove(player);
        var path=router.route(new Point(from.entrance().getX(),from.entrance().getZ()),target,closures).orElse(null);
        if(path==null)return "No open road route reaches this destination. Check its rail, ferry or flight services.";
        ACTIVE.put(player,new Journey(roads,router,path,target,to.address(),player.level().dimension(),closures,
                ImportedDeskRouting.departure(player,to.id(),plan.fingerprint()),endpoint));
        return "Directions started: "+path.distance()+" blocks to "+to.address()+". Follow the road guidance above your hotbar.";
    }
    public static String stop(ServerPlayer player){ACTIVE.remove(player);return "Road directions ended.";}
    public static boolean active(ServerPlayer player){return ACTIVE.containsKey(player);}
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer player)||player.tickCount%20!=0)return;
        Journey journey=ACTIVE.get(player);if(journey==null)return;
        var current=RoadConstructionServer.planFor(player.serverLevel()).orElse(null);
        var transport=TransportService.state(player.server);
        if(current==null||transport==null||!current.fingerprint().equals(journey.planFingerprint)
                ||!player.level().dimension().equals(journey.dimension)||!ModernWorldServer.enabled(player.serverLevel())||!player.isAlive()){
            ACTIVE.remove(player);return;
        }
        var destination=journey.path.sample(journey.path.distance(),0);
        if(Math.hypot(destination.x()-player.getX(),destination.z()-player.getZ())<=7&&Math.abs(destination.y()-player.getY())<=3){
            if(journey.endpoint.reception() && !player.isPassenger()){
                var plan=InfrastructureServer.planFor(player.serverLevel()).orElse(null);
                var facility=plan==null ? null : plan.facility(journey.endpoint.id()).orElse(null);
                if(!journey.endpoint.matches(ImportedDeskRouting.roadOffice(player,plan,facility))){
                    ACTIVE.remove(player,journey);
                    player.displayClientMessage(Component.literal("Road reached · Office directions unavailable"),true);
                    return;
                }
            }
            var hint=ImportedDeskRouting.arrival(player,journey.arrival,journey.address);
            if(!hint.waitForExit())ACTIVE.remove(player,journey);
            player.displayClientMessage(Component.literal(hint.message()),true);return;
        }
        if(journey.arrival.waiting()){ACTIVE.remove(player,journey);return;}
        double next=journey.path.project(player.getX(),player.getZ(),journey.progress);
        var closures=transport.closedRoadEdges();
        if(!closures.equals(journey.closures)){
            boolean affected=journey.path.remainingCells(next).stream().anyMatch(cell->closures.contains(cell)&&!journey.closures.contains(cell));
            journey.closures=closures;
            if(affected){
                var rerouted=journey.router.routeFromRoad(new Point(player.blockPosition().getX(),player.blockPosition().getZ()),journey.destination,closures).orElse(null);
                if(rerouted==null){
                    ACTIVE.remove(player);
                    player.displayClientMessage(Component.literal("Road route unavailable · "+journey.address+" · request new directions from a safe road terminal."),true);
                    return;
                }
                journey.path=rerouted;journey.progress=0;next=journey.path.project(player.getX(),player.getZ(),0);
            }
        }
        var nearest=journey.path.sample(next,0);double distance=Math.hypot(nearest.x()-player.getX(),nearest.z()-player.getZ());
        if(distance>18){
            player.displayClientMessage(Component.literal("Route to "+journey.address+" · reach the road at "+(int)nearest.x()+", "+(int)nearest.z()),true);return;
        }
        journey.progress=next;long remaining=Math.max(0,Math.round(journey.path.distance()-next));
        if(remaining<=7){player.displayClientMessage(Component.literal("Reach the road entrance · "+journey.address),true);return;}
        var ahead=journey.path.sample(Math.min(journey.path.distance(),next+24),0);
        double dx=ahead.x()-player.getX(),dz=ahead.z()-player.getZ();
        String direction=Math.abs(dx)>Math.abs(dz)?dx>0?"East":"West":dz>0?"South":"North";
        player.displayClientMessage(Component.literal(direction+" · "+remaining+" blocks · "+journey.address),true);
    }
}
