package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeState;
import java.util.*;

/** Bounded, read-only original mutation call sites for one authored fixture.
 * Never writes an account, baseline, clock, native actor or acceptance flag. */
public final class CityExternalFlowObservation {
    private static final Map<CityLifeState,Watch> WATCHES=new WeakHashMap<>();
    private static final class Watch {
        long in,out;final List<Map<String,Object>> changes=new ArrayList<>();
        Watch(CityLifeState state){in=state.externalInflow();out=state.externalOutflow();}
    }
    private CityExternalFlowObservation(){}
    public static void begin(CityLifeState state){WATCHES.put(state,new Watch(state));}
    public static void changed(CityLifeState state){
        var watch=WATCHES.get(state);if(watch==null)return;
        long in=state.externalInflow(),out=state.externalOutflow();
        if(in==watch.in&&out==watch.out)return;
        if(watch.changes.size()<8)watch.changes.add(Map.of("before_inflow",watch.in,"after_inflow",in,
                "before_outflow",watch.out,"after_outflow",out,"call_site",
                StackWalker.getInstance().walk(frames->frames.limit(16).map(Object::toString).toList())));
        watch.in=in;watch.out=out;
    }
    public static List<Map<String,Object>> snapshot(CityLifeState state){
        var watch=WATCHES.get(state);return watch==null?List.of():List.copyOf(watch.changes);
    }
    public static void end(CityLifeState state){WATCHES.remove(state);}
}
