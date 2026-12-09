package com.huntersandgates.test;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.*;
import com.huntersandgates.food.economy.*;
import com.huntersandgates.food.world.*;
import com.huntersandgates.society.SocietyServices;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

/** Read-only continuation after normal generated Food commissioning. Never
 * supplies stock, funds, actors, bindings, direct ticks or arrival evidence. */
final class NativeGeneratedFoodSupplyTrial {
    private final ServerLevel level;
    private final InfrastructurePlan.Facility facility,retail;
    private final JsonObject previous;
    private final Map<Long,Journey> journeys=new LinkedHashMap<>();
    private String supplier;
    private int ticks;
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
        var plan=InfrastructureServer.planFor(level).orElseThrow();
        facility=plan.foodDistricts().getFirst();
        retail=plan.facility(FoodDistrictReservations.retailId(facility.site())).orElseThrow();
    }
    boolean tick(){
        if(observation!=null)return true;
        if(++ticks>6000)throw new IllegalStateException("Generated automatic supply did not finish within 6000 ordinary ticks: "+diagnostics());
        var food=FoodRuntime.existingData(level.getServer());
        require(food!=null&&food.healthy()&&food.automaticCitySupply(),"Original generated Food automatic policy is unavailable");
        var city=SocietyServices.publishedCityState(level.getServer()).orElse(null);
        if(city==null||city.business(retail.id())==null)return false;
        require(InfrastructureServer.isReady(level,retail.id()),"Generated shop owner precedes actual commissioning");
        var business=city.business(retail.id());
        if(business.finiteFoodSupplier()==null)return false;
        if(supplier==null)supplier=business.finiteFoodSupplier();
        require(supplier.equals(business.finiteFoodSupplier()),"Automatic supply switched the original bound source");
        var district=food.districts().stream().filter(d->d.id.equals(FoodDistrictReservations.districtId(facility.site()))).findFirst().orElseThrow();
        var source=district.plan().sites().stream().filter(s->s.id().equals(supplier)).findFirst().orElseThrow();
        double separation=source.loadingDock().distSqr(retail.entrance());
        require(separation>9&&separation<=FoodWorldActors.MAX_CITY_WALK*FoodWorldActors.MAX_CITY_WALK,
                "Generated route exceeds the unchanged local courier limit");
        if(previous!=null){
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
        if(journeys.values().stream().filter(j->j.returned).count()<2||paid==null||!durable(food,city,paid))return false;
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
        return Map.of("schema",1,"scope","Generated normal scheduler and original native couriers; no regional freight claim",
                "retail",retail.id(),"supplier",supplier,"ordinary_ticks",ticks,"reopen",previous!=null,"last_paid",paid,
                "journeys",journeys.values().stream().map(j->Map.of("manifest",j.manifest,"driver",j.driver,"samples",j.samples,
                        "walked",j.walked,"largest_step",j.largestStep,"arrived",j.arrived,"paid",j.paid,"returned",j.returned)).toList());
    }
    private String diagnostics(){
        var food=FoodRuntime.existingData(level.getServer());var city=SocietyServices.publishedCityState(level.getServer()).orElse(null);
        var business=city==null?null:city.business(retail.id());
        return new Gson().toJson(Map.of("retail",retail.id(),"ready",InfrastructureServer.isReady(level,retail.id()),
                "registered",business!=null,"supplier",supplier==null?"":supplier,"journeys",journeys.size(),
                "pending",food==null||food.economy().pendingCitySupply(retail.id())==null?"":food.economy().pendingCitySupply(retail.id()).toString()));
    }
    Map<String,Object> record(){return observation==null?Map.of():observation;}
    private static void require(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
}
