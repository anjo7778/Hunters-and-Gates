package com.huntersandgates.food;

import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.integration.PrimarySavedDataCheckpoint;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportState;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/** Completed writes and independent readback of the two original owners.
 * No replacement owner, backup promotion, sidecar journal or raw-file write. */
final class RegionalSupplyCheckpoint {
    record View(FoodSavedData food,SocietyServicesState society){
        CityLifeState city(){return society.cityLife();}
        TransportState transport(){return society.transport();}
    }
    private final ServerLevel level;
    private final FoodSavedData food;
    private final SavedData society;
    private final Path foodPath,societyPath;
    private RegionalSupplyCheckpoint(ServerLevel level,FoodSavedData food,SavedData society,Path foodPath,Path societyPath){
        this.level=level;this.food=food;this.society=society;this.foodPath=foodPath;this.societyPath=societyPath;
    }
    static RegionalSupplyCheckpoint existing(ServerLevel level,FoodSavedData food){
        try{
            if(level==null||!level.dimension().equals(Level.OVERWORLD)||!level.getServer().isSameThread()
                    ||food==null||!food.healthy()||FoodRuntime.existingData(level.getServer())!=food)return null;
            SavedData owner=SocietyServices.publishedNativeOwner(level.getServer()).orElse(null);
            if(!(owner instanceof SocietyServicesCarrier carrier)||carrier.hg$getServices()==null||carrier.hg$getQuarantinedServices()!=null)return null;
            var access=(WorkshopDataStorageAccessor)(Object)level.getDataStorage();
            var a=NativeCitySupplySettlement.ownerPath(access,food);var b=NativeCitySupplySettlement.ownerPath(access,owner);
            if(a==null||b==null||a.getParent()==null||!a.getParent().equals(b.getParent())
                    ||!a.getFileName().toString().equals(FoodSavedData.NAME+".dat")||a.equals(b)
                    ||!NativeCitySupplySettlement.regular(a)||!NativeCitySupplySettlement.regular(b)||Files.isSameFile(a,b))return null;
            return new RegionalSupplyCheckpoint(level,food,owner,a,b);
        }catch(Exception|LinkageError unavailable){return null;}
    }
    View read(){
        var a=FoodSavedData.readPrimary(foodPath.getParent(),level.registryAccess()).orElse(null);
        var b=SocietyServicesStorage.readPrimaryServices(societyPath).orElse(null);
        return a==null||b==null?null:new View(a,b);
    }
    boolean saveFood(){
        boolean ok=false;
        try{
            var expected=food.save(new CompoundTag(),level.registryAccess());
            if(!NativeCitySupplySettlement.writeExisting(level,food,foodPath))return false;
            var saved=PrimarySavedDataCheckpoint.read(foodPath,32L*1024*1024).orElse(null);
            ok=matchesFoodPrimarySnapshot(expected,saved,food.save(new CompoundTag(),level.registryAccess()),level.registryAccess());return ok;
        }catch(Exception|LinkageError failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();return false;
        }finally{if(!ok)food.setDirty();}
    }
    /** Verify the actual saved data tag; decoding can reorder the economy's
     * JSON object keys, so a re-encoded tag is not the native write snapshot. */
    static boolean matchesFoodPrimarySnapshot(CompoundTag expected,CompoundTag saved,CompoundTag live,HolderLookup.Provider registries){
        return expected!=null&&saved!=null&&live!=null&&expected.equals(saved)&&expected.equals(live)
                &&FoodSavedData.load(saved,registries).healthy();
    }
    boolean saveSociety(){
        boolean ok=false;
        try{
            var services=((SocietyServicesCarrier)society).hg$getServices();
            if(services==null||((SocietyServicesCarrier)society).hg$getQuarantinedServices()!=null)return false;
            String city=CityLifeCodec.encode(services.cityLife());var transport=TransportCodec.encode(services.transport());
            if(!NativeCitySupplySettlement.writeExisting(level,society,societyPath))return false;
            var saved=SocietyServicesStorage.readPrimaryServices(societyPath).orElse(null);
            ok=saved!=null&&city.equals(CityLifeCodec.encode(saved.cityLife()))&&transport.equals(TransportCodec.encode(saved.transport()))
                    &&city.equals(CityLifeCodec.encode(services.cityLife()))&&transport.equals(TransportCodec.encode(services.transport()));return ok;
        }catch(Exception|LinkageError failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();return false;
        }finally{if(!ok)society.setDirty();}
    }
}
