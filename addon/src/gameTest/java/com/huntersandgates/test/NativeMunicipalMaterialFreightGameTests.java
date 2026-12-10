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

/** Declared finite cross-country workshop/road component. It proves
 * actual source debit, public purchase custody and native vehicle arrival;
 * natural extraction, full reconstruction and process restart are separate. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMunicipalMaterialFreightGameTests {
    @GameTest(template="empty",batch="huntersgates_municipal_material_freight",timeoutTicks=26000)
    public static void municipalMaterialsUseActualPeerStockPublicEscrowAndPhysicalRoadArrival(GameTestHelper h)throws Exception{
        run(h,false,false);
    }
    @GameTest(template="empty",batch="huntersgates_municipal_material_storage",timeoutTicks=26000)
    public static void municipalMaterialArrivalKeepsWholeCargoAndPurchaseEscrowUntilNativeStorageFits(GameTestHelper h)throws Exception{
        run(h,true,false);
    }
    @GameTest(template="empty",batch="huntersgates_municipal_material_reserve",timeoutTicks=26000)
    public static void municipalMaterialPurchaseIncludesNativeFareAndKeepsItsPublicReserve(GameTestHelper h)throws Exception{
        run(h,false,true);
    }
    @GameTest(template="empty",batch="huntersgates_municipal_material_reload",timeoutTicks=26000)
    public static void municipalMaterialReturnedOrderReloadsAndRebooksWithoutBuyingItsCargoAgain(GameTestHelper h)throws Exception{
        run(h,false,false,true);
    }
    @GameTest(template="empty",batch="huntersgates_municipal_material_source_loss",timeoutTicks=26000)
    public static void municipalMaterialAlreadyOnTheRoadSurvivesActualSourceBarrelDestruction(GameTestHelper h)throws Exception{
        run(h,false,false,false,true);
    }
    @GameTest(template="empty",batch="huntersgates_municipal_material_native_restock",timeoutTicks=26000)
    public static void municipalNativeRestockKeepsOriginalMaterialPurchaseEscrowFareAndArrivalConservation(GameTestHelper h)throws Exception{
        run(h,false,false,false,false,true);
    }
    private static void run(GameTestHelper h,boolean fullTarget,boolean limitedFunds)throws Exception{
        run(h,fullTarget,limitedFunds,false);
    }
    private static void run(GameTestHelper h,boolean fullTarget,boolean limitedFunds,boolean cancelAndReload)throws Exception{
        run(h,fullTarget,limitedFunds,cancelAndReload,false);
    }
    private static void run(GameTestHelper h,boolean fullTarget,boolean limitedFunds,boolean cancelAndReload,boolean sourceLoss)throws Exception{
        run(h,fullTarget,limitedFunds,cancelAndReload,sourceLoss,false);
    }
    private static void run(GameTestHelper h,boolean fullTarget,boolean limitedFunds,boolean cancelAndReload,boolean sourceLoss,boolean restock)throws Exception{
        var w=new Work(h,fullTarget,limitedFunds,cancelAndReload,sourceLoss,restock);
        h.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo t){}
            public void testPassed(GameTestInfo t,GameTestRunner r){w.close();}
            public void testFailed(GameTestInfo t,GameTestRunner r){w.close();}
            public void testAddedForRerun(GameTestInfo a,GameTestInfo b,GameTestRunner r){w.close();}
        });
        h.onEachTick(()->{try{w.tick();}catch(Exception e){throw new IllegalStateException(w.diagnostic(),e);}});
    }
    private static final class Work implements AutoCloseable {
        final GameTestHelper h;final NativeSocietyCityLifeGameTests.Fixture owner;final ServerLevel level;
        final boolean fullTarget;
        final boolean limitedFunds;final int quantity;
        final boolean cancelAndReload;UUID cancelledTicket;boolean restoredReturn;
        final boolean sourceLoss,restock;boolean sourceDestroyed;
        final Map<String,Map<CityLifeState.Good,Integer>> baselineGoods=new HashMap<>();
        final List<net.minecraft.world.entity.item.ItemEntity> sourceDrops=new ArrayList<>();
        final Set<Long> chunks=new TreeSet<>(),addedTickets=new HashSet<>();final List<TestHunters> observers=new ArrayList<>();
        Map countryCache,roadCache,trafficCache;Object oldCountry,oldRoad,oldTraffic;
        boolean countryInstalled,roadInstalled,trafficInstalled,closed,began,roundTrip;
        CountryState countries;InfrastructurePlan plan;InfrastructurePlan.Facility from,to;
        RoadConstructionPlan roads;RoadVehicleRoute.Path path;
        net.minecraft.world.level.block.entity.BarrelBlockEntity sourceStock,targetStock;
        UUID parcelId,tripId,bodyId;Entity originalBody;Vec3 previous;long previousTick,originalPublic,originalCash,originalSales,fare,totalGold;
        int ticks,samples,heldTicks;double walked;
        final ArrayDeque<Map<String,Object>> movementEvidence=new ArrayDeque<>();
        net.minecraft.world.entity.item.ItemEntity releasedStock;
        @SuppressWarnings("unchecked") Work(GameTestHelper h,boolean fullTarget,boolean limitedFunds,boolean cancelAndReload,boolean sourceLoss,boolean restock)throws Exception{
            this.h=h;this.fullTarget=fullTarget;this.limitedFunds=limitedFunds;quantity=limitedFunds?5:8;
            this.cancelAndReload=cancelAndReload;
            this.sourceLoss=sourceLoss;this.restock=restock;
            owner=new NativeSocietyCityLifeGameTests.Fixture(h,false);level=owner.level;
            try{
                long seed=223;var config=new CountryConfig(2,1024,0,1_300_000,1_300_000);
                countries=new CountryState(seed,config);
                var countryField=CountryServer.class.getDeclaredField("ACTIVE");countryField.setAccessible(true);countryCache=(Map)countryField.get(null);
                oldCountry=CountryServer.data(level.getServer());countryCache.put(level.getServer(),new CountrySavedData(countries));countryInstalled=true;
                var terrain=CityTerrainSurvey.survey(seed,countries.countries(),(x,z)->new CityTerrainSurvey.Heights(72,72));
                var cities=CitySitePlan.of(seed,terrain.countries());var graph=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
                plan=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,graph,List.of(),true,true,true).withMunicipalDistricts();
                h.assertTrue(plan.repairSupplier().orElseThrow().municipalDistrictSupplier(),"The declared fixture uses the original fresh physical-freight policy");
                from=plan.facilities().stream().filter(f->f.countryId()==0&&f.kind()==FacilityKind.WORKSHOP).findFirst().orElseThrow();
                to=plan.facilities().stream().filter(f->f.countryId()==1&&f.kind()==FacilityKind.WORKSHOP).findFirst().orElseThrow();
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
                // District policy requires its complete original reservation
                // groups. Keep that plan intact while this component observes
                // only the two declared endpoint footprints and connecting road.
                var built=plan;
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
                // This finite freight component declares no workshop worker
                // views or local mining/repair production. Vehicle visibility
                // belongs to the original separate transport density setting.
                owner.state.density(0);
                var init=CityLifeState.class.getDeclaredMethod("initializeDistricts",InfrastructurePlan.class);init.setAccessible(true);h.assertTrue(Boolean.TRUE.equals(init.invoke(owner.state,plan)),"Exact original peer districts enroll before source publication");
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
            }catch(Exception|Error failure){close();throw failure;}
        }
        @SuppressWarnings("unchecked") void tick()throws Exception{
            if(closed)return;if(++ticks>25000){observeMovement("original_guard_exhausted");throw new IllegalStateException("Original native travel component exhausted its finite guard");}
            var server=level.getServer();var city=CityLifeService.state(server);var transport=TransportService.state(server);
            if(!began){
                h.assertTrue(ticks<=4000,"Native IO setup retains its original bounded readiness guard");
                if(!NativeFixtureReadiness.ready(level,List.copyOf(chunks),72))return;
                h.assertTrue(RoadConstructionServer.isReady(level,path.points())&&InfrastructureServer.isReady(level,from.id())&&InfrastructureServer.isReady(level,to.id()),"Both native workshop endpoints and original inter-country road are commissioned");
                sourceStock=(net.minecraft.world.level.block.entity.BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(from));
                targetStock=(net.minecraft.world.level.block.entity.BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(to));
                h.assertTrue(sourceStock!=null&&targetStock!=null&&sourceStock.getItem(0).is(Items.IRON_PICKAXE)
                        &&targetStock.getItem(0).is(Items.IRON_PICKAXE)&&sourceStock.getItem(1).isEmpty()&&targetStock.getItem(1).isEmpty(),
                        "Both native barrels retain their original finite commissioning pickaxe and an empty material slot");
                // The single declared initial source stack is never created by
                // a runtime order, treasury payment or arrival callback.
                sourceStock.setItem(1,new ItemStack(Items.COBBLESTONE,16));sourceStock.setChanged();
                BlockPos furnace=null;
                for(int x=to.footprint().minX();x<=to.footprint().maxX();x++)for(int z=to.footprint().minZ();z<=to.footprint().maxZ();z++){
                    var p=new BlockPos(x,to.groundY()+1,z);if(level.getBlockState(p).is(Blocks.FURNACE))furnace=p;
                }
                h.assertTrue(furnace!=null,"Original target workshop contains its real empty native furnace");
                CityReconstruction.observe(level,List.of(furnace));level.setBlock(furnace,Blocks.AIR.defaultBlockState(),3);
                h.assertTrue(city.repairs().stream().anyMatch(j->j.facility().equals(to.id())&&!j.complete()),"Actual original hardware loss records its finite unpaid repair demand");
                if(limitedFunds)h.assertTrue(city.spendPublic(1,city.publicBalance(1)-108),"Declared initial public spending leaves eight spendable gold above its original hundred-gold reserve");
                baselineGoods.put(from.id(),city.business(from.id()).stock());baselineGoods.put(to.id(),city.business(to.id()).stock());
                originalPublic=publicValue(1);originalCash=vendorValue();originalSales=city.business(from.id()).totalSales();totalGold=city.totalGold();
                h.assertTrue(MunicipalRegionalSupply.dispatch(server,from.id(),to.id(),1),"Original finite target recipe buys actual surplus stock from the permitted adjacent peer country");
                var p=city.parcels().stream().filter(CityLifeState.Parcel::municipalOwned).findFirst().orElseThrow();parcelId=p.id();tripId=p.trip();fare=transport.trip(tripId).paid();
                h.assertTrue(fare==3&&sourceStock.getItem(1).getCount()==16-quantity&&targetStock.getItem(1).isEmpty()
                        &&publicValue(1)==originalPublic-quantity-fare&&vendorValue()==originalCash,
                        "Only the original quantity affordable with native road fare enters purchase custody, preserving the public reserve before any vendor payment");
                if(restock){
                    for(var f:List.of(from,to)){
                        long cash=city.business(f.id()).cash(),publicMoney=city.publicBalance(f.countryId());
                        var stock=city.business(f.id()).stock();
                        boolean supplied=city.restock(f.id(),CityLifeService.cycle(server));
                        long cost=0;var after=city.business(f.id()).stock();
                        for(var good:CityLifeState.Good.values())cost+=Math.multiplyExact((long)after.getOrDefault(good,0)-stock.getOrDefault(good,0),good.supplierPrice());
                        h.assertTrue(cost>=0&&(supplied?cost>0:cost==0)&&city.business(f.id()).cash()==cash-cost&&city.publicBalance(f.countryId())==publicMoney+cost,
                                "Actual ordinary stock and its exact cash-to-public transfer are independently visible before any cargo arrival");
                        String checkpoint=CityLifeCodec.encode(city);
                        h.assertTrue(!city.restock(f.id(),CityLifeService.cycle(server))&&checkpoint.equals(CityLifeCodec.encode(city)),
                                "The original current-cycle receipt cannot repeat its stock purchase or alter this cargo invoice");
                    }
                }
                String cityBefore=CityLifeCodec.encode(city);var sourceBefore=sourceStock.getItem(1).copy();
                h.assertTrue(!MunicipalRegionalSupply.dispatch(server,from.id(),to.id(),1)&&cityBefore.equals(CityLifeCodec.encode(city))&&ItemStack.matches(sourceBefore,sourceStock.getItem(1)),"A duplicate target cannot reserve another order, consume stock or debit funds");
                var original=transport.trip(tripId);transport.advanceOffscreen(tripId,TransportService.clock(server)+100000);
                h.assertTrue(original==transport.trip(tripId)&&CityFreightService.carriesParcel(server,original),"Elapsed time cannot move this public cargo; the original parcel alone authorizes its native carrier");
                if(fullTarget){
                    // Declared external stock arrives after booking; it cannot
                    // cancel the original purchase or create delivery space.
                    for(int slot=1;slot<targetStock.getContainerSize();slot++)targetStock.setItem(slot,new ItemStack(Items.DIRT,64));
                    targetStock.setChanged();
                }
                if(cancelAndReload){
                    cancelledTicket=tripId;
                    h.assertTrue(TransportService.cancelTrip(server,p.sender(),tripId).ok(),"Only the still-undispatched original public ticket is cancelled");
                    CityFreightService.advance(server,city,CityLifeService.cycle(server),16);
                    h.assertTrue(p.status()==CityLifeState.ParcelStatus.RETURNED&&transport.trip(tripId)==null
                            &&publicValue(1)==originalPublic-quantity&&sourceStock.getItem(1).getCount()==16-quantity
                            &&targetStock.getItem(1).isEmpty()&&vendorValue()==originalCash,
                            "Cancellation retires and refunds only its original fare, retaining the purchased cargo, invoice and non-null terminal ticket receipt");
                    exact();var bytes=owner.data.save(new CompoundTag(),level.registryAccess());
                    var decoded=NativeSocietyCityLifeGameTests.load(bytes,level.registryAccess());
                    var recovered=((SocietyServicesCarrier)(Object)decoded).hg$getServices();
                    h.assertTrue(recovered!=null&&CityLifeCodec.encode(recovered.cityLife()).equals(CityLifeCodec.encode(city)),
                            "The whole native extension decodes the exact returned waiting order before another booking");
                    owner.carrier.hg$setServices(recovered);restoredReturn=true;
                }
                exact();began=true;return;
            }
            TransportService.advance(server,owner.data,CityLifeService.cycle(server),16);RoadTrafficServer.tick(level);
            CityFreightService.advance(server,city,CityLifeService.cycle(server),16);
            var p=city.parcel(parcelId);
            if(!p.trip().equals(tripId)){
                h.assertTrue(cancelAndReload&&restoredReturn&&tripId.equals(cancelledTicket)&&transport.trip(cancelledTicket)==null
                        &&p.status()==CityLifeState.ParcelStatus.IN_TRANSIT&&p.origin().equals(from.id())&&p.transportOrigin().equals(from.id())
                        &&sourceStock.getItem(1).getCount()==16-quantity&&publicValue(1)==originalPublic-quantity-fare,
                        "The original bounded parcel cursor rebooks the restored same cargo from its actual reached stop without another stock debit or purchase");
                tripId=p.trip();
            }
            var trip=transport.trip(tripId);
            if(trip!=null&&trip.materialized()){
                var registration=transport.vehicle(trip.vehicle());var body=level.getEntity(registration.entityId());
                h.assertTrue(body!=null&&body.isAlive(),"The actual material carrier has one living native vehicle");
                if(bodyId==null){bodyId=body.getUUID();originalBody=body;h.assertTrue(body.distanceToSqr(Vec3.atBottomCenterOf(from.entrance()))<16*16,"The physical vehicle starts at the actual debited workshop");}
                h.assertTrue(body==originalBody&&bodyId.equals(body.getUUID()),"One continuous original native body carries the sole public parcel");
                if(previous!=null){long elapsed=Math.max(1,level.getGameTime()-previousTick);double step=body.position().distanceTo(previous);h.assertTrue(step<=4*elapsed,"All observed movement is bounded native vehicle physics");walked+=step;samples++;}
                previous=body.position();previousTick=level.getGameTime();if(ticks%200==0)observeMovement("ordinary_native_tick");
                if(walked>100&&!roundTrip){exact();roundTrip=true;}
                if(sourceLoss&&!sourceDestroyed&&walked>path.distance()*.5){
                    var locker=MunicipalRepairSupply.locker(from);
                    h.assertTrue(sourceStock.getItem(1).getCount()==16-quantity&&vendorValue()==originalCash
                            &&targetStock.getItem(1).isEmpty()&&p.status()==CityLifeState.ParcelStatus.IN_TRANSIT,
                            "The original purchased cargo is physically on the road and unpaid before actual source storage loss");
                    CityReconstruction.observe(level,List.of(locker));
                    var dropArea=new net.minecraft.world.phys.AABB(locker).inflate(6);
                    var earlierDrops=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,dropArea,Entity::isAlive)
                            .stream().map(Entity::getUUID).collect(java.util.stream.Collectors.toSet());
                    h.assertTrue(level.destroyBlock(locker,true)&&level.getBlockEntity(locker)==null,
                            "Native destruction removes the real source barrel and drops its remaining original contents");
                    sourceDestroyed=true;
                    sourceDrops.addAll(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            dropArea,entity->entity.isAlive()&&!earlierDrops.contains(entity.getUUID())));
                    h.assertTrue(sourceDropCount(Items.COBBLESTONE)==16-quantity&&sourceDropCount(Items.IRON_PICKAXE)==1,
                            "Actual source drops account for only its remaining stock and original tool, excluding the sole travelling consignment");
                    exact();
                }
            }
            if(fullTarget&&p.status()==CityLifeState.ParcelStatus.READY&&releasedStock==null){
                h.assertTrue(trip!=null&&trip.terminal()&&!trip.materialized()&&vendorValue()==originalCash
                        &&city.business(from.id()).totalSales()==originalSales&&targetStock.getItem(1).is(Items.DIRT)
                        &&targetStock.getItem(1).getCount()==64,"Actual arrival at a full native barrel holds the whole original parcel and unpaid purchase");
                if(heldTicks++==0)exact();
                if(heldTicks<20)return;
                var original=targetStock.removeItem(1,64);targetStock.setChanged();
                releasedStock=new net.minecraft.world.entity.item.ItemEntity(level,to.entrance().getX()+.5,to.entrance().getY()+3,to.entrance().getZ()+.5,original);
                releasedStock.setPickUpDelay(32767);h.assertTrue(level.addFreshEntity(releasedStock),"One existing native stock stack leaves the original barrel as its actual item entity");return;
            }
            if(p.status()!=CityLifeState.ParcelStatus.CLAIMED){
                h.assertTrue((fullTarget?targetStock.getItem(1).is(Items.DIRT):targetStock.getItem(1).isEmpty())&&vendorValue()==originalCash,
                        "No unarrived cargo or premature purchase payment can appear at either destination: "+diagnostic());return;
            }
            h.assertTrue(roundTrip&&samples>20&&walked>path.distance()*.75&&remainingSource()==16-quantity
                    &&targetStock.getItem(1).is(Items.COBBLESTONE)&&targetStock.getItem(1).getCount()==quantity
                    &&(sourceDestroyed?sourceDropCount(Items.IRON_PICKAXE)==1:sourceStock.getItem(0).is(Items.IRON_PICKAXE))&&targetStock.getItem(0).is(Items.IRON_PICKAXE)
                    &&vendorValue()==originalCash+quantity&&city.business(from.id()).totalSales()==originalSales+quantity
                    &&publicValue(1)==originalPublic-quantity-fare&&city.publicBalance(1)>=100
                    &&city.totalGold()+transport.revenue(0)+transport.revenue(1)==totalGold&&transport.trip(tripId)==null,
                    "Only actual physical peer-workshop arrival releases the original finite blocks and pays its original purchase exactly once");
            exact();String before=CityLifeCodec.encode(city);CityFreightService.advance(server,city,CityLifeService.cycle(server),16);
            if(cancelAndReload)h.assertTrue(restoredReturn&&!tripId.equals(cancelledTicket)&&transport.trip(cancelledTicket)==null,
                    "The restored return receipt is replaced by exactly one independently travelled successor ticket");
            if(sourceLoss)h.assertTrue(sourceDestroyed&&level.getBlockEntity(MunicipalRepairSupply.locker(from))==null,
                    "The original finite shipment settles without recreating its destroyed source inventory");
            if(fullTarget)h.assertTrue(heldTicks>=20&&releasedStock!=null&&releasedStock.isAlive()&&releasedStock.getItem().is(Items.DIRT)
                    &&releasedStock.getItem().getCount()==64&&java.util.stream.IntStream.range(2,targetStock.getContainerSize())
                        .allMatch(slot->targetStock.getItem(slot).is(Items.DIRT)&&targetStock.getItem(slot).getCount()==64),
                    "Only actual released capacity admits the whole consignment; all displaced and retained native stock remains exact");
            h.assertTrue(before.equals(CityLifeCodec.encode(city)),"Repeated settlement cannot duplicate delivered stock or vendor payment");close();h.succeed();
        }
        int sourceDropCount(Item item){
            return sourceDrops.stream().filter(entity->entity.isAlive()&&entity.getItem().is(item))
                    .mapToInt(entity->entity.getItem().getCount()).sum();
        }
        int remainingSource(){return sourceDestroyed?sourceDropCount(Items.COBBLESTONE):sourceStock.getItem(1).getCount();}
        void exact()throws Exception{
            var tag=owner.data.save(new CompoundTag(),level.registryAccess());var decoded=NativeSocietyCityLifeGameTests.load(tag,level.registryAccess());
            h.assertTrue(((SocietyServicesCarrier)(Object)decoded).hg$getQuarantinedServices()==null
                    &&tag.get("huntersgates_society_services").equals(decoded.save(new CompoundTag(),level.registryAccess()).get("huntersgates_society_services")),
                    "Every original native service module round-trips exact cargo, escrow, accounts and ticket references without publishing another view");
        }
        /** Account only for actual ordinary stock acquired at the original
         * native supplier prices. Physical municipal blocks remain separate.
         * Exact vendor sales, public transfer and whole-city conservation are
         * still independently asserted; this is never a balance tolerance. */
        long restockCost(String facility){
            var before=baselineGoods.get(facility);if(before==null)return 0;
            var after=CityLifeService.state(level.getServer()).business(facility).stock();long value=0;
            for(var good:CityLifeState.Good.values()){
                long added=(long)after.getOrDefault(good,0)-before.getOrDefault(good,0);
                if(added<0)throw new IllegalStateException("Ordinary goods left the declared freight component: "+facility+" "+good);
                value=Math.addExact(value,Math.multiplyExact(added,good.supplierPrice()));
            }
            return value;
        }
        long publicValue(int country){
            long value=CityLifeService.state(level.getServer()).publicBalance(country);
            for(var facility:List.of(from,to))if(facility.countryId()==country)value-=restockCost(facility.id());
            return value;
        }
        long vendorValue(){var b=CityLifeService.state(level.getServer()).business(from.id());return b.cash()+b.totalWages()+restockCost(from.id());}
        String diagnostic(){var city=CityLifeService.state(level.getServer());return "ticks="+ticks+" began="+began+" path="+(path==null?-1:path.distance())+" walked="+walked+" parcel="+(parcelId==null?null:city.parcel(parcelId).status())+" vendor="+(from==null?null:vendorValue())+" original_vendor="+originalCash+" city_gold="+city.totalGold()+" original_gold="+totalGold+" target_material="+(targetStock==null?null:targetStock.getItem(1))+" trip="+(tripId==null?null:TransportService.trip(level.getServer(),tripId));}
        void observeMovement(String phase){
            if(!began||tripId==null)return;
            try{
                var trip=TransportService.trip(level.getServer(),tripId);var row=new LinkedHashMap<String,Object>();
                row.put("phase",phase);row.put("tick",level.getGameTime());row.put("observed_ticks",ticks);row.put("walked",walked);row.put("path_distance",path.distance());
                row.put("trip",trip);row.put("vehicle",trip==null||trip.vehicle()==null?Map.of():RoadTrafficServer.diagnostics(level,trip.vehicle()));
                if(originalBody!=null){
                    row.put("nearby_living",level.getEntitiesOfClass(LivingEntity.class,originalBody.getBoundingBox().inflate(12),Entity::isAlive).stream().limit(16).map(body->{
                        var facts=new LinkedHashMap<String,Object>();facts.put("uuid",body.getUUID().toString());facts.put("type",body.getType().toString());facts.put("position",List.of(body.getX(),body.getY(),body.getZ()));
                        facts.put("removed",body.isRemoved());facts.put("bounds",body.getBoundingBox().toString());facts.put("passenger",body.isPassenger());
                        var profile=com.nexshey.huntersociety.presence.HunterPresenceManager.profileFor(owner.data,body);
                        if(profile!=null){facts.put("profile",profile.hunterId.toString());facts.put("presence",String.valueOf(profile.presenceEntityId));facts.put("life",profile.status.name());facts.put("operational",profile.operationalState.name());}
                        return facts;
                    }).toList());
                }
                movementEvidence.addLast(row);while(movementEvidence.size()>48)movementEvidence.removeFirst();
                var report=new LinkedHashMap<String,Object>();report.put("scope","Passive original finite municipal freight guard and native collision observations; no clock, driver, blocker, cargo or movement mutation");report.put("samples",movementEvidence);
                var folder=java.nio.file.Path.of("municipal-freight-evidence");Files.createDirectories(folder);
                String variant=sourceLoss?"source-loss":restock?"native-restock":cancelAndReload?"cancel-reload":limitedFunds?"public-reserve":fullTarget?"full-storage":"peer-delivery";
                Files.writeString(folder.resolve(variant+".json"),new com.google.gson.GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(report)+"\n");
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Passive original municipal freight evidence failed",failure);}
        }
        @SuppressWarnings("unchecked") public void close(){
            if(closed)return;observeMovement("before_original_cleanup");closed=true;
            if(originalBody instanceof AutomobileEntity auto&&!auto.isRemoved())auto.hitboxes.forEach(Entity::discard);
            if(originalBody!=null&&!originalBody.isRemoved())originalBody.discard();for(var observer:observers)observer.close();
            if(releasedStock!=null&&!releasedStock.isRemoved())releasedStock.discard();
            for(var dropped:sourceDrops)if(!dropped.isRemoved())dropped.discard();
            if(roadInstalled){if(oldRoad==null)roadCache.remove(level);else roadCache.put(level,oldRoad);}
            if(trafficInstalled){if(oldTraffic==null)trafficCache.remove(level);else trafficCache.put(level,oldTraffic);}
            if(countryInstalled){if(oldCountry==null)countryCache.remove(level.getServer());else countryCache.put(level.getServer(),oldCountry);}
            for(long key:addedTickets)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);owner.close();
        }
    }
}
