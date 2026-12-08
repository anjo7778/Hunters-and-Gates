package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.food.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Detached geometry and original native checkpoint components. No generated
 * world, worker movement, district bootstrap or restart process is claimed. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class FoodCityGenerationGameTests {
    private record Geometry(List<CountryModel.Country> countries,CitySitePlan cities,CityTerrainSurvey.Result terrain,
                            RoadNetworkPlan roads,InfrastructurePlan base,InfrastructurePlan admitted){}
    private static Geometry geometry(){
        long seed=9;var countries=CountryModel.generate(seed,new CountryConfig(1,4096,0));
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        var base=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),false,false,false);
        var admitted=FoodDistrictReservations.create(base,terrain.countries(),cities,terrain,roads,(x,z)->new CityTerrainSurvey.Heights(72,72));
        return new Geometry(terrain.countries(),cities,terrain,roads,base,admitted);
    }
    @GameTest(template="empty",batch="huntersgates_food_native_geometry",timeoutTicks=200)
    public static void completeFoodReservationHasAllOriginalPremisesAndFrozenNativeGeometry(GameTestHelper h){
        var g=geometry();var plan=g.admitted();var food=plan.foodDistricts().getFirst();
        var shop=plan.facility(FoodDistrictReservations.retailId(food.site())).orElseThrow();
        h.assertTrue(plan.foodDistricts().size()==1&&plan.facilities().size()==g.base().facilities().size()+2
                &&g.base().facilities().stream().allMatch(f->plan.facility(f.id()).filter(f::equals).isPresent()),
                "Detached food admission appends one whole compound and its real shop without moving any existing facility");
        var original=FoodDistrictTemplate.plan(food);var source=original.sites().stream().filter(s->s.kind().equals("WAREHOUSE")).findFirst().orElseThrow();
        var access=com.huntersandgates.transport.roads.RoadAccessPlanner.create(g.roads(),List.of(),plan,g.countries(),g.terrain());
        var road=com.huntersandgates.transport.roads.RoadConstructionPlan.create(g.roads(),g.cities(),g.terrain(),access,List.of(),
                (x,z)->new CityTerrainSurvey.Heights(72,72));
        var furniture=com.huntersandgates.transport.roads.RoadFurniturePlan.create(road,plan,g.roads(),g.countries());
        h.assertTrue(access.stream().anyMatch(a->a.id().equals(shop.id()))&&access.stream().noneMatch(a->a.id().equals(food.id()))
                &&furniture.snapshot().signs().stream().anyMatch(s->s.id().equals("address/"+shop.id()))
                &&furniture.snapshot().signs().stream().noneMatch(s->s.id().equals("address/"+food.id())),
                "Original road access and native sign owners share the paired retail entrance; the compound remains a protected obstacle");
        h.assertTrue(original.sites().size()==19&&shop.foodRetail()&&source.loadingDock().distSqr(shop.entrance())>9
                &&source.loadingDock().distSqr(shop.entrance())<=24*24,"Every original food premise is retained and the paired doorway obeys the unchanged local delivery bound");
        for(var placement:original.placements())h.assertTrue(placement.state().equals(ModernFacilityTemplates.block(food,
                placement.position().getX(),placement.position().getY(),placement.position().getZ())),
                "The actual infrastructure writer derives every cell from the original food template");
        var registries=h.getLevel().registryAccess();var saved=InfrastructureSavedData.create(plan);
        var tag=saved.save(new CompoundTag(),registries);var loaded=InfrastructureSavedData.load(tag,registries);
        h.assertTrue(loaded.healthy()&&!loaded.foodOwnerBound()&&loaded.plan().fingerprint().equals(plan.fingerprint())
                &&tag.equals(loaded.save(new CompoundTag(),registries)),"The admitted compound round-trips before any stock owner or physical readiness exists");
        var restored=FoodDistrictReservations.restore(g.base(),loaded.plan(),g.countries(),g.cities(),g.roads());
        h.assertTrue(restored.fingerprint().equals(plan.fingerprint()),"Reopening uses the exact frozen rows without any new terrain query");
        var grades=new java.util.LinkedHashMap<String,Integer>();
        for(var f:plan.facilities())if(!f.foodDistrict())grades.put(f.id(),f.groundY()+6);
        var shifted=plan.withGroundGrades(grades);var moved=shifted.foodDistricts().getFirst();
        h.assertTrue(moved.groundY()==shifted.facility(shop.id()).orElseThrow().groundY()&&moved.groundY()==food.groundY()+6,
                "The original road grade assignment moves the compound and paired shop together");
        saved.markFoodOwnerBound();var bound=saved.save(new CompoundTag(),registries);
        h.assertTrue(InfrastructureSavedData.load(bound,registries).foodOwnerBound(),"A typed food owner receipt survives native NBT");
        bound.putByte("food_owner_bound",(byte)2);var held=InfrastructureSavedData.load(bound,registries);
        h.assertTrue(!held.healthy()&&held.save(new CompoundTag(),registries).equals(bound),"An unknown receipt is preserved and quarantined");
        try{
            FoodDistrictReservations.create(g.base(),g.countries(),g.cities(),g.terrain(),g.roads(),(x,z)->new CityTerrainSurvey.Heights(40,64));
            h.fail("Flooded food compound must not be admitted");
        }catch(IllegalStateException rejected){h.assertTrue(g.base().foodDistricts().isEmpty(),"Failed detached admission cannot mutate its original plan");}
        h.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_food_native_owners",timeoutTicks=200)
    public static void nativeFoodOwnerAdmissionSavesOriginalPrimariesAndNeverReseedsMissingOrCorruptFood(GameTestHelper h)throws Exception{
        var level=h.getLevel();var server=level.getServer();var directory=server.getWorldPath(LevelResource.ROOT).resolve("data");
        IOUtilities.waitUntilIOWorkerComplete();
        var cache=map(DimensionDataStorage.class,"cache",level.getDataStorage());
        var active=map(FoodRuntime.class,"ACTIVE",null);var infrastructure=map(InfrastructureServer.class,"ACTIVE",null);
        var slots=List.of(new Slot(cache,FoodSavedData.NAME),new Slot(cache,InfrastructureSavedData.NAME),new Slot(active,server),new Slot(infrastructure,level),new Slot(map(FoodCityDistricts.class,"VERIFIED",null),server));
        var foodPath=directory.resolve(FoodSavedData.NAME+".dat");var rootPath=directory.resolve(InfrastructureSavedData.NAME+".dat");
        var originals=new ArrayList<FileState>();
        for(var path:List.of(foodPath,foodPath.resolveSibling(foodPath.getFileName()+"_old"),rootPath,rootPath.resolveSibling(rootPath.getFileName()+"_old")))originals.add(FileState.capture(path));
        var heldFood=directory.resolve("food-native-generation-held.dat");
        h.assertTrue(Files.notExists(heldFood,LinkOption.NOFOLLOW_LINKS),"The diagnostic cannot overwrite previous held evidence");
        try{
            for(var file:originals)Files.deleteIfExists(file.path());
            var root=InfrastructureSavedData.create(geometry().admitted());var food=new FoodSavedData();
            level.getDataStorage().set(FoodSavedData.NAME,food);active.put(server,food);
            level.getDataStorage().set(InfrastructureSavedData.NAME,root);infrastructure.put(level,root);
            root.setDirty();root.save(rootPath.toFile(),level.registryAccess());IOUtilities.waitUntilIOWorkerComplete();
            h.assertTrue(FoodCityDistricts.initialize(server,food)&&FoodCityDistricts.ready(server,food)&&root.foodOwnerBound()
                    &&food.districts().size()==1&&!food.districts().getFirst().commissioned&&food.economy().businesses().isEmpty(),
                    "The original owners persist the manifest and receipt before any construction or business bootstrap");
            var originalFood=Files.readAllBytes(foodPath);var originalRoot=Files.readAllBytes(rootPath);
            h.assertTrue(FoodSavedData.readPrimary(directory,level.registryAccess()).orElseThrow().districts().size()==1,
                    "An independent native primary read sees the admitted original food queue");
            FoodCityDistricts.clear(server);Files.move(foodPath,heldFood);
            cache.remove(FoodSavedData.NAME);active.remove(server);
            var missing=FoodRuntime.data(server);
            h.assertTrue(!missing.healthy()&&!FoodCityDistricts.initialize(server,missing)&&!FoodRuntime.enabled(server)
                    &&Files.notExists(foodPath,LinkOption.NOFOLLOW_LINKS)&&Arrays.equals(originalFood,Files.readAllBytes(heldFood)),
                    "A bound infrastructure receipt forbids a missing food owner from becoming replacement stock or money");
            Files.move(heldFood,foodPath);cache.put(FoodSavedData.NAME,food);active.put(server,food);
            h.assertTrue(FoodCityDistricts.initialize(server,food)&&food.economy().businesses().isEmpty(),"Restoring the actual original owner reopens its original uncommissioned queue");
            FoodCityDistricts.clear(server);byte[] corrupt={1,2,3};Files.write(foodPath,corrupt);
            h.assertTrue(!FoodCityDistricts.initialize(server,food)&&Arrays.equals(corrupt,Files.readAllBytes(foodPath))
                    &&food.economy().businesses().isEmpty()&&food.districts().size()==1,
                    "A corrupt primary cannot be overwritten by a new healthy economy or cause another queue admission");
            var row=food.districts().getFirst();row.commissioned=true;row.nextBlock=row.plan().placements().size();
            food.setDirty();food.save(foodPath.toFile(),level.registryAccess());IOUtilities.waitUntilIOWorkerComplete();
            var missingBusinesses=Files.readAllBytes(foodPath);
            h.assertTrue(!FoodCityDistricts.initialize(server,food)&&Arrays.equals(missingBusinesses,Files.readAllBytes(foodPath)),
                    "A commissioned district with missing original businesses cannot authorize a fresh ledger or another founder grant");
            row.commissioned=false;row.nextBlock=0;
            Files.write(foodPath,originalFood);Files.write(rootPath,originalRoot);FoodCityDistricts.clear(server);
            h.assertTrue(FoodCityDistricts.initialize(server,food)&&food.districts().size()==1&&food.economy().businesses().isEmpty(),
                    "Repeated verified admission preserves one exact queue and creates no stock, actor or balance");
        }finally{
            IOUtilities.waitUntilIOWorkerComplete();FoodCityDistricts.clear(server);
            Files.deleteIfExists(heldFood);
            for(var slot:slots)slot.restore();for(var file:originals)file.restore();
            for(var file:originals)h.assertTrue(file.restored(),"Original native checkpoint bytes and timestamps are restored");
        }
        h.succeed();
    }
    @SuppressWarnings("unchecked") private static Map<Object,Object> map(Class<?> type,String name,Object instance)throws Exception{
        var field=type.getDeclaredField(name);field.setAccessible(true);return (Map<Object,Object>)field.get(instance);
    }
    private record Slot(Map<Object,Object> map,Object key,Object previous,boolean present){
        Slot(Map<Object,Object> map,Object key){this(map,key,map.get(key),map.containsKey(key));}
        void restore(){if(present)map.put(key,previous);else map.remove(key);}
    }
    private record FileState(Path path,byte[] bytes,FileTime modified){
        static FileState capture(Path path)throws Exception{
            if(Files.notExists(path,LinkOption.NOFOLLOW_LINKS))return new FileState(path,null,null);
            if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>32L*1024*1024)throw new IllegalStateException("Cannot preserve original checkpoint");
            return new FileState(path,Files.readAllBytes(path),Files.getLastModifiedTime(path,LinkOption.NOFOLLOW_LINKS));
        }
        void restore()throws Exception{if(bytes==null)Files.deleteIfExists(path);else{Files.write(path,bytes);Files.setLastModifiedTime(path,modified);}}
        boolean restored()throws Exception{return bytes==null?Files.notExists(path,LinkOption.NOFOLLOW_LINKS):Arrays.equals(bytes,Files.readAllBytes(path))&&modified.equals(Files.getLastModifiedTime(path,LinkOption.NOFOLLOW_LINKS));}
    }
}
