package com.huntersandgates.test;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.*;
import com.huntersandgates.food.economy.*;
import com.huntersandgates.food.world.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

/** Read-only continuation after normal generated Food commissioning. Never
 * supplies stock, funds, actors, bindings, direct ticks or arrival evidence. */
final class NativeGeneratedFoodSupplyTrial implements AutoCloseable {
    private final ServerLevel level;
    private final InfrastructurePlan.Facility facility,retail;
    private final JsonObject previous;
    private final String stage=System.getProperty("huntersgates.cityFoodSupplyStage","setup");
    private final Map<Long,Journey> journeys=new LinkedHashMap<>();
    private String supplier;
    private Path nativeOwnerFile;
    private String infrastructure;
    private int ticks;
    private final List<net.minecraft.world.level.ChunkPos> observerChunks=new ArrayList<>();
    private final Set<net.minecraft.world.level.ChunkPos> observerTickets=new LinkedHashSet<>();
    private int observerCursor;
    private Map<String,Object> observation;
    private record Sample(long tick,Vec3 position){}
    private static final class Journey {
        final FoodEconomy.CitySupplyManifest manifest;
        final UUID driver;
        Sample last;
        int samples;
        double walked,largestStep;
        boolean arrived,paid,returned;
        Journey(FoodEconomy.CitySupplyManifest manifest,UUID driver){this.manifest=manifest;this.driver=driver;}
    }
    NativeGeneratedFoodSupplyTrial(ServerLevel level,JsonObject previous){
        this.level=level;this.previous=previous;
        require(Set.of("setup","deliver","verify").contains(stage),"Unknown generated supply phase");
        require(stage.equals("setup")?previous==null:previous!=null&&previous.get("schema").getAsInt()==2
                &&previous.get("stage").getAsString().equals(stage.equals("deliver")?"setup":"deliver"),
                "Generated supply requires its preceding actual native process phase");
        var plan=InfrastructureServer.planFor(level).orElseThrow();
        facility=plan.foodDistricts().getFirst();
        retail=plan.facility(FoodDistrictReservations.retailId(facility.site())).orElseThrow();
        if(stage.equals("deliver")){
            // Fixture visibility only. A valid local body may be 24 blocks
            // from the destination; its original native path search needs
            // another 40 around that body. Reservation-only tickets exposed
            // the initial dock search but not the westward moving search.
            int radius=FoodWorldActors.MAX_CITY_WALK+40;var door=retail.entrance();
            for(int z=Math.floorDiv(door.getZ()-radius,16);z<=Math.floorDiv(door.getZ()+radius,16);z++)
                for(int x=Math.floorDiv(door.getX()-radius,16);x<=Math.floorDiv(door.getX()+radius,16);x++)
                    observerChunks.add(new net.minecraft.world.level.ChunkPos(x,z));
            require(observerChunks.size()<=81,"Local path-search observer exceeded its bounded native area");
        }
    }
    boolean tick(){
        if(observation!=null)return true;
        if(++ticks>6000)throw new IllegalStateException("Generated automatic supply did not finish within 6000 ordinary ticks: "+diagnostics());
        if(observerCursor<observerChunks.size()){
            var pos=observerChunks.get(observerCursor++);
            if(!level.getForcedChunks().contains(pos.toLong())){level.setChunkForced(pos.x,pos.z,true);observerTickets.add(pos);}
            var chunk=level.getChunk(pos.x,pos.z,net.minecraft.world.level.chunk.status.ChunkStatus.FULL,true);
            var plan=InfrastructureServer.planFor(level).orElseThrow();
            if(plan.reservesChunk(pos.x,pos.z))require(chunk.hasData(InfrastructureServer.CHUNK_PROOF)
                    &&plan.fingerprint().equals(chunk.getData(InfrastructureServer.CHUNK_PROOF)),"Observer land lost its original native infrastructure writer");
            // Keep observing cargo on every real tick during preparation;
            // loading visibility must not hide a naturally admitted shipment.
        }
        var food=FoodRuntime.existingData(level.getServer());
        require(food!=null&&food.healthy()&&food.automaticCitySupply(),"Original generated Food automatic policy is unavailable");
        var city=SocietyServices.publishedCityState(level.getServer()).orElse(null);
        if(city==null||city.business(retail.id())==null)return false;
        require(InfrastructureServer.isReady(level,retail.id()),"Generated shop owner precedes actual commissioning");
        var business=city.business(retail.id());
        if(nativeOwnerFile==null){
            var owner=SocietyServices.publishedNativeOwner(level.getServer()).orElseThrow();
            var access=(WorkshopDataStorageAccessor)(Object)level.getDataStorage();
            var names=access.huntersgates$cachedData().entrySet().stream().filter(e->e.getValue()==owner).map(Map.Entry::getKey).toList();
            require(names.size()==1,"Original native Society owner is not uniquely cached");
            nativeOwnerFile=access.huntersgates$dataFile(names.getFirst()).toPath().toAbsolutePath().normalize();
            require(nativeOwnerFile.getParent().equals(level.getServer().getWorldPath(LevelResource.ROOT).resolve("data").toAbsolutePath().normalize()),
                    "Original Society primary escaped its native world data directory");
            infrastructure=city.infrastructureFingerprint();
        }
        if(stage.equals("setup")){
            supplier=business.finiteFoodSupplier();observation=record(null);return true;
        }
        if(business.finiteFoodSupplier()==null)return false;
        if(supplier==null)supplier=business.finiteFoodSupplier();
        require(supplier.equals(business.finiteFoodSupplier()),"Automatic supply switched the original bound source");
        var district=food.districts().stream().filter(d->d.id.equals(FoodDistrictReservations.districtId(facility.site()))).findFirst().orElseThrow();
        var source=district.plan().sites().stream().filter(s->s.id().equals(supplier)).findFirst().orElseThrow();
        double separation=source.loadingDock().distSqr(retail.entrance());
        require(separation>9&&separation<=FoodWorldActors.MAX_CITY_WALK*FoodWorldActors.MAX_CITY_WALK,
                "Generated route exceeds the unchanged local courier limit");
        if(stage.equals("verify")){
            require(previous.get("supplier").getAsString().equals(supplier)&&previous.get("retail").getAsString().equals(retail.id()),
                    "Actual process reopen changed the original finite binding");
            var paid=food.economy().latestCitySupplyAcknowledgement(retail.id());
            if(paid==null)return false;
            require(paid.sequence()>=previous.getAsJsonObject("last_paid").get("sequence").getAsLong(),"Reopen rolled back the original paid sequence");
            if(!durable(food,city,paid))return false;
            observation=record(paid);return true;
        }
        var pending=food.economy().pendingCitySupply(retail.id());
        if(pending!=null&&!journeys.containsKey(pending.sequence())){
            require(journeys.size()<32,"Generated supply observation exceeds its bounded journey inventory");
            var shipment=food.economy().shipments().stream().filter(s->s.id().equals(pending.shipmentId())).findFirst().orElseThrow();
            var body=FoodWorldActors.loaded(level,shipment.courier());
            require(body!=null&&body.isAlive()&&body.distanceToSqr(Vec3.atBottomCenterOf(source.loadingDock()))<=
                    FoodWorldActors.CITY_ARRIVAL_RADIUS*FoodWorldActors.CITY_ARRIVAL_RADIUS,"Original generated courier did not begin at its actual source dock");
            journeys.put(pending.sequence(),new Journey(pending,shipment.courier()));
        }
        var paid=food.economy().latestCitySupplyAcknowledgement(retail.id());
        for(var journey:journeys.values()){
            if(journey.returned)continue;
            var body=FoodWorldActors.loaded(level,journey.driver);
            require(body!=null&&body.isAlive()&&!body.isRemoved(),"An observed original courier disappeared before its return");
            var current=new Sample(level.getGameTime(),body.position());
            if(journey.last!=null&&current.tick()>journey.last.tick()){
                long elapsed=current.tick()-journey.last.tick();double distance=current.position().distanceTo(journey.last.position());
                require(distance<=1.5*elapsed,"Generated courier exceeded native continuous walking bound");
                journey.walked+=distance;journey.largestStep=Math.max(journey.largestStep,distance/elapsed);
            }
            journey.last=current;journey.samples++;
            if(body.distanceToSqr(Vec3.atBottomCenterOf(retail.entrance()))<=FoodWorldActors.CITY_ARRIVAL_RADIUS*FoodWorldActors.CITY_ARRIVAL_RADIUS)
                journey.arrived=true;
            if(journey.manifest.equals(paid)){
                require(journey.arrived&&journey.walked>3,"A generated paid receipt lacks observed native outward walking and arrival");
                journey.paid=true;
            }
            if(journey.paid&&body.distanceToSqr(Vec3.atBottomCenterOf(source.loadingDock()))<=FoodWorldActors.CITY_ARRIVAL_RADIUS*FoodWorldActors.CITY_ARRIVAL_RADIUS)
                journey.returned=true;
        }
        if(observerCursor<observerChunks.size()||journeys.values().stream().filter(j->j.returned).count()<2||paid==null||!durable(food,city,paid))return false;
        observation=record(paid);return true;
    }
    private boolean durable(FoodSavedData food,CityLifeState city,FoodEconomy.CitySupplyManifest paid){
        var savedFood=FoodSavedData.readPrimary(level.getServer().getWorldPath(LevelResource.ROOT).resolve("data"),level.registryAccess()).orElse(null);
        var savedCity=SocietyServices.publishedCityCheckpoint(level.getServer()).orElse(null);
        return savedFood!=null&&savedFood.healthy()&&savedCity!=null
                &&city.hasFiniteFoodSupplier(retail.id(),supplier)&&savedCity.hasFiniteFoodSupplier(retail.id(),supplier)
                &&food.economy().citySupplyEvidence(paid)==CitySupplyRecovery.Source.RETIRED
                &&savedFood.economy().citySupplyEvidence(paid)==CitySupplyRecovery.Source.RETIRED
                &&CitySupplyCoordinator.receiverEvidence(city,CitySupplyCoordinator.receipt(paid))==CitySupplyRecovery.Receiver.APPLIED
                &&CitySupplyCoordinator.receiverEvidence(savedCity,CitySupplyCoordinator.receipt(paid))==CitySupplyRecovery.Receiver.APPLIED;
    }
    private Map<String,Object> record(FoodEconomy.CitySupplyManifest paid){
        var row=new LinkedHashMap<String,Object>();row.put("schema",2);row.put("stage",stage);
        row.put("scope","Three original native processes: generated readiness/save, actual deliveries, persisted receipt reopen; bounded fixture-only loaded path-search observation; no regional freight claim");
        row.put("retail",retail.id());row.put("supplier",supplier==null?"":supplier);row.put("ordinary_ticks",ticks);
        row.put("reopen",!stage.equals("setup"));if(paid!=null)row.put("last_paid",paid);
        row.put("journeys",journeys.values().stream().map(j->Map.of("manifest",j.manifest,"driver",j.driver,"samples",j.samples,
                "walked",j.walked,"largest_step",j.largestStep,"arrived",j.arrived,"paid",j.paid,"returned",j.returned)).toList());
        return Map.copyOf(row);
    }
    Map<String,String> verifySaved()throws Exception{
        require(observation!=null&&nativeOwnerFile!=null&&Files.isRegularFile(nativeOwnerFile,LinkOption.NOFOLLOW_LINKS),
                "Original native Society primary was not saved by normal server stop");
        var saved=SocietyServicesStorage.readPrimaryCity(nativeOwnerFile).orElseThrow();
        require(saved.infrastructureFingerprint().equals(infrastructure)&&saved.business(retail.id())!=null,
                "Normal native stop lost the original registered generated shop");
        if(!stage.equals("setup")){
            var food=FoodSavedData.readPrimary(nativeOwnerFile.getParent(),level.registryAccess()).orElseThrow();
            var paid=food.economy().latestCitySupplyAcknowledgement(retail.id());
            require(food.healthy()&&new Gson().toJsonTree(paid).equals(new Gson().toJsonTree(observation.get("last_paid")))
                    &&saved.hasFiniteFoodSupplier(retail.id(),supplier)
                    &&food.economy().citySupplyEvidence(paid)==CitySupplyRecovery.Source.RETIRED
                    &&CitySupplyCoordinator.receiverEvidence(saved,CitySupplyCoordinator.receipt(paid))==CitySupplyRecovery.Receiver.APPLIED,
                    "Normal native stop lost the exact original retired source and paid receiver receipt");
        }
        return Map.of(nativeOwnerFile.getFileName().toString(),java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(nativeOwnerFile))));
    }
    private String diagnostics(){
        var food=FoodRuntime.existingData(level.getServer());var city=SocietyServices.publishedCityState(level.getServer()).orElse(null);
        var business=city==null?null:city.business(retail.id());
        var row=new LinkedHashMap<String,Object>();row.put("retail",retail.id());row.put("ready",InfrastructureServer.isReady(level,retail.id()));
        row.put("registered",business!=null);row.put("supplier",supplier==null?"":supplier);row.put("journeys",journeys.size());
        row.put("observed_journeys",journeys.values().stream().map(j->Map.of("sequence",j.manifest.sequence(),"driver",j.driver,
                "samples",j.samples,"walked",j.walked,"arrived",j.arrived,"paid",j.paid,"returned",j.returned,
                "last_position",j.last==null?"absent":j.last.position().toString())).toList());
        row.put("observer_chunks_prepared",observerCursor);row.put("observer_chunks_total",observerChunks.size());
        row.put("pending",food==null||food.economy().pendingCitySupply(retail.id())==null?"":food.economy().pendingCitySupply(retail.id()).toString());
        if(city!=null)row.put("demand",city.foodSupplyDemand(retail.id()));
        var source=food==null||supplier==null?null:food.economy().business(supplier);
        if(source!=null){
            row.put("source_stock",source.stock());row.put("food_clock",food.economy().now());
            row.put("drivers",source.workers().stream().filter(w->w.role()==FoodEconomy.WorkerRole.DRIVER).map(w->{
                var body=FoodWorldActors.loaded(level,w.id());
                return Map.of("id",w.id(),"on_duty",w.onDuty(),"body",body==null?"absent":body.position().toString(),
                        "last_path",body==null?-1:body.getPersistentData().getLong("huntersgates_food_last_path"),
                        "last_progress",body==null?-1:body.getPersistentData().getLong("huntersgates_food_last_progress"),
                        "waypoint",body==null?"absent":body.getPersistentData().getInt("huntersgates_food_route_index")+"/"+body.getPersistentData().getLongArray("huntersgates_food_route").length,
                        "shipments",food.economy().shipments().stream().filter(s->s.courier().equals(w.id())).toList());
            }).toList());
        }
        return new Gson().toJson(row);
    }
    Map<String,Object> record(){return observation==null?Map.of():observation;}
    @Override public void close(){for(var pos:observerTickets)level.setChunkForced(pos.x,pos.z,false);observerTickets.clear();}
    private static void require(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
}
