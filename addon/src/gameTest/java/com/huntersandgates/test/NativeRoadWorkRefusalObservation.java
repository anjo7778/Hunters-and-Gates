package com.huntersandgates.test;
import com.google.gson.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** Passive observations of existing native work gates only: no path search,
 * actor movement, memory writes, world changes, item grants or safety bypass. */
final class NativeRoadWorkRefusalObservation {
 static Map<String,Object> read(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,Villager body){
  var row=new LinkedHashMap<String,Object>();if(job==null||body==null)return row;
  try{
   var work=Class.forName("com.huntersandgates.citylife.MunicipalRoadWork");var crew=Class.forName("com.huntersandgates.citylife.CityRepairCrew");
   var current=work.getDeclaredMethod("current",ServerLevel.class,CityLifeState.class,RepairJob.class);current.setAccessible(true);
   var eligible=work.getDeclaredMethod("body",ServerLevel.class,CityLifeState.class,RepairJob.class);eligible.setAccessible(true);
   var owns=crew.getDeclaredMethod("ownsRoadIntent",ServerLevel.class,CityLifeState.class,RepairJob.class,Civilian.class);owns.setAccessible(true);
   row.put("current",current.invoke(null,level,state,job));row.put("eligible_body",eligible.invoke(null,level,state,job)==body);row.put("owns_road_intent",owns.invoke(null,level,state,job,worker));
   var field=work.getDeclaredField("WALK_INTENTS");field.setAccessible(true);var intent=((Map<?,?>)field.get(null)).get(body);
   var walk=body.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
   row.put("brain_walk_target",walk==null?null:walk.getTarget().currentBlockPosition().toShortString());row.put("brain_activities",body.getBrain().getActiveActivities().toString());
   if(intent!=null){
    var feet=intent.getClass().getDeclaredMethod("feet");feet.setAccessible(true);var target=intent.getClass().getDeclaredMethod("target");target.setAccessible(true);
    row.put("owned_stance",feet.invoke(intent).toString());row.put("brain_keeps_exact_owned_target",target.invoke(intent)==walk);
   }else row.put("owned_stance",null);
   var path=body.getNavigation().getPath();row.put("navigation_done",body.getNavigation().isDone());row.put("navigation_target",path==null?null:path.getTarget().toShortString());row.put("navigation_reachable",path!=null&&path.canReach());
   row.put("body_position",List.of(body.getX(),body.getY(),body.getZ()));row.put("body_on_ground",body.onGround());row.put("body_ai",!body.isNoAi());row.put("body_ticking",level.isPositionEntityTicking(body.blockPosition()));
   JsonObject a=null;for(var raw:JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject().getAsJsonArray("repairs"))if(raw.getAsJsonObject().get("id").getAsString().equals(job.id().toString()))a=raw.getAsJsonObject().getAsJsonObject("roadAccess");
   if(a==null)return row;var parts=a.getAsJsonArray("parts");boolean placed=a.get("placed").getAsBoolean();int index=placed?parts.size()-1-a.get("backfill").getAsInt():a.get("excavation").getAsInt();
   if(index>=0&&index<parts.size()){
    var p=parts.get(index).getAsJsonObject().getAsJsonObject("before").getAsJsonObject("position");var position=new BlockPos(p.get("x").getAsInt(),p.get("y").getAsInt(),p.get("z").getAsInt());
    row.put("target",position.toShortString());row.put("target_loaded",level.hasChunkAt(position));if(level.hasChunkAt(position))row.put("actual_target",level.getBlockState(position).toString());row.put("distance_squared",body.distanceToSqr(Vec3.atCenterOf(position)));
    var attended=work.getDeclaredMethod("attended",ServerLevel.class,Villager.class,BlockPos.class);attended.setAccessible(true);row.put("attended",attended.invoke(null,level,body,position));
    var occupied=work.getDeclaredMethod("protectedOrOccupied",ServerLevel.class,BlockPos.class);occupied.setAccessible(true);row.put("protected_or_occupied",occupied.invoke(null,level,position));
    var spawn=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);spawn.setAccessible(true);var stances=new ArrayList<String>();
    for(int rise=-2;rise<=6;rise++)for(var direction:Direction.Plane.HORIZONTAL)for(int distance=1;distance<=3;distance++){
     var feet=position.relative(direction,distance).above(rise);var point=Vec3.atBottomCenterOf(feet);if(point.distanceToSqr(Vec3.atCenterOf(position))>36||!level.hasChunkAt(feet)||!(Boolean)spawn.invoke(null,level,feet,body))continue;
     var hit=level.clip(new ClipContext(point.add(0,body.getEyeHeight(),0),Vec3.atCenterOf(position),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));if(hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(position))stances.add(feet.toShortString());
    }
    row.put("supported_loaded_clear_stances",stances);
    row.put("nearby_native_bodies",level.getEntities((net.minecraft.world.entity.Entity)null,new AABB(position).inflate(16),e->e instanceof net.minecraft.world.entity.LivingEntity||e.canBeCollidedWith()).stream().limit(24).map(e->e.getClass().getName()+"/"+e.getUUID()+"/"+e.position()).toList());
   }
  }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}return row;
 }
}
