package com.huntersandgates.city.ui;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** A physical entrypoint to the original directory, not a second service catalog.
 * Recorded terminal locations never establish current stock, staffing or road access. */
public final class CityServiceDiscovery {
    public static final int MAX_LOCATIONS=3;
    private CityServiceDiscovery(){}

    public record Lookup(String message,Optional<InfrastructurePlan.Facility> nearby,
                         List<InfrastructurePlan.Facility> recorded) {
        public Lookup {recorded=List.copyOf(recorded);}
    }

    /** Reads existing plan, completion and registration owners. Does not bind city
     * state, register facilities, request chunks or invoke the terminal portal. */
    public static Lookup locate(ServerPlayer player){
        CountryServer.requireThread(player.server);
        if(!player.isAlive()||player.isRemoved()||player.isSpectator()
                ||!ModList.get().isLoaded("hunter_society")||!ModernWorldServer.enabled(player.serverLevel()))
            return unavailable("City service terminals are unavailable here.");
        var level=player.serverLevel();
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null)return unavailable("This world's city terminal records are unavailable.");
        // The native getter can create a missing SavedData owner, and
        // SocietyServices.state initializes services and binds history. Read only
        // the already-cached native owner through the existing storage accessor.
        var storage=(WorkshopDataStorageAccessor)(Object)player.server.overworld().getDataStorage();
        if(!(storage.huntersgates$cachedData().get("hunter_society") instanceof HunterSocietySavedData data))
            return unavailable("Saved city service records are unavailable.");
        var carrier=(SocietyServicesCarrier)(Object)data;
        var services=carrier.hg$getServices();
        if(carrier.hg$getQuarantinedServices()!=null||services==null)
            return unavailable("Saved city service records are unavailable.");
        var state=services.cityLife();
        if(!plan.fingerprint().equals(state.infrastructureFingerprint()))
            return unavailable("City service records do not match the active city plan.");
        long cycle=Math.max(0,data.getSimulationCycle());
        var order=Comparator.comparingDouble((InfrastructurePlan.Facility f)->player.blockPosition().distSqr(f.terminal()))
                .thenComparing(InfrastructurePlan.Facility::id);
        var recorded=new ArrayList<InfrastructurePlan.Facility>(MAX_LOCATIONS+1);
        InfrastructurePlan.Facility nearby=null;
        for(var facility:plan.facilities()){
            var property=state.property(facility.id());
            if(!InfrastructureServer.isReady(level,facility.id())||!matches(property,facility))continue;
            recorded.add(facility);recorded.sort(order);
            if(recorded.size()>MAX_LOCATIONS)recorded.remove(MAX_LOCATIONS);
            if((loadedExterior(player,facility)||loadedInterior(player,facility,property,cycle))
                    &&(nearby==null||order.compare(facility,nearby)<0))nearby=facility;
        }
        return new Lookup(recorded.isEmpty()?"No completed, registered city terminal is recorded here."
                :"Recorded public terminal locations; current counter and service availability is unverified.",
                Optional.ofNullable(nearby),recorded);
    }

    public static int show(ServerPlayer player){
        var lookup=locate(player);
        var facility=lookup.nearby().orElse(null);
        if(facility!=null){
            // Preserve the original access owner at the actual opening boundary.
            boolean allowed=loadedExterior(player,facility)&&CityTerminalAccess.permitted(player,facility.id());
            if(!allowed){
                var interior=CityTerminalAccess.interiorPosition(facility).orElse(null);
                allowed=interior!=null&&CityTerminalAccess.permittedInterior(player,facility.id(),interior);
            }
            if(allowed){CityTerminalNetwork.open(player,facility.id(),CityTerminalNetwork.Section.DIRECTORY);return 1;}
        }
        player.sendSystemMessage(Component.literal(lookup.message()));
        for(var recorded:lookup.recorded()){
            var pos=recorded.terminal();
            long distance=Math.round(Math.sqrt(player.blockPosition().distSqr(pos)));
            player.sendSystemMessage(Component.literal(recorded.address()+" · terminal "+pos.getX()+", "+pos.getY()+", "+pos.getZ()
                    +" · about "+distance+" blocks straight-line"));
        }
        if(!lookup.recorded().isEmpty())player.sendSystemMessage(Component.literal(
                "Walk to a recorded terminal and use its lectern or run /huntercity services nearby to open the local directory."));
        return lookup.recorded().isEmpty()?0:1;
    }

    private static Lookup unavailable(String message){return new Lookup(message,Optional.empty(),List.of());}
    private static boolean matches(CityLifeState.Property property,InfrastructurePlan.Facility facility){
        return property!=null&&property.kind().equals(facility.kind().name())&&property.country()==facility.countryId()
                &&property.city()==facility.cityId()&&property.address().equals(facility.address());
    }
    private static boolean loadedExterior(ServerPlayer player,InfrastructurePlan.Facility facility){
        var pos=facility.terminal();var level=player.serverLevel();
        // Exterior civic terminals remain public even when the deed is private.
        return player.blockPosition().distSqr(pos)<=24*24&&level.hasChunkAt(pos)&&level.getBlockState(pos).is(Blocks.LECTERN);
    }
    private static boolean loadedInterior(ServerPlayer player,InfrastructurePlan.Facility facility,CityLifeState.Property property,long cycle){
        if(!facility.usableBounds().contains(player.position())||!property.mayEnter(player.getUUID(),cycle))return false;
        var pos=CityTerminalAccess.interiorPosition(facility).orElse(null);var level=player.serverLevel();
        return pos!=null&&player.distanceToSqr(Vec3.atCenterOf(pos))<=6*6
                &&level.hasChunkAt(pos)&&level.getBlockState(pos).is(Blocks.LECTERN);
    }
}
