package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;

/** Declared finite paid road-arrival checkpoint at an actual original stop.
 * This component measures native dismount, ticket transfer and save behavior;
 * it makes no claim about the preceding vehicle journey or construction. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyGrowthTransferGameTests {
    private NativeSocietyGrowthTransferGameTests(){}
    @GameTest(template="empty",batch="huntersgates_growth_native_transfer",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+101)
    public static void nativeRoadDismountRetainsTheOriginalBodyBeforeItsSavedGrowthWalkingLeg(GameTestHelper h)throws Exception{
        new Transfer(h).start();
    }
    @GameTest(template="empty",batch="huntersgates_growth_native_hunter_transfer",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+101)
    public static void nativeHunterRoadTransferKeepsItsOriginalProfileJourneyBodyAndCarriedItems(GameTestHelper h)throws Exception{
        new HunterTransfer(h).start();
    }

    private static final class ObservedVillager extends Villager {
        Vec3 nativeExit;int dismounts;
        ObservedVillager(ServerLevel level){super(EntityType.VILLAGER,level);}
        @Override public void stopRiding(){Entity previous=getVehicle();super.stopRiding();
            if(previous!=null&&getVehicle()!=previous){nativeExit=position();dismounts++;}}
    }
    private static class Transfer implements AutoCloseable {
        final GameTestHelper h;final NativeSocietyGrowthAdmissionGameTests.Fixture f;final ServerLevel level;
        final InfrastructurePlan.Facility anchor,target,origin;final TransportState transport;final Civilian person;final Route walk;
        final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();
        final Consumer<EntityMountEvent> listener=this::mount;
        TestHunters observer;ObservedVillager body;AutomobileEntity auto;Vehicle registration;Trip original;
        boolean deny=true,listening,closed,reentered;int cancelled;

        Transfer(GameTestHelper h)throws Exception{
            this.h=h;f=new NativeSocietyGrowthAdmissionGameTests.Fixture(h);level=f.level;
            try{
                anchor=f.plan.facility(f.proposal.anchor()).orElseThrow();target=f.proposal.facility();
                origin=f.plan.facilities().stream().filter(p->p.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
                transport=TransportService.state(level.getServer());f.state.density(0);
                h.assertTrue(f.state.registerFacility(origin.id(),origin.kind().name(),origin.countryId(),origin.cityId(),origin.address())
                                &&f.state.registerFacility("f/"+anchor.countryId()+"/"+anchor.cityId()+"/apartment/0","APARTMENT",anchor.countryId(),anchor.cityId(),"Original resident fixture"),
                        "The declared original population and departure record precede the new lot; growth creates no residents");
                for(var resident:f.state.civilians())field(resident,"routine",Routine.SHELTERED);
                person=f.state.civilians().stream().filter(p->p.job()!=Job.STUDENT&&p.job()!=Job.RETIRED&&p.gold()>=2).findFirst().orElseThrow();
                field(person,"location",origin.id());field(person,"position",new Position(origin.entrance().getX(),origin.entrance().getY(),origin.entrance().getZ()));
                h.assertTrue(InfrastructureServer.reserveLoaded(level,f.proposal).isPresent(),"Actual original native road and empty supported land admit the exact annex");
                var paid=NativeSocietyGrowthWalkingGameTests.class.getDeclaredMethod("declarePaidBuilding",GameTestHelper.class,NativeSocietyGrowthAdmissionGameTests.Fixture.class,
                        InfrastructurePlan.Facility.class,InfrastructurePlan.Facility.class);paid.setAccessible(true);
                var project=(DevelopmentProject)paid.invoke(null,h,f,anchor,target);
                var commission=NativeSocietyGrowthWalkingGameTests.class.getDeclaredMethod("commission",NativeSocietyGrowthAdmissionGameTests.Fixture.class,DevelopmentProject.class,InfrastructurePlan.Facility.class);
                commission.setAccessible(true);commission.invoke(null,f,project,target);
                var quote=TransportService.quote(level.getServer(),anchor.id(),target.id(),0,EnumSet.of(Mode.WALK));
                h.assertTrue(quote.available()&&quote.legs().size()==1,"The actual paid commissioned annex supplies its original production walking link");walk=quote.legs().getFirst();
                for(var p:InfrastructureGrowthPlanner.pedestrianPath(level,f.proposal).orElseThrow())
                    for(int x=(p.getX()>>4)-1;x<=(p.getX()>>4)+1;x++)for(int z=(p.getZ()>>4)-1;z<=(p.getZ()>>4)+1;z++)retain(x,z);
                observer=TestHunters.unawakened(h);observer.player.setPos(anchor.entrance().getX()+5.5,anchor.entrance().getY(),anchor.entrance().getZ()+.5);level.addNewPlayer(observer.player);
            }catch(Exception|Error failure){close();throw failure;}
        }
        void retain(int x,int z){long key=ChunkPos.asLong(x,z);if(!chunks.add(key))return;level.getChunk(x,z);
            if(!level.getForcedChunks().contains(key)){level.setChunkForced(x,z,true);forced.add(key);}}
        void start(){NativeFixtureReadiness.run(h,"growth_native_transfer",()->NativeFixtureReadiness.ready(level,chunks,anchor.entrance().getY()),100,
                ()->{try{run();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,
                ()->"tick="+level.getGameTime()+",cancelled="+cancelled+",body="+(body==null?"none":body.position()));}
        void run()throws Exception{
            long tick=level.getGameTime(),gold=f.state.totalGold(),revenue=transport.revenue(anchor.countryId());int people=f.state.civilians().size();
            // A paid prior leg and parked endpoint are explicit component
            // inputs. No frozen vehicle graph edge or prior motion is added.
            var first=new Route("road/declared_growth_transfer_checkpoint",origin.id(),anchor.id(),Mode.TAXI,anchor.countryId(),64,2,8,1,
                    ServiceStatus.READY,"declared_finite_arrival_checkpoint",List.of());transport.register(first);
            var actor=new Actor(ActorKind.CIVILIAN,person.id());long now=TransportService.clock(level.getServer());
            h.assertTrue(transport.canBook(actor,List.of(first,walk),now)&&CityLifeService.spendCivilian(level.getServer(),person.id(),2),
                    "The finite declared seat uses its original resident and exactly two existing gold");
            original=transport.book(UUID.randomUUID(),actor,Purpose.COMMUTE,List.of(first,walk),now,"");
            field(person,"trip",original.id());field(person,"destination",target.id());
            var distant=TransportCodec.decode(TransportCodec.encode(transport));distant.advanceOffscreen(original.id(),now+first.duration());
            var savedTransfer=TransportCodec.decode(TransportCodec.encode(distant));var pending=savedTransfer.trip(original.id());
            h.assertTrue(pending.status()==Status.TRANSFER&&pending.leg()==1&&pending.elapsed()==0
                            &&CityGrowthRoadTransfer.unobservedOrigin(level,savedTransfer,pending).equals(Vec3.atBottomCenterOf(anchor.entrance()))
                            &&transport.trip(original.id()).equals(original)&&level.getGameTime()==tick,
                    "A separately saved untouched transfer selects the actually named next-leg anchor, not the stale original departure position, without changing live progress or clocks");
            savedTransfer.observeWalking(actor,pending.id(),0,pending.lastCycle());
            var observed=TransportCodec.decode(TransportCodec.encode(savedTransfer));
            h.assertTrue(CityGrowthRoadTransfer.unobservedOrigin(level,observed,observed.trip(pending.id()))==null,
                    "Once a native walking observation is saved, even zero elapsed progress preserves the body's saved position instead of rebasing to the entrance");

            var parked=Vec3.atBottomCenterOf(anchor.entrance().relative(anchor.facing(),2));
            registration=new Vehicle(UUID.randomUUID(),new Actor(ActorKind.PUBLIC,new UUID(0,1)),"huntersgates:city_taxi",origin.id(),VehicleStatus.STORED,
                    UUID.randomUUID(),null,null,-1,0,true,Set.of(),0,100,"");transport.registerVehicle(registration);
            auto=AutomobilityAdapter.create(level,registration.entityId(),registration.model(),parked,180,true);
            publishCheckpoint(now);
            body=new ObservedVillager(level);body.setUUID(person.id());body.setPersistenceRequired();body.setPos(parked);
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);body.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,original.id());
            body.getInventory().setItem(0,new ItemStack(Items.EMERALD,3));
            f.state.density(1); // Readiness suppresses background views; this component now admits its one observed original resident.
            h.assertTrue(level.addFreshEntity(body)&&board(),"The original existing civilian actually occupies the declared native seat, retaining three finite carried items");
            var before=transport.trip(original.id());var token=CityGrowthRoadTransfer.prepare(level,transport,before,auto,body);
            h.assertTrue(token!=null&&!token.complete(now),"A live seat alone cannot manufacture the later dismount and transfer receipt");
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,true,EntityMountEvent.class,listener);listening=true;
            arrive(before);
            h.assertTrue(cancelled==1&&transport.trip(original.id()).equals(before)&&body.getVehicle()==auto&&body.nativeExit==null
                            &&transport.revenue(anchor.countryId())==revenue&&person.location().equals(origin.id())&&person.trip().equals(original.id()),
                    "Canceling the actual native dismount preserves the original ticket, fare, vehicle, logical location and body before transfer");
            deny=false;arrive(before);var current=transport.trip(original.id());
            h.assertTrue(reentered&&body.dismounts==1&&body.nativeExit!=null&&body.position().equals(body.nativeExit)
                            &&level.getEntity(person.id())==body&&body.isAlive()&&!body.isPassenger()&&!body.isNoAi()&&!body.isNoGravity()
                            &&body.nativeExit.distanceToSqr(Vec3.atBottomCenterOf(anchor.entrance()))<=16,
                    "The same native collision-aware exit is retained exactly; reentrant arrival adds no dismount, replacement body or movement to the new lot");
            h.assertTrue(current.leg()==1&&current.status()==Status.TRAVELLING&&current.elapsed()==0&&!current.materialized()&&!current.terminal()
                            &&current.paid()==2&&current.refundable()==0&&person.trip().equals(original.id())&&person.destination().equals(target.id())
                            &&person.location().equals(anchor.id())&&body.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG).equals(original.id())
                            &&body.getInventory().getItem(0).is(Items.EMERALD)&&body.getInventory().getItem(0).getCount()==3,
                    "Only the existing road fare settles; the observed next walking leg keeps its original ticket, exact body, local anchor and finite inventory");
            h.assertTrue(f.state.totalGold()==gold-2&&transport.revenue(anchor.countryId())==revenue+2&&f.state.civilians().size()==people
                            &&level.getGameTime()==tick&&!TransportService.completeWalk(level.getServer(),actor,current.id())
                            &&TransportService.currentRoadPosition(level.getServer(),current.id()).isEmpty()&&!token.complete(now),
                    "Neither final growth arrival nor a vehicle path, extra gold, clock advance, population or repeated receipt is manufactured");
            var restoredTransport=TransportCodec.decode(TransportCodec.encode(transport));var restoredCity=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
            var savedPerson=restoredCity.civilian(person.id());
            h.assertTrue(restoredTransport.trip(current.id()).equals(current)&&CityGrowthRoadTransfer.unobservedOrigin(level,restoredTransport,current)==null
                            &&savedPerson.trip().equals(current.id())&&savedPerson.position().equals(new Position(body.getBlockX(),body.getBlockY(),body.getBlockZ())),
                    "A save after the native transfer preserves the actual local exit and already observed next leg, without rebasing it after reload");
            close();h.succeed();
        }
        void publishCheckpoint(long now){
            // This component declares the real parked arrival checkpoint, not
            // a preceding drive. Publish its captured native generation before
            // attaching the paid seat; joined must retain its original guard.
            auto.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,registration.id());
            auto.getPersistentData().putLong("huntersgates_generation",1);
            transport.captureVehicle(registration.id(),AutomobilityAdapter.capture(auto).toString(),registration.odometer(),registration.condition(),VehicleStatus.PARKED);
            h.assertTrue(level.addFreshEntity(auto)&&level.getEntity(registration.entityId())==auto&&!auto.isRemoved(),
                    "The original native publication owner accepts the captured parked checkpoint and exact vehicle generation");
            h.assertTrue(transport.materialize(original.id(),registration.id(),now),
                    "The original paid ticket obtains its one native checkpoint seat without inventing a preceding road path");
            auto.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,original.id());
            transport.captureVehicle(registration.id(),AutomobilityAdapter.capture(auto).toString(),registration.odometer(),registration.condition(),VehicleStatus.TRAVELLING);
        }
        boolean board()throws Exception{var method=RoadTrafficServer.class.getDeclaredMethod("materializeCivilian",ServerLevel.class,Trip.class,AutomobileEntity.class);method.setAccessible(true);
            return (Boolean)method.invoke(null,level,transport.trip(original.id()),auto);}
        void arrive(Trip ticket)throws Exception{var method=RoadTrafficServer.class.getDeclaredMethod("arrive",ServerLevel.class,TransportState.class,AutomobileEntity.class,Trip.class,long.class);method.setAccessible(true);
            method.invoke(null,level,transport,auto,ticket,TransportService.clock(level.getServer()));}
        void mount(EntityMountEvent event){
            if(!event.isDismounting()||event.getEntityMounting()!=body||event.getEntityBeingMounted()!=auto)return;
            if(deny){event.setCanceled(true);cancelled++;}
            else if(!reentered){reentered=true;var before=transport.trip(original.id());
                try{arrive(before);h.assertTrue(transport.trip(original.id()).equals(before)&&body.getVehicle()==auto,
                        "A native callback cannot reenter the original vehicle's pending arrival");}
                catch(Exception failure){throw new IllegalStateException(failure);}}
        }
        @Override public void close(){if(closed)return;closed=true;if(listening)NeoForge.EVENT_BUS.unregister(listener);
            if(body!=null)body.discard();if(auto!=null){for(var hitbox:List.copyOf(auto.hitboxes))hitbox.discard();auto.discard();}
            if(observer!=null)observer.close();f.close();for(long key:forced){var p=new ChunkPos(key);level.setChunkForced(p.x,p.z,false);}}
    }
    /** The same finite stop and dismount component, with the native Hunter
     * presence owner supplying the original profile and physical body. */
    private static final class HunterTransfer extends Transfer {
        SocietyHunterProfile profile;HunterJourney journey;HunterEntity hunter;UUID guild;
        HunterTransfer(GameTestHelper h)throws Exception{super(h);}
        @Override void start(){NativeFixtureReadiness.run(h,"growth_native_hunter_transfer",()->NativeFixtureReadiness.ready(level,chunks,anchor.entrance().getY()),100,
                ()->{try{run();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,
                ()->"tick="+level.getGameTime()+",cancelled="+cancelled+",hunter="+(hunter==null?"none":hunter.position()));}
        @Override @SuppressWarnings("unchecked") void run()throws Exception{
            long tick=level.getGameTime(),cityGold=f.state.totalGold(),revenue=transport.revenue(anchor.countryId());int people=f.state.civilians().size();
            f.original.registerPlayer(observer.player);
            var guilds=GuildSavedData.get(level);var originalGuild=guilds.createGuild("HG growth transfer "+UUID.randomUUID(),UUID.randomUUID(),"Finite native transfer fixture");guild=originalGuild.id;
            profile=new SocietyHunterProfile(UUID.randomUUID(),guild,"HG native growth traveler","E","Fighter");
            profile.marketGold=20;profile.level=1;profile.potential=50;profile.awakeningPower=100;profile.powerCeiling=200;
            com.nexshey.huntersociety.hunter.HunterProgressionRules.recalculatePower(profile);f.original.data.putHunterProfile(profile);
            originalGuild.hunters.add(new GuildHunter(profile.hunterId,profile.name,profile.rank,profile.hunterClass));
            UUID operation=UUID.randomUUID();var parked=Vec3.atBottomCenterOf(anchor.entrance().relative(anchor.facing(),2));
            h.assertTrue(HunterPresenceManager.anchorProfileAt(level.getServer(),profile,BlockPos.containing(parked),operation),
                    "The original native presence owner anchors the one declared existing Hunter at the real transfer checkpoint");
            hunter=profile.presenceEntityId==null?null:(HunterEntity)level.getEntity(profile.presenceEntityId);
            h.assertTrue(hunter!=null&&HunterPresenceManager.profileFor(f.original.data,hunter)==profile&&!hunter.isNoGravity(),
                    "The original native factory supplies one real ordinary-gravity Hunter body bound to its original profile");
            UUID view=hunter.getUUID();int hunters=f.original.data.allHunterProfiles().size();
            var carried=new ItemStack(Items.EMERALD,3);hunter.setItemSlot(EquipmentSlot.MAINHAND,carried);
            var exactItems=hunter.getMainHandItem().save(level.registryAccess());
            profile.independentActivityGroupId=operation;profile.operationalState=HunterOperationalState.TRAVELING;
            var first=new Route("road/declared_hunter_growth_transfer_checkpoint",origin.id(),anchor.id(),Mode.TAXI,anchor.countryId(),64,2,8,1,
                    ServiceStatus.READY,"declared_finite_hunter_arrival_checkpoint",List.of());transport.register(first);
            var actor=new Actor(ActorKind.HUNTER,profile.hunterId);long now=TransportService.clock(level.getServer());
            h.assertTrue(transport.canBook(actor,List.of(first,walk),now)&&TransportService.spend(level.getServer(),actor,2),
                    "The declared paid prior leg debits exactly two gold through the original Hunter wallet owner");
            original=transport.book(UUID.randomUUID(),actor,Purpose.GATE,List.of(first,walk),now,"");
            var constructor=HunterJourney.class.getDeclaredConstructor(UUID.class,UUID.class,JourneyKind.class,String.class,String.class,Position.class,long.class);constructor.setAccessible(true);
            journey=constructor.newInstance(profile.hunterId,operation,JourneyKind.INDEPENDENT_GATE,origin.id(),target.id(),
                    new Position(target.entrance().getX(),target.entrance().getY(),target.entrance().getZ()),CityLifeService.cycle(level.getServer()));
            field(journey,"trip",original.id());field(journey,"view",view);field(journey,"stage",JourneyStage.TRAVELLING);field(journey,"previousGroup",operation);
            var journeys=CityLifeState.class.getDeclaredField("hunterJourneys");journeys.setAccessible(true);
            ((Map<UUID,HunterJourney>)journeys.get(f.state)).put(profile.hunterId,journey);
            registration=new Vehicle(UUID.randomUUID(),new Actor(ActorKind.PUBLIC,new UUID(0,1)),"huntersgates:city_taxi",origin.id(),VehicleStatus.STORED,
                    UUID.randomUUID(),null,null,-1,0,true,Set.of(),0,100,"");transport.registerVehicle(registration);
            auto=AutomobilityAdapter.create(level,registration.entityId(),registration.model(),parked,180,true);
            publishCheckpoint(now);
            h.assertTrue(TransportHunterBridge.materializePassenger(level,profile.hunterId,original.id(),auto),
                    "The original Hunter boarding adapter actually seats that same native body in the one declared automobile");
            var before=transport.trip(original.id());
            field(journey,"view",UUID.randomUUID());
            h.assertTrue(CityGrowthRoadTransfer.prepare(level,transport,before,auto,hunter)==null,
                    "A different saved journey view cannot authorize the native Hunter transfer");field(journey,"view",view);
            profile.presenceEntityId=UUID.randomUUID();
            h.assertTrue(CityGrowthRoadTransfer.prepare(level,transport,before,auto,hunter)==null,
                    "A mismatched original profile presence cannot authorize the native Hunter transfer");profile.presenceEntityId=view;
            var token=CityGrowthRoadTransfer.prepare(level,transport,before,auto,hunter);
            h.assertTrue(token!=null&&!token.complete(now),"The correctly bound real Hunter seat still requires its actual native dismount and next-leg receipt");
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,true,EntityMountEvent.class,listener);listening=true;
            arrive(before);
            h.assertTrue(cancelled==1&&transport.trip(original.id()).equals(before)&&hunter.getVehicle()==auto
                            &&profile.marketGold==18&&transport.revenue(anchor.countryId())==revenue
                            &&f.state.hunterJourney(profile.hunterId)==journey&&journey.stage()==JourneyStage.TRAVELLING,
                    "A canceled native Hunter dismount holds the original physical ticket, prior fare and unchanged journey");
            deny=false;arrive(before);var current=transport.trip(original.id());var exit=hunter.position();
            h.assertTrue(reentered&&level.getEntity(view)==hunter&&hunter.isAlive()&&!hunter.isRemoved()&&!hunter.isPassenger()&&!hunter.isNoAi()&&!hunter.isNoGravity()
                            &&exit.distanceToSqr(Vec3.atBottomCenterOf(anchor.entrance()))<=16&&exit.distanceToSqr(Vec3.atBottomCenterOf(target.entrance()))>16
                            &&profile.presenceEntityId.equals(view)&&journey.view().equals(view)
                            &&f.original.data.getHunterProfile(profile.hunterId)==profile&&HunterPresenceManager.profileFor(f.original.data,hunter)==profile,
                    "The same original native body exits locally at the reached anchor, retaining its exact profile and view instead of moving to the final growth lot");
            h.assertTrue(f.state.hunterJourney(profile.hunterId)==journey&&journey.stage()==JourneyStage.TRAVELLING&&!journey.terminal()
                            &&journey.trip().equals(original.id())&&journey.operation().equals(operation)&&journey.destination().equals(target.id())
                            &&current.leg()==1&&current.status()==Status.TRAVELLING&&current.elapsed()==0&&!current.materialized()&&!current.terminal()
                            &&hunter.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG).equals(original.id())
                            &&hunter.getMainHandItem().save(level.registryAccess()).equals(exactItems),
                    "The original Hunter journey, pending walking ticket and exact finite carried stack survive the transfer without a new identity or item copy");
            h.assertTrue(profile.marketGold==18&&current.paid()==2&&current.refundable()==0&&transport.revenue(anchor.countryId())==revenue+2
                            &&f.state.totalGold()==cityGold&&f.state.civilians().size()==people&&f.original.data.allHunterProfiles().size()==hunters
                            &&level.getGameTime()==tick&&!TransportService.completeWalk(level.getServer(),actor,current.id())&&!token.complete(now),
                    "Only the original road fare settles; the native Hunter transfer adds no final-lot credit, money, population, clock progress or repeated receipt");
            var restoredProfile=SocietyHunterProfile.load(profile.save());var restoredJourney=CityLifeCodec.decode(CityLifeCodec.encode(f.state)).hunterJourney(profile.hunterId);
            var restoredTransport=TransportCodec.decode(TransportCodec.encode(transport));
            h.assertTrue(restoredProfile.hunterId.equals(profile.hunterId)&&restoredProfile.presenceEntityId.equals(view)
                            &&restoredProfile.marketGold==18&&new Vec3(restoredProfile.presenceX,restoredProfile.presenceY,restoredProfile.presenceZ).equals(exit)
                            &&restoredJourney.view().equals(view)&&restoredJourney.trip().equals(original.id())&&restoredJourney.stage()==JourneyStage.TRAVELLING
                            &&restoredTransport.trip(current.id()).equals(current)&&CityGrowthRoadTransfer.unobservedOrigin(level,restoredTransport,current)==null,
                    "Original native profile and city/transport codecs preserve the same Hunter, exact local exit, active journey and observed walking leg");
            close();h.succeed();
        }
        @Override void mount(EntityMountEvent event){
            if(!event.isDismounting()||event.getEntityMounting()!=hunter||event.getEntityBeingMounted()!=auto)return;
            if(deny){event.setCanceled(true);cancelled++;}
            else if(!reentered){reentered=true;var before=transport.trip(original.id());
                try{arrive(before);h.assertTrue(transport.trip(original.id()).equals(before)&&hunter.getVehicle()==auto,
                        "The native Hunter dismount callback cannot reenter the original vehicle arrival");}
                catch(Exception failure){throw new IllegalStateException(failure);}}
        }
        @Override public void close(){if(closed)return;
            if(listening){NeoForge.EVENT_BUS.unregister(listener);listening=false;}
            if(hunter!=null)hunter.discard();
            if(profile!=null){HunterPresenceManager.clearProfile(level.getServer(),profile);f.original.data.allHunterProfiles().remove(profile);}
            if(guild!=null){var guilds=GuildSavedData.get(level);guilds.deleteGuild(guild);guilds.markDirty();}
            super.close();
        }
    }
    private static void field(Object target,String name,Object value)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
}
