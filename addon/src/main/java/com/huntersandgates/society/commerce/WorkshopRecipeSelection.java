package com.huntersandgates.society.commerce;

import java.util.*;
import com.huntersandgates.equipment.NativeStationWorkPlan;

/** Bounded stock-only candidate ordering; real native admission still owns authority. */
final class WorkshopRecipeSelection {
    static List<NativeStationWorkPlan.Stage> affordableStages(Map<String,Integer> counts,String mode){
        var result=new ArrayList<NativeStationWorkPlan.Stage>();
        for(var stage:NativeStationWorkPlan.stages()){
            var needs=new HashMap<String,Integer>();
            for(var input:stage.inputs())needs.merge(input,1,Integer::sum);
            if(stage.pattern()!=null)needs.merge(stage.pattern(),1,Integer::sum);
            if(needs.entrySet().stream().allMatch(e->counts.getOrDefault(e.getKey(),0)>=e.getValue()))result.add(stage);
        }
        // Prefer a currently configured station, then finished products
        // over new precursor work, using the stable reviewed recipe ID.
        result.sort(Comparator.comparing((NativeStationWorkPlan.Stage s)->!s.mode().equals(mode))
            .thenComparing(s->s.recipe().contains("/shaping/")||s.recipe().contains("/preparation/"))
            .thenComparing(NativeStationWorkPlan.Stage::recipe));
        return List.copyOf(result);
    }
    private WorkshopRecipeSelection(){}
}
