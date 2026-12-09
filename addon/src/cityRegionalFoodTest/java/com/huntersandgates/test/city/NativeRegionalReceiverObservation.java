package com.huntersandgates.test.city;

import com.google.gson.JsonObject;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.NativeRegionalFoodFreight;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;

/** Read-only observation of the original transient view lifecycle. Native
 * integer-cell republication is recorded separately from physical travel. */
final class NativeRegionalReceiverObservation {
    final UUID entity;
    private final BlockPos saved,spawn;
    private final Vec3 first;
    private final long tick;
    private final boolean reserved;
    private Vec3 previous;
    private double travelled,maximumStep;
    private int observations=1;
    NativeRegionalReceiverObservation(ServerLevel level,CityLifeState.Civilian person,BlockPos spawn,Villager body){
        this.entity=body.getUUID();this.spawn=spawn.immutable();this.first=this.previous=body.position();this.tick=level.getGameTime();
        var position=person.position();this.saved=position==null?null:new BlockPos(position.x(),position.y(),position.z());
        this.reserved=NativeRegionalFoodFreight.receiverReserved(level.getServer(),person.id());
    }
    void observe(ServerLevel level){
        var body=CityLifeService.transitBody(level,entity);
        require(body!=null&&body.isAlive()&&!body.isPassenger()&&count(level,entity)==1,
                "Original republished receiver disappeared, duplicated or boarded a vehicle");
        double step=body.position().distanceTo(previous);
        require(step<1,"Original receiver moved discontinuously after native republication");
        travelled+=step;maximumStep=Math.max(maximumStep,step);previous=body.position();observations++;
    }
    void verify(JsonObject prior,UUID receiver){
        var cell=prior.getAsJsonArray("saved_cell");
        var expected=new BlockPos(cell.get(0).getAsInt(),cell.get(1).getAsInt(),cell.get(2).getAsInt());
        require(entity.equals(receiver)&&prior.get("entity").getAsString().equals(receiver.toString())
                        &&reserved&&expected.equals(saved)&&expected.equals(spawn)
                        &&first.distanceToSqr(Vec3.atBottomCenterOf(expected))<1e-12,
                "Original receiver was not republished at its exact original saved cell");
    }
    NativeRegionalFoodJourney.ReceiverResume resume(){
        return new NativeRegionalFoodJourney.ReceiverResume(entity,previous,travelled,maximumStep,observations);
    }
    Map<String,Object> receipt(ServerLevel level){
        var row=new LinkedHashMap<String,Object>();row.put("entity",entity.toString());
        row.put("saved_cell",saved==null?List.of():coordinates(saved));row.put("spawn_cell",coordinates(spawn));
        row.put("first",coordinates(first));row.put("end",coordinates(previous));row.put("tick",tick);
        row.put("reserved",reserved);row.put("loaded_bodies",count(level,entity));
        row.put("travelled_after_publication",travelled);row.put("maximum_step_after_publication",maximumStep);
        row.put("observations_after_publication",observations);return row;
    }
    static Map<String,Object> saved(ServerLevel level,UUID receiver){
        var person=CityLifeService.state(level.getServer()).civilian(receiver);var body=CityLifeService.transitBody(level,receiver);
        require(person!=null&&person.position()!=null&&body!=null&&count(level,receiver)==1,
                "Original receiver lacks a unique native body and saved observed cell before stopping");
        var position=person.position();var cell=new BlockPos(position.x(),position.y(),position.z());
        require(body.blockPosition().equals(cell),"Original receiver owner did not retain its last observed physical cell");
        return Map.of("entity",receiver.toString(),"saved_cell",coordinates(cell),"observed_position",coordinates(body.position()),"loaded_bodies",1);
    }
    private static int count(ServerLevel level,UUID id){
        int count=0;for(var body:level.getAllEntities())if(body.isAlive()&&body.getUUID().equals(id))count++;return count;
    }
    private static List<Integer> coordinates(BlockPos p){return List.of(p.getX(),p.getY(),p.getZ());}
    private static List<Double> coordinates(Vec3 p){return List.of(p.x,p.y,p.z);}
    private static void require(boolean condition,String reason){if(!condition)throw new IllegalStateException(reason);}
}
