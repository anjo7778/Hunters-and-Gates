package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.transport.aircraft.SimplePlanesAdapter;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import xyz.przemyk.simpleplanes.entities.HelicopterEntity;
import xyz.przemyk.simpleplanes.entities.PlaneEntity;
import xyz.przemyk.simpleplanes.container.PlaneInventoryContainer;
import xyz.przemyk.simpleplanes.container.ModifyUpgradesContainer;
import xyz.przemyk.simpleplanes.container.StorageContainer;
import xyz.przemyk.simpleplanes.misc.MathUtil;
import xyz.przemyk.simpleplanes.network.*;
import xyz.przemyk.simpleplanes.setup.SimplePlanesRegistries;
import xyz.przemyk.simpleplanes.setup.SimplePlanesUpgrades;
import xyz.przemyk.simpleplanes.upgrades.engines.furnace.FurnaceEngineUpgrade;
import xyz.przemyk.simpleplanes.upgrades.storage.ChestUpgrade;

/** Exact native engines, native input packets and actual generated air assets.
 * No aircraft position, velocity or tick is supplied by a test flight loop. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportAircraftGameTests {
    @GameTest(template="empty", timeoutTicks=4300, batch="huntersgates_native_air_plane_registration")
    public static void privatePlaneKeepsNativeFuelCargoDamageKeysAndOneBodyAcrossHangarAndCheckpoint(GameTestHelper helper) throws Exception {
        lifecycle(helper, SimplePlanesAdapter.PLANE, FacilityKind.HANGAR, 815104);
    }
    @GameTest(template="empty", timeoutTicks=4300, batch="huntersgates_native_air_heli_registration")
    public static void privateHelicopterKeepsNativeFuelCargoDamageKeysAndOneBodyAcrossHelipadAndCheckpoint(GameTestHelper helper) throws Exception {
        lifecycle(helper, SimplePlanesAdapter.HELICOPTER, FacilityKind.HELIPAD, 815360);
    }
    @GameTest(template="empty", timeoutTicks=5500, batch="huntersgates_native_air_plane_flight")
    public static void nativePrivatePlaneTakesOffBurnsRealFuelAndLandsFromTheGeneratedAirport(GameTestHelper helper) throws Exception {
        flight(helper, false, 816128);
    }
    @GameTest(template="empty", timeoutTicks=5500, batch="huntersgates_native_air_heli_flight")
    public static void nativePrivateHelicopterLiftsTurnsAndLandsOnTheGeneratedHelipad(GameTestHelper helper) throws Exception {
        flight(helper, true, 817408);
    }

    private static void lifecycle(GameTestHelper helper, String model, FacilityKind kind, int x) throws Exception {
        var fixture = new Fixture(helper, kind, x);
        afterEntityChunksReady(helper,fixture,()->beginLifecycle(helper,fixture,model));
    }
    private static TickAction beginLifecycle(GameTestHelper helper, Fixture fixture, String model) throws Exception {
        long before=PlayerGuildFunds.balance(fixture.owner.player);
        var purchase=com.huntersandgates.phone.PhoneAirService.aircraft(fixture.owner.player).stream()
                .filter(o->o.choice()!=null&&o.choice().action()==com.huntersandgates.phone.PhoneTravel.Action.BUY_AIRCRAFT
                        &&o.choice().model().equals(model)).findFirst().orElseThrow();
        helper.assertTrue(PlayerGuildFunds.balance(fixture.owner.player)==before
                &&!com.huntersandgates.phone.PhoneAirService.execute(fixture.intruder.player,purchase).ok(),
                "The read-only aircraft quote is owner-bound and cannot charge a different player");
        var bought=com.huntersandgates.phone.PhoneAirService.execute(fixture.owner.player,purchase);
        helper.assertTrue(bought.ok()&&PlayerGuildFunds.balance(fixture.owner.player)==before-purchase.row().fare(),
                "Phone purchase uses the exact native aircraft registration and shared gold");
        UUID id=bought.tripId();fixture.vehicles.add(id);
        Vec3 collection = PrivateAircraftService.collectionPosition(fixture.facility);
        BlockPos obstruction = BlockPos.containing(collection).above(); fixture.level.setBlock(obstruction, Blocks.STONE.defaultBlockState(), 2);
        int loaded = fixture.level.getChunkSource().getLoadedChunksCount();
        helper.assertTrue(!PrivateAircraftService.collect(fixture.owner.player,id).ok()
                        && TransportService.state(fixture.level.getServer()).vehicle(id).status() == VehicleStatus.STORED
                        && fixture.level.getChunkSource().getLoadedChunksCount() == loaded,
                "Obstructed native collection neither publishes a body nor loads remote chunks");
        fixture.level.setBlock(obstruction, Blocks.AIR.defaultBlockState(), 2);
        var collect=com.huntersandgates.phone.PhoneAirService.aircraft(fixture.owner.player).stream()
                .filter(o->o.choice()!=null&&o.choice().action()==com.huntersandgates.phone.PhoneTravel.Action.COLLECT_AIRCRAFT
                        &&id.equals(o.choice().registration())).findFirst().orElseThrow();
        helper.assertTrue(com.huntersandgates.phone.PhoneAirService.execute(fixture.owner.player,collect).ok()
                &&!com.huntersandgates.phone.PhoneAirService.execute(fixture.owner.player,collect).ok(),
                "The phone collects the original native aircraft and refuses repeated collection");
        var plane = fixture.body(id); helper.assertTrue(plane!=null&&SimplePlanesAdapter.matches(plane,model),
                "Collection uses the exact visible native aircraft entity type: "+fixture.visibility(id));
        ItemStack cargo = new ItemStack(Items.EMERALD,19); cargo.set(DataComponents.CUSTOM_NAME,Component.literal("Native private air cargo"));
        chest(plane).itemStackHandler.setStackInSlot(0,cargo.copy());
        furnace(plane).burnTime = 733; furnace(plane).burnTimeTotal = 1600; plane.setHealth(7);
        helper.assertTrue(!plane.canAddUpgrade(SimplePlanesUpgrades.FOLDING.get()), "A registered native aircraft cannot also become an unregistered portable copy");
        fixture.intruder.player.setPos(collection.add(8,0,0)); fixture.owner.player.setPos(collection.add(-8,0,0));
        helper.assertTrue(plane.interact(fixture.intruder.player,InteractionHand.MAIN_HAND)==InteractionResult.FAIL
                        && !fixture.intruder.player.startRiding(plane,true), "A forged direct native interaction or forced mount cannot bypass registered keys");
        helper.assertTrue(fixture.owner.player.startRiding(plane,true), "The registered owner can pilot the real native entity");
        helper.assertTrue(VehicleOwnershipService.keys(fixture.owner.player,id,true,fixture.intruder.player.getUUID(),true).ok()
                        && fixture.intruder.player.startRiding(plane,true), "An explicitly granted named key permits a real passenger seat");
        var ownerFuel=new PlaneInventoryContainer(60,fixture.owner.player.getInventory(),plane);
        var ownerCargo=new StorageContainer(61,fixture.owner.player.getInventory(),chest(plane).itemStackHandler,"minecraft:chest",1);
        var guestFuel=new PlaneInventoryContainer(62,fixture.intruder.player.getInventory(),plane);
        var guestCargo=new StorageContainer(63,fixture.intruder.player.getInventory(),chest(plane).itemStackHandler,"minecraft:chest",1);
        var guestParts=new ModifyUpgradesContainer(64,fixture.intruder.player.getInventory(),plane.getId());
        helper.assertTrue(ownerFuel.stillValid(fixture.owner.player)&&ownerCargo.stillValid(fixture.owner.player)
                        &&guestFuel.stillValid(fixture.intruder.player)&&guestCargo.stillValid(fixture.intruder.player)&&!guestParts.stillValid(fixture.intruder.player),
                "Actual keyed native fuel and cargo menus work, while a passenger key cannot remove the owner's installed parts");
        new ChangeThrottlePacket(ChangeThrottlePacket.Direction.UP).handle(context(fixture.intruder.player));
        helper.assertTrue(plane.getThrottle()==0, "A keyed passenger cannot forge the pilot's native throttle packet");
        new RotationPacket(MathUtil.toQuaternionf(90,0,0)).handle(context(fixture.intruder.player));
        helper.assertTrue(Math.abs(Mth.wrapDegrees(plane.getYRot()-PrivateAircraftService.collectionYaw(fixture.facility)))<.01,
                "The native rotation packet also requires the current controlling pilot");
        new ChangeThrottlePacket(ChangeThrottlePacket.Direction.UP).handle(context(fixture.owner.player));
        helper.assertTrue(plane.getThrottle()==1, "The authenticated native pilot packet reaches the unmodified throttle implementation");
        throttle(fixture.owner.player,plane,0);
        helper.assertTrue(VehicleOwnershipService.keys(fixture.owner.player,id,true,fixture.intruder.player.getUUID(),false).ok()
                        &&!guestFuel.stillValid(fixture.intruder.player)&&!guestCargo.stillValid(fixture.intruder.player),
                "Revoked keys immediately close the real native fuel and cargo menus while their passenger is still seated");
        fixture.intruder.player.stopRiding(); fixture.owner.player.stopRiding();
        helper.assertTrue(!fixture.intruder.player.startRiding(plane,true), "Revoked keys immediately stop another native boarding attempt");
        var other=SimplePlanesAdapter.create(fixture.level,UUID.randomUUID(),model,collection.add(6,0,0),0);
        try{
            helper.assertTrue(fixture.level.addFreshEntity(other)&&fixture.owner.player.startRiding(other,true),"A separate unregistered native aircraft supplies an actual negative menu control");
            helper.assertTrue(!ownerFuel.stillValid(fixture.owner.player)&&!ownerCargo.stillValid(fixture.owner.player),
                    "Switching native aircraft cannot keep the first aircraft's fuel or chest inventory open");
        }finally{fixture.owner.player.stopRiding();other.discard();}
        int[] ticks={0}; boolean[] done={false}; CompoundTag[] firstNative={null};
        return ()->{
            if(done[0])return;
            try{
                ticks[0]++;
                if(ticks[0]==25){
                    var original=fixture.body(id); firstNative[0]=SimplePlanesAdapter.capture(original);
                    var storedResult=PrivateAircraftService.store(fixture.owner.player,id,fixture.facility.id());
                    helper.assertTrue(storedResult.ok() && original.isRemoved(),
                            "A landed stopped native aircraft can enter its completed air facility storage: "+storedResult.message()
                                    +"; position="+original.position()+", apron="+collection+", ground="+original.onGround()
                                    +", throttle="+original.getThrottle()+", motion="+original.getDeltaMovement()+", passengers="+original.getPassengers().size());
                    fixture.noDrops(helper); var stored=TransportService.state(fixture.level.getServer()).vehicle(id);
                    helper.assertTrue(stored.condition()==70 && stored.owner().id().equals(fixture.owner.player.getUUID()), "Native damage and registered ownership survive hangar storage");
                    fixture.reload(helper); var after=TransportService.state(fixture.level.getServer()).vehicle(id);
                    helper.assertTrue(after.nativeData().equals(stored.nativeData()), "The full native society checkpoint preserves aircraft upgrades and fuel byte-for-byte");
                    helper.assertTrue(PrivateAircraftService.collect(fixture.owner.player,id).ok(), "The restored registration collects one native body");
                    assertContents(helper,fixture.body(id),cargo,firstNative[0]);
                    var stale=SimplePlanesAdapter.restore(fixture.level,after.entityId(),model,firstNative[0],collection,PrivateAircraftService.collectionYaw(fixture.facility));
                    helper.assertTrue(!PrivateAircraftService.joined(fixture.level,stale), "The old pre-storage native generation cannot join after collection");
                    stale.getPersistentData().remove(SimplePlanesAdapter.VEHICLE_TAG); stale.discard();
                    helper.assertTrue(!PrivateAircraftService.collect(fixture.owner.player,id).ok(), "Repeated collection cannot publish a duplicate aircraft");
                }
                if(ticks[0]==55){
                    CompoundTag current=SimplePlanesAdapter.capture(fixture.body(id));
                    helper.assertTrue(PrivateAircraftService.store(fixture.owner.player,id,fixture.facility.id()).ok(), "A second ordinary storage cycle preserves the single registration");
                    long balance=PlayerGuildFunds.balance(fixture.owner.player);
                    long fee=TransportService.state(fixture.level.getServer()).vehicle(id).purchasePrice()*30/500;
                    helper.assertTrue(PrivateAircraftService.repair(fixture.owner.player,id).ok()&&PlayerGuildFunds.balance(fixture.owner.player)==balance-fee,
                            "Actual native health repair charges the existing owner account once");
                    current.putInt("health",current.getInt("max_health"));
                    helper.assertTrue(PrivateAircraftService.collect(fixture.owner.player,id).ok(), "The paid native repair returns the same aircraft registration");
                    assertContents(helper,fixture.body(id),cargo,current); fixture.noDrops(helper);
                    helper.assertTrue(fixture.level.getEntitiesOfClass(PlaneEntity.class,new AABB(collection,collection).inflate(24)).size()==1,
                            "Only one live native plane or helicopter exists for this registered body");
                    done[0]=true; fixture.close(); helper.succeed();
                }
            }catch(Exception|Error failure){done[0]=true;fixture.close();rethrow(failure);}
        };
    }
    private static void assertContents(GameTestHelper helper,PlaneEntity plane,ItemStack cargo,CompoundTag expected){
        var actual=chest(plane).itemStackHandler.getStackInSlot(0);
        helper.assertTrue(actual.getCount()==cargo.getCount()&&ItemStack.isSameItemSameComponents(actual,cargo),"Native cargo count and custom components survive exactly");
        helper.assertTrue(SimplePlanesAdapter.capture(plane).getCompound("upgrades").equals(expected.getCompound("upgrades"))
                        &&plane.getHealth()==expected.getInt("health"),"Fuel items, partially burned fuel, native installed components and damage are not refilled by collection");
    }
    private static void flight(GameTestHelper helper,boolean helicopter,int x)throws Exception{
        var fixture=new Fixture(helper,helicopter?FacilityKind.HELIPAD:FacilityKind.AIRPORT,x);
        afterEntityChunksReady(helper,fixture,()->beginFlight(helper,fixture,helicopter));
    }
    private static TickAction beginFlight(GameTestHelper helper,Fixture fixture,boolean helicopter)throws Exception{
        String model=helicopter?SimplePlanesAdapter.HELICOPTER:SimplePlanesAdapter.PLANE;UUID id=fixture.purchase(helper,model);
        helper.assertTrue(PrivateAircraftService.collect(fixture.owner.player,id).ok(),"The real generated apron publishes the purchased native aircraft");
        var plane=fixture.body(id);helper.assertTrue(plane!=null,"The actual native body is visible after ready chunk publication: "+fixture.visibility(id));
        UUID nativeId=plane.getUUID();
        ItemStack luggage=new ItemStack(Items.DIAMOND_PICKAXE);luggage.setDamageValue(31);
        luggage.set(DataComponents.CUSTOM_NAME,Component.literal("Original private-flight luggage"));
        chest(plane).itemStackHandler.setStackInSlot(0,luggage.copy());
        Vec3 initial=plane.position();fixture.owner.player.setPos(initial.add(-8,0,0));
        helper.assertTrue(fixture.owner.player.startRiding(plane,true)&&!plane.isCreative(),"A real survival native player pilots without creative fuel bypass");
        int[] ticks={0};boolean[] done={false},airborne={false};double[] peak={initial.y},distance={0};int[] landingAt={-1};
        int[] groundedAt={-1};String[] firstContact={null};
        return ()->{
            if(done[0])return;
            try{
                ticks[0]++;peak[0]=Math.max(peak[0],plane.getY());distance[0]=Math.max(distance[0],plane.position().distanceTo(initial));
                helper.assertTrue(!plane.isRemoved()&&plane.getHealth()==plane.getMaxHealth(),"Native controlled takeoff/landing retains the real aircraft without collision damage");
                helper.assertTrue(plane.getUUID().equals(nativeId)&&plane.getControllingPassenger()==fixture.owner.player,
                        "The original registered native body and authenticated pilot own the entire flight");
                if(landingAt[0]<0){
                    throttle(fixture.owner.player,plane,5);
                    if(helicopter){
                        new MoveHeliUpPacket(true).handle(context(fixture.owner.player));
                        if(plane.getY()>initial.y+6){
                            airborne[0]=true;fixture.owner.player.xxa=-.5F;
                            new MoveHeliUpPacket(false).handle(context(fixture.owner.player));
                            if(plane.getY()>initial.y+9&&Math.abs(Mth.wrapDegrees(plane.getYRot()-PrivateAircraftService.collectionYaw(fixture.facility)))>=20){landingAt[0]=ticks[0];fixture.owner.player.xxa=0;}
                        }
                    }else{
                        byte pitch=(byte)(plane.getXRot()<14?1:0);new PitchPacket(pitch).handle(context(fixture.owner.player));
                        if(plane.getY()>initial.y+5&&plane.position().distanceTo(initial)>28){airborne[0]=true;landingAt[0]=ticks[0];}
                    }
                }else{
                    throttle(fixture.owner.player,plane,0);
                    if(helicopter)new MoveHeliUpPacket(false).handle(context(fixture.owner.player));
                    else{
                        float target=-3;byte pitch=(byte)(plane.getXRot()<target-1?1:plane.getXRot()>target+1?-1:0);
                        new PitchPacket(pitch).handle(context(fixture.owner.player));
                    }
                    if(plane.onGround()){
                        if(groundedAt[0]<0)groundedAt[0]=plane.tickCount;
                        if(firstContact[0]==null)firstContact[0]=landingState(fixture,plane);
                    }else groundedAt[0]=-1;
                    // A collision can zero native velocity on the touchdown
                    // frame while the body still moved materially that tick.
                    // Observe continuing native grounded ticks before asking
                    // the normal storage owner to accept a stopped aircraft.
                    if(groundedAt[0]>=0&&plane.tickCount>=groundedAt[0]+5&&ticks[0]>landingAt[0]+20
                            &&plane.getDeltaMovement().lengthSqr()<.003){
                        helper.assertTrue(airborne[0]&&peak[0]>initial.y+(helicopter?8:5)
                                        &&(helicopter?Math.abs(Mth.wrapDegrees(plane.getYRot()-PrivateAircraftService.collectionYaw(fixture.facility)))>5:distance[0]>28),
                                "The native body really takes off, responds to steering and reaches a controlled landing");
                        var engine=furnace(plane);helper.assertTrue(engine.itemStackHandler.getStackInSlot(0).getCount()<16&&engine.burnTime<engine.burnTimeTotal,
                                "The real furnace engine consumed inventory fuel and advanced its native burn timer");
                        helper.assertTrue(plane.getPersistentData().getDouble(SimplePlanesAdapter.DISTANCE)>8,
                                "The single vehicle registration measures actual native movement");
                        var carried=chest(plane).itemStackHandler.getStackInSlot(0);
                        helper.assertTrue(carried.getCount()==luggage.getCount()&&ItemStack.isSameItemSameComponents(carried,luggage),
                                "The actual native flight preserves the original worn and named luggage");
                        com.mojang.logging.LogUtils.getLogger().info("Native private-air landing {}: first_contact=[{}], settled=[{}]",model,firstContact[0],landingState(fixture,plane));
                        new PitchPacket((byte)0).handle(context(fixture.owner.player));fixture.owner.player.stopRiding();
                        if(helicopter){
                            CompoundTag landed=SimplePlanesAdapter.capture(plane);
                            var stored=PrivateAircraftService.store(fixture.owner.player,id,fixture.facility.id());
                            helper.assertTrue(stored.ok(),"The helicopter returns to normal helipad storage after its real flight: "+stored.message()+"; "+landingState(fixture,plane));
                            var registration=TransportService.state(fixture.level.getServer()).vehicle(id);
                            helper.assertTrue(registration.status()==VehicleStatus.STORED&&registration.entityId().equals(nativeId)
                                            &&registration.owner().id().equals(fixture.owner.player.getUUID())&&plane.isRemoved()
                                            &&TagParser.parseTag(registration.nativeData()).equals(landed),
                                    "Ordinary post-flight storage preserves the original identity and exact native fuel, luggage, components and health");
                            fixture.noDrops(helper);
                            var recollected=PrivateAircraftService.collect(fixture.owner.player,id);
                            helper.assertTrue(recollected.ok(),"The same landed helicopter can be collected normally: "+recollected.message());
                            var restored=fixture.body(id);
                            helper.assertTrue(restored!=null&&restored!=plane&&restored.getUUID().equals(nativeId),
                                    "Post-flight collection publishes one new native body for the same original registration");
                            assertContents(helper,restored,luggage,landed);fixture.noDrops(helper);
                        }
                        done[0]=true;fixture.close();helper.succeed();
                    }
                }
                if(ticks[0]>=1350)helper.fail("Native private air trial incomplete: type="+model+" pos="+plane.position()+" velocity="+plane.getDeltaMovement()+" throttle="+plane.getThrottle()
                        +" pitch="+plane.getXRot()+" nativeTicks="+plane.tickCount+" peak="+peak[0]+" distance="+distance[0]+" landing="+landingAt[0]+" ground="+plane.onGround());
            }catch(Exception|Error failure){done[0]=true;fixture.close();rethrow(failure);}
        };
    }
    private static String landingState(Fixture fixture,PlaneEntity plane){
        return "native_tick="+plane.tickCount+", position="+plane.position()+", motion="+plane.getDeltaMovement()
                +", moved_sqr="+plane.position().distanceToSqr(new Vec3(plane.xo,plane.yo,plane.zo))
                +", ground="+plane.onGround()+", throttle="+plane.getThrottle()+", stopped="+SimplePlanesAdapter.stoppedOnGround(plane)
                +", apron_distance_sqr="+plane.position().distanceToSqr(PrivateAircraftService.collectionPosition(fixture.facility))
                +", pilot_distance_sqr="+fixture.owner.player.distanceToSqr(plane)+", passengers="+plane.getPassengers().size();
    }
    private static void throttle(ServerPlayer player,PlaneEntity aircraft,int desired){
        for(int i=0;i<10&&aircraft.getThrottle()!=desired;i++)new ChangeThrottlePacket(aircraft.getThrottle()<desired?ChangeThrottlePacket.Direction.UP:ChangeThrottlePacket.Direction.DOWN).handle(context(player));
    }
    @FunctionalInterface private interface TickAction { void run() throws Exception; }
    @FunctionalInterface private interface ReadyAction { TickAction run() throws Exception; }
    /** Forced block chunks are not yet entity-visible until their native IO promotion completes. */
    private static void afterEntityChunksReady(GameTestHelper helper,Fixture fixture,ReadyAction action){
        boolean[] stopped={false};int[] waited={0};TickAction[] ticking={null};long started=System.nanoTime();
        // Register once before GameTestInfo starts iterating its scheduled map.
        // Installing another onEachTick from a running callback mutates that
        // native fastutil iterator and can crash the entire GameTest server.
        helper.onEachTick(()->{
            if(stopped[0])return;
            try{
                if(ticking[0]!=null){ticking[0].run();return;}
                if(!fixture.entityChunksReady()){
                    // GameTestServer runs without a 50ms pacing delay. In the
                    // full CI suite, 180 ticks took only half a second while
                    // native entity storage was still completing its real IO.
                    // Wait for that IO, separately from the unchanged flight
                    // and lifecycle tick limits; never manufacture visibility.
                    if(++waited[0]>=4000||System.nanoTime()-started>=java.util.concurrent.TimeUnit.SECONDS.toNanos(30))
                        helper.fail("Native aircraft fixture entity chunks did not become ready: "+fixture.facility.id()
                                +", polls="+waited[0]+", elapsed_ms="+(System.nanoTime()-started)/1_000_000+", "+fixture.readiness());
                    // Match the existing native traffic-spacing preparation:
                    // service queued native work for at most one ordinary tick,
                    // then let the next normal entity-manager tick admit its IO.
                    // Neither the original 4000 polls nor the 30-second cap changes.
                    long sliceEnd=Math.min(started+java.util.concurrent.TimeUnit.SECONDS.toNanos(30),System.nanoTime()+50_000_000L);
                    fixture.level.getServer().managedBlock(()->fixture.entityChunksReady()||System.nanoTime()>=sliceEnd);
                    return;
                }
                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_AIRCRAFT_READY facility={} polls={} elapsed_ms={} {}",
                        fixture.facility.id(),waited[0],(System.nanoTime()-started)/1_000_000,fixture.readiness());
                ticking[0]=action.run();
            }catch(Exception|Error failure){stopped[0]=true;fixture.close();rethrow(failure);}
        });
    }
    private static FurnaceEngineUpgrade furnace(PlaneEntity plane){return(FurnaceEngineUpgrade)plane.engineUpgrade;}
    private static ChestUpgrade chest(PlaneEntity plane){return(ChestUpgrade)plane.upgrades.get(SimplePlanesRegistries.UPGRADE_TYPE.getKey(SimplePlanesUpgrades.CHEST.get()));}
    private static IPayloadContext context(ServerPlayer player){
        return(IPayloadContext)Proxy.newProxyInstance(IPayloadContext.class.getClassLoader(),new Class[]{IPayloadContext.class},(proxy,method,args)->switch(method.getName()){
            case "player"->player;
            case "flow"->PacketFlow.SERVERBOUND;
            case "listener"->player.connection;
            case "enqueueWork"->{if(args[0]instanceof Runnable task){task.run();yield CompletableFuture.completedFuture(null);}yield CompletableFuture.completedFuture(((Supplier<?>)args[0]).get());}
            case "toString"->"Actual native air packet test context";
            default->throw new UnsupportedOperationException(method.toString());
        });
    }
    private static void rethrow(Throwable failure){if(failure instanceof RuntimeException runtime)throw runtime;if(failure instanceof Error error)throw error;throw new AssertionError(failure);}
    private static final class Fixture implements AutoCloseable{
        final NativeSocietyCityLifeGameTests.Fixture society;final ServerLevel level;final TestHunters owner,intruder;
        final InfrastructurePlan.Facility facility;final Set<Long> chunks=new HashSet<>();final Set<UUID> vehicles=new HashSet<>();boolean closed;
        Fixture(GameTestHelper helper,FacilityKind kind,int x)throws Exception{
            society=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=society.level;
            owner=TestHunters.unawakened(helper);intruder=TestHunters.unawakened(helper);society.registerPlayer(owner.player);society.registerPlayer(intruder.player);
            owner.state().golds=1_000_000;intruder.state().golds=1_000_000;
            int z=804864;var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
            facility=new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(Locale.ROOT)+"/0",new SiteKey(0,0),kind,box,71,Direction.EAST,
                    InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,box,71));
            var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
            var plan=(InfrastructurePlan)constructor.newInstance(29L,"a".repeat(64),"b".repeat(64),List.of(facility),List.of(),List.of());var saved=InfrastructureSavedData.create(plan);
            try{
                // Submit the original airport footprint before materializing it so
                // native entity readiness for its last chunks can progress during
                // the same required construction work, without extending setup.
                if(kind==FacilityKind.AIRPORT)for(int cx=box.minX()>>4;cx<=box.maxX()>>4;cx++)for(int cz=box.minZ()>>4;cz<=box.maxZ()>>4;cz++){
                    level.setChunkForced(cx,cz,true);chunks.add(ChunkPos.asLong(cx,cz));
                }
                for(int cx=box.minX()>>4;cx<=box.maxX()>>4;cx++)for(int cz=box.minZ()>>4;cz<=box.maxZ()>>4;cz++){
                    if(kind!=FacilityKind.AIRPORT){level.setChunkForced(cx,cz,true);chunks.add(ChunkPos.asLong(cx,cz));}
                    var proto=RoadFurnitureGameTests.chunk(level,new ChunkPos(cx,cz));
                    for(int xx=cx*16;xx<cx*16+16;xx++)for(int zz=cz*16;zz<cz*16+16;zz++)for(int y=64;y<70;y++)proto.setBlockState(new BlockPos(xx,y,zz),Blocks.STONE.defaultBlockState(),false);
                    InfrastructureGeneration.build(proto,plan);
                    for(int xx=Math.max(cx*16,box.minX());xx<=Math.min(cx*16+15,box.maxX());xx++)for(int zz=Math.max(cz*16,box.minZ());zz<=Math.min(cz*16+15,box.maxZ());zz++)
                        for(int y=64;y<=facility.maximumY();y++){
                            var at=new BlockPos(xx,y,zz);level.setBlock(at,proto.getBlockState(at),2);var source=proto.getBlockEntity(at);var live=level.getBlockEntity(at);
                            if(source!=null&&live!=null)live.loadWithComponents(source.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
                        }
                    saved.markComplete(cx,cz);
                }
                society.active.put(level,saved);society.state.bind(plan.fingerprint());society.state.registerFacility(facility.id(),kind.name(),0,0,facility.address());
                owner.player.setPos(Vec3.atBottomCenterOf(facility.entrance()));intruder.player.setPos(owner.player.position().add(0,0,8));
                if(kind!=FacilityKind.AIRPORT)helper.assertTrue(CityLifeService.purchase(owner.player,facility.id(),society.state.property(facility.id()).version()).ok(),"The real native gold account purchases the completed private air property");
            }catch(Exception|Error failure){
                try{close();}catch(Exception|Error cleanupFailure){if(cleanupFailure!=failure)failure.addSuppressed(cleanupFailure);}
                throw failure;
            }
        }
        UUID purchase(GameTestHelper helper,String model){
            long fee=PrivateAircraftService.OFFERS.stream().filter(o->o.model().equals(model)).findFirst().orElseThrow().price();long before=PlayerGuildFunds.balance(owner.player);
            helper.assertTrue(!PrivateAircraftService.purchase(owner.player,facility.id(),model,fee+1).ok()&&PlayerGuildFunds.balance(owner.player)==before,
                    "An aircraft purchase requires the exact displayed price before native gold is charged");
            var bought=PrivateAircraftService.purchase(owner.player,facility.id(),model,fee);
            helper.assertTrue(bought.ok()&&PlayerGuildFunds.balance(owner.player)==before-fee,"One paid native aircraft purchase uses the existing shared wallet: "+bought.message());
            vehicles.add(bought.tripId());return bought.tripId();
        }
        PlaneEntity body(UUID id){var v=TransportService.state(level.getServer()).vehicle(id);return(PlaneEntity)level.getEntity(v.entityId());}
        boolean entityChunksReady(){return chunks.stream().allMatch(key->level.areEntitiesLoaded(key)
                &&level.isPositionEntityTicking(new BlockPos(ChunkPos.getX(key)*16+8,facility.groundY()+1,ChunkPos.getZ(key)*16+8)));}
        String readiness(){return "chunks="+chunks.size()+", pending="+chunks.stream().filter(key->!level.areEntitiesLoaded(key)
                ||!level.isPositionEntityTicking(new BlockPos(ChunkPos.getX(key)*16+8,facility.groundY()+1,ChunkPos.getZ(key)*16+8)))
                .limit(8).map(key->new ChunkPos(key)+"/loaded="+level.areEntitiesLoaded(key)+"/ticking="
                        +level.isPositionEntityTicking(new BlockPos(ChunkPos.getX(key)*16+8,facility.groundY()+1,ChunkPos.getZ(key)*16+8))).toList();}
        String visibility(UUID id){var v=TransportService.state(level.getServer()).vehicle(id);return "registration="+v+" ready="+entityChunksReady()
                +" anchor="+PrivateAircraftService.collectionPosition(facility)+" body="+(v==null?null:level.getEntity(v.entityId()));}
        void noDrops(GameTestHelper helper){Vec3 anchor=PrivateAircraftService.collectionPosition(facility);helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class,new AABB(anchor,anchor).inflate(24)).isEmpty(),"Storage does not drop another copy of native fuel, installed parts or cargo");}
        void reload(GameTestHelper helper)throws Exception{
            var load=HunterSocietySavedData.class.getDeclaredMethod("load",CompoundTag.class,HolderLookup.Provider.class);load.setAccessible(true);
            var restored=(SocietyServicesCarrier)load.invoke(null,society.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            helper.assertTrue(restored.hg$getQuarantinedServices()==null&&restored.hg$getServices()!=null,"The real native save envelope accepts all aircraft ownership and native component records");
            society.carrier.hg$setServices(restored.hg$getServices());
        }
        public void close(){if(closed)return;closed=true;owner.player.stopRiding();intruder.player.stopRiding();
            for(UUID id:vehicles){var v=TransportService.state(level.getServer()).vehicle(id);var body=v==null?null:level.getEntity(v.entityId());if(body!=null){body.getPersistentData().remove(SimplePlanesAdapter.VEHICLE_TAG);body.discard();}}
            for(long key:chunks)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);owner.close();intruder.close();society.close();
        }
    }
}
