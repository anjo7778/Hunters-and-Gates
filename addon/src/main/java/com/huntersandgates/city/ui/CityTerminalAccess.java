package com.huntersandgates.city.ui;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.citylife.CityLifeService;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** The existing civic terminal, with an additional exact physical indoor access point.
 * The original plan, construction ledger, property and transaction owners retain authority. */
public final class CityTerminalAccess {
    private CityTerminalAccess(){}
    public static Optional<BlockPos> interiorPosition(InfrastructurePlan.Facility facility){
        // Only authored reception lecterns may act as service counters. These
        // institutional templates expose existing Society pages, not new services.
        // Training equipment, private homes and restricted annexes are not counters.
        if(!switch(facility.kind()){
            case SHOP,SUPERMARKET,RESTAURANT,HOSPITAL,CLINIC,
                 GUILD_HQ,ASSOCIATION,GOVERNMENT,POLICE,CONTAINMENT,WORKSHOP,
                 AUCTION_HOUSE,BANK,INSURANCE,NEWSROOM,UNIVERSITY,FREIGHT_TERMINAL->true;
            default->false;
        })return Optional.empty();
        var box=facility.footprint();
        var pos=new BlockPos(box.minX()+5,facility.groundY()+1,box.minZ()+9);
        var expected=ModernFacilityTemplates.block(facility,pos.getX(),pos.getY(),pos.getZ());
        return expected!=null&&expected.is(Blocks.LECTERN)?Optional.of(pos):Optional.empty();
    }
    /** The authored observation lectern operates the existing training systems.
     * It is equipment, not a reception counter or a civilian staff destination. */
    public static Optional<BlockPos> trainingConsolePosition(InfrastructurePlan.Facility facility){
        if(!facility.kind().training())return Optional.empty();
        return facility.rooms().stream().filter(room->room.kind().equals("observation"))
                .map(room->new BlockPos(room.minX(),room.minY(),room.minZ()))
                .filter(pos->{
                    var expected=ModernFacilityTemplates.block(facility,pos.getX(),pos.getY(),pos.getZ());
                    return facility.usableBounds().contains(Vec3.atCenterOf(pos))&&expected!=null&&expected.is(Blocks.LECTERN);
                }).findFirst();
    }
    /** Authored passenger-desk positions, separate from civilian work counters.
     * No arbitrary lectern, control tower, depot or boarding platform is admitted. */
    public static List<BlockPos> travelCounterPositions(InfrastructurePlan.Facility facility){
        List<BlockPos> local=switch(facility.kind()){
            case BUS_TERMINAL -> List.of(new BlockPos(5,1,9));
            case RAIL_STATION,METRO_STATION -> List.of(new BlockPos(6,1,6));
            case PORT -> List.of(new BlockPos(5,1,5));
            case AIRPORT -> java.util.stream.IntStream.rangeClosed(2,8)
                    .mapToObj(i->new BlockPos(i*8,1,10)).toList();
            default -> List.of();
        };
        var box=facility.footprint();
        return local.stream().map(pos->pos.offset(box.minX(),facility.groundY(),box.minZ()))
                .filter(pos->{
                    var expected=ModernFacilityTemplates.block(facility,pos.getX(),pos.getY(),pos.getZ());
                    return facility.usableBounds().contains(Vec3.atCenterOf(pos))&&expected!=null&&expected.is(Blocks.LECTERN);
                }).toList();
    }
    public static boolean permitted(ServerPlayer player,String id){
        if(!ModernWorldServer.enabled(player.serverLevel()))return false;
        var facility=InfrastructureServer.facility(player.serverLevel(),id).orElse(null);
        return facility!=null&&InfrastructureServer.isReady(player.serverLevel(),id)
                &&(player.blockPosition().distSqr(facility.terminal())<=24*24||nearInterior(player,facility)
                    ||nearTravelCounter(player,facility)||nearTrainingConsole(player,facility));
    }
    /** Only an existing, loaded original interior block can open the indoor counter. */
    public static boolean permittedInterior(ServerPlayer player,String id,BlockPos clicked){
        if(!ModernWorldServer.enabled(player.serverLevel()))return false;
        var facility=InfrastructureServer.facility(player.serverLevel(),id).orElse(null);
        return facility!=null&&InfrastructureServer.isReady(player.serverLevel(),id)
                &&interiorPosition(facility).filter(clicked::equals).isPresent()&&nearInterior(player,facility);
    }
    /** Exact clicked desk admission; a second valid desk cannot authorize the wrong click. */
    public static boolean permittedTravelInterior(ServerPlayer player,String id,BlockPos clicked){
        if(!ModernWorldServer.enabled(player.serverLevel()))return false;
        var facility=InfrastructureServer.facility(player.serverLevel(),id).orElse(null);
        return facility!=null&&InfrastructureServer.isReady(player.serverLevel(),id)
                &&travelCounterPositions(facility).contains(clicked)&&nearCounter(player,facility,clicked);
    }
    public static boolean permittedTrainingInterior(ServerPlayer player,String id,BlockPos clicked){
        if(!ModernWorldServer.enabled(player.serverLevel()))return false;
        var facility=InfrastructureServer.facility(player.serverLevel(),id).orElse(null);
        return facility!=null&&InfrastructureServer.isReady(player.serverLevel(),id)
                &&trainingConsolePosition(facility).filter(clicked::equals).isPresent()
                &&nearCounter(player,facility,clicked);
    }
    /** Local booking admission only; never a boarding, route or ticket receipt. */
    public static boolean permittedTravelCounter(ServerPlayer player,String id){
        if(!ModernWorldServer.enabled(player.serverLevel()))return false;
        var facility=InfrastructureServer.facility(player.serverLevel(),id).orElse(null);
        return facility!=null&&InfrastructureServer.isReady(player.serverLevel(),id)&&nearTravelCounter(player,facility);
    }
    private static boolean nearInterior(ServerPlayer player,InfrastructurePlan.Facility facility){
        return nearCounter(player,facility,interiorPosition(facility).orElse(null));
    }
    private static boolean nearTravelCounter(ServerPlayer player,InfrastructurePlan.Facility facility){
        return travelCounterPositions(facility).stream().anyMatch(pos->nearCounter(player,facility,pos));
    }
    private static boolean nearTrainingConsole(ServerPlayer player,InfrastructurePlan.Facility facility){
        return nearCounter(player,facility,trainingConsolePosition(facility).orElse(null));
    }
    private static boolean nearCounter(ServerPlayer player,InfrastructurePlan.Facility facility,BlockPos pos){
        if(!player.isAlive()||player.isRemoved()||player.isSpectator()||!ModList.get().isLoaded("hunter_society")
                ||!facility.usableBounds().contains(player.position()))return false;
        var level=player.serverLevel();
        if(pos==null||player.distanceToSqr(Vec3.atCenterOf(pos))>6*6
                ||!level.hasChunkAt(pos)||!level.getBlockState(pos).is(Blocks.LECTERN))return false;
        var state=CityLifeService.state(player.server);
        var property=state==null?null:state.property(facility.id());
        return property!=null&&property.kind().equals(facility.kind().name())&&property.country()==facility.countryId()
                &&property.city()==facility.cityId()&&property.mayEnter(player.getUUID(),CityLifeService.cycle(player.server));
    }
}
