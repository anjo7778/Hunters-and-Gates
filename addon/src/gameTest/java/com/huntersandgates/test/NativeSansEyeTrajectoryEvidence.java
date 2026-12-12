package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.RangedThreatTrajectory;
import java.util.*;

/** Test-only scalar projection of the exact observed ordinary arrow. Never
 * serialize opaque records, Optional internals, sources, bodies or worlds. */
final class NativeSansEyeTrajectoryEvidence {
    private NativeSansEyeTrajectoryEvidence(){}
    static List<Map<String,Object>> project(UUID original,List<RangedThreatTrajectory> trajectories){
        if(original==null||trajectories==null||trajectories.size()>32)throw new IllegalArgumentException("Bounded original arrow snapshot required");
        var selected=trajectories.stream().filter(t->t.originalSource().equals(original)).toList();
        if(selected.size()!=1)throw new IllegalArgumentException("Exactly one actual original arrow trajectory required");
        var trajectory=selected.getFirst();
        if(trajectory.segments().isEmpty()||trajectory.segments().size()>4)throw new IllegalArgumentException("Original bounded arrow forecast required");
        var segments=new ArrayList<Map<String,Object>>();
        for(var segment:trajectory.segments()){
            if(segment.nativeVolume().isPresent())throw new IllegalArgumentException("Ordinary launched arrow must have its actual segment geometry, not an invented melee volume");
            segments.add(Map.of("afterTicks",segment.afterTicks(),"from",segment.from(),"to",segment.to(),"width",segment.width(),"nativeVolumePresent",false));
        }
        return List.of(Map.of("originalSource",original,"segments",List.copyOf(segments)));
    }
}
