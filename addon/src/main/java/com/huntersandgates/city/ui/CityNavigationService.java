package com.huntersandgates.city.ui;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Optional directions along the authoritative physical graph; never loads a destination or moves a traveler. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class CityNavigationService {
    private static final Map<ServerPlayer,Journey> ACTIVE=new WeakHashMap<>();
    private static final class Journey {
        final RoadVehicleRoute.Path path;final String destination,address;double progress;
        Journey(RoadVehicleRoute.Path path,String destination,String address){this.path=path;this.destination=destination;this.address=address;}
    }
    private CityNavigationService(){}
    public static String start(ServerPlayer player,String origin,String destination){
        var plan=InfrastructureServer.planFor(player.serverLevel()).orElse(null);
        var roads=RoadConstructionServer.planFor(player.serverLevel()).orElse(null);
        if(plan==null||roads==null||!ModernWorldServer.enabled(player.serverLevel()))return "Road navigation is unavailable in this world.";
        var from=plan.facility(origin).orElse(null);var to=plan.facility(destination).orElse(null);
        if(from==null||to==null||from.id().equals(to.id())||player.distanceToSqr(Vec3.atCenterOf(from.terminal()))>24*24)
            return "Choose another destination at a nearby city terminal.";
        var path=new RoadVehicleRoute(roads).route(new Point(from.entrance().getX(),from.entrance().getZ()),new Point(to.entrance().getX(),to.entrance().getZ())).orElse(null);
        if(path==null)return "There is no continuous road route to this destination. Check its rail, ferry or flight services.";
        ACTIVE.put(player,new Journey(path,to.id(),to.address()));
        return "Directions started: "+path.distance()+" blocks to "+to.address()+". Follow the road guidance above your hotbar.";
    }
    public static String stop(ServerPlayer player){ACTIVE.remove(player);return "Road directions ended.";}
    public static boolean active(ServerPlayer player){return ACTIVE.containsKey(player);}
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer player)||player.tickCount%20!=0)return;
        Journey journey=ACTIVE.get(player);if(journey==null)return;
        var current=RoadConstructionServer.planFor(player.serverLevel()).orElse(null);
        if(current==null||!current.fingerprint().equals(journey.path.fingerprint())||!player.isAlive()){
            ACTIVE.remove(player);return;
        }
        double next=journey.path.project(player.getX(),player.getZ(),journey.progress);
        var nearest=journey.path.sample(next,0);double distance=Math.hypot(nearest.x()-player.getX(),nearest.z()-player.getZ());
        if(distance>18){
            player.displayClientMessage(Component.literal("Route to "+journey.address+" · reach the road at "+(int)nearest.x()+", "+(int)nearest.z()),true);return;
        }
        journey.progress=next;long remaining=Math.max(0,Math.round(journey.path.distance()-next));
        if(remaining<=7){ACTIVE.remove(player);player.displayClientMessage(Component.literal("Arrived · "+journey.address),true);return;}
        var ahead=journey.path.sample(Math.min(journey.path.distance(),next+24),0);
        double dx=ahead.x()-player.getX(),dz=ahead.z()-player.getZ();
        String direction=Math.abs(dx)>Math.abs(dz)?dx>0?"East":"West":dz>0?"South":"North";
        player.displayClientMessage(Component.literal(direction+" · "+remaining+" blocks · "+journey.address),true);
    }
}
