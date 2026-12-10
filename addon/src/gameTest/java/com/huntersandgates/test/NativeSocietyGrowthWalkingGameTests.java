package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A declared original resident, finite paid completed annex, production
 * native road blocks and saved road receipts supply this journey fixture.
 * After one original-entrance spawn, only normal native navigation moves the
 * body. This does not claim autonomous regional production or a full city. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyGrowthWalkingGameTests {
    private NativeSocietyGrowthWalkingGameTests(){}
    @GameTest(template="empty",batch="huntersgates_growth_native_walking",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void commissionedGrowthLotRequiresItsSavedRoadAndRealOriginalResidentArrival(GameTestHelper h)throws Exception{
        new Walk(h).start();
    }
    private static final class Walk implements AutoCloseable {
        final GameTestHelper h;final NativeSocietyGrowthAdmissionGameTests.Fixture f;final ServerLevel level;
        final InfrastructurePlan.Facility anchor,target;final TransportState transport;final Civilian person;
        final DevelopmentProject project;final Route route;final long money,wallet;final int people;final String roadFingerprint;
        final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();
        TestHunters observer;Villager body;UUID ticketId;Vec3 initial,previous;long started=-1;double walked;boolean closed;
        Walk(GameTestHelper h)throws Exception{
            this.h=h;f=new NativeSocietyGrowthAdmissionGameTests.Fixture(h);level=f.level;
            try{
                anchor=f.plan.facility(f.proposal.anchor()).orElseThrow();target=f.proposal.facility();transport=TransportService.state(level.getServer());
                roadFingerprint=f.road.fingerprint();f.state.density(0);
                // Baseline normal household enrollment supplies the original
                // resident before expansion. The appended lot creates none.
                String residence="f/"+anchor.countryId()+"/"+anchor.cityId()+"/apartment/0";
                h.assertTrue(f.state.registerFacility(residence,"APARTMENT",anchor.countryId(),anchor.cityId(),"Declared original residential fixture"),
                        "Normal baseline household enrollment supplies existing identities and conserves their original public grants");
                for(var citizen:f.state.civilians())field(citizen,"routine",Routine.SHELTERED);
                person=f.state.civilians().stream().filter(c->c.job()!=Job.STUDENT&&c.job()!=Job.RETIRED).findFirst().orElseThrow();
                field(person,"location",anchor.id());field(person,"destination","");
                people=f.state.civilians().size();long before=f.state.totalGold();
                h.assertTrue(InfrastructureServer.reserveLoaded(level,f.proposal).filter(f.proposal::equals).isPresent(),
                        "The original production-built native pavement admits one exact clear unbuilt annex reservation");
                h.assertTrue(!quote().available()&&!f.saved.ready(target.id()),
                        "An unbuilt saved annex never advertises an available passenger entrance");
                project=declarePaidBuilding(h,f,anchor,target);
                h.assertTrue(!quote().available()&&!project.commissioned(),
                        "An actual installed blueprint without its original commissioning owner still has no walking quote");
                commission(f,project,target);
                h.assertTrue(f.state.totalGold()==before&&f.state.civilians().size()==people&&f.saved.ready(target.id()),
                        "Declared finite paid commissioning conserves existing gold and original residents");
                var offered=quote();h.assertTrue(offered.available()&&offered.fare()==0&&offered.legs().size()==1,
                        "The commissioned exact annex has one zero-fare pedestrian link to its original public anchor");
                route=offered.legs().getFirst();
                h.assertTrue(route.mode()==Mode.WALK&&TransportState.growthWalk(route)
                                &&route.roadEdges().getFirst().equals("growth/"+f.proposal.fingerprint())
                                &&GrowthWalking.ready(level,route)&&f.road.access(target.id()).isEmpty()
                                &&f.road.fingerprint().equals(roadFingerprint)&&transport.vehicles().isEmpty(),
                        "The saved proof-bound walking link adds no vehicle access spur, road graph mutation or vehicle owner");
                var restored=TransportCodec.decode(TransportCodec.encode(transport));
                h.assertTrue(restored.route(route.id()).equals(route),"The exact pedestrian path manifest survives the existing transport codec");
                var path=InfrastructureGrowthPlanner.pedestrianPath(level,f.proposal).orElseThrow();
                for(var point:path)for(int x=(point.getX()>>4)-1;x<=(point.getX()>>4)+1;x++)
                    for(int z=(point.getZ()>>4)-1;z<=(point.getZ()>>4)+1;z++)retain(x,z);
                for(var p:f.blocks.keySet())retain(p.getX()>>4,p.getZ()>>4);
                observer=TestHunters.unawakened(h);var entry=anchor.entrance();observer.player.setPos(entry.getX()+4.5,entry.getY(),entry.getZ()+.5);level.addNewPlayer(observer.player);
                money=f.state.totalGold();wallet=person.gold();
            }catch(Exception|Error failure){close();throw failure;}
        }
        private TransportService.Quote quote(){return TransportService.quote(level.getServer(),anchor.id(),target.id(),0,EnumSet.of(Mode.WALK));}
        private void retain(int x,int z){long key=ChunkPos.asLong(x,z);if(!chunks.add(key))return;level.getChunk(x,z);
            if(!level.getForcedChunks().contains(key)){level.setChunkForced(x,z,true);forced.add(key);}}
        void start(){NativeFixtureReadiness.run(h,"commissioned_growth_native_walk",()->NativeFixtureReadiness.ready(level,chunks,anchor.entrance().getY()),600,
                ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);}
        void step()throws Exception{
            if(closed)return;
            if(started<0){begin();return;}
            var current=transport.trip(ticketId);
            h.assertTrue(CityLifeService.transitBody(level,person.id())==body&&body.isAlive()&&!body.isPassenger()
                            &&!body.isNoGravity()&&!body.isNoAi(),
                    "One original living ordinary-AI civilian remains the native owner throughout the whole walking leg");
            double movement=body.position().distanceTo(previous);walked+=movement;previous=body.position();
            h.assertTrue(movement<=1.5,"Every position change belongs to bounded ordinary native walking and collision, never synthetic arrival");
            h.assertTrue(current!=null&&current.actor().equals(new Actor(ActorKind.CIVILIAN,person.id()))&&!current.materialized()
                            &&current.paid()==0&&current.refundable()==0&&transport.vehicles().isEmpty()
                            &&f.state.totalGold()==money&&person.gold()==wallet&&f.state.civilians().size()==people,
                    "The same original zero-fare ticket retains its resident, money and population without another vehicle or custody owner");
            if(current.status()!=Status.ARRIVED){
                h.assertTrue(person.location().equals(anchor.id())&&person.trip().equals(ticketId)&&current.elapsed()<route.duration(),
                        "A saved progress estimate does not claim the appended facility before native arrival");
                return;
            }
            var destination=Vec3.atBottomCenterOf(target.entrance());
            h.assertTrue(body.distanceToSqr(destination)<=16&&walked>=initial.distanceTo(destination)-4.5
                            &&person.location().equals(target.id())&&person.trip()==null&&person.destination().isEmpty()
                            &&GrowthWalking.ready(level,route)&&f.road.fingerprint().equals(roadFingerprint),
                    "Only the original body's actual walking arrival settles the one saved link into the original resident's new location");
            h.assertTrue(!TransportService.completeWalk(level.getServer(),current.actor(),ticketId),"The original native arrival cannot settle twice");
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_GROWTH_WALK route={} elapsedNativeTicks={} walked={} resident={} destination={} fare=0",
                    route.id(),level.getGameTime()-started,walked,person.id(),target.id());
            close();h.succeed();
        }
        private void begin()throws Exception{
            var entry=anchor.entrance();body=EntityType.VILLAGER.create(level);body.setUUID(person.id());body.setPersistenceRequired();body.setCanPickUpLoot(false);
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);body.moveTo(entry.getX()+.5,entry.getY(),entry.getZ()+.5,0,0);
            h.assertTrue(level.addFreshEntity(body),"One existing resident publishes its original native body at the actual original public entrance");
            var booking=TransportService.requestTrip(level.getServer(),person.id(),ActorKind.CIVILIAN,anchor.id(),target.id(),Purpose.COMMUTE,0);
            h.assertTrue(booking.ok(),"The original transport service books the real commissioned walking leg");ticketId=booking.tripId();
            field(person,"trip",ticketId);field(person,"destination",target.id());field(person,"position",new Position(entry.getX(),entry.getY(),entry.getZ()));
            body.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,ticketId);f.state.density(2);
            var current=transport.trip(ticketId);h.assertTrue(current.routes().equals(List.of(route.id()))&&current.elapsed()==0,
                    "The original ticket stores exactly the quoted native pedestrian manifest");
            var detached=TransportCodec.decode(TransportCodec.encode(transport));
            detached.advanceOffscreen(ticketId,current.lastCycle()+100_000);
            h.assertTrue(!detached.trip(ticketId).terminal()&&detached.trip(ticketId).elapsed()==0&&transport.trip(ticketId).equals(current),
                    "Even distant elapsed-time projection cannot finish this walking link; the actual saved clock and ticket remain untouched");
            var pavement=f.proposal.frontage().below();var original=level.getBlockState(pavement);level.setBlock(pavement,Blocks.AIR.defaultBlockState(),18);
            try{
                h.assertTrue(!GrowthWalking.ready(level,route)&&GrowthWalking.waypoint(level,body,current).equals(body.position())
                                &&transport.trip(ticketId).elapsed()==0&&!TransportService.completeWalk(level.getServer(),current.actor(),ticketId),
                        "A physically destroyed recorded road cell holds the same ticket and native body without alternative-path or elapsed credit");
            }finally{level.setBlock(pavement,original,18);}
            var changedRefs=new ArrayList<>(route.roadEdges());changedRefs.set(0,"growth/"+(f.proposal.fingerprint().equals("0".repeat(64))?"1":"0").repeat(64));
            var changed=new Route(route.id(),route.origin(),route.destination(),route.mode(),route.country(),route.distance(),route.fare(),route.duration(),route.interval(),route.status(),route.verification(),changedRefs);
            transport.register(changed);
            try{
                h.assertTrue(!GrowthWalking.ready(level,changed)&&GrowthWalking.waypoint(level,body,current).equals(body.position())
                                &&transport.trip(ticketId).elapsed()==0&&!TransportService.completeWalk(level.getServer(),current.actor(),ticketId),
                        "A changed saved reservation manifest cannot borrow another lot's native path or manufacture arrival");
            }finally{transport.register(route);}
            h.assertTrue(GrowthWalking.ready(level,route)&&body.blockPosition().equals(entry),"Only restoring the exact original world and manifest reopens walking at its unchanged origin");
            initial=body.position();previous=initial;started=level.getGameTime();
            // From here onward the fixture never moves, teleports, recreates,
            // or pushes the body and never changes a route or native clock.
        }
        private String diagnostics(){var ticket=ticketId==null?null:transport.trip(ticketId);var path=body==null?null:body.getNavigation().getPath();
            return "tick="+level.getGameTime()+",started="+started+",body="+(body==null?"absent":body.position())+",walked="+walked
                    +",ticket="+(ticket==null?"none":ticket.status()+"/"+ticket.elapsed())+",ready="+GrowthWalking.ready(level,route)
                    +",path="+(path==null?"none":path.getTarget()+"/"+path.canReach()+"/"+path.getNextNodeIndex()+"/"+path.getNodeCount());}
        @Override public void close(){if(closed)return;closed=true;if(body!=null)body.discard();if(observer!=null)observer.close();f.close();
            for(long key:forced){var pos=new ChunkPos(key);level.setChunkForced(pos.x,pos.z,false);}}
    }
    @SuppressWarnings("unchecked") private static DevelopmentProject declarePaidBuilding(GameTestHelper h,NativeSocietyGrowthAdmissionGameTests.Fixture f,
                                                                                          InfrastructurePlan.Facility source,InfrastructurePlan.Facility target)throws Exception{
        var steps=DevelopmentBlueprint.steps(target);var constructor=DevelopmentProject.class.getDeclaredConstructor(String.class,String.class,String.class,long.class,long.class,int.class,UUID.class,String.class);constructor.setAccessible(true);
        var project=constructor.newInstance(target.id(),source.id(),source.id(),128L,0L,steps.size(),null,f.proposal.fingerprint());
        var add=CityLifeState.class.getDeclaredMethod("addDevelopment",DevelopmentProject.class);add.setAccessible(true);
        var funds=(Map<Integer,Long>)read(f.state,"publicFunds");long money=f.state.totalGold();
        h.assertTrue(f.state.publicBalance(source.countryId())>=project.escrow()+100&&(Boolean)add.invoke(f.state,project),
                "The explicit finite building component uses the exact reserved project and existing public commitment");
        funds.put(source.countryId(),f.state.publicBalance(source.countryId())-project.escrow());
        var stock=(BarrelBlockEntity)f.level.getBlockEntity(MunicipalRepairSupply.locker(source));h.assertTrue(stock!=null&&stock.isEmpty(),"The original native source locker begins without hidden building inputs");
        var inputs=new LinkedHashMap<Item,Integer>();for(var step:steps)inputs.merge(step.item(),1,Integer::sum);
        int slot=0;for(var entry:inputs.entrySet())for(int left=entry.getValue();left>0;){int n=Math.min(left,entry.getKey().getDefaultMaxStackSize());
            h.assertTrue(slot<stock.getContainerSize(),"All finite declared finished building inputs fit the actual original source");stock.setItem(slot++,new ItemStack(entry.getKey(),n));left-=n;}
        var company=f.state.business(source.id());
        for(int index=0;index<steps.size();index++){
            var step=steps.get(index);boolean removed=false;
            for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(step.item())){removed=stock.removeItem(i,1).getCount()==1;break;}
            h.assertTrue(removed&&InfrastructureGeneration.placeDevelopmentStep(f.level,target,step),"Every declared original foundation, furnishing and wall cell consumes its finite native material");
            field(project,"cursor",index+1);field(project,"escrow",project.escrow()-1);field(company,"cash",company.cash()+1);
        }
        stock.setChanged();h.assertTrue(stock.isEmpty()&&f.state.totalGold()==money
                        &&InfrastructureGeneration.developmentClear(f.level,target,steps,steps.size()),
                "The complete declared paid blueprint and unchanged original gold are physically observed before commissioning");
        return project;
    }
    @SuppressWarnings("unchecked") private static void commission(NativeSocietyGrowthAdmissionGameTests.Fixture f,DevelopmentProject project,
                                                                   InfrastructurePlan.Facility target)throws Exception{
        var funds=(Map<Integer,Long>)read(f.state,"publicFunds");funds.put(target.countryId(),f.state.publicBalance(target.countryId())+project.escrow());field(project,"escrow",0L);
        if(!f.state.registerFacility(target.id(),target.kind().name(),target.countryId(),target.cityId(),target.address()))throw new IllegalStateException("Fixture commissioning did not enroll the exact annex");
        ((Map<?,?>)read(f.state.business(target.id()),"stock")).clear();field(project,"commissioned",true);f.saved.markDevelopmentComplete(target.id());
    }
    private static Object read(Object target,String name)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(target);}
    private static void field(Object target,String name,Object value)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
}
