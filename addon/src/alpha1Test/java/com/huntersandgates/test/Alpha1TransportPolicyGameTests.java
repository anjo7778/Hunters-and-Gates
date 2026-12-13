package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.city.ui.CityTerminalPortal;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.phone.PhoneNetwork;
import com.huntersandgates.phone.PhoneSafety;
import com.huntersandgates.phone.PhoneTravel;
import com.huntersandgates.release.Alpha1Profile;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.init.SololevelingModBlocks;

/** Explicit local component geometry and route setup. No production policy bypass,
 * generated-route claim, distant chunk request, natural-play claim or vehicle body. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class Alpha1TransportPolicyGameTests {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private Alpha1TransportPolicyGameTests() {}

    @GameTest(template="formation_arena",batch="alpha1_transport_policy",timeoutTicks=500)
    public static void nativeWalkingKeepsObservedAndDistantCivilianCustody(GameTestHelper helper) throws Exception {
        var fixture = new Fixture(helper);
        try {
            fixture.observer();
            fixture.retainWalkColumns();
            var person = fixture.nativeFixture.state.civilians().stream().findFirst().orElseThrow();
            set(person,"location",fixture.association.id());
            set(person,"job",CityLifeState.Job.RETIRED);
            set(person,"routine",CityLifeState.Routine.SHELTERED);
            set(person,"nextTravelTick",0L);
            var body = EntityType.VILLAGER.create(fixture.level());
            check(helper,body!=null,"Native civilian body is available");
            body.setUUID(person.id()); body.setPersistenceRequired();
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            body.setPos(Vec3.atBottomCenterOf(fixture.association.entrance()));
            check(helper,fixture.level().addFreshEntity(body),"Only the original civilian UUID materializes");
            fixture.body=body;
            fixture.walkRoute(fixture.association,fixture.shop);
            fixture.walkRoute(fixture.shop,fixture.association);
            // The real city owner invokes the real Alpha request and attaches its ticket.
            fixture.travel(person,fixture.shop.id());
            UUID first=person.trip(); var transport=fixture.transport();
            var original=transport.trip(first);
            check(helper,first!=null&&original!=null&&original.actor().id().equals(person.id())
                    &&original.actor().kind()==TransportState.ActorKind.CIVILIAN&&original.paid()==0
                    &&transport.route(original.currentRoute()).mode()==TransportState.Mode.WALK,
                    "Alpha admission books exactly the original civilian and a free WALK leg");
            check(helper,transport.vehicles().isEmpty()&&!original.materialized()
                    &&!TransportService.completeWalk(fixture.serverPlayer().server,original.actor(),first),
                    "No vehicle or wrong-position completion can stand in for the actual walk");
            long gold=fixture.nativeFixture.state.totalGold(); UUID owner=person.id(); Vec3 start=body.position();
            fixture.cage(true);
            int[] ticks={0},phase={0}; UUID[] second={null}; long[] distantStart={-1};
            Runnable observe=()->observeWalking(fixture,person,body,transport,first,second[0],
                    distantStart[0],ticks[0],phase[0]);
            helper.onEachTick(()->{
                try {
                    ticks[0]++;
                    TransportService.advance(fixture.serverPlayer().server,fixture.nativeFixture.data,
                            CityLifeService.cycle(fixture.serverPlayer().server),32);
                    // At most nine passive snapshots within the original deadline, including transitions.
                    if(ticks[0]<=500&&(ticks[0]==1||ticks[0]%100==0))observe.run();
                    if(phase[0]==0){
                        check(helper,!CityLifeService.mayAdvanceOffscreen(fixture.serverPlayer().server,first),
                                "A real nearby observer keeps this original civilian under physical custody");
                        check(helper,!transport.trip(first).terminal()&&body.getUUID().equals(owner)
                                        &&fixture.level().getEntity(owner)==body&&!body.isPassenger(),
                                "Elapsed scheduling cannot finish an observed walker blocked at its source");
                        if(ticks[0]>=60){fixture.cage(false);phase[0]=1;observe.run();}
                    }else if(phase[0]==1){
                        if(transport.trip(first).status()!=TransportState.Status.ARRIVED)return;
                        check(helper,body.position().distanceToSqr(start)>64
                                        &&body.distanceToSqr(Vec3.atBottomCenterOf(fixture.shop.entrance()))<=16
                                        &&person.location().equals(fixture.shop.id())&&person.trip()==null,
                                "Original native navigation and arrival commit moved the same living civilian to its destination");
                        check(helper,gold==fixture.nativeFixture.state.totalGold()&&transport.vehicles().isEmpty()
                                        &&transport.trip(first).paid()==0,
                                "The observed walk neither creates money nor a vehicle payment");
                        var roundTrip=TransportCodec.decode(TransportCodec.encode(transport));
                        check(helper,transport.trip(first).equals(roundTrip.trip(first)),
                                "The original walking ticket and actor survive the existing native transport codec");
                        // Declared observer departure and view retirement; no actor is moved to an arrival.
                        fixture.actor.close(); body.discard(); fixture.body=null;
                        fixture.releaseWalkColumns();
                        set(person,"nextTravelTick",0L);
                        fixture.travel(person,fixture.association.id()); second[0]=person.trip();
                        check(helper,second[0]!=null&&!second[0].equals(first)
                                        &&CityLifeService.mayAdvanceOffscreen(fixture.serverPlayer().server,second[0]),
                                "The same saved civilian may use the existing distant owner only after its observer leaves");
                        distantStart[0]=TransportService.clock(fixture.serverPlayer().server);phase[0]=2;
                        observe.run();
                    }else{
                        var trip=transport.trip(second[0]);
                        if(trip.status()!=TransportState.Status.ARRIVED)return;
                        check(helper,TransportService.clock(fixture.serverPlayer().server)>distantStart[0]
                                        &&trip.actor().id().equals(owner)&&trip.paid()==0&&!trip.materialized()
                                        &&fixture.level().getEntity(owner)==null&&transport.vehicles().isEmpty()
                                        &&fixture.nativeFixture.state.totalGold()==gold,
                                "Only elapsed native offscreen scheduling completes the same finite, unobserved WALK ticket");
                        observe.run();
                        fixture.close();helper.succeed();
                    }
                }catch(Throwable failure){fixture.close();helper.fail("Alpha walking component: "+failure);}
            });
        }catch(Throwable failure){fixture.close();throw failure;}
    }

    /** Reads original owners only; these bounded observations never qualify an outcome. */
    private static void observeWalking(Fixture fixture,CityLifeState.Civilian person,Villager body,
                                       TransportState transport,UUID first,UUID second,long distantStart,
                                       int tick,int phase){
        new NativeFailureObservation("alpha1_walking/phase_"+phase+"/tick_"+tick,LOGGER::info).capture(()->{
            var facts=new LinkedHashMap<String,Object>();
            facts.put("phase",switch(phase){case 0->"observed_blocked";case 1->"physical_walk";default->"distant_walk";});
            facts.put("fixture_tick",tick);
            facts.put("game_time",fixture.level().getGameTime());
            facts.put("transport_clock",TransportService.clock(fixture.level().getServer()));
            facts.put("distant_start_clock",distantStart);
            facts.put("first_ticket",walkingTicket(transport.trip(first)));
            facts.put("second_ticket",walkingTicket(second==null?null:transport.trip(second)));
            facts.put("saved_civilian_trip",String.valueOf(person.trip()));
            facts.put("saved_civilian_location",person.location());
            facts.put("association_entrance",fixture.association.entrance().toShortString());
            facts.put("shop_entrance",fixture.shop.entrance().toShortString());
            facts.put("body_id",body.getUUID().toString());
            facts.put("body_present",fixture.level().getEntity(body.getUUID())==body);
            facts.put("body_position",body.position().toString());
            facts.put("body_delta",body.getDeltaMovement().toString());
            facts.put("body_alive",body.isAlive());
            facts.put("body_removed",body.isRemoved());
            facts.put("body_tick_count",body.tickCount);
            facts.put("entity_ticking",fixture.level().isPositionEntityTicking(body.blockPosition()));
            facts.put("retained_columns",fixture.walkColumns.size());
            facts.put("body_on_ground",body.onGround());
            facts.put("navigation_done",body.getNavigation().isDone());
            var path=body.getNavigation().getPath();
            facts.put("navigation_path",path==null?"none":Map.of("target",path.getTarget().toShortString(),
                    "nodes",path.getNodeCount(),"next",path.getNextNodeIndex(),"reaches",path.canReach(),"done",path.isDone()));
            return facts;
        });
    }

    private static Map<String,?> walkingTicket(TransportState.Trip ticket){
        return ticket==null?Map.of("present",false):Map.of("id",ticket.id().toString(),
                "actor",ticket.actor().id().toString(),"status",ticket.status().name(),
                "departure_clock",ticket.departureCycle(),"last_clock",ticket.lastCycle(),
                "elapsed",ticket.elapsed(),"completed_clock",ticket.completedCycle());
    }

    @GameTest(template="formation_arena",batch="alpha1_transport_policy",timeoutTicks=100)
    public static void retiredTransportAndPhoneActionsPreserveNativeRecords(GameTestHelper helper) throws Exception {
        try(var f=new Fixture(helper)){
            f.observer(); f.historicalPlayerRecords();f.walkRoute(f.association,f.shop);var player=f.serverPlayer();var before=f.snapshot();
            var route=f.transport().routes().stream().filter(r->r.mode()==TransportState.Mode.TAXI).findFirst().orElseThrow();
            var ticket=f.transport().trips().iterator().next();
            check(helper,!TransportService.quote(player.server,f.association.id(),f.shop.id(),1000,null).available()
                    &&!TransportService.quote(player.server,f.association.id(),f.shop.id(),1000,Set.of(TransportState.Mode.TAXI)).available(),
                    "Alpha refuses default and explicit physical passenger quotes before registering services");
            check(helper,TransportService.quoteRegisteredPassenger(player,List.of(route)).message().contains("Waystone"),
                    "The registered-itinerary owner refuses specifically at its Alpha policy boundary");
            List<TransportService.TripResult> refusals=List.of(
                    TransportService.requestTrip(player.server,player.getUUID(),TransportState.ActorKind.PLAYER,f.association.id(),f.shop.id(),TransportState.Purpose.PERSONAL,1000),
                    TransportService.requestPassengerTrip(player,f.association.id(),f.shop.id(),Set.of(TransportState.Mode.TAXI),1000),
                    TransportService.requestFreight(player,f.association.id(),f.shop.id(),UUID.randomUUID().toString(),1000),
                    TransportService.requestRegisteredPassengerTrip(player,List.of(route),route.fare()),
                    TransportService.board(player,ticket.id()),TransportService.requestMedicalTransport(player,null),
                    TransportService.requestMedicalDispatch(player,null),
                    TransportService.purchaseVehicle(player,f.association.id(),f.shop.id(),"huntersgates:city_car"),
                    TransportService.rentVehicle(player,f.shop.id(),"huntersgates:city_car",1),
                    TransportService.configure(player,64,false));
            List<String> reasons=List.of("Awakening admits","Awakening admits","Awakening admits","exact public itinerary",
                    "Waystones","local clinic","local clinic","Awakening","Awakening","Awakening");
            for(int index=0;index<refusals.size();index++)check(helper,!refusals.get(index).ok()
                    &&refusals.get(index).message().contains(reasons.get(index)),
                    "A retired direct transport action must reach its actual policy refusal: "+index);
            var npcFreight=TransportService.requestTrip(player.server,UUID.randomUUID(),TransportState.ActorKind.HUNTER,
                    f.association.id(),f.shop.id(),TransportState.Purpose.FREIGHT,0);
            check(helper,!npcFreight.ok()&&npcFreight.message().contains("Awakening admits"),
                    "The Alpha walking allowlist cannot carry a freight purpose under an NPC actor kind");
            for(var action:PhoneTravel.Action.values())if(action!=PhoneTravel.Action.NONE){
                var reply=(PhoneNetwork.TravelReply)invoke("com.huntersandgates.phone.PhoneTravelService","act",
                        new Class<?>[]{ServerPlayer.class,PhoneNetwork.TravelRequest.class},player,new PhoneNetwork.TravelRequest(UUID.randomUUID(),0,action));
                check(helper,!reply.travel().available()&&reply.travel().token()==null
                        &&reply.travel().message().contains("Alpha 1"),"Retired phone travel refuses at the explicit Alpha boundary: "+action);
            }
            for(var action:List.of(PhoneSafety.Action.REQUEST_AMBULANCE,PhoneSafety.Action.DISPATCH_AMBULANCE,
                    PhoneSafety.Action.TREAT_ON_SCENE,PhoneSafety.Action.ASSIST_BOARDING,PhoneSafety.Action.RECOVER,
                    PhoneSafety.Action.LOCK,PhoneSafety.Action.UNLOCK,PhoneSafety.Action.REPORT_FIRE)){
                var reply=(PhoneNetwork.SafetyReply)invoke("com.huntersandgates.phone.PhoneSafetyService","act",
                        new Class<?>[]{ServerPlayer.class,PhoneNetwork.SafetyRequest.class},player,new PhoneNetwork.SafetyRequest(UUID.randomUUID(),0,action));
                check(helper,!reply.safety().available()&&reply.safety().token()==null
                        &&reply.safety().message().contains("Alpha 1"),"Retired safety action refuses at the Alpha boundary: "+action);
            }
            check(helper,before.equals(f.snapshot()),"Rejected actions preserve original tickets, vehicle ownership, stock, inventory and both money owners byte-for-byte");
            helper.succeed();
        }
    }

    @GameTest(template="formation_arena",batch="alpha1_transport_policy",timeoutTicks=100)
    public static void retiredTerminalVerbsRefuseWhileFiniteLocalTradeStillWorks(GameTestHelper helper) throws Exception {
        try(var f=new Fixture(helper)){
            f.observer();f.historicalPlayerRecords();f.serverPlayer().setPos(Vec3.atBottomCenterOf(f.shop.terminal()));
            var before=f.snapshot();long request=0;
            for(String verb:List.of("travel_mode","ticket","charter_buy","charter_guest","board","vehicle_owner",
                    "vehicle_buy","vehicle_used_buy","vehicle_used_sell","aircraft_buy","aircraft_repair","vehicle_collect",
                    "vehicle_store","vehicle_recover","vehicle_rent","vehicle_return","vehicle_lock","vehicle_guest",
                    "vehicle_repair","freight_send","traffic_density","international_travel")){
                var reply=CityTerminalPortal.handle(f.serverPlayer(),new CityTerminalNetwork.Request(++request,f.shop.id(),
                        CityTerminalNetwork.Section.OVERVIEW,0,verb,UUID.randomUUID().toString(),"1",0));
                check(helper,reply.message().contains("physical transport profile"),"Exact retired terminal verb refused: "+verb);
                check(helper,before.equals(f.snapshot()),"A refused terminal action cannot charge, dispatch, delete historical ownership or consume stock: "+verb);
            }
            long wallet=PlayerGuildFunds.balance(f.serverPlayer());int stock=f.nativeFixture.state.business(f.shop.id()).stock().get(CityLifeState.Good.BREAD);
            var reply=CityTerminalPortal.handle(f.serverPlayer(),new CityTerminalNetwork.Request(++request,f.shop.id(),
                    CityTerminalNetwork.Section.SERVICES,0,"shop_buy","bread","1",0));
            check(helper,reply.message().startsWith("Purchased")&&PlayerGuildFunds.balance(f.serverPlayer())==wallet-CityLifeState.Good.BREAD.price()
                    &&f.nativeFixture.state.business(f.shop.id()).stock().get(CityLifeState.Good.BREAD)==stock-1
                    &&f.serverPlayer().getInventory().countItem(Items.BREAD)==1,
                    "The same Alpha terminal still uses the original finite paid local service");
            helper.succeed();
        }
    }

    @GameTest(template="formation_arena",batch="alpha1_transport_policy",timeoutTicks=100)
    public static void brokenNativeServiceBlocksRevokeAlphaReadinessWithoutErasingReceipts(GameTestHelper helper) throws Exception {
        try(var f=new Fixture(helper)){
            f.observer();f.historicalPlayerRecords();f.walkRoute(f.association,f.shop);
            for(var facility:List.of(f.association,f.shop)){
                var changes=new LinkedHashMap<BlockPos,BlockState>();
                changes.put(facility.terminal(),Blocks.AIR.defaultBlockState());
                changes.put(facility.entrance().below(),Blocks.AIR.defaultBlockState());
                changes.put(facility.entrance(),Blocks.STONE.defaultBlockState());
                changes.put(facility.entrance().above(),Blocks.STONE.defaultBlockState());
                if(facility.kind()==FacilityKind.ASSOCIATION)changes.put(AwakeningSettlementPolicy.evaluatorPosition(facility),Blocks.AIR.defaultBlockState());
                for(var change:changes.entrySet()){
                    var original=f.level().getBlockState(change.getKey());var receipt=f.checkpoint.save(new CompoundTag(),f.level().registryAccess());
                    f.serverPlayer().setPos(Vec3.atBottomCenterOf(facility.terminal()));var before=f.snapshot();
                    f.put(change.getKey(),change.getValue());
                    check(helper,f.checkpoint.ready(facility.id())&&!InfrastructureServer.isReady(f.level(),facility.id()),
                            "Historical construction cannot advertise a currently broken loaded service: "+change.getKey());
                    check(helper,!TransportService.quote(f.serverPlayer().server,f.association.id(),f.shop.id(),100,Set.of(TransportState.Mode.WALK)).available(),
                            "Broken real endpoints cannot admit a walking journey");
                    check(helper,!(boolean)invoke(CityTerminalNetwork.class.getName(),"permitted",new Class<?>[]{ServerPlayer.class,String.class},f.serverPlayer(),facility.id()),
                            "The actual server terminal boundary refuses the damaged facility");
                    if(facility==f.shop)check(helper,!CityLifeService.buyGoods(f.serverPlayer(),f.shop.id(),"bread",1).ok(),
                            "Broken service cannot sell from its otherwise valid finite inventory");
                    check(helper,before.equals(f.snapshot())&&receipt.equals(f.checkpoint.save(new CompoundTag(),f.level().registryAccess())),
                            "Physical refusal preserves payments, inventory and original construction evidence");
                    f.put(change.getKey(),original);
                    check(helper,InfrastructureServer.isReady(f.level(),facility.id()),"Restoring the exact real block restores readiness without a new receipt");
                }
            }
            helper.succeed();
        }
    }

    private static Object invoke(String owner,String method,Class<?>[] signature,Object...arguments)throws Exception{
        Method selected=Class.forName(owner).getDeclaredMethod(method,signature);selected.setAccessible(true);return selected.invoke(null,arguments);
    }
    private static void set(Object owner,String name,Object value)throws Exception{var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);field.set(owner,value);}
    private static void check(GameTestHelper helper,boolean condition,String message){helper.assertTrue(condition,message);}

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture nativeFixture;
        final TestHunters actor;
        final InfrastructurePlan.Facility association,shop;
        final InfrastructureSavedData checkpoint;
        final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
        final Map<BlockPos,CompoundTag> blockEntities=new HashMap<>();
        Villager body;boolean closed;
        final Set<net.minecraft.world.level.ChunkPos> walkColumns=new LinkedHashSet<>();
        // 16694441550 stopped at x=16416.4 on body tick 97. The 24-block
        // corridor runs beyond the template's entity-ticking columns. Keep
        // only its already prepared local columns resident during observation.
        void retainWalkColumns(){
            var a=association.entrance();var b=shop.entrance();
            check(helper,a.getZ()==b.getZ()&&b.getX()-a.getX()==24,"Original walking distance and heading");
            for(int x=a.getX()>>4;x<=(b.getX()>>4);x++){
                int z=a.getZ()>>4;
                var column=new net.minecraft.world.level.ChunkPos(x,z);
                check(helper,level().hasChunk(x,z),"Walking support cannot request a cold column");
                if(!level().getForcedChunks().contains(column.toLong())){
                    check(helper,level().setChunkForced(x,z,true),"Retain original loaded walking column");
                    walkColumns.add(column);
                }
            }
        }
        void releaseWalkColumns(){
            for(var column:walkColumns)level().setChunkForced(column.x,column.z,false);
            walkColumns.clear();
        }
        Fixture(GameTestHelper helper)throws Exception{
            this.helper=helper;
            check(helper,Alpha1Profile.enabled()&&!ModList.get().isLoaded("automobility")&&!ModList.get().isLoaded("mtr")&&!ModList.get().isLoaded("simpleplanes"),
                    "Actual isolated Alpha runtime is required");
            nativeFixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);
            try{
                actor=TestHunters.unawakened(helper);
                var countries=CountryModel.generate(9,AwakeningSettlementPolicy.newWorldConfig());
                var terrain=CityTerrainSurvey.survey(9,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
                var sites=CitySitePlan.of(9,terrain.countries());var roads=RoadNetworkPlan.create(9,terrain.countries(),sites,terrain);
                var original=InfrastructurePlan.createAwakening(9,terrain.countries(),sites,terrain,roads);
                var origin=helper.absolutePos(BlockPos.ZERO);
                var first=original.facilities().stream().filter(f->f.kind()==FacilityKind.ASSOCIATION).findFirst().orElseThrow();
                var store=original.bySite(first.site()).stream().filter(f->f.kind()==FacilityKind.SHOP).findFirst().orElseThrow();
                association=local(first,origin.offset(-1,0,0));shop=local(store,origin.offset(31,0,0));
                var all=new ArrayList<>(original.facilities());all.set(all.indexOf(first),association);all.set(all.indexOf(store),shop);
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
                var plan=(InfrastructurePlan)constructor.newInstance(9L,"a".repeat(64),"b".repeat(64),all,List.of(),List.of());
                checkpoint=InfrastructureSavedData.createAwakening(plan);nativeFixture.state.bind(plan.fingerprint());
                // Other original reservations remain pure data and are never loaded or completed.
                for(var facility:List.of(association,shop)){
                    var box=facility.footprint();
                    for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++){
                        check(helper,level().hasChunk(x,z),"Only already-prepared arena columns may hold fixture services");checkpoint.markComplete(x,z);
                    }
                    nativeFixture.state.registerFacility(facility.id(),facility.kind().name(),facility.countryId(),facility.cityId(),facility.address());
                }
                var house=original.bySite(first.site()).stream().filter(f->f.kind()==FacilityKind.HOUSE&&f.id().endsWith("/1")).findFirst().orElseThrow();
                nativeFixture.state.registerFacility(house.id(),house.kind().name(),house.countryId(),house.cityId(),house.address());
                for(int x=association.entrance().getX()-2;x<=shop.terminal().getX()+1;x++)for(int z=origin.getZ()-2;z<=origin.getZ()+6;z++){
                    put(new BlockPos(x,origin.getY(),z),Blocks.SMOOTH_STONE.defaultBlockState());
                    for(int y=1;y<=3;y++)put(new BlockPos(x,origin.getY()+y,z),Blocks.AIR.defaultBlockState());
                }
                put(association.terminal(),Blocks.LECTERN.defaultBlockState());put(shop.terminal(),Blocks.LECTERN.defaultBlockState());
                put(AwakeningSettlementPolicy.evaluatorPosition(association),SololevelingModBlocks.HUNTER_RANK_EVALUATOR.get().defaultBlockState());
                nativeFixture.active.put(level(),checkpoint);
                check(helper,InfrastructureServer.isReady(level(),association.id())&&InfrastructureServer.isReady(level(),shop.id()),"Native physical service guards accept the declared local blocks");
                helper.testInfo.addListener(new GameTestListener(){
                    public void testStructureLoaded(GameTestInfo test){}
                    public void testPassed(GameTestInfo test,GameTestRunner runner){close();}
                    public void testFailed(GameTestInfo test,GameTestRunner runner){close();}
                    public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){close();}
                });
            }catch(Throwable failure){close();throw failure;}
        }
        private InfrastructurePlan.Facility local(InfrastructurePlan.Facility source,BlockPos corner){
            var box=new InfrastructurePlan.Footprint(corner.getX(),corner.getZ(),corner.getX()+source.kind().width()-1,corner.getZ()+source.kind().depth()-1);
            return new InfrastructurePlan.Facility(source.id(),source.site(),source.kind(),box,corner.getY(),Direction.NORTH,
                    AwakeningSettlementPolicy.TEMPLATE_ID,InfrastructurePlan.rooms(source.kind(),box,corner.getY()));
        }
        net.minecraft.server.level.ServerLevel level(){return nativeFixture.level;}
        ServerPlayer serverPlayer(){return actor.player;}
        TransportState transport(){return TransportService.state(level().getServer());}
        void observer(){actor.observeNativePresences();actor.player.setPos(Vec3.atBottomCenterOf(association.entrance()).add(-6,0,4));}
        void put(BlockPos at,BlockState value){
            check(helper,level().hasChunkAt(at),"Fixture mutation cannot request a cold column");
            if(!blocks.containsKey(at)){blocks.put(at.immutable(),level().getBlockState(at));var entity=level().getBlockEntity(at);if(entity!=null)blockEntities.put(at.immutable(),entity.saveWithFullMetadata(level().registryAccess()));}
            level().setBlock(at,value,3);
        }
        void cage(boolean present){var at=association.entrance();for(var direction:Direction.Plane.HORIZONTAL)for(int y=0;y<=2;y++)put(at.relative(direction).above(y),present?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState());}
        void walkRoute(InfrastructurePlan.Facility from,InfrastructurePlan.Facility to){
            transport().register(new TransportState.Route("fixture/alpha_walk/"+from.kind().name().toLowerCase(Locale.ROOT),from.id(),to.id(),TransportState.Mode.WALK,
                    from.countryId(),24,0,1,1,TransportState.ServiceStatus.READY,"declared_preexisting_local_walk",List.of()));
        }
        void travel(CityLifeState.Civilian person,String destination)throws Exception{
            invoke(CityLifeService.class.getName(),"travel",new Class<?>[]{net.minecraft.server.MinecraftServer.class,CityLifeState.class,CityLifeState.Civilian.class,String.class},
                    level().getServer(),nativeFixture.state,person,destination);
        }
        void historicalPlayerRecords(){
            check(helper,PlayerGuildFunds.add(actor.player,1000),"Declared component funding enters the existing wallet");
            actor.player.getInventory().setItem(0,new ItemStack(Items.IRON_INGOT,3));
            var owner=new TransportState.Actor(TransportState.ActorKind.PLAYER,actor.player.getUUID());
            var route=new TransportState.Route("fixture/historical_taxi",association.id(),shop.id(),TransportState.Mode.TAXI,association.countryId(),24,7,6,1,TransportState.ServiceStatus.READY,"declared_historical_record",List.of());
            transport().register(route);var id=UUID.randomUUID();long now=TransportService.clock(level().getServer());
            check(helper,transport().canBook(id,owner,TransportState.Purpose.PERSONAL,List.of(route),now,"")&&PlayerGuildFunds.spend(actor.player,7),"Explicit historical ticket has actual original escrow funding");
            transport().book(id,owner,TransportState.Purpose.PERSONAL,List.of(route),now,"");
            transport().registerVehicle(new TransportState.Vehicle(UUID.randomUUID(),owner,"huntersgates:city_car",shop.id(),TransportState.VehicleStatus.STORED,UUID.randomUUID(),null,null,-1,0,true,Set.of(),0,100,""));
        }
        CompoundTag snapshot(){
            var tag=new CompoundTag();tag.putLong("wallet",PlayerGuildFunds.balance(actor.player));tag.putDouble("private_gold",actor.state().golds);
            tag.put("inventory",actor.player.getInventory().save(new ListTag()));SocietyServicesStorage.write(nativeFixture.carrier,tag);return tag;
        }
        public void close(){
            if(closed)return;closed=true;
            try{
                if(body!=null)body.discard();if(actor!=null)actor.close();
            }finally{releaseWalkColumns();}
            for(var entry:blocks.entrySet())level().setBlock(entry.getKey(),entry.getValue(),3);
            for(var entry:blockEntities.entrySet()){var entity=level().getBlockEntity(entry.getKey());if(entity!=null)entity.loadWithComponents(entry.getValue(),level().registryAccess());}
            nativeFixture.close();
        }
    }
}
