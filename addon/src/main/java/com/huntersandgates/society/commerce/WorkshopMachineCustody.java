package com.huntersandgates.society.commerce;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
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
    private static final String CAPTURE="huntersgates_workshop_capture";
    private static final String STAGED="huntersgates_workshop_staged";
    private static final String FUEL="huntersgates_workshop_fuel";
    private static final String FUELED="huntersgates_workshop_fuel_inserted";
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
        return entity!=null&&(entity.getPersistentData().contains(MARKER)||entity.getPersistentData().contains(CAPTURE)||entity.getPersistentData().contains(STAGED)
            ||entity.getPersistentData().contains(FUEL)||entity.getPersistentData().contains(FUELED));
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
    /** Called only after observing the entire exact input inventory. */
    static boolean recordStaged(ServerLevel level,CommerceState state,WorkshopReservations.Job job){
        var transfer=state.workshopTransfers.get(job.id());
        if(transfer==null||transfer.phase()!=WorkshopTransfers.Phase.INTENT||!marked(level,job)
                ||!WorkshopReservations.currentOriginals(state,job))return false;
        var station=anvil(level,job);var data=station.getPersistentData();
        if(data.contains(STAGED)||data.contains(CAPTURE))return false;
        data.putUUID(STAGED,job.id());station.setChanged();return true;
    }
    static boolean staged(ServerLevel level,WorkshopReservations.Job job){
        if(!marked(level,job))return false;
        var data=anvil(level,job).getPersistentData();
        return data.hasUUID(STAGED)&&job.id().equals(data.getUUID(STAGED));
    }
    static boolean hasCapture(ServerLevel level,WorkshopReservations.Job job){
        var station=anvil(level,job);return station!=null&&station.getPersistentData().contains(CAPTURE);
    }
    /**
     * Save the actual fully extracted output and pattern with the same
     * controller that now holds neither. This is an extraction receipt,
     * never a second spendable inventory or a recipe preview.
     */
    static boolean recordCapture(ServerLevel level,CommerceState state,WorkshopReservations.Job job,
                                 WorkshopCollection.Capture receipt){
        var transfer=state.workshopTransfers.get(job.id());
        var station=anvil(level,job);
        if(transfer==null||transfer.phase()!=WorkshopTransfers.Phase.COLLECTING
                ||!marked(level,job)||!WorkshopReservations.currentOriginals(state,job)
                ||!WorkshopCollection.matches(transfer,receipt)
                ||station.getPersistentData().contains(CAPTURE))return false;
        var tag=new CompoundTag();tag.putUUID("job",receipt.job());
        tag.put("output",receipt.output());tag.put("pattern",receipt.pattern());
        tag.putLong("collected",receipt.collectedAt());
        station.getPersistentData().put(CAPTURE,tag);station.setChanged();return true;
    }
    static WorkshopCollection.Capture captured(ServerLevel level,WorkshopReservations.Job job){
        if(!marked(level,job))return null;
        var data=anvil(level,job).getPersistentData();
        if(!data.contains(CAPTURE,Tag.TAG_COMPOUND))return null;
        var tag=data.getCompound(CAPTURE);
        if(!tag.hasUUID("job")||!tag.getUUID("job").equals(job.id())
                ||!tag.contains("output",Tag.TAG_COMPOUND)||!tag.contains("pattern",Tag.TAG_COMPOUND)
                ||!tag.contains("collected",Tag.TAG_LONG))return null;
        try{
            return new WorkshopCollection.Capture(job.id(),tag.getCompound("output"),tag.getCompound("pattern"),tag.getLong("collected"));
        }catch(IllegalArgumentException invalid){return null;}
    }
    /** A partially cleared checkpoint may be retried, never erase another job's marker. */
    static boolean matchingOrAbsent(BlockEntity entity,UUID job){
        if(entity==null)return false;
        var data=entity.getPersistentData();
        if(data.contains(FUEL)||data.contains(FUELED))return false;
        if(data.contains(MARKER)&&!marked(entity,job))return false;
        if(data.contains(STAGED)&&(!data.hasUUID(STAGED)||!job.equals(data.getUUID(STAGED))))return false;
        if(!data.contains(CAPTURE))return true;
        if(!data.contains(CAPTURE,Tag.TAG_COMPOUND))return false;
        var receipt=data.getCompound(CAPTURE);
        return receipt.hasUUID("job")&&job.equals(receipt.getUUID("job"));
    }
    static boolean clearSettled(ServerLevel level,CommerceState state,WorkshopCollection.Closed receipt){
        if(!WorkshopCollection.currentHeld(state,receipt))return false;
        var station=anvil(level,receipt.station());var source=pylon(level,receipt.pylon());
        if(!matchingOrAbsent(station,receipt.job())||!matchingOrAbsent(source,receipt.job()))return false;
        for(var entity:java.util.List.of(station,source)){
            entity.getPersistentData().remove(MARKER);entity.getPersistentData().remove(CAPTURE);
            entity.getPersistentData().remove(STAGED);entity.setChanged();
        }
        return !hasMarker(station)&&!hasMarker(source);
    }
    static boolean fuelUnmarked(ServerLevel level,WorkshopFuel.Charge f){
        var a=anvil(level,f.station());var p=pylon(level,f.pylon());
        return a!=null&&p!=null&&!hasMarker(a)&&!hasMarker(p);
    }
    static boolean fuelMarked(BlockEntity entity,UUID id){
        return entity!=null&&entity.getPersistentData().hasUUID(FUEL)&&id.equals(entity.getPersistentData().getUUID(FUEL))
            &&!entity.getPersistentData().contains(MARKER)&&!entity.getPersistentData().contains(STAGED)
            &&!entity.getPersistentData().contains(CAPTURE);
    }
    static boolean fuelMarked(ServerLevel level,WorkshopFuel.Charge f){
        return fuelMarked(anvil(level,f.station()),f.id())&&fuelMarked(pylon(level,f.pylon()),f.id());
    }
    static boolean markFuel(ServerLevel level,CommerceState state,WorkshopFuel.Charge f){
        if(!WorkshopFuel.current(state,f)||f.phase()!=WorkshopFuel.Phase.INTENT||!fuelUnmarked(level,f))return false;
        for(var entity:java.util.List.of(anvil(level,f.station()),pylon(level,f.pylon()))){
            entity.getPersistentData().putUUID(FUEL,f.id());entity.setChanged();
        }
        return fuelMarked(level,f);
    }
    static boolean fuelWitness(ServerLevel level,WorkshopFuel.Charge f){
        var source=pylon(level,f.pylon());
        return fuelMarked(level,f)&&source.getPersistentData().hasUUID(FUELED)
            &&f.id().equals(source.getPersistentData().getUUID(FUELED));
    }
    static boolean recordFuel(ServerLevel level,CommerceState state,WorkshopFuel.Charge f){
        if(!WorkshopFuel.current(state,f)||f.phase()!=WorkshopFuel.Phase.INTENT||!fuelMarked(level,f))return false;
        var source=pylon(level,f.pylon());var data=source.getPersistentData();
        if(data.contains(FUELED))return false;
        data.putUUID(FUELED,f.id());source.setChanged();return true;
    }
    private static boolean fuelMatchingOrAbsent(BlockEntity entity,UUID id){
        if(entity==null)return false;
        var data=entity.getPersistentData();
        return !data.contains(MARKER)&&!data.contains(STAGED)&&!data.contains(CAPTURE)
            &&(!data.contains(FUEL)||fuelMarked(entity,id))
            &&(!data.contains(FUELED)||data.hasUUID(FUELED)&&id.equals(data.getUUID(FUELED)));
    }
    static boolean clearFuel(ServerLevel level,CommerceState state,WorkshopFuel.Charge f){
        if(!WorkshopFuel.current(state,f)||f.phase()!=WorkshopFuel.Phase.SETTLED)return false;
        var a=anvil(level,f.station());var p=pylon(level,f.pylon());
        if(!fuelMatchingOrAbsent(a,f.id())||!fuelMatchingOrAbsent(p,f.id()))return false;
        for(var entity:java.util.List.of(a,p)){
            entity.getPersistentData().remove(FUEL);entity.getPersistentData().remove(FUELED);entity.setChanged();
        }
        return fuelUnmarked(level,f);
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
