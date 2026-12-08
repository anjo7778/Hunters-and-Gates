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

    /** One destination visit after the native scheduler has established the
     * exact commissioned source/destination mapping. Operational closure or
     * an absent fresh driver may prevent a new order or receiver application,
     * but must not prevent saving cargo already reserved or an already paid
     * acknowledgement. The original native owners and primary checkpoints
     * still authorize every transition; this method creates no route or owner.
     * Isolated-owner tests may declare the mapping and operational state. */
    public static void visitMapped(ServerLevel level,DimensionDataStorage storage,FoodSavedData foodOwner,SavedData societyOwner,
            String destination,String supplier,FoodEconomy.Position position,boolean operational,
            java.util.function.Predicate<java.util.UUID> driverAllowed){
        if(level==null||!level.dimension().equals(Level.OVERWORLD)||!level.getServer().isSameThread()
                ||storage==null||foodOwner==null||!foodOwner.healthy()||!foodOwner.settings().enabled()
                ||!(societyOwner instanceof SocietyServicesCarrier carrier)||carrier.hg$getQuarantinedServices()!=null
                ||carrier.hg$getServices()==null||destination==null||supplier==null||position==null||driverAllowed==null)return;
        var city=carrier.hg$getServices().cityLife();
        if(!city.hasFiniteFoodSupplier(destination,supplier))return;
        var food=foodOwner.economy();
        var manifest=food.pendingCitySupply(destination);
        if(manifest!=null){
            if(!supplier.equals(manifest.source())||!position.equals(manifest.position()))return;
            var shipment=food.shipments().stream().filter(s->s.id().equals(manifest.shipmentId())).findFirst().orElse(null);
            if(shipment==null||shipment.status()!=FoodEconomy.ShipmentStatus.WAITING_FOR_PICKUP
                    &&shipment.status()!=FoodEconomy.ShipmentStatus.WAITING_FOR_CITY_RECEIPT)return;
            boolean applied=CitySupplyCoordinator.receiverEvidence(city,CitySupplyCoordinator.receipt(manifest))
                    ==CitySupplyRecovery.Receiver.APPLIED;
            if(shipment.status()==FoodEconomy.ShipmentStatus.WAITING_FOR_CITY_RECEIPT&&!applied&&!operational)return;
            advance(level,storage,foodOwner,societyOwner,manifest,CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY,true);
            return;
        }
        var previous=food.latestCitySupplyAcknowledgement(destination);
        if(previous!=null&&(!supplier.equals(previous.source())||!position.equals(previous.position())))return;
        if(previous==null&&!operational)return;
        // A mapped previous acknowledgement reaches its save retry even with
        // no new demand, a closed route or no driver. A closed route supplies
        // no eligible driver and can never reserve a new shipment.
        admit(level,storage,foodOwner,societyOwner,destination,supplier,position,true,
                operational?driverAllowed:ignored->false);
    }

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
                ||carrier.hg$getServices()==null||destination==null||supplier==null||position==null
                ||!commissionedLocalRoute||driverAllowed==null)return new Admission(null,false);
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
            var city=carrier.hg$getServices().cityLife();
            var food=foodOwner.economy();
            // A previous supplier credit may be live but not yet saved.
            // Retry that exact acknowledgement; never admit a new shipment
            // in the same visit as the repaired final checkpoint.
            var previous=food.latestCitySupplyAcknowledgement(destination);
            if(previous!=null&&(!supplier.equals(previous.source())||!position.equals(previous.position())))
                return new Admission(null,false);
            if(previous!=null&&food.pendingCitySupply(destination)==null
                    &&food.citySupplyEvidence(previous)==CitySupplyRecovery.Source.RETIRED
                    &&!com.huntersandgates.food.economy.CitySupplyAdmission.previousComplete(food,diskFood.economy(),city,diskCity,destination,supplier)){
                var retry=CitySupplyCoordinator.step(food,city,previous,diskFood.economy().citySupplyEvidence(previous),
                        java.util.Optional.of(diskCity),CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY,true);
                if(retry.decision()==CitySupplyRecovery.Decision.WAIT_FOR_SOURCE_ACK_SAVE)
                    saveFood(level,foodOwner,foodPath,previous);
                return new Admission(null,false);
            }
            reserved=com.huntersandgates.food.economy.CitySupplyAdmission.reserveNext(food,diskFood.economy(),
                    city,diskCity,destination,supplier,position,commissionedLocalRoute,driverAllowed);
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

    /** Enrollment uses the same original cache/path and native primary
     * barriers as settlement. A missing checkpoint is never bootstrapped. */
    static boolean canSaveEnrollment(ServerLevel level,FoodSavedData food,SavedData society,CityLifeState city,
                                     String destination,String supplier){
        return canSaveEnrollment(level,food,society,city,destination,supplier,false);
    }
    static boolean canSaveEnrollment(ServerLevel level,FoodSavedData food,SavedData society,CityLifeState city,
                                     String destination,String supplier,boolean automatic){
        try{
            if(level==null||!level.dimension().equals(Level.OVERWORLD)||!level.getServer().isSameThread()
                    ||food==null||!food.healthy()||!(society instanceof SocietyServicesCarrier carrier)
                    ||carrier.hg$getQuarantinedServices()!=null||carrier.hg$getServices()==null
                    ||carrier.hg$getServices().cityLife()!=city||!city.mayBindFiniteFoodSupplier(destination,supplier))return false;
            var access=(WorkshopDataStorageAccessor)(Object)level.getDataStorage();
            var foodPath=ownerPath(access,food);var cityPath=ownerPath(access,society);
            if(foodPath==null||cityPath==null||foodPath.getParent()==null||!foodPath.getParent().equals(cityPath.getParent())
                    ||!foodPath.getFileName().toString().equals(FoodSavedData.NAME+".dat")||foodPath.equals(cityPath))return false;
            IOUtilities.waitUntilIOWorkerComplete();
            if(!regular(foodPath)||!regular(cityPath)||Files.isSameFile(foodPath,cityPath))return false;
            var diskFood=FoodSavedData.readPrimary(foodPath.getParent(),level.registryAccess()).orElse(null);
            var diskCity=SocietyServicesStorage.readPrimaryCity(cityPath).orElse(null);
            return diskFood!=null&&diskCity!=null
                    &&(!automatic||food.automaticCitySupply()&&diskFood.automaticCitySupply()
                        &&food.settings().enabled()&&diskFood.settings().enabled())
                    &&diskCity.infrastructureFingerprint().equals(city.infrastructureFingerprint())
                    &&diskCity.mayBindFiniteFoodSupplier(destination,supplier)
                    &&NativeCitySupplyScheduler.candidateRoute(level,diskFood,diskCity,destination,supplier)!=null;
        }catch(Exception|LinkageError unavailable){
            if(unavailable instanceof InterruptedException)Thread.currentThread().interrupt();return false;
        }
    }
    static boolean saveEnrollment(ServerLevel level,FoodSavedData food,SavedData society,CityLifeState city,
                                  String destination,String supplier){
        boolean ok=false;
        try{
            if(!city.hasFiniteFoodSupplier(destination,supplier)
                    ||!canSaveEnrollment(level,food,society,city,destination,supplier))return false;
            var path=ownerPath((WorkshopDataStorageAccessor)(Object)level.getDataStorage(),society);
            var expected=CityLifeCodec.encode(city);
            if(!writeExisting(level,society,path))return false;
            var disk=SocietyServicesStorage.readPrimaryCity(path).orElse(null);
            ok=disk!=null&&disk.hasFiniteFoodSupplier(destination,supplier)
                    &&expected.equals(CityLifeCodec.encode(disk))&&expected.equals(CityLifeCodec.encode(city));
            return ok;
        }catch(Exception|LinkageError unavailable){
            if(unavailable instanceof InterruptedException)Thread.currentThread().interrupt();return false;
        }finally{if(!ok)society.setDirty();}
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
