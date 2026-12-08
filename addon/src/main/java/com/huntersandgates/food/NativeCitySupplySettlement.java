package com.huntersandgates.food;

import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.economy.CitySupplyCoordinator;
import com.huntersandgates.food.economy.CitySupplyRecovery;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.integration.PrimarySavedDataCheckpoint;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.common.IOUtilities;

/** Ordered native save adapter for a previously admitted shipment.
 * Trusted server callers must bind the actual commissioned finite-supply
 * destination and retain this shipment until COMPLETE. No tick registration,
 * ledger creation, raw file writes, backup promotion, or automatic activation.
 * File force and independent readback are required here, but do not prove
 * directory-entry or power-loss durability on every filesystem. */
public final class NativeCitySupplySettlement {
    private NativeCitySupplySettlement(){}
    public record Step(CitySupplyRecovery.Decision decision,boolean cityChanged,boolean foodChanged,
                       boolean checkpointVerified){}

    public record Admission(FoodEconomy.CitySupplyManifest manifest,boolean checkpointVerified){}

    /** Admission on the original cached native owners. Route/driver inputs
     * must come from a trusted physical mapping, not a client or timer.
     * A failed reservation save retains the existing live shipment and dirty
     * owner; the next observation must persist it instead of ordering again.
     * Not registered as an automatic runtime scheduler. */
    public static Admission admit(ServerLevel level,DimensionDataStorage storage,FoodSavedData foodOwner,SavedData societyOwner,
            String destination,String supplier,FoodEconomy.Position position,boolean commissionedLocalRoute,
            java.util.function.Predicate<java.util.UUID> driverAllowed){
        if(level==null||!level.dimension().equals(Level.OVERWORLD)||!level.getServer().isSameThread()
                ||storage==null||foodOwner==null||!foodOwner.healthy()||!foodOwner.settings().enabled()
                ||!(societyOwner instanceof SocietyServicesCarrier carrier)||carrier.hg$getQuarantinedServices()!=null
                ||carrier.hg$getServices()==null||!commissionedLocalRoute||driverAllowed==null)return new Admission(null,false);
        FoodEconomy.CitySupplyManifest reserved=null;
        try{
            var accessor=(WorkshopDataStorageAccessor)(Object)storage;
            var foodPath=ownerPath(accessor,foodOwner);var cityPath=ownerPath(accessor,societyOwner);
            if(foodPath==null||cityPath==null||foodPath.getParent()==null
                    ||!foodPath.getFileName().toString().equals(FoodSavedData.NAME+".dat")
                    ||!foodPath.getParent().equals(cityPath.getParent())||foodPath.equals(cityPath))return new Admission(null,false);
            IOUtilities.waitUntilIOWorkerComplete();
            if(!regular(foodPath)||!regular(cityPath)||Files.isSameFile(foodPath,cityPath))return new Admission(null,false);
            force(foodPath);force(cityPath);
            var diskFood=FoodSavedData.readPrimary(foodPath.getParent(),level.registryAccess()).orElse(null);
            var diskCity=SocietyServicesStorage.readPrimaryCity(cityPath).orElse(null);
            if(diskFood==null||!diskFood.settings().enabled()||diskCity==null)return new Admission(null,false);
            reserved=com.huntersandgates.food.economy.CitySupplyAdmission.reserveNext(foodOwner.economy(),diskFood.economy(),
                    carrier.hg$getServices().cityLife(),diskCity,destination,supplier,position,commissionedLocalRoute,driverAllowed);
            if(reserved==null)return new Admission(null,false);
            foodOwner.setDirty();
            return new Admission(reserved,saveFood(level,foodOwner,foodPath,reserved));
        }catch(Exception|LinkageError unavailable){
            if(unavailable instanceof InterruptedException)Thread.currentThread().interrupt();
            if(reserved!=null)foodOwner.setDirty();
            return new Admission(reserved,false);
        }
    }

    /** One bounded action per call: wait, mutate one ledger, or persist one
     * native owner. An isolated storage with the real owners is also valid for
     * qualification. The existing world runtime must not call this before
     * destination mapping, supply authority and restart qualification. */
    public static Step advance(ServerLevel level,DimensionDataStorage storage,FoodSavedData foodOwner,
                               SavedData societyOwner,FoodEconomy.CitySupplyManifest manifest,
                               CityLifeState.FoodSupplyAuthority authority,boolean commissioned){
        if(level==null||!level.dimension().equals(Level.OVERWORLD)||!level.getServer().isSameThread()
                ||storage==null||foodOwner==null||!foodOwner.healthy()||!foodOwner.settings().enabled()
                ||!(societyOwner instanceof SocietyServicesCarrier carrier)||carrier.hg$getQuarantinedServices()!=null
                ||carrier.hg$getServices()==null||manifest==null
                // Domain staging has no qualified native recovery/locker
                // mapping yet. Do not enable a live leather receipt.
                ||manifest.regionalLeather()
                ||authority!=CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY||!commissioned)return blocked();
        CityLifeState city=carrier.hg$getServices().cityLife();
        try{
            var accessor=(WorkshopDataStorageAccessor)(Object)storage;
            var foodPath=ownerPath(accessor,foodOwner);
            var cityPath=ownerPath(accessor,societyOwner);
            if(foodPath==null||cityPath==null||foodPath.getParent()==null
                    ||!foodPath.getFileName().toString().equals(FoodSavedData.NAME+".dat")
                    ||!foodPath.getParent().equals(cityPath.getParent())||foodPath.equals(cityPath))return blocked();
            // Finish earlier native asynchronous writes before inspecting or
            // forcing the existing primaries. Never create a missing file.
            IOUtilities.waitUntilIOWorkerComplete();
            if(!regular(foodPath)||!regular(cityPath)||Files.isSameFile(foodPath,cityPath))return blocked();
            force(foodPath);force(cityPath);
            var savedSource=FoodSavedData.primaryCitySupplyEvidence(foodPath.getParent(),level.registryAccess(),manifest);
            var savedCity=SocietyServicesStorage.readPrimaryCity(cityPath);
            var result=CitySupplyCoordinator.step(foodOwner.economy(),city,manifest,savedSource,savedCity,authority,commissioned);
            boolean verified=false;
            if(result.cityChanged())societyOwner.setDirty();
            if(result.foodChanged())foodOwner.setDirty();
            // No opposite-owner write can occur after an unsuccessful save.
            // Re-entry always independently re-reads both original primaries.
            switch(result.decision()){
                case WAIT_FOR_SOURCE_READY_SAVE,ACKNOWLEDGE_SOURCE,WAIT_FOR_SOURCE_ACK_SAVE ->
                        verified=saveFood(level,foodOwner,foodPath,manifest);
                case APPLY_RECEIVER,WAIT_FOR_RECEIVER_SAVE ->
                        verified=saveCity(level,societyOwner,city,cityPath,manifest);
                case WAIT_FOR_ARRIVAL -> {
                    if(savedSource==CitySupplyRecovery.Source.NOT_RESERVED)
                        verified=saveFood(level,foodOwner,foodPath,manifest);
                }
                case COMPLETE -> verified=true;
                default -> {}
            }
            return new Step(result.decision(),result.cityChanged(),result.foodChanged(),verified);
        }catch(Exception|LinkageError unavailable){
            if(unavailable instanceof InterruptedException)Thread.currentThread().interrupt();
            return blocked();
        }
    }

    public record LeatherReleaseStep(String decision,boolean checkpointVerified){}
    /** Unregistered endpoint. Requires an already-paid exact manifest and
     * the real combined recovery template. Neither this call nor an
     * in-memory receipt can bypass independent native primary readback. */
    public static LeatherReleaseStep advanceRegionalLeatherRelease(ServerLevel level,DimensionDataStorage storage,
            FoodSavedData foodOwner,SavedData societyOwner,FoodEconomy.CitySupplyManifest manifest){
        if(level==null||level!=level.getServer().overworld()||!level.getServer().isSameThread()
                ||storage==null||foodOwner==null||!foodOwner.healthy()||!foodOwner.settings().enabled()
                ||!(societyOwner instanceof SocietyServicesCarrier carrier)||carrier.hg$getQuarantinedServices()!=null
                ||carrier.hg$getServices()==null||manifest==null||!manifest.regionalLeather())
            return new LeatherReleaseStep("BLOCKED",false);
        try{
            var city=carrier.hg$getServices().cityLife();var receipt=CitySupplyCoordinator.receipt(manifest);
            var accessor=(WorkshopDataStorageAccessor)(Object)storage;
            var foodPath=ownerPath(accessor,foodOwner);var cityPath=ownerPath(accessor,societyOwner);
            if(foodPath==null||cityPath==null||foodPath.getParent()==null
                    ||!foodPath.getFileName().toString().equals(FoodSavedData.NAME+".dat")
                    ||!foodPath.getParent().equals(cityPath.getParent())||foodPath.equals(cityPath))
                return new LeatherReleaseStep("BLOCKED",false);
            IOUtilities.waitUntilIOWorkerComplete();
            if(!regular(foodPath)||!regular(cityPath)||Files.isSameFile(foodPath,cityPath))return new LeatherReleaseStep("BLOCKED",false);
            force(foodPath);force(cityPath);
            var savedFood=FoodSavedData.readPrimary(foodPath.getParent(),level.registryAccess()).orElse(null);
            var savedCity=SocietyServicesStorage.readPrimaryCity(cityPath).orElse(null);
            if(savedFood==null||!savedFood.settings().enabled()||savedCity==null
                    ||!com.huntersandgates.food.economy.CitySupplyAdmission.previousComplete(foodOwner.economy(),savedFood.economy(),
                        city,savedCity,manifest.destination(),manifest.source())
                    ||foodOwner.economy().citySupplyEvidence(manifest)!=CitySupplyRecovery.Source.RETIRED
                    ||savedFood.economy().citySupplyEvidence(manifest)!=CitySupplyRecovery.Source.RETIRED)
                return new LeatherReleaseStep("BLOCKED",false);
            var barrel=NativeRegionalLeatherLocker.locker(level,city,manifest.destination());
            if(barrel==null)return new LeatherReleaseStep("BLOCKED",false);
            var live=NativeRegionalLeatherLocker.live(barrel);var disk=NativeRegionalLeatherLocker.saved(level,barrel);
            // Retry only first enrollment, preserving its exact original
            // identity after a failed marker checkpoint. initialize verifies
            // the complete unmarked saved snapshot and rejects pending data.
            if(disk==null&&city.business(manifest.destination()).nativeLeatherRelease()==null
                    &&savedCity.business(manifest.destination()).nativeLeatherRelease()==null)
                return new LeatherReleaseStep("ENROLL_ORIGINAL_LOCKER",NativeRegionalLeatherLocker.initialize(level,city,receipt,barrel));
            var result=com.huntersandgates.food.economy.RegionalLeatherHandoff.step(foodOwner.economy(),savedFood.economy(),city,
                    savedCity,manifest,live,disk,true);
            boolean verified=false;
            if(result.cityChanged())societyOwner.setDirty();
            switch(result.decision()){
                case PREPARE_INTENT,WAIT_INTENT_SAVE,CLEAR_STAGED,WAIT_CITY_SAVE ->
                    verified=saveCity(level,societyOwner,city,cityPath,manifest);
                case APPLY_NATIVE -> {
                    if(NativeRegionalLeatherLocker.apply(level,city,city.business(manifest.destination()).nativeLeatherRelease(),barrel))
                        verified=com.huntersandgates.society.commerce.WorkshopSaveCheckpoint.regionalLocker(level,barrel);
                }
                case WAIT_NATIVE_SAVE -> verified=com.huntersandgates.society.commerce.WorkshopSaveCheckpoint.regionalLocker(level,barrel);
                case COMPLETE -> verified=true;
                default -> {}
            }
            return new LeatherReleaseStep(result.decision().name(),verified);
        }catch(Exception|LinkageError unavailable){
            if(unavailable instanceof InterruptedException)Thread.currentThread().interrupt();
            return new LeatherReleaseStep("BLOCKED",false);
        }
    }

    private static Path ownerPath(WorkshopDataStorageAccessor accessor,SavedData owner){
        var names=accessor.huntersgates$cachedData().entrySet().stream().filter(e->e.getValue()==owner)
                .map(Map.Entry::getKey).toList();
        return names.size()==1?accessor.huntersgates$dataFile(names.getFirst()).toPath().toAbsolutePath().normalize():null;
    }
    private static boolean regular(Path path){
        return Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS);
    }
    private static void force(Path path)throws java.io.IOException{
        try(var channel=FileChannel.open(path,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){
            channel.force(true);
        }
    }
    private static boolean writeExisting(ServerLevel level,SavedData owner,Path path)throws Exception{
        if(!regular(path))return false;
        owner.setDirty();
        owner.save(path.toFile(),level.registryAccess());
        IOUtilities.waitUntilIOWorkerComplete();
        if(owner.isDirty()||!regular(path))return false;
        force(path);
        return true;
    }
    private static boolean saveFood(ServerLevel level,FoodSavedData owner,Path path,FoodEconomy.CitySupplyManifest manifest){
        boolean ok=false;
        try{
            var expected=owner.economy().toJson();
            var evidence=owner.economy().citySupplyEvidence(manifest);
            if(evidence!=CitySupplyRecovery.Source.RESERVED&&evidence!=CitySupplyRecovery.Source.READY
                    &&evidence!=CitySupplyRecovery.Source.RETIRED)return false;
            if(!writeExisting(level,owner,path))return false;
            var root=PrimarySavedDataCheckpoint.read(path,32L*1024*1024);
            if(root.isEmpty())return false;
            var saved=FoodSavedData.load(root.get(),level.registryAccess());
            ok=saved.healthy()&&saved.settings().equals(owner.settings())
                    &&saved.economy().toJson().equals(expected)&&owner.economy().toJson().equals(expected)
                    &&saved.economy().citySupplyEvidence(manifest)==evidence;
            return ok;
        }catch(Exception|LinkageError failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();
            return false;
        }finally{if(!ok)owner.setDirty();}
    }
    private static boolean saveCity(ServerLevel level,SavedData owner,CityLifeState city,Path path,FoodEconomy.CitySupplyManifest manifest){
        boolean ok=false;
        try{
            var expected=CityLifeCodec.encode(city);
            var receipt=CitySupplyCoordinator.receipt(manifest);
            if(CitySupplyCoordinator.receiverEvidence(city,receipt)!=CitySupplyRecovery.Receiver.APPLIED)return false;
            if(!writeExisting(level,owner,path))return false;
            var saved=SocietyServicesStorage.readPrimaryCity(path);
            ok=saved.isPresent()&&expected.equals(CityLifeCodec.encode(saved.get()))
                    &&expected.equals(CityLifeCodec.encode(city))
                    &&CitySupplyCoordinator.receiverEvidence(saved.get(),receipt)==CitySupplyRecovery.Receiver.APPLIED;
            return ok;
        }catch(Exception|LinkageError failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();
            return false;
        }finally{if(!ok)owner.setDirty();}
    }
    private static Step blocked(){return new Step(CitySupplyRecovery.Decision.BLOCKED,false,false,false);}
}
