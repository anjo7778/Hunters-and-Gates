package com.huntersandgates.society.commerce;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Independent marker on the actual native controller. A missing or corrupt
 * society journal cannot make a marked machine available for another job.
 * Block-entity and SavedData disk writes are not assumed to be atomic. */
final class WorkshopMachineCustody {
    private static final String MARKER="huntersgates_workshop_transfer";
    private static final ResourceLocation ANVIL=ResourceLocation.parse("slrforge:mana_anvil");
    private static final ResourceLocation PYLON=ResourceLocation.parse("slrforge:mana_pylon");
    private static boolean loaded(ServerLevel level,BlockPos pos){
        return !level.isOutsideBuildHeight(pos)&&level.getWorldBorder().isWithinBounds(pos)
            &&level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)!=null;
    }
    private static BlockEntity controller(ServerLevel level,BlockPos pos,ResourceLocation expected){
        if(level==null||!level.dimension().equals(Level.OVERWORLD)||!level.getServer().isSameThread()
                ||!loaded(level,pos)||!expected.equals(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock())))return null;
        var entity=level.getBlockEntity(pos);
        return entity==null||entity.isRemoved()?null:entity;
    }
    static BlockEntity anvil(ServerLevel level,BlockPos pos){return controller(level,pos,ANVIL);}
    static BlockEntity anvil(ServerLevel level,WorkshopReservations.Job job){return anvil(level,job.station());}
    static BlockEntity pylon(ServerLevel level,BlockPos pos){return controller(level,pos,PYLON);}
    static BlockEntity pylon(ServerLevel level,WorkshopReservations.Job job){return pylon(level,job.pylon());}
    private static boolean hasMarker(BlockEntity entity){
        return entity!=null&&entity.getPersistentData().contains(MARKER);
    }
    static boolean marked(BlockEntity entity,UUID job){
        return entity!=null&&entity.getPersistentData().hasUUID(MARKER)&&job.equals(entity.getPersistentData().getUUID(MARKER));
    }
    static boolean marked(ServerLevel level,WorkshopReservations.Job job){
        return marked(anvil(level,job),job.id())&&marked(pylon(level,job),job.id());
    }
    static boolean unmarkedLoaded(ServerLevel level,WorkshopReservations.Job job){
        var station=anvil(level,job);var source=pylon(level,job);
        return station!=null&&source!=null&&!hasMarker(station)&&!hasMarker(source);
    }
    static boolean mark(ServerLevel level,CommerceState state,WorkshopReservations.Job job){
        var transfer=state.workshopTransfers.get(job.id());
        if(transfer==null||transfer.phase()!=WorkshopTransfers.Phase.INTENT
                ||!WorkshopReservations.currentOriginals(state,job)||!unmarkedLoaded(level,job))return false;
        var station=anvil(level,job);var source=pylon(level,job);
        // The marker remains even when only part of a transfer succeeds.
        for(var entity:java.util.List.of(station,source)){
            entity.getPersistentData().putUUID(MARKER,job.id());entity.setChanged();
        }
        return marked(level,job);
    }
    /** A partially cleared checkpoint may be retried, never erase another job's marker. */
    static boolean matchingOrAbsent(BlockEntity entity,UUID job){
        return entity!=null&&(!hasMarker(entity)||marked(entity,job));
    }
    static boolean clearSettled(ServerLevel level,CommerceState state,WorkshopCollection.Closed receipt){
        if(!WorkshopCollection.currentHeld(state,receipt))return false;
        var station=anvil(level,receipt.station());var source=pylon(level,receipt.pylon());
        if(!matchingOrAbsent(station,receipt.job())||!matchingOrAbsent(source,receipt.job()))return false;
        for(var entity:java.util.List.of(station,source)){
            entity.getPersistentData().remove(MARKER);entity.setChanged();
        }
        return !hasMarker(station)&&!hasMarker(source);
    }
    /** Includes the Pylon upper half, even when it has no block entity.
     * A malformed marker still protects the controller. */
    static boolean at(ServerLevel level,BlockPos pos){
        if(level==null||pos==null||!level.getServer().isSameThread()||!loaded(level,pos))return false;
        if(hasMarker(controller(level,pos,ANVIL))||hasMarker(controller(level,pos,PYLON)))return true;
        return PYLON.equals(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()))
            &&hasMarker(controller(level,pos.below(),PYLON));
    }
    private WorkshopMachineCustody(){}
}
