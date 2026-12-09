package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.country.*;
import com.huntersandgates.society.*;
import com.huntersandgates.society.commerce.*;
import com.huntersandgates.transport.*;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.vehicle.*;
import com.huntersandgates.worldgen.*;
import com.nexshey.huntersociety.data.*;
import java.util.*;
import java.nio.file.Files;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;

/** Authored finite road component: real national bounds and native road/body
 * physics, stationary observers, original paid item and wallet. This is not
 * normal generated-city admission or an actual process-restart qualification. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeRegionalFreightRoadGameTests {
    @GameTest(template="empty",batch="huntersgates_regional_freight_road",timeoutTicks=26000)
    public static void physicalRegionalMarketLotTravelsAcrossRealCountryBoundary(GameTestHelper h)throws Exception{
        run(h,false);
    }
    @GameTest(template="empty",batch="huntersgates_regional_freight_resume",timeoutTicks=26000)
    public static void physicalRegionalMarketFreightRetainsCargoThroughVisibleHoldAndViewResume(GameTestHelper h)throws Exception{
        run(h,true);
    }
    private static void run(GameTestHelper h,boolean stress)throws Exception{
        var work=new Work(h,stress);
        h.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo t){}
            public void testPassed(GameTestInfo t,GameTestRunner r){work.close();}
            public void testFailed(GameTestInfo t,GameTestRunner r){work.close();}
            public void testAddedForRerun(GameTestInfo a,GameTestInfo b,GameTestRunner r){work.close();}
        });
        h.onEachTick(()->{
            try{work.tick();}catch(Exception failure){work.close();throw new IllegalStateException(work.diagnostic(),failure);}
        });
    }

    private static final class Work implements AutoCloseable {
        final GameTestHelper h;
        final NativeSocietyCityLifeGameTests.Fixture owner;
        final ServerLevel level;
        final boolean stress;
        final Map<BlockPos,net.minecraft.world.level.block.state.BlockState> barrier=new LinkedHashMap<>();
        final Set<Long> chunks=new TreeSet<>(),addedTickets=new HashSet<>();
        final List<TestHunters> observers=new ArrayList<>();
        Map countryCache,roadCache,trafficCache;Object oldCountry,oldRoad,oldTraffic;
        boolean countryInstalled,roadInstalled,trafficInstalled,closed,began,roundTrip;
        CountryState countries;
        InfrastructurePlan plan;
        InfrastructurePlan.Facility from,to;
        RoadConstructionPlan roads;
        RoadVehicleRoute.Path path;
        TestHunters seller;
        SocietyHunterProfile buyer;
        CommerceState.Lot lot;
        ItemStack exact;
        UUID tripId,parcelId,bodyId;
        Entity originalBody;
        Vec3 previous;
        long previousTick,gameplayStart,originalGold,fare;
        int ticks,samples;
        long observedMarketIncome,marketIncomeEvents,marketBefore,marketExpected,marketCycle;
        String marketObservationFailure;
        NativeMarketIncomeObservation.Observer marketObserver;
        long fareBalance(){return Math.addExact(originalGold-fare,observedMarketIncome);}
        void observeNativeIncome(){
            marketObserver=new NativeMarketIncomeObservation.Observer(){
                public void before(long cycle){
                    if(marketObservationFailure!=null)return;
                    if(owner.data.getHunterProfile(buyer.hunterId)!=buyer||marketBefore!=0){marketObservationFailure="Native buyer changed or nested market call";return;}
                    marketBefore=buyer.marketGold;marketCycle=cycle;
                    try{
                        // Exact pinned SLHS runDaily rule, checked against its
                        // complete actual before/after call. No income is minted.
                        if(marketBefore<=0)throw new IllegalStateException("Native fixture wallet unexpectedly empty");
                        long cap=Math.max(2000,Math.addExact(Math.multiplyExact(buyer.marketValue,2),Math.multiplyExact(buyer.dailySalary,30)));
                        marketExpected=Math.min(cap,Math.addExact(marketBefore,Math.max(20,buyer.dailySalary)));
                    }catch(RuntimeException error){marketObservationFailure=error.toString();}
                }
                public void after(long cycle){
                    if(marketObservationFailure!=null)return;
                    if(marketBefore<=0||cycle!=marketCycle||owner.data.getHunterProfile(buyer.hunterId)!=buyer||buyer.marketGold!=marketExpected){
                        marketObservationFailure="Original native market call changed other buyer money: before="+marketBefore+" expected="+marketExpected+" actual="+buyer.marketGold;return;
                    }
                    observedMarketIncome=Math.addExact(observedMarketIncome,marketExpected-marketBefore);marketIncomeEvents++;marketBefore=0;
                }
            };
            NativeMarketIncomeObservation.register(level.getServer(),marketObserver);
        }
        double walked;
        int stressPhase;
        int observedStuck;
        long retiredTicks;
        long pausedAt;
        Vec3 retainedPosition;
        String retainedNative;
        TransportState.Options drivingOptions;

        @SuppressWarnings("unchecked") Work(GameTestHelper h,boolean stress)throws Exception{
            this.h=h;this.stress=stress;owner=new NativeSocietyCityLifeGameTests.Fixture(h,false);level=owner.level;
            try{
                long seed=223;var config=new CountryConfig(2,1024,0,1_300_000,1_300_000);
                countries=new CountryState(seed,config);
                var countryField=CountryServer.class.getDeclaredField("ACTIVE");countryField.setAccessible(true);countryCache=(Map)countryField.get(null);
                oldCountry=CountryServer.data(level.getServer());countryCache.put(level.getServer(),new CountrySavedData(countries));countryInstalled=true;
                var terrain=CityTerrainSurvey.survey(seed,countries.countries(),(x,z)->new CityTerrainSurvey.Heights(72,72));
                var cities=CitySitePlan.of(seed,terrain.countries());var graph=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
                plan=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,graph,List.of(),true,true,true).withRegionalFreight();
                h.assertTrue(plan.repairSupplier().orElseThrow().municipalRegionalFreight(),"The declared fixture uses the original fresh physical-freight policy");
                from=plan.facilities().stream().filter(f->f.countryId()==0&&f.kind()==FacilityKind.AUCTION_HOUSE).findFirst().orElseThrow();
                to=plan.facilities().stream().filter(f->f.countryId()==1&&f.kind()==FacilityKind.AUCTION_HOUSE).findFirst().orElseThrow();
                h.assertTrue(countries.country(0).bounds().contains(from.entrance().getX(),from.entrance().getZ())
                        &&countries.country(1).bounds().contains(to.entrance().getX(),to.entrance().getZ()),"Both real market entrances stand inside their original separate national bounds");
                var access=RoadAccessPlanner.create(graph,List.of(),plan,terrain.countries());
                roads=RoadConstructionPlan.create(graph,cities,terrain,access,List.of(),(x,z)->new CityTerrainSurvey.Heights(70,70));
                path=new RoadVehicleRoute(roads).route(new RoadNetworkPlan.Point(from.entrance().getX(),from.entrance().getZ()),
                        new RoadNetworkPlan.Point(to.entrance().getX(),to.entrance().getZ())).orElseThrow();
                h.assertTrue(path.distance()>500&&path.distance()<4096,"The component traverses a bounded genuine inter-country road, rather than relabelled nearby endpoints");
                chunks.addAll(RoadConstructionServer.requiredChunks(path.points()));
                for(var f:List.of(from,to))for(int x=f.footprint().minX()>>4;x<=f.footprint().maxX()>>4;x++)
                    for(int z=f.footprint().minZ()>>4;z<=f.footprint().maxZ()>>4;z++)chunks.add(ChunkPos.asLong(x,z));
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
                var built=(InfrastructurePlan)constructor.newInstance(seed,plan.geometryFingerprint(),plan.roadFingerprint(),List.of(from,to),List.of(),List.of());
                var infrastructure=InfrastructureSavedData.create(plan);var roadData=RoadConstructionSavedData.create(roads);
                for(long key:chunks){
                    var pos=new ChunkPos(key);if(!level.getForcedChunks().contains(key)){level.setChunkForced(pos.x,pos.z,true);addedTickets.add(key);}
                    var generated=RoadFurnitureGameTests.chunk(level,pos);
                    for(int x=pos.getMinBlockX();x<=pos.getMaxBlockX();x++)for(int z=pos.getMinBlockZ();z<=pos.getMaxBlockZ();z++)
                        for(int y=64;y<70;y++)generated.setBlockState(new BlockPos(x,y,z),Blocks.STONE.defaultBlockState(),false);
                    RoadConstruction.build(generated,roads);InfrastructureGeneration.build(generated,built);
                    for(int x=pos.getMinBlockX();x<=pos.getMaxBlockX();x++)for(int z=pos.getMinBlockZ();z<=pos.getMaxBlockZ();z++){
                        boolean facility=from.footprint().contains(x,z)||to.footprint().contains(x,z);
                        if(!facility&&roads.surface(x,z).isEmpty())continue;
                        for(int y=64;y<=Math.max(from.maximumY(),to.maximumY())+2;y++){
                            var at=new BlockPos(x,y,z);level.setBlock(at,generated.getBlockState(at),2);
                            var source=generated.getBlockEntity(at);var live=level.getBlockEntity(at);
                            if(source!=null&&live!=null)live.loadWithComponents(source.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
                        }
                    }
                    if(roads.reservesChunk(pos.x,pos.z)){roadData.markComplete(pos.x,pos.z,roads);level.getChunk(pos.x,pos.z).setData(RoadConstructionServer.CHUNK_PROOF,roads.fingerprint());}
                    if(built.reservesChunk(pos.x,pos.z))infrastructure.markComplete(pos.x,pos.z);
                }
                owner.active.put(level,infrastructure);owner.state.bind(plan.fingerprint());
                for(var f:List.of(from,to))owner.state.registerFacility(f.id(),f.kind().name(),f.countryId(),f.cityId(),f.address());
                var roadField=RoadConstructionServer.class.getDeclaredField("ACTIVE");roadField.setAccessible(true);roadCache=(Map)roadField.get(null);
                var active=Class.forName(RoadConstructionServer.class.getName()+"$Active").getDeclaredConstructor(RoadConstructionPlan.class,RoadConstructionSavedData.class,RoadConstructionServer.Diagnostics.class,RoadSurfacePalette.class);active.setAccessible(true);
                oldRoad=roadCache.put(level,active.newInstance(roads,roadData,new RoadConstructionServer.Diagnostics(true,0,0),RoadSurfacePalette.legacy()));roadInstalled=true;
                var trafficField=RoadTrafficServer.class.getDeclaredField("ACTIVE");trafficField.setAccessible(true);trafficCache=(Map)trafficField.get(null);
                oldTraffic=trafficCache.remove(level);trafficInstalled=true;
                for(double distance=0;distance<=path.distance()+80;distance+=80){
                    double along=Math.min(distance,path.distance());var at=path.sample(along,0);
                    var adjacent=path.sample(along<path.distance()?Math.min(path.distance(),along+1):Math.max(0,along-1),0);
                    double dx=adjacent.x()-at.x(),dz=adjacent.z()-at.z(),length=Math.hypot(dx,dz);
                    h.assertTrue(length>0,"Every fixed observer has a measured native road heading");
                    var feet=new BlockPos((int)Math.floor(at.x()-10*dz/length),(int)Math.floor(at.y())+12,(int)Math.floor(at.z()+10*dx/length));
                    long observerChunk=ChunkPos.asLong(feet.getX()>>4,feet.getZ()>>4);chunks.add(observerChunk);
                    if(!level.getForcedChunks().contains(observerChunk)){level.setChunkForced(feet.getX()>>4,feet.getZ()>>4,true);addedTickets.add(observerChunk);}
                    level.setBlockAndUpdate(feet.below(),Blocks.STONE.defaultBlockState());
                    var observer=TestHunters.unawakened(h);observers.add(observer);owner.registerPlayer(observer.player);
                    observer.player.setPos(Vec3.atBottomCenterOf(feet));level.addNewPlayer(observer.player);
                }
                seller=TestHunters.unawakened(h);owner.registerPlayer(seller.player);seller.state().golds=10_000;seller.player.setPos(Vec3.atBottomCenterOf(from.entrance()));
                buyer=new SocietyHunterProfile(UUID.randomUUID(),null,"Regional native freight buyer","E","Fighter");
                buyer.level=1;buyer.potential=50;buyer.awakeningPower=100;buyer.powerCeiling=500;buyer.marketGold=1000;
                // The native loader requires ambition in [1,100]; the bare
                // constructor leaves zero, which is not a stable saved profile.
                buyer.ambition=50;buyer.markIndependent();
                HunterProgressionRules.recalculatePower(buyer);owner.data.putHunterProfile(buyer);
                long cycle=CityLifeService.cycle(level.getServer());
                countries.enroll(seller.player.getUUID(),true,"",from.entrance().getX(),from.entrance().getZ(),true,null,cycle);
                countries.enroll(buyer.hunterId,false,"Test",to.entrance().getX(),to.entrance().getZ(),true,null,cycle);
                exact=new ItemStack(Items.DIAMOND_SWORD);exact.setDamageValue(37);var serial=new CompoundTag();serial.putUUID("original_serial",UUID.randomUUID());exact.set(DataComponents.CUSTOM_DATA,CustomData.of(serial));
            }catch(Exception|Error failure){close();throw failure;}
        }
        void tick()throws Exception{
            if(closed)return;
            if(++ticks>25000)throw new IllegalStateException("Regional native journey exceeded its bounded component budget");
            if(!began){
                h.assertTrue(ticks<=4000,"Original native entity IO readiness has a finite setup budget");
                if(!NativeFixtureReadiness.ready(level,List.copyOf(chunks),72))return;
                h.assertTrue(RoadConstructionServer.isReady(level,path.points())&&InfrastructureServer.isReady(level,from.id())&&InfrastructureServer.isReady(level,to.id()),"Original road and both physical market endpoints are genuinely commissioned");
                var commerce=SocietyServices.state(level.getServer()).commerce();seller.player.setItemSlot(EquipmentSlot.MAINHAND,exact.copy());
                var opened=CommerceService.openAuction(seller.player,owner.data,commerce,20,1);
                h.assertTrue(opened.ok()&&CommerceService.bidHunter(level.getServer(),owner.data,commerce,buyer.hunterId,opened.id(),20).ok(),"Declared setup acquires one exact finite item through the original funded native auction APIs");
                originalGold=buyer.marketGold;h.assertTrue(originalGold==980,"The original funded bid debits exactly twenty native gold before any road fare");
                lot=commerce.lot(opened.id());
                for(int i=0;i<64&&lot.status==CommerceState.LotStatus.AUCTION;i++)CommerceService.advance(level.getServer(),owner.data,commerce,lot.endsCycle,32);
                h.assertTrue(lot.status==CommerceState.LotStatus.IN_TRANSIT&&lot.roadFreight!=null&&buyer.marketGold<=980&&seller.player.getMainHandItem().isEmpty(),"The funded winning stack stays inaccessible at its original source pending physical freight");
                gameplayStart=level.getGameTime();began=true;return;
            }
            h.assertTrue(marketObservationFailure==null,"Exact native payroll observation: "+marketObservationFailure);
            h.assertTrue(level.getGameTime()-gameplayStart<=21000,"Native road travel has a finite ordinary-tick budget");
            var services=SocietyServices.state(level.getServer());var commerce=services.commerce();var transport=services.transport();
            CommerceService.advance(level.getServer(),owner.data,commerce,CityLifeService.cycle(level.getServer()),32);
            TransportService.advance(level.getServer(),owner.data,CityLifeService.cycle(level.getServer()),16);
            RoadTrafficServer.tick(level);CityFreightService.advance(level.getServer(),services.cityLife(),CityLifeService.cycle(level.getServer()),16);
            if(lot.roadFreight!=null&&lot.roadFreight.parcel()!=null&&tripId==null){
                parcelId=lot.roadFreight.parcel();tripId=services.cityLife().parcel(parcelId).trip();fare=transport.trip(tripId).paid();
                h.assertTrue(fare>0&&buyer.marketGold==fareBalance(),"The actual existing buyer wallet funds exactly one original road fare");
                observeNativeIncome();
            }
            var trip=tripId==null?null:transport.trip(tripId);
            if(stress&&trip!=null)stress(transport,trip);
            if(trip!=null&&trip.materialized()){
                var registration=transport.vehicle(trip.vehicle());var body=level.getEntity(registration.entityId());
                h.assertTrue(body!=null&&body.isAlive(),"The physical trip has its original living native vehicle");
                if(bodyId==null){bodyId=body.getUUID();originalBody=body;h.assertTrue(body.distanceToSqr(Vec3.atBottomCenterOf(from.entrance()))<16*16,"The native carrier starts at its actual recorded source market");}
                if(stressPhase==5){
                    h.assertTrue(body!=originalBody&&originalBody.isRemoved()&&bodyId.equals(body.getUUID())
                            &&body.position().distanceToSqr(retainedPosition)<=4&&body.getPersistentData().getLong("huntersgates_generation")==2,
                            "Only native retirement permits a new view, with the same UUID at its actual retained pose");
                    originalBody=body;previous=retainedPosition;previousTick=level.getGameTime()-1;stressPhase=6;
                }
                if(body!=originalBody||!bodyId.equals(body.getUUID()))com.mojang.logging.LogUtils.getLogger().error(
                        "HG_REGIONAL_CARRIER_CHANGE trip={} old_body={} new_body={} old_position={} new_position={} old_progress={} old_stuck={} old_removed={} old_path={} near_players={} new_progress={}",
                        trip,bodyId,body.getUUID(),previous,body.position(),originalBody.getPersistentData().getDouble("huntersgates_progress"),
                        originalBody.getPersistentData().getInt("huntersgates_stuck"),originalBody.isRemoved(),path.points(),
                        level.players().stream().filter(p->p.position().distanceToSqr(previous)<128*128).map(p->p.position().toString()).toList(),body.getPersistentData().getDouble("huntersgates_progress"));
                h.assertTrue(body==originalBody&&bodyId.equals(body.getUUID()),"One continuous original vehicle carries the unique lot");
                long now=level.getGameTime();if(previous!=null){double step=body.position().distanceTo(previous);h.assertTrue(step<=2*Math.max(1,now-previousTick),"All observed cargo movement is continuous native vehicle physics");walked+=step;}
                previous=body.position();previousTick=now;samples++;
                if(!roundTrip&&walked>path.distance()/3){
                    var tag=owner.data.save(new CompoundTag(),level.registryAccess());var load=HunterSocietySavedData.class.getDeclaredMethod("load",CompoundTag.class,HolderLookup.Provider.class);load.setAccessible(true);
                    var decoded=(HunterSocietySavedData)load.invoke(null,tag,level.registryAccess());
                    var restored=decoded.save(new CompoundTag(),level.registryAccess());
                    if(!tag.equals(restored)){
                        var evidence=level.getServer().getWorldPath(LevelResource.ROOT).resolve("regional-owner-roundtrip");Files.createDirectory(evidence);
                        NbtIo.writeCompressed(tag,evidence.resolve("before.nbt"));NbtIo.writeCompressed(restored,evidence.resolve("after.nbt"));
                        var differences=new ArrayList<String>();differences(tag,restored,"root",differences);
                        com.mojang.logging.LogUtils.getLogger().error("HG_REGIONAL_OWNER_DIFFERENCES {}",differences);
                    }
                    h.assertTrue(tag.equals(restored)
                            &&lot.roadFreight.equals(((SocietyServicesCarrier)(Object)decoded).hg$getServices().commerce().lot(lot.id).roadFreight),"The original combined native owner strictly round-trips the active sole item/parcel/ticket reference without installing a second view");roundTrip=true;
                }
            }
            if(lot.status!=CommerceState.LotStatus.STORED)return;
            var endpoint=new LinkedHashMap<String,Object>();endpoint.put("scope","OBSERVATION_ONLY_NO_ACCEPTANCE");
            endpoint.put("stock_country",lot.stockCountry);endpoint.put("freight_cleared",lot.roadFreight==null);endpoint.put("whole_owner_roundtrip",roundTrip);
            endpoint.put("stress",stress);endpoint.put("stress_phase",stressPhase);endpoint.put("samples",samples);endpoint.put("walked",walked);endpoint.put("path_distance",path.distance());
            endpoint.put("item_matches",ItemStack.matches(exact,ItemStack.parseOptional(level.registryAccess(),lot.stack)));
            endpoint.put("original_item",exact.save(level.registryAccess()).toString());endpoint.put("stored_item",lot.stack);
            endpoint.put("observed_native_market_income",observedMarketIncome);endpoint.put("native_market_income_events",marketIncomeEvents);endpoint.put("income_observation_failure",marketObservationFailure);
            endpoint.put("original_gold",originalGold);endpoint.put("fare",fare);endpoint.put("buyer_gold",buyer.marketGold);
            var nativeBuyer=owner.data.getHunterProfile(buyer.hunterId);endpoint.put("same_native_buyer",nativeBuyer==buyer);
            endpoint.put("canonical_gold",nativeBuyer==null?-1:nativeBuyer.marketGold);
            endpoint.put("parcel_status",services.cityLife().parcel(parcelId).status().name());
            Files.writeString(level.getServer().getWorldPath(LevelResource.ROOT).resolve(stress?"city-regional-freight-native-resume-endpoint.json":"city-regional-freight-native-endpoint.json"),
                    new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(endpoint));
            h.assertTrue(lot.stockCountry==1&&lot.roadFreight==null&&roundTrip&&(!stress||stressPhase==6)&&samples>20&&walked>path.distance()*.75
                    &&ItemStack.matches(exact,ItemStack.parseOptional(level.registryAccess(),lot.stack))&&buyer.marketGold==fareBalance()
                    &&services.cityLife().parcel(parcelId).status()==CityLifeState.ParcelStatus.CLAIMED,
                    "Only actual inter-country vehicle arrival releases the same exact native item and matching reference once");
            var record=Map.of("scope","Authored real-boundary native road journey; strict same-process owner round-trip, not process restart",
                    "source_country",0,"destination_country",1,"distance",path.distance(),"walked",walked,"samples",samples,"fare",fare,"vehicle",bodyId.toString(),
                    "visible_hold",Map.of("consecutive_stuck_ticks",observedStuck),"retired_view",Map.of("ordinary_ticks",retiredTicks,"final_generation",originalBody.getPersistentData().getLong("huntersgates_generation")));
            Files.writeString(level.getServer().getWorldPath(LevelResource.ROOT).resolve(stress?"city-regional-freight-native-resume-result.json":"city-regional-freight-native-result.json"),new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(record));
            close();h.succeed();
        }
        void stress(TransportState transport,TransportState.Trip trip)throws Exception{
            if(stressPhase==0&&walked>120){
                double distance=Math.min(path.distance()-40,originalBody.getPersistentData().getDouble("huntersgates_progress")+20);
                var at=path.sample(distance,0);var next=path.sample(distance+1,0);
                double dx=next.x()-at.x(),dz=next.z()-at.z(),length=Math.hypot(dx,dz);
                for(int side=-4;side<=4;side++)for(int height=0;height<4;height++){
                    var pos=BlockPos.containing(at.x()-side*dz/length,at.y()+height,at.z()+side*dx/length);
                    h.assertTrue(level.getBlockState(pos).isAir()&&level.getBlockEntity(pos)==null,"The authored temporary barrier occupies only original empty fixture cells");
                    barrier.put(pos,level.getBlockState(pos));
                }
                barrier.keySet().forEach(pos->level.setBlock(pos,Blocks.STONE.defaultBlockState(),2));stressPhase=1;
            }
            if(stressPhase==1&&originalBody.getPersistentData().getInt("huntersgates_stuck")>=1100){
                observedStuck=originalBody.getPersistentData().getInt("huntersgates_stuck");
                h.assertTrue(!originalBody.isRemoved()&&trip.materialized()&&bodyId.equals(originalBody.getUUID())
                        &&lot.status==CommerceState.LotStatus.IN_TRANSIT&&lot.stockCountry==0&&buyer.marketGold==fareBalance(),
                        "An observed native clearance hold beyond the retirement threshold retains the same funded carrier and inaccessible source lot");
                for(var entry:barrier.entrySet()){
                    h.assertTrue(level.getBlockState(entry.getKey()).is(Blocks.STONE),"The fixture removes only its unchanged authored barrier");
                    level.setBlock(entry.getKey(),entry.getValue(),2);
                }
                barrier.clear();stressPhase=2;
            }
            if(stressPhase==2&&walked>250){
                drivingOptions=transport.options();transport.configure(new TransportState.Options(0,drivingOptions.internationalTravel(),drivingOptions.skipTravel(),
                        drivingOptions.fuel(),drivingOptions.maintenance(),drivingOptions.licenses(),drivingOptions.theft()));stressPhase=3;
            }
            if(stressPhase==3&&!trip.materialized()){
                var vehicle=transport.vehicle(UUID.nameUUIDFromBytes(("fleet:"+trip.id()+":"+trip.leg()).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                h.assertTrue(originalBody.isRemoved()&&vehicle!=null&&vehicle.status()==TransportState.VehicleStatus.STORED&&!vehicle.nativeData().isEmpty(),
                        "The original density owner retires and captures the actual native vehicle");
                retainedPosition=originalBody.position();retainedNative=vehicle.nativeData();pausedAt=level.getGameTime();
                rejectChangedSnapshots(vehicle,trip);stressPhase=4;
            }
            if(stressPhase==4){
                h.assertTrue(!trip.materialized()&&!trip.terminal()&&lot.status==CommerceState.LotStatus.IN_TRANSIT&&lot.stockCountry==0
                        &&buyer.marketGold==fareBalance()&&parcelId.equals(lot.roadFreight.parcel())
                        &&TransportService.currentRoadPosition(level.getServer(),trip.id()).filter(retainedPosition::equals).isPresent(),
                        "Ordinary elapsed ticks while retired cannot move, refund, deliver or replace the original cargo reference");
                if(level.getGameTime()-pausedAt>=200){retiredTicks=level.getGameTime()-pausedAt;transport.configure(drivingOptions);stressPhase=5;}
            }
        }
        void rejectChangedSnapshots(TransportState.Vehicle vehicle,TransportState.Trip trip)throws Exception{
            var check=RoadTrafficServer.class.getDeclaredMethod("freightResume",TransportState.Vehicle.class,TransportState.Trip.class,TransportState.Route.class,RoadVehicleRoute.Path.class);check.setAccessible(true);
            h.assertTrue(((Optional<?>)check.invoke(null,vehicle,trip,TransportService.state(level.getServer()).route(trip.currentRoute()),path)).isPresent(),
                    "The exact original retired native snapshot is admitted");
            List<java.util.function.Consumer<CompoundTag>> changes=List.of(
                    t->t.putUUID("UUID",UUID.randomUUID()),
                    t->t.getCompound("NeoForgeData").putUUID(AutomobilityAdapter.TRIP_TAG,UUID.randomUUID()),
                    t->t.getCompound("NeoForgeData").putUUID(AutomobilityAdapter.VEHICLE_TAG,UUID.randomUUID()),
                    t->t.getCompound("NeoForgeData").putString("huntersgates_freight_path","foreign"),
                    t->t.getCompound("NeoForgeData").putString("huntersgates_freight_route","foreign"),
                    t->t.getCompound("NeoForgeData").putInt("huntersgates_freight_leg",trip.leg()+1),
                    t->t.getCompound("NeoForgeData").putDouble("huntersgates_progress",Double.NaN),
                    t->t.getCompound("NeoForgeData").putInt("huntersgates_progress",0),
                    t->t.getCompound("NeoForgeData").putLong("huntersgates_generation",0),
                    t->t.remove("Pos"),
                    t->t.getList("Pos",Tag.TAG_DOUBLE).set(0,DoubleTag.valueOf(40_000_000)),
                    t->t.getList("Rotation",Tag.TAG_FLOAT).set(1,FloatTag.valueOf(Float.NaN)));
            for(var change:changes){
                var data=TagParser.parseTag(retainedNative);change.accept(data);
                var altered=new TransportState.Vehicle(vehicle.id(),vehicle.owner(),vehicle.model(),vehicle.garage(),vehicle.status(),vehicle.entityId(),vehicle.trip(),vehicle.renter(),vehicle.rentalUntil(),vehicle.purchasePrice(),vehicle.locked(),vehicle.keys(),vehicle.odometer(),vehicle.condition(),data.toString());
                h.assertTrue(((Optional<?>)check.invoke(null,altered,trip,TransportService.state(level.getServer()).route(trip.currentRoute()),path)).isEmpty(),
                        "A mismatched, malformed or missing native pose credential cannot authorize freight restoration");
            }
        }
        String diagnostic(){return "ticks="+ticks+" began="+began+" path="+(path==null?"absent":path.distance())+" walked="+walked+" samples="+samples+" trip="+tripId
                +" stress_phase="+stressPhase+" current_trip="+(tripId==null?"absent":TransportService.trip(level.getServer(),tripId))+" lot="+(lot==null?"absent":lot.status+"/"+lot.stockCountry+"/"+lot.roadFreight);}
        static void differences(Tag before,Tag after,String path,List<String> result){
            if(Objects.equals(before,after)||result.size()>=32)return;
            if(before instanceof CompoundTag a&&after instanceof CompoundTag b){
                var keys=new TreeSet<String>(a.getAllKeys());keys.addAll(b.getAllKeys());
                for(String key:keys)differences(a.get(key),b.get(key),path+"."+key,result);
            }else if(before instanceof ListTag a&&after instanceof ListTag b&&a.size()==b.size()){
                for(int i=0;i<a.size();i++)differences(a.get(i),b.get(i),path+"["+i+"]",result);
            }else{
                String a=String.valueOf(before),b=String.valueOf(after);
                result.add(path+": "+a.substring(0,Math.min(160,a.length()))+" -> "+b.substring(0,Math.min(160,b.length())));
            }
        }
        @SuppressWarnings("unchecked") public void close(){
            if(closed)return;closed=true;
            if(marketObserver!=null)NativeMarketIncomeObservation.remove(level.getServer(),marketObserver);
            for(var entry:barrier.entrySet())if(level.getBlockState(entry.getKey()).is(Blocks.STONE))level.setBlock(entry.getKey(),entry.getValue(),2);
            barrier.clear();
            if(originalBody instanceof AutomobileEntity auto&&!auto.isRemoved())auto.hitboxes.forEach(Entity::discard);
            if(originalBody!=null&&!originalBody.isRemoved())originalBody.discard();
            if(buyer!=null)owner.data.allHunterProfiles().remove(buyer);
            for(var observer:observers)observer.close();if(seller!=null)seller.close();
            if(roadInstalled){if(oldRoad==null)roadCache.remove(level);else roadCache.put(level,oldRoad);}
            if(trafficInstalled){if(oldTraffic==null)trafficCache.remove(level);else trafficCache.put(level,oldTraffic);}
            if(countryInstalled){if(oldCountry==null)countryCache.remove(level.getServer());else countryCache.put(level.getServer(),oldCountry);}
            for(long key:addedTickets)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);
            owner.close();
        }
    }
}
