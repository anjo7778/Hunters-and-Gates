package com.huntersandgates.city.ui;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.InstitutionVisit;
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
        // These five original templates already contain a ground-floor lectern at (5,1,9).
        // Do not reinterpret classroom, private residential or arbitrary schematic furniture.
        if(!switch(facility.kind()){
            case SHOP,SUPERMARKET,RESTAURANT,HOSPITAL,CLINIC->true;
            default->false;
        })return Optional.empty();
        var box=facility.footprint();
        var pos=new BlockPos(box.minX()+5,facility.groundY()+1,box.minZ()+9);
        var expected=ModernFacilityTemplates.block(facility,pos.getX(),pos.getY(),pos.getZ());
        return expected!=null&&expected.is(Blocks.LECTERN)?Optional.of(pos):Optional.empty();
    }
    /** Recheck the original forecourt at the time of a workshop or institution request.
     * Never fetch a missing chunk to answer an old menu. */
    public static boolean atServiceLectern(ServerPlayer player, InfrastructurePlan.Facility facility) {
        var level = player.serverLevel();
        if (facility.kind() != FacilityKind.WORKSHOP && !InstitutionVisit.required(facility.kind())) return false;
        if (level != player.server.overworld() || !player.isAlive() || player.isRemoved() || player.isSpectator()
                || !ModernWorldServer.enabled(level) || !level.hasChunkAt(player.blockPosition())) return false;
        var terminal = facility.terminal();
        return player.distanceToSqr(Vec3.atCenterOf(terminal)) <= 6*6 && level.hasChunkAt(terminal)
                && InfrastructureServer.isReady(level,facility.id()) && level.getBlockState(terminal).is(Blocks.LECTERN);
    }

    public static boolean permitted(ServerPlayer player,String id){
        if(!ModernWorldServer.enabled(player.serverLevel()))return false;
        var facility=InfrastructureServer.facility(player.serverLevel(),id).orElse(null);
        return facility!=null&&InfrastructureServer.isReady(player.serverLevel(),id)
                &&(player.blockPosition().distSqr(facility.terminal())<=24*24||nearInterior(player,facility));
    }
    /** Only an existing, loaded original interior block can open the indoor counter. */
    public static boolean permittedInterior(ServerPlayer player,String id,BlockPos clicked){
        if(!ModernWorldServer.enabled(player.serverLevel()))return false;
        var facility=InfrastructureServer.facility(player.serverLevel(),id).orElse(null);
        return facility!=null&&InfrastructureServer.isReady(player.serverLevel(),id)
                &&interiorPosition(facility).filter(clicked::equals).isPresent()&&nearInterior(player,facility);
    }
    private static boolean nearInterior(ServerPlayer player,InfrastructurePlan.Facility facility){
        if(!player.isAlive()||player.isRemoved()||player.isSpectator()||!ModList.get().isLoaded("hunter_society")
                ||!facility.usableBounds().contains(player.position()))return false;
        var pos=interiorPosition(facility).orElse(null);
        var level=player.serverLevel();
        if(pos==null||player.distanceToSqr(Vec3.atCenterOf(pos))>6*6
                ||!level.hasChunkAt(pos)||!level.getBlockState(pos).is(Blocks.LECTERN))return false;
        var state=CityLifeService.state(player.server);
        var property=state==null?null:state.property(facility.id());
        return property!=null&&property.kind().equals(facility.kind().name())&&property.country()==facility.countryId()
                &&property.city()==facility.cityId()&&property.mayEnter(player.getUUID(),CityLifeService.cycle(player.server));
    }
}
