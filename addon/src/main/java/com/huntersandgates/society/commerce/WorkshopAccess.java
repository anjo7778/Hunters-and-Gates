package com.huntersandgates.society.commerce;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * Read-only event boundary for saved pre-transfer reservations. Existing
 * property restrictions still apply; this never grants permission to a
 * player or authorizes physical station IO by an NPC.
 */
public final class WorkshopAccess {
    private static final ResourceLocation ANVIL=ResourceLocation.parse("slrforge:mana_anvil");
    private static final ResourceLocation PYLON=ResourceLocation.parse("slrforge:mana_pylon");
    private static boolean nativeController(ServerLevel level,BlockPos pos){
        if(level.isOutsideBuildHeight(pos)||level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null)
            return false;
        var id=BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
        return ANVIL.equals(id)||PYLON.equals(id);
    }
    /** Only native overworld sites are currently reservable. Do not initialize
     * a new commerce state, or force any chunk load to check an event. */
    public static boolean denies(ServerLevel level,BlockPos position,boolean perimeter){
        if(level==null||position==null||!level.dimension().equals(Level.OVERWORLD)
                ||!level.getServer().isSameThread()||!ModList.get().isLoaded("hunter_society")
                ||!ModList.get().isLoaded("slrforge"))return false;
        // A machine marker is authoritative for denial even if the society
        // save rolled back to a pre-transfer snapshot or lost the journal.
        if(WorkshopMachineCustody.at(level,position))return true;
        if(perimeter)for(var direction:Direction.values())
            if(WorkshopMachineCustody.at(level,position.relative(direction)))return true;
        var data=SocietyServices.nativeData(level.getServer());
        var carrier=(SocietyServicesCarrier)(Object)data;
        // In a quarantined society save the set of reserved sites is
        // unknowable. Conservatively deny direct access to native controllers
        // rather than silently permit disturbance of unknown original stock.
        if(carrier.hg$getQuarantinedServices()!=null){
            if(nativeController(level,position))return true;
            if(perimeter)for(var direction:Direction.values())
                if(nativeController(level,position.relative(direction)))return true;
            return false;
        }
        var services=carrier.hg$getServices();
        return services!=null&&WorkshopReservations.protects(services.commerce(),position,perimeter);
    }
    private WorkshopAccess(){}
}
