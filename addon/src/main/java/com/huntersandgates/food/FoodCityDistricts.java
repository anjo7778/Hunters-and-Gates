package com.huntersandgates.food;

import com.huntersandgates.city.infrastructure.FoodDistrictReservations;
import com.huntersandgates.city.infrastructure.FoodDistrictTemplate;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.integration.PrimarySavedDataCheckpoint;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.IOUtilities;

/** Original Food/infrastructure admission only. Geometry belongs to the frozen
 * infrastructure manifest; native stocks and construction cursor stay in Food. */
public final class FoodCityDistricts {
    private record Binding(FoodSavedData food,InfrastructureSavedData infrastructure,String fingerprint){}
    private static final Map<MinecraftServer,Binding> VERIFIED=new WeakHashMap<>();
    private FoodCityDistricts(){}
    public static boolean requested(ServerLevel level){
        var server=level.getServer();var owner=server.getSingleplayerProfile();
        if(owner!=null){
            var selected=NewWorldFoodHandoff.peek(server.getWorldPath(LevelResource.ROOT),owner.getId());
            if(selected.isPresent())return selected.orElseThrow().enabled();
        }
        // The explicit full civilization codec includes food in a new server
        // world. Existing saved manifests, and explicit creation-off choices,
        // never enter this fresh-only path.
        return !Boolean.getBoolean("huntersgates.disableCityFood");
    }
    private static InfrastructureSavedData infrastructure(MinecraftServer server){
        var level=server.overworld();return level==null?null:InfrastructureServer.checkpointFor(level).orElse(null);
    }
    public static boolean requiresExistingOwner(MinecraftServer server){
        var root=infrastructure(server);return root!=null&&(!root.healthy()||root.foodOwnerBound());
    }
    public static boolean ready(MinecraftServer server,FoodSavedData food){
        var root=infrastructure(server);
        if(root==null)return true;
        if(!root.healthy())return false;
        if(root.plan().foodDistricts().isEmpty())return true;
        var binding=VERIFIED.get(server);
        return food.healthy()&&root.healthy()&&binding!=null&&binding.food()==food&&binding.infrastructure()==root
                &&binding.fingerprint().equals(root.plan().fingerprint());
    }
    private static boolean matches(FoodSavedData food,InfrastructureSavedData root){
        if(!food.healthy()||!root.healthy())return false;
        for(var facility:root.plan().foodDistricts()){
            String id=FoodDistrictReservations.districtId(facility.site());
            var rows=food.districts.stream().filter(d->d.id.equals(id)).toList();
            if(rows.size()!=1)return false;
            var row=rows.getFirst();
            if(!row.dimension.equals("minecraft:overworld")||row.layout!=FoodSavedData.PERIMETER_LOGISTICS_LAYOUT
                    ||!row.origin.equals(FoodDistrictTemplate.origin(facility))
                    ||!row.fingerprint.equals(FoodDistrictTemplate.plan(facility).fingerprint()))return false;
            if(row.commissioned)for(var site:row.plan().sites()){
                var business=food.economy().business(site.id());var counter=site.counter();
                if(business==null||!business.kind().name().equals(site.kind())
                        ||!business.position().equals(new com.huntersandgates.food.economy.FoodEconomy.Position(
                            "minecraft:overworld",counter.getX(),counter.getY(),counter.getZ())))return false;
            }
        }
        return true;
    }
    private static boolean regular(Path path){return Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS);}
    private static boolean save(ServerLevel level,SavedData owner,Path path,boolean mayCreate)throws Exception{
        if(Files.exists(path,LinkOption.NOFOLLOW_LINKS)&&!regular(path)||!mayCreate&&!regular(path))return false;
        owner.setDirty();owner.save(path.toFile(),level.registryAccess());IOUtilities.waitUntilIOWorkerComplete();
        if(owner.isDirty()||!regular(path))return false;
        try(var channel=java.nio.channels.FileChannel.open(path,java.nio.file.StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){channel.force(true);}
        return true;
    }
    /** No actor/stock bootstrap can run until both original primaries prove
     * the same admitted manifest. Retry retains every previous native owner. */
    public static boolean initialize(MinecraftServer server,FoodSavedData food){
        var root=infrastructure(server);
        if(root==null)return true;
        if(!root.healthy())return false;
        if(root.plan().foodDistricts().isEmpty())return true;
        if(!server.isSameThread()||!food.healthy()||!root.healthy())return false;
        VERIFIED.remove(server);var level=server.overworld();
        var directory=server.getWorldPath(LevelResource.ROOT).resolve("data");
        var foodPath=directory.resolve(FoodSavedData.NAME+".dat");var rootPath=directory.resolve(InfrastructureSavedData.NAME+".dat");
        try{
            var storage=level.getDataStorage();
            if(FoodSavedData.readExisting(storage,directory)!=food
                    ||storage.get(new SavedData.Factory<>(InfrastructureSavedData::unreadableFile,InfrastructureSavedData::load,null),InfrastructureSavedData.NAME)!=root
                    ||!regular(rootPath))return false;
            IOUtilities.waitUntilIOWorkerComplete();
            var originalRoot=PrimarySavedDataCheckpoint.read(rootPath,32L*1024*1024).orElse(null);
            var checkpoint=originalRoot==null?null:InfrastructureSavedData.load(originalRoot,level.registryAccess());
            if(checkpoint==null||!checkpoint.healthy()||!checkpoint.plan().fingerprint().equals(root.plan().fingerprint()))return false;
            boolean bound=root.foodOwnerBound()||checkpoint.foodOwnerBound();
            var previous=FoodSavedData.readPrimary(directory,level.registryAccess()).orElse(null);
            if(previous==null&&com.huntersandgates.integration.SaveCheckpointGuard.mayHaveCheckpoint(directory,FoodSavedData.NAME))return false;
            if(bound&&(previous==null||!matches(previous,root)))return false;
            if(!bound){
                int absent=(int)root.plan().foodDistricts().stream().filter(f->food.districts.stream().noneMatch(d->d.id.equals(FoodDistrictReservations.districtId(f.site())))).count();
                if(food.districts.size()+absent>6)return false;
                for(var facility:root.plan().foodDistricts()){
                    var id=FoodDistrictReservations.districtId(facility.site());
                    if(food.districts.stream().noneMatch(d->d.id.equals(id)))
                        food.districts.add(new FoodSavedData.District(id,"minecraft:overworld",FoodDistrictTemplate.origin(facility),FoodSavedData.PERIMETER_LOGISTICS_LAYOUT));
                }
                if(previous==null){food.settings(new FoodSettings(true,food.settings().hunger()));food.automaticCitySupply(true);}
            }
            if(!matches(food,root))return false;
            if(!save(level,food,foodPath,!bound))return false;
            var diskFood=FoodSavedData.readPrimary(directory,level.registryAccess()).orElse(null);
            if(diskFood==null||!matches(diskFood,root))return false;
            root.markFoodOwnerBound();
            if(!save(level,root,rootPath,false))return false;
            var disk=PrimarySavedDataCheckpoint.read(rootPath,32L*1024*1024).orElse(null);
            var diskRoot=disk==null?null:InfrastructureSavedData.load(disk,level.registryAccess());
            if(diskRoot==null||!diskRoot.healthy()||!diskRoot.foodOwnerBound()
                    ||!diskRoot.plan().fingerprint().equals(root.plan().fingerprint()))return false;
            VERIFIED.put(server,new Binding(food,root,root.plan().fingerprint()));return true;
        }catch(Exception|LinkageError unavailable){
            if(unavailable instanceof InterruptedException)Thread.currentThread().interrupt();
            food.notice="Food districts paused: original infrastructure and food checkpoints could not be verified.";
            return false;
        }
    }
    public static void clear(MinecraftServer server){VERIFIED.remove(server);}
}
