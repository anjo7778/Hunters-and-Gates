package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Passive exact-call evidence for one genuine NPC fixture; never combat authority. */
public final class NativeSocietyAltarPlacementObservationGameTests {
    private static final int MAX_SETS=64,MAX_SPOTS=4,TAIL_SETS=1,MAX_ATTACKS=401;
    private static volatile Watch armed;
    private static final ThreadLocal<SetCall> currentSet=new ThreadLocal<>();
    private static final ThreadLocal<Spot> currentSpot=new ThreadLocal<>();

    public static final class Watch {
        final Thread thread=Thread.currentThread();
        NativeSocietyNpcAegisAcquisitionGameTests.Fixture fixture;
        DungeonMobEntity boss;
        long setCalls,uncapturedSets,otherOriginalBodies,attackCalls,uncapturedAttacks,errors,uncapturedSpots;
        boolean closed,reported;
        Map<String,Object> firstSet,firstOutsideSet,lastAttack;
        final ArrayDeque<Map<String,Object>> tail=new ArrayDeque<>();
        Watch(NativeSocietyNpcAegisAcquisitionGameTests.Fixture fixture){this.fixture=fixture;}
    }
    public static final class SetCall {
        final Watch watch;
        final DungeonMobEntity boss;
        final ServerLevel level;
        final Map<String,Object> row=new LinkedHashMap<>();
        final List<Spot> spots=new ArrayList<>();
        boolean outsideOriginalRoom,roomComparisonObserved;
        List<Integer> roomMin,roomMax;
        SetCall(Watch watch,DungeonMobEntity boss,ServerLevel level){this.watch=watch;this.boss=boss;this.level=level;}
    }
    public static final class Spot {
        final SetCall set;
        final Map<String,Object> row=new LinkedHashMap<>();
        Spot(SetCall set){this.set=set;}
    }
    public record SetScope(SetCall previous,Spot previousSpot,SetCall call){}
    public record SpotScope(Spot previous,Spot spot){}
    public record Attack(Watch watch,LivingEntity boss,long sequence,long existingNow,Map<String,Object> before){}

    static Watch arm(NativeSocietyNpcAegisAcquisitionGameTests.Fixture fixture){
        try{
            if(!Boolean.getBoolean("huntersgates.npcAegisAcquisition")
                    ||!Boolean.getBoolean("huntersgates.npcAltarPlacementObservations")||armed!=null)return null;
            var watch=new Watch(fixture);armed=watch;return watch;
        }catch(Throwable unavailable){return null;}
    }
    private static boolean original(Watch watch,DungeonMobEntity boss,ServerLevel level){
        var f=watch.fixture;
        if(watch.closed||watch.thread!=Thread.currentThread()||f==null||level!=f.dungeon
                ||!f.originalNativeBosses.contains(boss))return false;
        if(watch.boss==null)watch.boss=boss;
        if(watch.boss!=boss){watch.otherOriginalBodies++;return false;}
        return true;
    }
    public static SetScope beginSet(DungeonMobEntity boss,ServerLevel level){
        SetCall previous=null;Spot previousSpot=null;SetCall call=null;
        try{
            previous=currentSet.get();previousSpot=currentSpot.get();
            currentSet.remove();currentSpot.remove();
            var watch=armed;
            if(watch!=null&&original(watch,boss,level)){
                watch.setCalls++;
                if(watch.setCalls>MAX_SETS)watch.uncapturedSets++;
                else{
                    call=new SetCall(watch,boss,level);currentSet.set(call);
                    call.row.put("sequence",watch.setCalls);
                    var room=watch.fixture.lair;
                    if(room!=null){call.roomMin=block(room.bounds().min());call.roomMax=block(room.bounds().max());}
                    call.row.put("room_min",call.roomMin==null?"unavailable":call.roomMin);
                    call.row.put("room_max",call.roomMax==null?"unavailable":call.roomMax);
                    call.row.put("entry",frame(watch,boss,true));
                    call.row.put("preceding_completed_fixture_attack",watch.lastAttack==null?Map.of():watch.lastAttack);
                }
            }
        }catch(Throwable unavailable){error(call==null?armed:call.watch);}
        return new SetScope(previous,previousSpot,call);
    }
    public static void endSet(SetScope scope,int count,boolean returnedNormally){
        if(scope==null)return;
        try{
            var call=scope.call();
            if(call==null||call.watch.closed)return;
            call.row.put("native_returned_normally",returnedNormally);
            call.row.put("native_return_count",returnedNormally?count:"unavailable");
            call.row.put("boss_position_after",position(call.boss.position()));
            call.row.put("boss_tick_after",call.boss.tickCount);
            call.row.put("find_spots",call.spots.stream().map(spot->Map.copyOf(spot.row)).toList());
            call.row.put("selected_anchor_outside_known_original_room",call.roomComparisonObserved?call.outsideOriginalRoom:"unavailable");
            var frozen=Map.copyOf(call.row);var watch=call.watch;
            if(watch.firstSet==null)watch.firstSet=frozen;
            watch.tail.addLast(frozen);if(watch.tail.size()>TAIL_SETS)watch.tail.removeFirst();
            if(call.outsideOriginalRoom&&watch.firstOutsideSet==null)watch.firstOutsideSet=frozen;
        }catch(Throwable unavailable){error(scope.call()==null?armed:scope.call().watch);}
        finally{
            try{
                if(scope.previous()==null)currentSet.remove();else currentSet.set(scope.previous());
                if(scope.previousSpot()==null)currentSpot.remove();else currentSpot.set(scope.previousSpot());
            }catch(Throwable ignored){}
        }
    }
    public static SpotScope beginSpot(ServerLevel level,DungeonMobEntity boss,int dx,int dz,List<Vec3> taken){
        Spot previous=null,spot=null;
        try{
            previous=currentSpot.get();currentSpot.remove();
            var call=currentSet.get();
            if(call!=null&&!call.watch.closed&&call.boss==boss&&call.level==level){
                if(call.spots.size()>=MAX_SPOTS)call.watch.uncapturedSpots++;
                else{
                    spot=new Spot(call);call.spots.add(spot);currentSpot.set(spot);
                    spot.row.put("dx",dx);spot.row.put("dz",dz);spot.row.put("prior_chosen_count",taken.size());
                }
            }
        }catch(Throwable unavailable){error(armed);}
        return new SpotScope(previous,spot);
    }
    public static void actualFeet(DungeonMobEntity boss,BlockPos value){
        try{var spot=currentSpot.get();if(spot!=null&&spot.set.boss==boss)spot.row.put("actual_native_feet",block(value));}
        catch(Throwable unavailable){error(armed);}
    }
    public static void actualReachable(ServerLevel level,DungeonMobEntity boss,String branch,BlockPos value){
        try{
            var spot=currentSpot.get();
            if(spot!=null&&spot.set.boss==boss&&spot.set.level==level){
                spot.row.put(branch+"_evaluated",true);spot.row.put(branch+"_return",value==null?"none":block(value));
            }
        }catch(Throwable unavailable){error(armed);}
    }
    public static void endSpot(SpotScope scope,Vec3 result,boolean returnedNormally){
        if(scope==null)return;
        try{
            var spot=scope.spot();if(spot==null||spot.set.watch.closed)return;
            spot.row.put("returned_normally",returnedNormally);
            spot.row.put("actual_return",returnedNormally&&result!=null?position(result):"unavailable");
            if(returnedNormally&&result!=null&&spot.set.roomMin!=null){
                var point=BlockPos.containing(result);var min=spot.set.roomMin;var max=spot.set.roomMax;
                boolean outside=point.getX()<min.get(0)||point.getX()>max.get(0)
                    ||point.getY()<min.get(1)||point.getY()>max.get(1)||point.getZ()<min.get(2)||point.getZ()>max.get(2);
                spot.row.put("outside_original_room_at_set_entry",outside);
                spot.set.roomComparisonObserved=true;spot.set.outsideOriginalRoom|=outside;
            }else spot.row.put("outside_original_room_at_set_entry","unavailable");
        }catch(Throwable unavailable){error(scope.spot()==null?armed:scope.spot().set.watch);}
        finally{try{if(scope.previous()==null)currentSpot.remove();else currentSpot.set(scope.previous());}catch(Throwable ignored){}}
    }
    public static void actualSpawnRecord(ServerLevel level,DungeonMobEntity boss,Object value){
        try{
            var call=currentSet.get();
            if(call!=null&&!call.watch.closed&&call.boss==boss&&call.level==level&&!call.spots.isEmpty())
                call.spots.getLast().row.put("actual_spawn_record_present",value!=null);
        }catch(Throwable unavailable){error(armed);}
    }
    static Attack beforeAttack(Watch watch,LivingEntity actor,LivingEntity boss,long existingNow){
        try{
            if(watch==null||watch.closed||watch.thread!=Thread.currentThread()||watch.fixture==null)return null;
            var f=watch.fixture;
            if(actor!=f.raidBody||boss!=f.boss||!(boss instanceof DungeonMobEntity god)||!original(watch,god,f.dungeon))return null;
            watch.attackCalls++;
            if(watch.attackCalls>MAX_ATTACKS){watch.uncapturedAttacks++;return null;}
            return new Attack(watch,boss,watch.attackCalls,existingNow,frame(watch,boss,false));
        }catch(Throwable unavailable){error(watch);return null;}
    }
    static void afterAttack(Attack attack,boolean returnedNormally,boolean result){
        if(attack==null)return;
        try{
            var watch=attack.watch();if(watch.closed)return;
            var row=new LinkedHashMap<String,Object>();
            row.put("sequence",attack.sequence());row.put("existing_home_tick",attack.existingNow());
            row.put("returned_normally",returnedNormally);row.put("actual_return",returnedNormally?result:"unavailable");
            row.put("same_original_fixture_references_at_entry",true);
            row.put("before",attack.before());row.put("after",frame(watch,attack.boss(),false));
            watch.lastAttack=Map.copyOf(row);
        }catch(Throwable unavailable){error(attack.watch());}
    }
    private static Map<String,Object> frame(Watch watch,LivingEntity boss,boolean identity){
        try{
            var f=watch.fixture;var row=new LinkedHashMap<String,Object>();
            row.put("boss_tick",boss.tickCount);
            row.put("boss_position",position(boss.position()));row.put("boss_delta_movement",position(boss.getDeltaMovement()));
            row.put("boss_health",finite(boss.getHealth()));
            row.put("player_position",position(f.hunter.player.position()));
            row.put("helper_position",f.raidBody==null?"unavailable":position(f.raidBody.position()));
            if(identity){
                row.put("boss_uuid",boss.getUUID().toString());
                row.put("fixture_boss_assigned",f.boss!=null);row.put("same_as_assigned_boss",f.boss==null?"unavailable":f.boss==boss);
                row.put("stage",f.stage);row.put("cached_stage_tick",f.stageTick);
                row.put("player_uuid",f.hunter.player.getUUID().toString());
                row.put("helper_uuid",f.raidBody==null?"unavailable":f.raidBody.getUUID().toString());
            }
            return Map.copyOf(row);
        }catch(Throwable unavailable){error(watch);return Map.of("observation","unavailable");}
    }
    static void finish(Watch watch){
        if(watch==null)return;
        try{
            if(watch.reported)return;watch.reported=true;
            var f=watch.fixture;var rows=new TreeMap<Long,Map<String,Object>>();
            if(watch.firstSet!=null)rows.put((Long)watch.firstSet.get("sequence"),watch.firstSet);
            for(var row:watch.tail)rows.put((Long)row.get("sequence"),row);
            if(watch.firstOutsideSet!=null)rows.put((Long)watch.firstOutsideSet.get("sequence"),watch.firstOutsideSet);
            var report=new LinkedHashMap<String,Object>();
            report.put("schema",1);report.put("status","diagnostic_only");
            report.put("run_id",f.runId.toString());
            report.put("bound_body_same_as_fixture_boss_at_finish",watch.boss==null?"unavailable":watch.boss==f.boss);
            report.put("body_scope","First held body from the original passive spawn observer in the exact fixture dungeon; entry assignment relation is recorded, not accepted as new authority.");
            report.put("arm_scope","After original passive observer registration; any prior placement is unobserved, not inferred absent.");
            report.put("placement_scope","First64 actual original-body spawnSet calls; retain first1, latest1 captured and first selected outside known room. Missing branch fields were not captured/evaluated or observation failed.");
            report.put("attack_scope","Latest completed original fixture melee pair preceding each captured set; maximum401 pairs includes one refused attack. Native AI attacks and intervening motion are not reconstructed.");
            report.put("time_scope","Boss tickCount and existing fixture home/stage tick values are distinct observation points; no clock is advanced or newly queried.");
            report.put("native_set_calls",watch.setCalls);report.put("uncaptured_sets",watch.uncapturedSets);
            report.put("other_original_body_calls",watch.otherOriginalBodies);report.put("uncaptured_spots",watch.uncapturedSpots);
            report.put("fixture_attack_calls",watch.attackCalls);report.put("uncaptured_attacks",watch.uncapturedAttacks);
            report.put("observation_errors",watch.errors);report.put("sets",new ArrayList<>(rows.values()));
            report.put("original_first_unavailable_altar_geometry",f.firstUnavailableAltarGeometry);
            String json=new GsonBuilder().setPrettyPrinting().create().toJson(report);
            if(json.getBytes(StandardCharsets.UTF_8).length>32768||json.lines().anyMatch(line->line.length()>512)){
                LogUtils.getLogger().warn("HG_NPC_ALTAR_PLACEMENT_UNAVAILABLE payload_bound");return;
            }
            LogUtils.getLogger().info("HG_NPC_ALTAR_PLACEMENT {}",json);
        }catch(Throwable unavailable){try{LogUtils.getLogger().warn("HG_NPC_ALTAR_PLACEMENT_UNAVAILABLE observation_failed");}catch(Throwable ignored){}}
        finally{
            try{
                watch.closed=true;if(armed==watch)armed=null;
                var call=currentSet.get();if(call!=null&&call.watch==watch){currentSet.remove();currentSpot.remove();}
                watch.fixture=null;watch.boss=null;watch.lastAttack=null;watch.firstSet=null;watch.firstOutsideSet=null;watch.tail.clear();
            }catch(Throwable ignored){}
        }
    }
    private static void error(Watch watch){try{if(watch!=null)watch.errors++;}catch(Throwable ignored){}}
    private static Object finite(double value){return Double.isFinite(value)?value:"nonfinite";}
    private static List<Object> position(Vec3 value){return List.of(finite(value.x),finite(value.y),finite(value.z));}
    private static List<Integer> block(BlockPos value){return List.of(value.getX(),value.getY(),value.getZ());}
    private NativeSocietyAltarPlacementObservationGameTests(){}
}
