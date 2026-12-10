package com.huntersandgates.test.monarch;

import com.huntersandgates.society.NativeSocietyMonarchAccess;
import com.huntersandgates.society.NativeMonarchState.Waypoint;
import java.util.List;
import net.solocraft.entity.HunterEntity;

/** Optional native route view; every cleanup uses the actual saved owner's compare-and-set. */
public final class NativeSocietyMonarchRouteFixture {
    private NativeSocietyMonarchRouteFixture() {}
    public static MonarchRouteFixture.Store preserve(HunterEntity hunter){
        var original=NativeSocietyMonarchAccess.voidRoutes(hunter).orElseThrow();
        return new MonarchRouteFixture.Store(){
            @Override public List<Waypoint> points(){return NativeSocietyMonarchAccess.voidRoutes(hunter).orElseThrow().waypoints();}
            @Override public void close(){
                var current=NativeSocietyMonarchAccess.voidRoutes(hunter).orElseThrow();
                if(!NativeSocietyMonarchAccess.updateVoidRoutes(hunter,current,original.waypoints())||!points().equals(original.waypoints()))
                    throw new AssertionError("Only the disposable case's prior owned NPC routes must be restored");
            }
        };
    }
}
