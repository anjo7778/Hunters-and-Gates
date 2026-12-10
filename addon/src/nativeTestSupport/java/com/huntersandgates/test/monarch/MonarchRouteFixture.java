package com.huntersandgates.test.monarch;

import com.huntersandgates.monarch.MonarchRouteState;
import com.huntersandgates.monarch.VoidRoutes;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.society.NativeMonarchState.Waypoint;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;

/** Observe a paid endpoint placement and restore only this fixture's prior owned routes. */
public final class MonarchRouteFixture {
    public interface Store extends AutoCloseable {
        List<Waypoint> points();
        @Override void close();
    }
    private MonarchRouteFixture() {}
    public static Scope prepare(LivingEntity actor,String abilityId){
        if(!abilityId.equals("monarch_void_route"))return new Scope(actor,null);
        if(actor.getServer()==null||!actor.getServer().isSameThread())throw new AssertionError("Owned route fixture requires its native server thread");
        Store store;
        if(actor instanceof ServerPlayer player){
            boolean present=player.hasData(PowerProfiles.MONARCH_ROUTES);
            var original=present?player.getData(PowerProfiles.MONARCH_ROUTES).copy():null;
            var before=present?MonarchRouteState.decode(original):MonarchRouteState.empty(player.getUUID());
            if(!before.owner().equals(player.getUUID()))throw new AssertionError("The fixture cannot adopt another player's routes");
            int available=-1;
            for(int i=0;i<4;i++){final int slot=i;if(before.waypoints().stream().noneMatch(p->p.slot()==slot)){available=i;break;}}
            if(available<0)throw new AssertionError("The controlled route placement requires a genuinely empty owned slot");
            if(available!=before.selected()&&!VoidRoutes.select(player,available))throw new AssertionError("The original owned-route selection must accept an empty slot");
            store=new Store(){
                @Override public List<Waypoint> points(){
                    if(!player.hasData(PowerProfiles.MONARCH_ROUTES))return List.of();
                    var state=MonarchRouteState.decode(player.getData(PowerProfiles.MONARCH_ROUTES));
                    if(!state.owner().equals(player.getUUID()))throw new AssertionError("Paid route changed its canonical native owner");
                    return state.waypoints();
                }
                @Override public void close(){
                    if(present)player.setData(PowerProfiles.MONARCH_ROUTES,original.copy());else player.removeData(PowerProfiles.MONARCH_ROUTES);
                }
            };
        }else if(actor instanceof HunterEntity hunter){
            try{store=(Store)Class.forName("com.huntersandgates.test.monarch.NativeSocietyMonarchRouteFixture")
                    .getMethod("preserve",HunterEntity.class).invoke(null,hunter);}
            catch(ReflectiveOperationException failure){throw new AssertionError("Cannot observe the actual saved NPC route owner",failure);}
        }else throw new AssertionError("Unsupported original route owner");
        return new Scope(actor,store);
    }
    public static final class Scope implements AutoCloseable {
        private final LivingEntity actor;private final Store store;private Vec3 position;private String dimension;
        private long tick;private int count;private boolean verified,closed;
        private Scope(LivingEntity actor,Store store){this.actor=actor;this.store=store;}
        public boolean active(){return store!=null;}
        public void beforeCast(){
            if(store==null)return;
            position=actor.position();dimension=actor.level().dimension().location().toString();tick=actor.level().getGameTime();count=store.points().size();
        }
        public void verifyPlaced(){
            if(store==null)return;
            if(closed||position==null)throw new AssertionError("Paid route observation must follow its actual cast preparation");
            var points=store.points();
            if(points.size()!=count+1||points.stream().noneMatch(point->point.dimension().equals(dimension)
                    &&new Vec3(point.x(),point.y(),point.z()).distanceToSqr(position)<.01
                    &&point.recordedTick()>=tick&&point.recordedTick()<=actor.level().getGameTime()))
                throw new AssertionError("The paid Void cast must record exactly one actual owned endpoint at its original position");
            verified=true;
        }
        public Map<String,Object> evidence(){
            if(store==null)return Map.of();
            if(!verified)throw new AssertionError("Owned route evidence requires its real paid placement");
            return Map.of("scope","paid_owned_endpoint_placement","travel_playthrough",false,
                    "recorded_current_position",true,"new_owned_endpoints",1,"prior_owned_routes_restored_on_close",true);
        }
        @Override public void close(){if(!closed){closed=true;if(store!=null)store.close();}}
    }
}
