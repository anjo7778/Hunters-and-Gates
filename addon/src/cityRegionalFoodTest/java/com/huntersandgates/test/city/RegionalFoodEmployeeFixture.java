package com.huntersandgates.test.city;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;

/** Read-only observation of the original native household and normal hiring.
 * This helper creates no person, employment, body, position, wage or account. */
public final class RegionalFoodEmployeeFixture {
    private static final int MAX_TICKS=4000,MAX_SAMPLES=202;
    private final ServerLevel level;
    private final InfrastructurePlan.Facility home,store;
    private final Map<UUID,Walk> walks=new LinkedHashMap<>();
    private static final class Walk {
        final UUID person;final long initialGold;final List<Map<String,Object>> samples=new ArrayList<>();
        Villager body;Vec3 previous,first;double travelled,maximumStep;int ticks;boolean arrived;long previousGold,observedWage,wageCycle=-1;
        Walk(UUID person,long gold){this.person=person;initialGold=gold;previousGold=gold;}
    }
    public RegionalFoodEmployeeFixture(ServerLevel level,InfrastructurePlan.Facility home,InfrastructurePlan.Facility store){
        this.level=level;this.home=home;this.store=store;var city=CityLifeService.state(level.getServer());
        require(city!=null&&home.nativeStorefront()&&city.nativeHomeFounded(home.id())
                &&city.households().size()==1&&city.civilians().size()==2&&city.business(store.id())!=null,
                "The receiver must belong to one actual registered original native household");
        for(var person:city.civilians()){
            require(person.home().equals(home.id()),"An unrelated biography cannot substitute for the original household");
            walks.put(person.id(),new Walk(person.id(),person.gold()));
        }
    }
    public void observe(){
        var city=CityLifeService.state(level.getServer());
        require(city!=null&&city.nativeHomeFounded(home.id())&&city.civilians().size()==2&&city.households().size()==1,
                "Original receiver founding membership changed during autonomous hiring");
        for(var walk:walks.values()){
            var person=city.civilian(walk.person);var body=CityLifeService.transitBody(level,walk.person);
            require(person!=null&&person.home().equals(home.id()),"The original native resident disappeared");
            if(body==null){require(walk.body==null,"A loaded original commuter lost its native body before qualification");continue;}
            require(body.isAlive()&&!body.isNoAi()&&!body.isNoGravity()&&!body.noPhysics&&!body.isPassenger()
                    &&level.getEntity(person.id())==body&&person.trip()==null,
                    "The same original resident requires native AI, gravity, collision and a physical local commute");
            var position=body.position();boolean first=walk.body==null;
            if(first){
                require(position.distanceTo(Vec3.atBottomCenterOf(home.entrance()))<=2.5,
                        "Initial original resident publication must occur at its actual native home");
                walk.body=body;walk.first=position;walk.previous=position;
            }
            require(walk.body==body&&++walk.ticks<=MAX_TICKS,"Original commuter identity or existing4000-frame observation bound changed");
            double moved=position.distanceTo(walk.previous);walk.maximumStep=Math.max(walk.maximumStep,moved);
            require(moved<1.5,"A relocated original resident cannot qualify native walking");
            boolean atWork=person.location().equals(store.id())&&person.destination().isEmpty()
                    &&person.routine()==CityLifeState.Routine.WORKING;
            long cycle=CityLifeService.cycle(level.getServer());
            if(atWork&&city.hasFundedWork(person.id(),cycle)&&walk.wageCycle!=cycle){
                require(person.gold()>walk.previousGold,"The actual successful original wage must be observed as a positive resident transfer");
                walk.observedWage+=person.gold()-walk.previousGold;walk.wageCycle=cycle;
            }
            if(person.destination().equals(store.id())||!walk.arrived&&atWork)walk.travelled+=moved;
            if(first||level.getGameTime()%20==0||atWork&&!walk.arrived){
                require(walk.samples.size()<MAX_SAMPLES,"Original native commute observation exceeded its bounded sample count");
                walk.samples.add(Map.of("tick",level.getGameTime(),"position",List.of(position.x,position.y,position.z),
                        "location",person.location(),"destination",person.destination(),"routine",person.routine().name(),
                        "gold",person.gold(),"funded_current_cycle",city.hasFundedWork(person.id(),CityLifeService.cycle(level.getServer()))));
            }
            walk.arrived|=atWork;walk.previous=position;walk.previousGold=person.gold();
        }
    }
    public UUID qualified(){
        var city=CityLifeService.state(level.getServer());
        return walks.values().stream().sorted(Comparator.comparing(w->w.person)).filter(w->w.arrived&&w.travelled>3&&w.observedWage>0
                &&CityLifeService.regionalFreightReceiverAvailable(level,w.person,store.id())).map(w->w.person).findFirst().orElse(null);
    }
    public Map<String,Object> receipt(UUID id){
        var walk=walks.get(id);require(walk!=null&&walk.arrived&&walk.travelled>3,"Original paid commute has not qualified");
        var person=CityLifeService.state(level.getServer()).civilian(id);var result=new LinkedHashMap<String,Object>();
        result.put("schema",1);result.put("person",id);result.put("household",person.household());
        result.put("home",home.id());result.put("workplace",store.id());
        result.put("home_entrance",List.of(home.entrance().getX(),home.entrance().getY(),home.entrance().getZ()));
        result.put("store_entrance",List.of(store.entrance().getX(),store.entrance().getY(),store.entrance().getZ()));
        result.put("observed_until",level.getGameTime());result.put("native_frames",walk.ticks);result.put("travelled",walk.travelled);result.put("maximum_step",walk.maximumStep);
        result.put("observed_wage",walk.observedWage);result.put("wage_cycle",walk.wageCycle);
        result.put("initial_gold",walk.initialGold);result.put("paid_gold",person.gold());result.put("samples",List.copyOf(walk.samples));
        return result;
    }
    private static void require(boolean value,String reason){if(!value)throw new IllegalStateException(reason);}
}
