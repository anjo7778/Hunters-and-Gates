package com.huntersandgates.test.city;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;

/** Read-only failure diagnosis. Never navigation, arrival or workforce credit.
 * Caller caps two original people at128observations each, every100ticks.
 * No chunk requests, body/brain writes, larger path search or native retries. */
final class NativeWorkforcePathTrace {
    private NativeWorkforcePathTrace(){}
    private static List<Integer> point(BlockPos p){return List.of(p.getX(),p.getY(),p.getZ());}
    static Map<String,Object> observe(Villager body,BlockPos goal){
        var level=body.level();var row=new LinkedHashMap<String,Object>();
        row.put("scope","READ_ONLY_NATIVE_NAVIGATION_DIAGNOSIS_NO_ACCEPTANCE");
        row.put("entity",body.getUUID().toString());row.put("tick",level.getGameTime());
        row.put("day_time",level.getDayTime());row.put("goal",point(goal));
        row.put("position",List.of(body.getX(),body.getY(),body.getZ()));
        row.put("on_ground",body.onGround());row.put("no_ai",body.isNoAi());
        row.put("passenger",body.isPassenger());row.put("in_water",body.isInWater());
        row.put("horizontal_collision",body.horizontalCollision);row.put("vertical_collision",body.verticalCollision);
        var brain=body.getBrain();var path=body.getNavigation().getPath();
        row.put("navigation_done",body.getNavigation().isDone());
        row.put("brain_path_is_navigation_path",path!=null&&brain.getMemory(MemoryModuleType.PATH).orElse(null)==path);
        row.put("cant_reach_since",brain.getMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).orElse(-1L));
        row.put("walk_target",brain.getMemory(MemoryModuleType.WALK_TARGET).map(w->Map.of("position",point(w.getTarget().currentBlockPosition()),
                "speed",w.getSpeedModifier(),"close_enough",w.getCloseEnoughDist())).orElse(Map.of()));
        var details=new LinkedHashMap<String,Object>();
        if(path!=null){
            details.put("target",point(path.getTarget()));details.put("can_reach",path.canReach());
            details.put("done",path.isDone());details.put("node_count",path.getNodeCount());details.put("next_index",path.getNextNodeIndex());
            var nodes=new ArrayList<List<Integer>>();int first=Math.max(0,path.getNextNodeIndex()-1);
            for(int n=first;n<path.getNodeCount()&&nodes.size()<8;n++)nodes.add(point(path.getNode(n).asBlockPos()));
            details.put("nodes",nodes);
        }
        row.put("path",details);
        var cells=new ArrayList<Map<String,Object>>();
        for(int y=-1;y<=2;y++){
            var at=body.blockPosition().above(y);boolean loaded=level.hasChunkAt(at);
            cells.add(Map.of("position",point(at),"loaded",loaded,"block",loaded?level.getBlockState(at).toString():"UNLOADED"));
        }
        row.put("body_column",cells);return row;
    }
}
