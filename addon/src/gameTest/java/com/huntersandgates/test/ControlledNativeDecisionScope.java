package com.huntersandgates.test;

import com.huntersandgates.monarch.MonarchSoloTrials;
import java.util.IdentityHashMap;
import java.util.Map;
import net.solocraft.entity.HunterEntity;

/** Controlled asynchronous effect tests only. Paid effects keep their real
 * entity ticks and resource owner; unrelated AI choices are isolated. Personal
 * campaigns can never enter this scope and retain their complete native AI. */
public final class ControlledNativeDecisionScope {
    private static final Map<HunterEntity,Integer> HELD=new IdentityHashMap<>();
    private ControlledNativeDecisionScope(){}
    public static Runnable hold(HunterEntity actor){
        if(actor.getServer()==null||!actor.getServer().isSameThread()||MonarchSoloTrials.active(actor))
            throw new IllegalStateException("Only an original controlled effect fixture may isolate decisions");
        HELD.merge(actor,1,Integer::sum);
        boolean[] closed={false};
        return ()->{if(closed[0])return;closed[0]=true;
            HELD.computeIfPresent(actor,(key,count)->count==1?null:count-1);};
    }
    public static boolean held(HunterEntity actor){
        return HELD.containsKey(actor)&&!MonarchSoloTrials.active(actor);
    }
}
