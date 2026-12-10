package com.huntersandgates.test;

import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState.*;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native authority component using the existing finite paid-house fixture.
 * Logical arrival is a declared input. The unchanged full-house journey owns
 * actual transport, walking, all-member arrival and occupancy qualification. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyHousingEntryGameTests {
    private NativeSocietyHousingEntryGameTests() {}

    @GameTest(template="empty",batch="huntersgates_housing_final_entry_authority",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+101)
    public static void pendingHouseholdEntryRespectsOriginalNativeNavigationAuthority(GameTestHelper h)throws Exception{
        new Probe(h).start();
    }

    private static final class Probe implements AutoCloseable {
        final GameTestHelper h;
        final NativeSocietyHousingConstructionGameTests.Fixture f;
        final Civilian person;
        final Household family;
        final Method physical;
        final Set<Long> chunks=new LinkedHashSet<>(),forced=new LinkedHashSet<>();
        final long started=System.nanoTime();
        TestHunters observer;
        Villager body;
        boolean closed;

        Probe(GameTestHelper h)throws Exception{
            this.h=h;f=new NativeSocietyHousingConstructionGameTests.Fixture(h,true);
            try{
                CityDevelopment.advance(f.level,f.state,4);
                h.assertTrue(f.project.commissioned()&&f.state.housing().purchased()&&!f.state.housing().occupied(),
                        "Existing paid native geometry settles its real deed before final-entry controls");
                family=f.state.households().stream().filter(x->x.id().equals(f.state.housing().household())).findFirst().orElseThrow();
                person=f.state.civilian(family.members().getLast());
                physical=CityHousingDemand.class.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,Civilian.class,Villager.class);
                physical.setAccessible(true);
                var center=new ChunkPos(f.target.entrance());
                for(int x=center.x-1;x<=center.x+1;x++)for(int z=center.z-1;z<=center.z+1;z++){
                    long key=ChunkPos.asLong(x,z);chunks.add(key);
                    if(!f.level.getForcedChunks().contains(key)){forced.add(key);f.level.setChunkForced(x,z,true);}
                }
                observer=TestHunters.observerInLevel(f.level,f.target.entrance().relative(f.target.facing().getClockWise(),12));
            }catch(Exception|Error failure){close();throw failure;}
        }
        void start(){
            NativeFixtureReadiness.run(h,"pending_household_final_entry_authority",
                    ()->NativeFixtureReadiness.ready(f.level,chunks,f.target.groundY()+1),100,
                    ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,
                    ()->NativeFixtureReadiness.describe(f.level,chunks,f.target.groundY()+1,started));
        }
        void step()throws Exception{
            if(body==null){
                body=EntityType.VILLAGER.create(f.level);h.assertTrue(body!=null,"Original resident has a native body");
                body.setUUID(person.id());body.setPersistenceRequired();
                var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);safe.setAccessible(true);
                h.assertTrue((boolean)safe.invoke(null,f.level,f.target.entrance(),body),"Original forecourt is loaded and supports the one declared publication");
                body.setPos(Vec3.atBottomCenterOf(f.target.entrance()));
                h.assertTrue(f.level.addFreshEntity(body),"Publish this exact resident once before native ground readiness");return;
            }
            if(!body.onGround())return;
            h.assertTrue(f.level.getEntity(person.id())==body&&!body.isNoAi()&&!body.isNoGravity()
                    &&!f.target.usableBounds().contains(body.position()),"Native ground ticks retain the original body outside the interior");
            h.assertTrue(person.trip()==null&&TransportService.state(f.level.getServer()).trips().stream()
                    .noneMatch(t->!t.terminal()&&t.actor().equals(new Actor(ActorKind.CIVILIAN,person.id()))),
                    "Declared logical arrival cannot erase an existing native journey");
            field(person,"routine",Routine.HOME);field(person,"location",f.target.id());field(person,"destination","");
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            var retreat=f.target.entrance().relative(f.target.facing().getCounterClockWise(),4);
            var oldPath=body.getNavigation().createPath(retreat,0);
            h.assertTrue(oldPath!=null&&oldPath.canReach()&&oldPath.getEndNode()!=null&&oldPath.getEndNode().asBlockPos().equals(retreat)
                    &&body.getNavigation().moveTo(oldPath,.65)&&!body.getNavigation().isDone(),
                    "The original native pathfinder installs a real unfinished forecourt path before authority is exercised");
            var demand=f.state.housing();var target=f.state.property(f.target.id());var origin=f.state.property(family.home());
            field(demand,"purchased",false);denied("unpaid deed",f.state,person,body);field(demand,"purchased",true);
            field(f.state,"housing",null);denied("removed original demand",f.state,person,body);field(f.state,"housing",demand);
            field(origin,"version",origin.version()+1);denied("changed original household permission",f.state,person,body);field(origin,"version",origin.version()-1);
            @SuppressWarnings("unchecked") var guests=(Set<UUID>)read(target,"guests");
            guests.remove(person.id());denied("withheld target guest permission",f.state,person,body);guests.add(person.id());
            var stale=CityLifeCodec.decode(CityLifeCodec.encode(f.state));denied("same-UUID replacement state",stale,stale.civilian(person.id()),body);
            var foreign=EntityType.VILLAGER.create(f.level);h.assertTrue(foreign!=null,"Foreign body control exists");foreign.setUUID(person.id());
            denied("unregistered same-UUID body",f.state,person,foreign);foreign.discard();
            field(person,"health",15);denied("injured original resident",f.state,person,body);field(person,"health",20);
            field(person,"routine",Routine.RESPONDING);denied("emergency routine",f.state,person,body);field(person,"routine",Routine.HOME);
            activeTrip();retainedCargo();
            var before=body.position();var home=body.getBrain().getMemory(MemoryModuleType.HOME);
            h.assertTrue(invoke(f.state,person,body),"Purchased intact original household owns its remaining physical entry");
            var entry=body.getNavigation().getPath();
            h.assertTrue(entry!=null&&entry!=oldPath&&entry.canReach()&&entry.getEndNode()!=null
                    &&f.target.usableBounds().contains(Vec3.atBottomCenterOf(entry.getTarget()))
                    &&f.target.usableBounds().contains(Vec3.atBottomCenterOf(entry.getEndNode().asBlockPos()))
                    &&body.position().equals(before)&&body.getBrain().getMemory(MemoryModuleType.HOME).equals(home)
                    &&!body.isNoAi()&&!body.isNoGravity()&&!f.state.housing().occupied()
                    &&person.home().equals(family.home())&&f.state.property(family.home()).guests().containsAll(family.members()),
                    "Admission selects a native interior path without teleport, brain-home rewrite, early occupancy or old-home permission changes");
            close();h.succeed();
        }
        void activeTrip()throws Exception{
            var transport=TransportService.state(f.level.getServer());long cycle=TransportService.clock(f.level.getServer());
            var actor=new Actor(ActorKind.CIVILIAN,person.id());
            var route=new Route("fixture/housing_entry",family.home(),f.target.id(),Mode.WALK,0,65,0,17,1,
                    ServiceStatus.READY,"declared entry component",List.of());transport.register(route);
            var trip=transport.book(UUID.randomUUID(),actor,Purpose.COMMUTE,List.of(route),cycle,"");
            field(person,"trip",trip.id());denied("active original transport ticket",f.state,person,body);
            h.assertTrue(transport.trip(trip.id())==trip&&!trip.terminal(),"Rejected entry cannot settle or replace the native ticket");
            h.assertTrue(transport.cancel(actor,trip.id(),cycle),"The component closes only its own zero-fare control ticket");field(person,"trip",null);
        }
        void retainedCargo()throws Exception{
            var point=f.shop.entrance().relative(f.shop.facing().getOpposite(),4).below();
            h.assertTrue(f.level.getBlockState(point).is(net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ),
                    "Recorded prior work belongs to the actual distinct original shop floor");
            var constructor=RepairJob.class.getDeclaredConstructor(UUID.class,String.class,List.class,long.class);constructor.setAccessible(true);
            var job=(RepairJob)constructor.newInstance(UUID.randomUUID(),f.shop.id(),
                    List.of(new RepairBlock(new Position(point.getX(),point.getY(),point.getZ()),"minecraft:smooth_quartz",Map.of())),CityLifeService.cycle(f.level.getServer()));
            h.assertTrue(f.stock.isEmpty(),"Retained-cargo negative control starts with empty native supplier storage");
            var baseline=f.stock.saveWithoutMetadata(f.level.registryAccess());
            @SuppressWarnings("unchecked") var repairs=(Map<UUID,RepairJob>)read(f.state,"repairs");
            try{
                f.stock.setItem(0,new ItemStack(Items.SMOOTH_QUARTZ));var original=f.stock.removeItem(0,1);f.stock.setChanged();
                field(job,"repairCargo",new RepairCargo(f.source.id(),person.id(),"minecraft:smooth_quartz",0));repairs.put(job.id(),job);
                h.assertTrue(original.getCount()==1&&job.repairWorker()==null&&job.repairCargo()!=null&&f.stock.isEmpty(),
                        "One declared native input remains carried after its old staffing assignment was released");
                var decoded=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
                h.assertTrue(decoded.repairs().stream().anyMatch(saved->saved.id().equals(job.id())&&saved.repairCargo().equals(job.repairCargo())),
                        "Retained repair custody is accepted by the original strict saved-owner codec");
                denied("retained original repair cargo without assignment",f.state,person,body);
                h.assertTrue(job.repairCargo()!=null&&f.stock.isEmpty(),"Rejected housing movement preserves sole original repair custody");
            }finally{
                repairs.remove(job.id(),job);f.stock.loadWithComponents(baseline,f.level.registryAccess());f.stock.setChanged();
                h.assertTrue(f.stock.saveWithoutMetadata(f.level.registryAccess()).equals(baseline),"Control cleanup restores the exact original supplier barrel");
            }
        }
        void denied(String label,CityLifeState state,Civilian person,Villager candidate)throws Exception{
            var path=body.getNavigation().getPath();int index=path.getNextNodeIndex();var position=body.position();
            var home=body.getBrain().getMemory(MemoryModuleType.HOME);String before=CityLifeCodec.encode(f.state);
            h.assertTrue(!invoke(state,person,candidate)&&body.getNavigation().getPath()==path&&path.getNextNodeIndex()==index
                    &&body.position().equals(position)&&body.getBrain().getMemory(MemoryModuleType.HOME).equals(home)
                    &&CityLifeCodec.encode(f.state).equals(before),label+" must leave the exact original native path, body, memory and saved owners untouched");
        }
        boolean invoke(CityLifeState state,Civilian person,Villager candidate)throws Exception{return (boolean)physical.invoke(null,f.level,state,person,candidate);}
        @Override public void close(){
            if(closed)return;closed=true;
            try{if(body!=null)body.discard();if(observer!=null)observer.close();f.close();}
            finally{for(long key:forced)f.level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);}
        }
    }
    private static Object read(Object target,String name)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(target);}
    private static void field(Object target,String name,Object value)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
}
