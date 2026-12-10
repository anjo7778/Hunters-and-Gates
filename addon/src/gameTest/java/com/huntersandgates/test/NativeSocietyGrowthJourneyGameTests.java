package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.country.CountryModel.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.commerce.CommerceState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored original road, facilities and separately paid SHOP/0 starting
 * checkpoint. New paid retail demand triggers automatic reservation and
 * zero-prefix annex construction by one original engineer. Every later
 * native pickup, write and payment belongs to the production owners.
 * This does not certify generated-world growth, upstream raw production,
 * restart recovery or sustained multi-district acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyGrowthJourneyGameTests {
    private static final int NATIVE_CYCLE_TICKS = 24_000;
    // Only this new annex scales the existing shop allowance by its exact
    // item-backed work. The original 393-step journey remains unchanged.
    private static final int BUILD_TICKS = (23_999 * 651 + 393 - 1) / 393;
    private static final int EXPECTED_STEPS = 651, EXPECTED_CELLS = 654, EXPECTED_PICKUPS = 117;
    private static final long EXPECTED_COMMITMENT = 5_651;
    private NativeSocietyGrowthJourneyGameTests() {}

    @GameTest(template = "empty", batch = "huntersgates_automatic_growth_journey",
            timeoutTicks = NativeFixtureReadiness.SETUP_TICK_BACKSTOP + NATIVE_CYCLE_TICKS + BUILD_TICKS + 2)
    public static void originalEngineerAutomaticallyReservesBuildsAndOpensAnAdditionalShopFromNewSales(GameTestHelper helper) throws Exception {
        new Journey(helper).start();
    }

    private static final class Journey implements AutoCloseable, NativeGrowthCycleObservation.Listener {
        final GameTestHelper helper;
        final NativeSocietyGrowthAdmissionGameTests.Fixture fixture;
        final NativeSocietyCityLifeGameTests.Fixture society;
        final List<Map<String,Object>> events=new ArrayList<>(), purchases=new ArrayList<>(), residentMovement=new ArrayList<>();
        final List<Map<String,Object>> nativeCycles=new ArrayList<>(), wageReceipts=new ArrayList<>();
        final Set<Long> paidWorkCycles=new TreeSet<>(), placementCycles=new TreeSet<>();
        final Map<UUID,Long> pendingNativeBuyerDeltas=new TreeMap<>();
        Map<String,Object> nativeCycleBefore, nativeCycleAfter;
        Map<UUID,Long> nativeCycleBuyers;
        long nativeCycleMoneyDelta, precedingWages, precedingWorkerGold, precedingPaidCycle;
        String nativeObservationFailure="";
        boolean cycleObserverInstalled;
        final Map<String,Object> prerequisite=new LinkedHashMap<>(), demand=new LinkedHashMap<>(), reservation=new LinkedHashMap<>(),
                opening=new LinkedHashMap<>(), completion=new LinkedHashMap<>(), firstUse=new LinkedHashMap<>(), residentReceipt=new LinkedHashMap<>(), capacityHold=new LinkedHashMap<>();
        final Map<String,Object> reservationObservation=new LinkedHashMap<>(), reservationGates=new LinkedHashMap<>();
        InfrastructurePlan.Facility originalShop;
        InfrastructurePlan.GrowthReservation secondProposal;
        CityLifeState.Civilian resident;
        Villager residentBody;
        UUID residentTicket;
        Vec3 residentPrevious,residentInitial;
        Route residentRoute;
        int originalPeople;
        long useStarted=-1,verifiedRetailSales,verifiedRetailCost,precedingPublic,precedingStockValue,precedingSettled,precedingWorkshopCost;
        double residentWalked,residentLargest;
        boolean used,residentArrived;
        Map<String,Object> precedingEconomy=Map.of();
        final ServerLevel level;
        final CityLifeState state;
        final Set<Long> chunks = new TreeSet<>(), forced = new TreeSet<>();
        final List<TestHunters> viewers = new ArrayList<>();
        final List<Map<String, Object>> trace = new ArrayList<>();
        final ArrayDeque<Map<String, Object>> movementTail = new ArrayDeque<>();
        final Map<String, Integer> initialMaterials = materials();
        final Map<UUID, Long> observedHunterWallets = new TreeMap<>();
        final long preparationStarted = System.nanoTime();
        InfrastructurePlan plan;
        InfrastructureSavedData infrastructure;
        RoadConstructionPlan road;
        RoadVehicleRoute.Path path;
        InfrastructurePlan.Facility source, civic, target, supermarket, restaurant;
        List<DevelopmentBlueprint.Step> steps;
        CityLifeState.Civilian worker;
        CityLifeState.Business company;
        CityLifeState.DevelopmentProject project;
        BarrelBlockEntity sourceStock;
        TestHunters supermarketCustomer, restaurantCustomer, customer;
        Map<ServerLevel, Object> activeRoads;
        Object previousRoads;
        Villager body;
        Vec3 previousPosition, initialPosition;
        long demandCycle = -1, cycleWaitStarted = -1, started = -1, buildCycle = -1, lastPlacement = -1;
        int observedCursor, pickups, previousCargo;
        String previousCargoItem = "";
        UUID precedingWorker;
        double walked, largestStep;
        long beforeDemandGold, beforeDemandInflow, beforeDemandOutflow, beforeDemandPublic, beforeDemandStockValue, demandSettlement;
        long baselineGold, baselinePublic, baselineInflow, baselineOutflow, baselineSupplierValue, baselineStockValue, baselineWages, baselineSupplierSales;
        long verifiedWorkshopSales, verifiedWorkshopCost;
        final Map<String, Integer> soldWorkshopGoods = new TreeMap<>();
        final Set<UUID> knownLots = new HashSet<>();
        Map<UUID, Long> precedingBuyerAccounts = Map.of();
        Map<CityLifeState.Good, Integer> precedingGoods = Map.of();
        long precedingSourceSales, precedingRestockCycle;
        final List<Map<String, Object>> workshopReceipts = new ArrayList<>();
        MoneyBoundary baselineMoney, observedMoney;
        TransportFlow baselineWorkerFlow;
        boolean closed, passed, roadsInstalled, demandCreated;
        String lastStage = "preparation";

        Journey(GameTestHelper helper) throws Exception {
            this.helper=helper;fixture=new NativeSocietyGrowthAdmissionGameTests.Fixture(helper,-19,true);
            society=fixture.original;level=fixture.level;state=fixture.state;
            try {
                plan=fixture.plan;infrastructure=fixture.saved;road=fixture.road;
                source=plan.repairSupplier().orElseThrow();target=fixture.proposal.facility();
                civic=baseline(FacilityKind.GOVERNMENT);supermarket=baseline(FacilityKind.SUPERMARKET);
                restaurant=baseline(FacilityKind.RESTAURANT);originalShop=baseline(FacilityKind.SHOP);
                state.density(0);buildOriginalPrerequisites();
                helper.assertTrue(source.countryId()==0&&plan.growthReservations().isEmpty(),
                        "The original country-zero accounting cohort begins with no appended land manifest");
                for(var facility:plan.facilities()) {
                    if(facility.municipalDevelopmentLot()||facility.id().equals(source.id()))continue;
                    helper.assertTrue(InfrastructureServer.isReady(level,facility.id())&&state.registerFacility(facility.id(),facility.kind().name(),facility.countryId(),facility.cityId(),facility.address()),
                            "Only physically completed original prerequisites enroll through the existing owner");
                }
                steps=DevelopmentBlueprint.steps(target);
                helper.assertTrue(steps.size()==EXPECTED_STEPS&&steps.stream().mapToInt(s->s.cells().size()).sum()==EXPECTED_CELLS&&blueprintMaterials().equals(initialMaterials),
                        "The reviewed west-facing annex has 651 paid steps, 654 native cells and its exact 17-material bill");
                helper.assertTrue(!infrastructure.landReady(target.id())&&state.property(target.id())==null&&state.business(target.id())==null
                                &&state.development(target.id())==null&&InfrastructureGrowthPlanner.clearLoadedLand(level,target),
                        "Setup reserves no new lot and supplies no annex project, paid prefix, business or commissioning");
                for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
                worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
                helper.assertTrue(state.employ(worker.id(),source.id())&&worker.gold()==200,"The original apartment supplies one preexisting engineer with unchanged funds");
                field(worker,"location",source.id());resident=state.civilians().stream().filter(c->!c.id().equals(worker.id())&&c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
                field(resident,"location",source.id());field(resident,"destination","");originalPeople=state.civilians().size();company=state.business(source.id());
                sourceStock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                helper.assertTrue(sourceStock!=null&&sourceStock.isEmpty(),"The actual original native source locker begins empty");
                // A second supported empty window is declared before any body
                // publication. Later capacity, rather than absent land, holds it.
                var first=target.footprint();var box=new InfrastructurePlan.Footprint(first.minX(),first.minZ()-36,first.maxX(),first.maxZ()-36);
                var next=new InfrastructurePlan.Facility("f/0/0/shop/2",source.site(),FacilityKind.SHOP,box,target.groundY(),target.facing(),
                        InfrastructurePlan.EXTENSION_TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.SHOP,box,target.groundY()));
                secondProposal=new InfrastructurePlan.GrowthReservation(next,source.id(),source.id(),next.entrance().relative(next.facing(),2).below(),road.fingerprint());
                for(int z=box.minZ();z<=box.maxZ();z++)for(int x=box.minX();x<=box.maxX();x++) {
                    level.getChunk(x>>4,z>>4);fixture.put(new BlockPos(x,target.groundY()-1,z),Blocks.DIRT.defaultBlockState());
                    for(int y=target.groundY();y<=next.maximumY();y++)fixture.put(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
                }
                capacityHold.put("setup_land_observation",secondLandObservation(plan));
                var touched=new HashSet<Long>();for(var at:fixture.blocks.keySet())touched.add(ChunkPos.asLong(at.getX()>>4,at.getZ()>>4));
                for(long key:touched)for(int x=ChunkPos.getX(key)-1;x<=ChunkPos.getX(key)+1;x++)for(int z=ChunkPos.getZ(key)-1;z<=ChunkPos.getZ(key)+1;z++)retain(x,z);
                supermarketCustomer=addViewer(supermarket.entrance().offset(-3,0,0));restaurantCustomer=addViewer(restaurant.entrance().offset(-3,0,0));
                customer=addViewer(target.entrance().relative(target.facing(),4).below());for(var viewer:viewers)viewer.state().golds=256;
                TransportService.stopped(level.getServer());capture("original_geometry_and_empty_annex_soil");
            }catch(Exception|Error failure){close();throw failure;}
        }
        private InfrastructurePlan.Facility baseline(FacilityKind kind){return plan.facilities().stream().filter(f->f.kind()==kind).findFirst().orElseThrow();}
        private void retain(int x,int z){long key=ChunkPos.asLong(x,z);if(!chunks.add(key))return;level.getChunk(x,z);if(!level.getForcedChunks().contains(key)){level.setChunkForced(x,z,true);forced.add(key);}}
        private void buildOriginalPrerequisites() throws ReflectiveOperationException {
            var factory=InfrastructureConstructionGameTests.class.getDeclaredMethod("chunk",GameTestHelper.class,ChunkPos.class,int.class);factory.setAccessible(true);
            for(var facility:plan.facilities()) {
                if(facility.id().equals(source.id()))continue;var box=facility.footprint();
                for(int z=box.minZ()>>4;z<=box.maxZ()>>4;z++)for(int x=box.minX()>>4;x<=box.maxX()>>4;x++) {
                    var position=new ChunkPos(x,z);var proto=(net.minecraft.world.level.chunk.ProtoChunk)factory.invoke(null,helper,position,60);
                    InfrastructureGeneration.build(proto,plan);var live=level.getChunk(x,z);
                    if(!fixture.infrastructureProofs.containsKey(position))fixture.infrastructureProofs.put(position,live.hasData(InfrastructureServer.CHUNK_PROOF)?live.getData(InfrastructureServer.CHUNK_PROOF):null);
                    for(int zz=Math.max(box.minZ(),position.getMinBlockZ());zz<=Math.min(box.maxZ(),position.getMaxBlockZ());zz++)
                        for(int xx=Math.max(box.minX(),position.getMinBlockX());xx<=Math.min(box.maxX(),position.getMaxBlockX());xx++)
                            for(int y=60;y<=facility.maximumY();y++) {
                                var at=new BlockPos(xx,y,zz);fixture.put(at,proto.getBlockState(at));var original=proto.getBlockEntity(at);var actual=level.getBlockEntity(at);
                                if(original!=null&&actual!=null)actual.loadWithComponents(original.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
                            }
                    live.setData(InfrastructureServer.CHUNK_PROOF,proto.getData(InfrastructureServer.CHUNK_PROOF));infrastructure.markComplete(x,z);
                }
            }
        }
        /** Explicit separately funded original SHOP/0 starting checkpoint.
         * This setup helper cannot name or reserve an appended target. */
        @SuppressWarnings("unchecked") private void originalShopCheckpoint() throws ReflectiveOperationException {
            helper.assertTrue(!originalShop.municipalExpansionLot()&&originalShop.id().equals("f/0/0/shop/0")&&realizedSales()==128
                    &&state.development(originalShop.id())==null&&plan.growthReservations().isEmpty(),"Only the original shop is an authored paid starting checkpoint");
            var originalSteps=DevelopmentBlueprint.steps(originalShop);
            var ctor=CityLifeState.DevelopmentProject.class.getDeclaredConstructor(String.class,String.class,String.class,long.class,long.class,int.class,UUID.class,String.class);ctor.setAccessible(true);
            var original=ctor.newInstance(originalShop.id(),source.id(),source.id(),128L,CityLifeService.cycle(level.getServer()),originalSteps.size(),null,null);
            var add=CityLifeState.class.getDeclaredMethod("addDevelopment",CityLifeState.DevelopmentProject.class);add.setAccessible(true);
            var funds=(Map<Integer,Long>)value(state,"publicFunds");long money=state.totalGold();
            helper.assertTrue((Boolean)add.invoke(state,original)&&state.publicBalance(0)>=original.escrow()+100,"The starting checkpoint uses the original public commitment");
            funds.put(0,state.publicBalance(0)-original.escrow());var finite=new TreeMap<String,Integer>();for(var step:originalSteps)finite.merge(itemKey(step.item()),1,Integer::sum);seed(finite);
            for(int index=0;index<originalSteps.size();index++) {
                var step=originalSteps.get(index);boolean removed=false;for(int slot=0;slot<sourceStock.getContainerSize();slot++)if(sourceStock.getItem(slot).is(step.item())){removed=sourceStock.removeItem(slot,1).getCount()==1;break;}
                helper.assertTrue(removed&&InfrastructureGeneration.placeDevelopmentStep(level,originalShop,step),"Every original starting-shop cell consumes its separate finite native input");
                field(original,"cursor",index+1);field(original,"escrow",original.escrow()-1);field(company,"cash",company.cash()+1);
            }
            helper.assertTrue(sourceStock.isEmpty()&&InfrastructureGeneration.developmentClear(level,originalShop,originalSteps,originalSteps.size()),"The whole paid starting checkpoint is physically installed");
            funds.put(0,state.publicBalance(0)+original.escrow());field(original,"escrow",0L);
            helper.assertTrue(state.registerFacility(originalShop.id(),originalShop.kind().name(),0,0,originalShop.address()),"The existing registry owns the original starting business and capital");
            ((Map<?,?>)value(state.business(originalShop.id()),"stock")).clear();field(original,"commissioned",true);infrastructure.markDevelopmentComplete(originalShop.id());
            helper.assertTrue(state.totalGold()==money&&InfrastructureServer.isReady(level,originalShop.id()),"The original funded starting checkpoint conserves gold and has physical readiness");
            prerequisite.put("facility",originalShop.id());prerequisite.put("authored_paid_checkpoint",true);prerequisite.put("steps",originalSteps.size());
            prerequisite.put("cells",originalSteps.stream().mapToInt(s->s.cells().size()).sum());prerequisite.put("materials",finite);prerequisite.put("observed_sales",original.observedSales());
            prerequisite.put("cursor",original.cursor());prerequisite.put("escrow",original.escrow());prerequisite.put("commissioned",original.commissioned());
            prerequisite.put("money_before",money);prerequisite.put("money_after",state.totalGold());
        }
        private int seed(Map<String,Integer> bill) {
            helper.assertTrue(sourceStock.isEmpty(),"A declared initial input bill cannot overwrite held native custody");int slot=0;
            for(var entry:bill.entrySet()){var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(entry.getKey()));for(int left=entry.getValue();left>0;left-=64){
                helper.assertTrue(slot<sourceStock.getContainerSize(),"The finite input bill fits the actual native source barrel");sourceStock.setItem(slot++,new ItemStack(item,Math.min(64,left)));}}
            sourceStock.setChanged();return slot;
        }
        private long realizedSales(){return state.businesses().stream().filter(b->{var p=state.property(b.facility());return p.country()==0&&p.city()==0&&Set.of("RESTAURANT","SUPERMARKET").contains(p.kind());}).mapToLong(CityLifeState.Business::totalSales).sum();}

        private TestHunters addViewer(BlockPos position) throws Exception {
            var viewer = TestHunters.unawakened(helper); viewers.add(viewer);
            viewer.player.setPos(Vec3.atBottomCenterOf(position));
            level.addNewPlayer(viewer.player); society.registerPlayer(viewer.player);
            return viewer;
        }

        void start() {
            // A reused disposable GameTest save can retain an original
            // simulation anchor a few ticks ahead of its newly started level.
            // Observe a completed tick after that native anchor before measuring
            // the cycle window: GameTest observes before native ServerTick.Post;
            // neither clock nor the existing gameplay deadline is changed.
            NativeFixtureReadiness.run(helper,"automatic_annex_growth",()->NativeFixtureReadiness.ready(level,chunks,source.groundY()+1)
                    &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(level.getServer())&&society.data.isWorldAgeInitialized()
                    &&level.getGameTime()>society.data.getLastSimulationTick(),NATIVE_CYCLE_TICKS+BUILD_TICKS+1,
                    ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);
        }
        private void createDemand() throws ReflectiveOperationException {
            helper.assertTrue(realizedSales()==0&&state.developments().isEmpty(),"No sales watermark or paid development is prefilled");
            purchase(supermarketCustomer,supermarket,CityLifeState.Good.BREAD,16,"baseline_sales");purchase(restaurantCustomer,restaurant,CityLifeState.Good.BREAD,16,"baseline_sales");
            originalShopCheckpoint();helper.assertTrue(seed(initialMaterials)==23&&sourceMaterials().equals(initialMaterials),
                    "The 651 annex inputs are declared once in23 native slots before publication; no runtime replenishment follows");
            demand.put("baseline_sales",realizedSales());demand.put("required_watermark",256L);
            // Untouched original apple/potato stock supplies new demand. No
            // forced restock, counter edit or replacement customer is needed.
            purchase(supermarketCustomer,supermarket,CityLifeState.Good.APPLE,8,"new_growth_demand");purchase(supermarketCustomer,supermarket,CityLifeState.Good.BAKED_POTATO,8,"new_growth_demand");
            purchase(restaurantCustomer,restaurant,CityLifeState.Good.APPLE,8,"new_growth_demand");purchase(restaurantCustomer,restaurant,CityLifeState.Good.BAKED_POTATO,8,"new_growth_demand");
            helper.assertTrue(realizedSales()==256&&infrastructure.plan().growthReservations().isEmpty()&&state.development(target.id())==null&&worker.gold()==200,
                    "Exactly128 new paid sales follow the prior128 watermark without reserving land for an unavailable engineer");
            demand.put("actual_sales",realizedSales());demand.put("incremental_paid_sales",128L);demand.put("tick",level.getGameTime());
            demandCreated=true;demandCycle=CityLifeService.cycle(level.getServer());cycleWaitStarted=level.getGameTime();capture("actual_new_retail_demand");
        }
        private void publish() throws ReflectiveOperationException {
            helper.assertTrue(infrastructure.plan().growthReservations().isEmpty()&&state.development(target.id())==null&&worker.gold()==200&&sourceMaterials().equals(initialMaterials),
                    "No land reservation, payment or native annex prefix precedes original engineer publication");
            buildCycle=CityLifeService.cycle(level.getServer());helper.assertTrue(buildCycle>demandCycle&&level.getGameTime()-society.data.getLastSimulationTick()<=1,
                    "The build starts at a genuine new native cycle with no clock or deadline edit");
            field(worker,"routine",CityLifeState.Routine.WORKING);field(worker,"lastRoutineSlot",level.getGameTime()/6000);state.density(1);
            body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"The original engineer has one ordinary native body");body.setUUID(worker.id());body.setPersistenceRequired();body.setCanPickUpLoot(false);
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);initialPosition=Vec3.atBottomCenterOf(source.entrance());body.setPos(initialPosition);
            helper.assertTrue(level.addFreshEntity(body)&&level.getEntity(worker.id())==body,"Only initial publication places this original body at its original supplier entrance");
            previousPosition=initialPosition;started=level.getGameTime();baselineGold=state.totalGold();baselinePublic=state.publicBalance(0);baselineInflow=state.externalInflow();baselineOutflow=state.externalOutflow();
            baselineSupplierValue=company.cash()+company.totalWages()+stockValue(company);baselineStockValue=stockValue();baselineWages=company.totalWages();baselineSupplierSales=company.totalSales();
            baselineMoney=moneyBoundary();observedMoney=baselineMoney;baselineWorkerFlow=transportFlow(new Actor(ActorKind.CIVILIAN,worker.id()));
            helper.assertTrue(baselineWorkerFlow.paid()==0&&baselineWorkerFlow.refunded()==0,"No worker trip or refund is prefilled");
            SocietyServices.state(level.getServer()).commerce().lots().forEach(lot->knownLots.add(lot.id));precedingBuyerAccounts=buyerAccounts();precedingGoods=Map.copyOf(company.stock());
            precedingSourceSales=company.totalSales();precedingRestockCycle=number(company,"lastRestockCycle");rememberEconomy();capture("original_engineer_published");
            precedingWages=company.totalWages();precedingWorkerGold=worker.gold();precedingPaidCycle=number(worker,"lastPaidCycle");
            NativeGrowthCycleObservation.begin(level.getServer(),this);cycleObserverInstalled=true;
            // No fixture clock, worker movement, AI, logical location, material
            // stock, goods, path or paid-prefix write occurs after publication.
        }
        private void step() throws ReflectiveOperationException {
            if(closed)return;long now=level.getGameTime();if(!demandCreated){createDemand();return;}
            if(body==null) {
                helper.assertTrue(infrastructure.plan().growthReservations().isEmpty()&&state.development(target.id())==null&&worker.gold()==200&&sourceMaterials().equals(initialMaterials),
                        "Waiting for a real native cycle cannot supply workers, edit funds or create annex progress");
                if(CityLifeService.cycle(level.getServer())<=demandCycle){helper.assertTrue(now-cycleWaitStarted<NATIVE_CYCLE_TICKS,"Unchanged24000-tick preparation bound: "+diagnostics());if((now-cycleWaitStarted)%1000==0)capture("waiting_for_native_cycle");return;}
                helper.assertTrue(now-cycleWaitStarted<=NATIVE_CYCLE_TICKS,"The real cycle wait remains within its original limit");publish();return;
            }
            var current=state.development(target.id());if(project==null&&current!=null)project=current;observeMovement();
            helper.assertTrue(nativeObservationFailure.isEmpty()&&nativeCycleBefore==null,
                    "The exact native cycle observer must finish intact: "+nativeObservationFailure);
            helper.assertTrue(now-started<BUILD_TICKS&&CityLifeService.cycle(level.getServer())==buildCycle+nativeCycles.size(),
                    "The new 651-step annex stays within its explicit39755-tick work allowance and observed native cycles: "+diagnostics());
            if((now-started)%1000==0)com.mojang.logging.LogUtils.getLogger().info(
                    "HG_NATIVE_GROWTH_PROGRESS tick={} elapsed={} limit={} nativeCycle={} cursor={} pickups={} walked={} body={}",
                    now,now-started,BUILD_TICKS,CityLifeService.cycle(level.getServer()),project==null?0:project.cursor(),pickups,walked,body.position());
            helper.assertTrue(level.getEntity(worker.id())==body&&body.isAlive()&&!body.isRemoved(),"The one original native engineer remains the same living body");
            boolean building=project==null||!project.commissioned();double movement=body.position().distanceTo(previousPosition);walked+=movement;
            if(building){largestStep=Math.max(largestStep,movement);helper.assertTrue(movement<=1.5&&!body.isPassenger()&&!body.isNoAi()&&!body.isNoGravity(),
                    "Every build tick retains ordinary independent native collision movement without repositioning");
                helper.assertTrue(worker.trip()==null&&worker.destination().isEmpty()&&worker.location().equals(source.id()),"The original same-source construction anchor never substitutes logical arrival for actual attendance");}
            helper.assertTrue(infrastructure.plan().fingerprint().equals(plan.fingerprint())&&infrastructure.plan().generationPlan().fingerprint().equals(plan.fingerprint())
                    &&RoadConstructionServer.planFor(level).orElseThrow().fingerprint().equals(road.fingerprint())&&state.civilians().size()==originalPeople,
                    "Appended land preserves frozen generation, roads and original population");
            observeWorkshopTransactions();observeWages();observedMoney=moneyBoundary();verifyEconomy();
            if(reservation.isEmpty()&&!infrastructure.plan().growthReservations().isEmpty())observeReservation();
            if(project!=null&&opening.isEmpty())observeOpening();
            if(project==null){assertMaterials(0,"",0);helper.assertTrue(state.property(target.id())==null&&!InfrastructureServer.isReady(level,target.id()),"A pending proposal exposes no consumer or paid work");previousPosition=body.position();rememberEconomy();return;}
            helper.assertTrue(current==project&&project.repairIndex()==-1&&!cargoReturn()&&(project.commissioned()?project.worker()==null:project.worker()==null||worker.id().equals(project.worker())),
                    "The same original project retains sole workforce/custody without substitute work or fabricated repair credit");
            int cursor=project.cursor(),carried=cargoCount();String carriedItem=cargoItem();assertMaterials(cursor,carriedItem,carried);
            if(carried>previousCargo){helper.assertTrue(previousCargo==0&&cursor==observedCursor&&worker.id().equals(project.worker())&&body.distanceToSqr(Vec3.atCenterOf(MunicipalRepairSupply.locker(source)))<=36,
                    "An attended source pickup moves one finite native stack into original persisted project custody");pickups++;events.add(event("pickup",now,observedCursor,cursor,previousCargo,carried,carriedItem));capture("native_supplier_pickup");}
            if(cursor!=observedCursor){
                helper.assertTrue(cursor==observedCursor+1&&previousCargo>0&&carried==previousCargo-1&&previousCargoItem.equals(itemKey(steps.get(observedCursor).item()))&&worker.id().equals(precedingWorker)
                        &&(project.commissioned()?project.worker()==null:worker.id().equals(project.worker())),"One paid native cursor advance consumes exactly one already-held original item");
                long paidTick=number(project,"lastBuildTick");helper.assertTrue(paidTick>=now-1&&paidTick<=now&&(lastPlacement<0||paidTick-lastPlacement>=20),
                        "Actual native writes and payments retain at least20 unchanged ticks between steps");
                var placed=steps.get(observedCursor);helper.assertTrue(visibleFrom(previousPosition,placed.position())||visibleFrom(body.position(),placed.position()),
                        "The same engineer has the original six-block native collision sight for each paid write");
                for(var cell:placed.cells())helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state())&&(!cell.state().hasBlockEntity()||level.getBlockEntity(cell.position())!=null&&!level.getBlockEntity(cell.position()).isRemoved()),
                        "All cells and required native block entities of every paid step physically exist");
                var row=event("placement",now,observedCursor,cursor,previousCargo,carried,previousCargoItem);row.put("paid_tick",paidTick);row.put("native_cell_count",placed.cells().size());
                placementCycles.add(CityLifeService.cycle(level.getServer()));
                row.put("cells",placed.cells().stream().map(c->Map.of("position",position(c.position()),"state",c.state().toString())).toList());events.add(row);
                lastPlacement=paidTick;observedCursor=cursor;capture("native_paid_placement");
            }
            helper.assertTrue(project.escrow()==(project.commissioned()?0:EXPECTED_COMMITMENT-cursor)&&company.totalSales()==baselineSupplierSales+verifiedWorkshopSales
                    &&company.cash()+company.totalWages()+stockValue(company)==baselineSupplierValue+cursor+verifiedWorkshopSales-verifiedWorkshopCost,
                    "Each placed item pays exactly one existing company gold while original commitment custody remains exact");
            var flow=transportFlow(new Actor(ActorKind.CIVILIAN,worker.id()));long paid=flow.paid()-baselineWorkerFlow.paid(),refund=flow.refunded()-baselineWorkerFlow.refunded();
            if(!project.commissioned()||completion.isEmpty())helper.assertTrue(company.totalWages()-baselineWages==worker.gold()-200+paid-refund,
                    "Original construction and commissioning wages conserve employer and worker money; released routines retain their ordinary spending owner");
            if(!project.commissioned())helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&state.property(target.id())==null&&state.business(target.id())==null,"Partial work has no commissioned property, business, consumer or sale");
            previousPosition=body.position();previousCargo=carried;previousCargoItem=carriedItem;precedingWorker=project.worker();rememberEconomy();
            if((now-started)%100==0)capture("building");if(!project.commissioned())return;if(completion.isEmpty())observeCommission();
            if(!used){
                if(state.business(target.id()).stock().getOrDefault(CityLifeState.Good.BREAD,0)<1)return;
                purchase(customer,target,CityLifeState.Good.BREAD,1,"first_annex_use");firstUse.putAll(purchases.getLast());used=true;long before=realizedSales();
                purchase(supermarketCustomer,supermarket,CityLifeState.Good.APPLE,8,"capacity_hold_demand");purchase(supermarketCustomer,supermarket,CityLifeState.Good.BAKED_POTATO,8,"capacity_hold_demand");
                purchase(restaurantCustomer,restaurant,CityLifeState.Good.APPLE,8,"capacity_hold_demand");purchase(restaurantCustomer,restaurant,CityLifeState.Good.BAKED_POTATO,8,"capacity_hold_demand");
                capacityHold.put("sales_before",before);capacityHold.put("sales_after",realizedSales());capacityHold.put("incremental_paid_sales",128L);capacityHold.put("required_watermark",project.observedSales()+128);
                capacityHold.put("reservations_before",infrastructure.plan().growthReservations().size());capacityHold.put("growth_fingerprint_before",infrastructure.plan().growthFingerprint());useStarted=now;beginResident();rememberEconomy();
            }
            observeResident();if(!residentArrived||now-useStarted<100||!verifyCapacityHold())return;observedMoney=moneyBoundary();verifyEconomy();
            passed=true;capture("automatic_annex_commissioned_used_and_capacity_held");close();helper.succeed();
        }
        private void observeReservation() throws ReflectiveOperationException {
            var actual=infrastructure.plan().growthReservations();
            // Retain the rejected proposal and read-only physical operands
            // before the original assertion can end this journey. The gate
            // wrappers preserve its order and original short-circuit calls.
            reservationObservation.put("tick",level.getGameTime());reservationObservation.put("evaluated_gates",reservationGates);
            try{observeReservationInputs(actual);}catch(RuntimeException diagnosticFailure){reservationObservation.put("diagnostic_error",diagnosticFailure.toString());}
            helper.assertTrue(reservationGate("exact_declared_reservation",actual.equals(List.of(fixture.proposal)))
                    &&reservationGate("project_absent",project==null)
                    &&reservationGate("original_development_clear",InfrastructureGeneration.developmentClear(level,target,steps,0))
                    &&reservationGate("all_paid_cells_air",steps.stream().flatMap(s->s.cells().stream()).allMatch(c->level.getBlockState(c.position()).isAir()))
                    &&reservationGate("property_absent",state.property(target.id())==null)&&reservationGate("business_absent",state.business(target.id())==null),
                    "The ordinary scheduler alone reserves exact supported land with every annex cell still unpaid and absent");
            reservation.put("tick",level.getGameTime());reservation.put("facility",target.id());reservation.put("supplier",source.id());reservation.put("anchor",fixture.proposal.anchor());
            reservation.put("fingerprint",fixture.proposal.fingerprint());reservation.put("road_fingerprint",fixture.proposal.roadFingerprint());reservation.put("growth_fingerprint",infrastructure.plan().growthFingerprint());
            reservation.put("count",actual.size());reservation.put("cursor",0);reservation.put("cargo",0);reservation.put("installed_cells",0);
            reservation.put("property",false);reservation.put("business",false);reservation.put("ready",false);capture("automatic_empty_land_reservation");
        }
        private boolean reservationGate(String name,boolean result){reservationGates.put(name,result);return result;}
        /** Observe immutable plans and already-loaded native maps only. This
         * never repeats a search/admission owner, loads a chunk or promotes a
         * pending block entity. Unreached original gates remain absent above. */
        private void observeReservationInputs(List<InfrastructurePlan.GrowthReservation> actual){
            reservationObservation.put("declared",reservationDescription(fixture.proposal));
            reservationObservation.put("actual_count",actual.size());reservationObservation.put("actual_omitted",Math.max(0,actual.size()-8));
            reservationObservation.put("actual",actual.stream().limit(8).map(this::reservationDescription).toList());
            reservationObservation.put("same_saved_owner",InfrastructureServer.checkpointFor(level).orElse(null)==infrastructure);
            reservationObservation.put("same_city_state",CityLifeService.state(level.getServer())==state);
            reservationObservation.put("generation_fingerprint",infrastructure.plan().generationPlan().fingerprint());
            reservationObservation.put("growth_fingerprint",infrastructure.plan().growthFingerprint());
            reservationObservation.put("declared_facility_matches",InfrastructureServer.facility(level,target.id()).filter(target::equals).isPresent());
            reservationObservation.put("declared_land_ready",infrastructure.landReady(target.id()));
            reservationObservation.put("declared_project_present",state.development(target.id())!=null);
            reservationObservation.put("declared_property_present",state.property(target.id())!=null);
            reservationObservation.put("declared_business_present",state.business(target.id())!=null);
            reservationObservation.put("retail_search_cursor",infrastructure.growthSearchCursor(source.site(),FacilityKind.SHOP));
            reservationObservation.put("housing_search_cursor",infrastructure.growthSearchCursor(source.site(),FacilityKind.HOUSE));
            reservationObservation.put("declared_loaded_land",loadedReservationLand(target));
        }
        private Map<String,Object> reservationDescription(InfrastructurePlan.GrowthReservation proposal){
            var f=proposal.facility();var bounds=f.footprint();var row=new LinkedHashMap<String,Object>();
            row.put("fingerprint",proposal.fingerprint());row.put("equals_declared",proposal.equals(fixture.proposal));
            row.put("facility",f.id());row.put("kind",f.kind().name());row.put("supplier",proposal.supplier());row.put("anchor",proposal.anchor());
            row.put("footprint",List.of(bounds.minX(),bounds.minZ(),bounds.maxX(),bounds.maxZ()));row.put("ground_y",f.groundY());
            row.put("vertical_bounds",List.of(f.minimumY(),f.maximumY()));row.put("facing",f.facing().name());row.put("template",f.templateId());
            row.put("frontage",position(proposal.frontage()));row.put("entrance",position(f.entrance()));row.put("road_fingerprint",proposal.roadFingerprint());return row;
        }
        private Map<String,Object> loadedReservationLand(InfrastructurePlan.Facility f){
            var bounds=f.footprint();var row=new LinkedHashMap<String,Object>();
            if(bounds.width()>32||bounds.depth()>32||f.maximumY()-f.minimumY()>64){row.put("omitted_unexpected_bounds",true);return row;}
            var volume=new net.minecraft.world.phys.AABB(bounds.minX(),f.minimumY(),bounds.minZ(),bounds.maxX()+1,f.maximumY()+1,bounds.maxZ()+1);
            var occupants=level.getEntities((net.minecraft.world.entity.Entity)null,volume,
                    entity->entity instanceof net.minecraft.world.entity.LivingEntity||entity.canBeCollidedWith());
            row.put("occupant_count",occupants.size());row.put("occupants_omitted",Math.max(0,occupants.size()-16));
            row.put("occupants",occupants.stream().limit(16).map(entity->Map.of("uuid",entity.getUUID(),
                    "type",BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(),"position",vector(entity.position()),
                    "box",box(entity.getBoundingBox()),"alive",entity.isAlive(),"registered_civilian",state.civilian(entity.getUUID())!=null)).toList());
            int unloadedColumns=0,invalidSupports=0,nonAir=0,blockEntities=0,pendingEntities=0;
            var supports=new ArrayList<Map<String,Object>>();var cells=new ArrayList<Map<String,Object>>();
            for(int z=bounds.minZ();z<=bounds.maxZ();z++)for(int x=bounds.minX();x<=bounds.maxX();x++){
                var chunk=level.getChunkSource().getChunkNow(x>>4,z>>4);
                if(chunk==null){unloadedColumns++;continue;}
                var support=new BlockPos(x,f.groundY()-1,z);var ground=chunk.getBlockState(support);
                boolean entity=chunk.getBlockEntities().containsKey(support),pending=chunk.getBlockEntityNbt(support)!=null;
                boolean soil=(ground.is(Blocks.GRASS_BLOCK)||ground.is(Blocks.DIRT)||ground.is(Blocks.COARSE_DIRT)||ground.is(Blocks.ROOTED_DIRT)
                        ||ground.is(Blocks.PODZOL)||ground.is(Blocks.MYCELIUM))&&ground.isFaceSturdy(level,support,Direction.UP)&&ground.getFluidState().isEmpty();
                if(!soil||entity||pending||!level.getWorldBorder().isWithinBounds(support)){
                    invalidSupports++;if(supports.size()<16)supports.add(Map.of("position",position(support),"state",ground.toString(),
                            "block_entity",entity,"pending_block_entity",pending,"inside_border",level.getWorldBorder().isWithinBounds(support)));
                }
                for(int y=f.minimumY();y<=f.maximumY();y++){
                    var p=new BlockPos(x,y,z);var block=chunk.getBlockState(p);entity=chunk.getBlockEntities().containsKey(p);pending=chunk.getBlockEntityNbt(p)!=null;
                    if(!block.isAir())nonAir++;if(entity)blockEntities++;if(pending)pendingEntities++;
                    if((!block.isAir()||entity||pending)&&cells.size()<16)cells.add(Map.of("position",position(p),"state",block.toString(),
                            "block_entity",entity,"pending_block_entity",pending));
                }
            }
            row.put("unloaded_columns",unloadedColumns);row.put("invalid_support_count",invalidSupports);row.put("invalid_support_samples",supports);
            row.put("non_air_cells",nonAir);row.put("block_entities",blockEntities);row.put("pending_block_entities",pendingEntities);row.put("obstruction_samples",cells);
            return row;
        }
        private void observeOpening() throws ReflectiveOperationException {
            helper.assertTrue(!reservation.isEmpty()&&project.facility().equals(target.id())&&project.supplier().equals(source.id())&&project.anchor().equals(source.id())
                    &&project.observedSales()==256&&project.steps()==EXPECTED_STEPS&&project.cursor()==0&&project.escrow()==EXPECTED_COMMITMENT&&cargoCount()==0&&!project.commissioned()
                    &&Objects.equals(value(project,"reservationFingerprint"),fixture.proposal.fingerprint()),
                    "The next original scheduler pass funds the exact proof-bound zero-prefix annex from actual new sales");
            long stockDelta=stockValue()-precedingStockValue,settled=observedMoney.settledCountryZero()-precedingSettled,cost=verifiedWorkshopCost-precedingWorkshopCost;
            helper.assertTrue(state.publicBalance(0)-precedingPublic==stockDelta+settled+cost-EXPECTED_COMMITMENT,
                    "Exact5651 funding comes from observed public funds after actual paid restock and route settlements");
            opening.put("tick",level.getGameTime());opening.put("facility",project.facility());opening.put("supplier",project.supplier());opening.put("anchor",project.anchor());
            opening.put("reservation_fingerprint",value(project,"reservationFingerprint"));opening.put("observed_sales",project.observedSales());opening.put("steps",project.steps());
            opening.put("cursor",project.cursor());opening.put("cargo",cargoCount());opening.put("escrow",project.escrow());opening.put("before",precedingEconomy);opening.put("after",economy());capture("automatic_zero_prefix_funded_project");
        }
        private Map<String,Object> event(String type,long tick,int before,int after,int cargoBefore,int cargoAfter,String item) {
            var row=new LinkedHashMap<String,Object>();row.put("type",type);row.put("tick",tick);row.put("worker",worker.id());row.put("cursor_before",before);row.put("cursor_after",after);
            row.put("item",item);row.put("cargo_before",cargoBefore);row.put("cargo_after",cargoAfter);row.put("escrow_before",EXPECTED_COMMITMENT-before);row.put("escrow_after",project.escrow());row.put("commissioned",project.commissioned());
            row.put("position",vector(body.position()));row.put("previous_position",vector(previousPosition));row.put("walked",walked);row.put("largest_tick_step",largestStep);
            row.put("source_materials",sourceMaterials());row.put("money",economy());return row;
        }
        private void observeCommission() throws ReflectiveOperationException {
            var flow=transportFlow(new Actor(ActorKind.CIVILIAN,worker.id()));long paid=flow.paid()-baselineWorkerFlow.paid(),refund=flow.refunded()-baselineWorkerFlow.refunded();
            long workDays=CityLifeService.cycle(level.getServer())-buildCycle+1,expectedWages=45*workDays;
            helper.assertTrue(workDays==2&&paidWorkCycles.equals(placementCycles)&&paidWorkCycles.size()==workDays
                    &&paidWorkCycles.contains(buildCycle)&&paidWorkCycles.contains(buildCycle+1)&&wageReceipts.size()==workDays,
                    "The longer annex witnesses actual paid construction on both original native days, without edited clocks or skipped daily wages");
            helper.assertTrue(project.cursor()==EXPECTED_STEPS&&observedCursor==EXPECTED_STEPS&&pickups==EXPECTED_PICKUPS&&cargoCount()==0
                    &&sourceMaterials().values().stream().allMatch(n->n==0)&&worker.gold()+paid-refund==200+expectedWages&&company.totalWages()==baselineWages+expectedWages&&walked>100&&body.position().distanceToSqr(initialPosition)>16,
                    "The same original engineer completes651 steps and117 pickups, exhausts the finite bill and receives its unchanged45-gold wage on each actual work day");
            helper.assertTrue(InfrastructureGeneration.developmentClear(level,target,steps,steps.size())&&InfrastructureServer.isReady(level,target.id())&&state.property(target.id())!=null
                    &&state.business(target.id())!=null&&project.worker()==null&&project.escrow()==0,"Only original full-blueprint and utility owners commission the fully paid annex");
            helper.assertTrue(state.business(target.id()).cash()+stockValue(state.business(target.id()))==5000&&state.business(target.id()).totalSales()==0&&state.civilians().size()==originalPeople,
                    "Exactly5000 reserved capital funds normal paid stock without creating residents or extra startup money");
            completion.put("tick",level.getGameTime());completion.put("cursor",project.cursor());completion.put("cargo",cargoCount());completion.put("escrow",project.escrow());
            completion.put("pickups",pickups);completion.put("source_materials",sourceMaterials());completion.put("ready",InfrastructureServer.isReady(level,target.id()));
            completion.put("property",state.property(target.id())!=null);completion.put("business",state.business(target.id())!=null);completion.put("commissioned",project.commissioned());
            completion.put("company_capital_and_stock",state.business(target.id()).cash()+stockValue(state.business(target.id())));completion.put("worker",worker.id());
            completion.put("worker_gold",worker.gold());completion.put("paid_fares",paid);completion.put("refunds",refund);completion.put("wage",company.totalWages()-baselineWages);
            completion.put("daily_wage",45);completion.put("worked_cycles",List.copyOf(paidWorkCycles));completion.put("placement_cycles",List.copyOf(placementCycles));
            completion.put("walked",walked);completion.put("largest_tick_step",largestStep);completion.put("initial_position",vector(initialPosition));completion.put("position",vector(body.position()));
            completion.put("people",state.civilians().size());completion.put("money",economy());capture("fully_native_paid_commissioning");
        }
        private void beginResident() throws ReflectiveOperationException {
            var quote=TransportService.quote(level.getServer(),source.id(),target.id(),0,EnumSet.of(Mode.WALK));
            helper.assertTrue(quote.available()&&quote.fare()==0&&quote.legs().size()==1&&TransportState.growthWalk(quote.legs().getFirst()),"Production transport now offers the actual commissioned proof-bound pedestrian entrance");
            residentRoute=quote.legs().getFirst();var entry=source.entrance();residentBody=EntityType.VILLAGER.create(level);residentBody.setUUID(resident.id());residentBody.setPersistenceRequired();residentBody.setCanPickUpLoot(false);
            residentBody.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);residentBody.setPos(Vec3.atBottomCenterOf(entry));state.density(2);
            helper.assertTrue(level.addFreshEntity(residentBody)&&level.getEntity(resident.id())==residentBody,"One separately existing original resident publishes once at its unchanged original public entrance");
            var booking=TransportService.requestTrip(level.getServer(),resident.id(),ActorKind.CIVILIAN,source.id(),target.id(),Purpose.COMMUTE,0);
            helper.assertTrue(booking.ok(),"The original transport service books its offered real zero-fare walk");residentTicket=booking.tripId();
            field(resident,"trip",residentTicket);field(resident,"destination",target.id());field(resident,"position",new CityLifeState.Position(entry.getX(),entry.getY(),entry.getZ()));
            residentBody.getPersistentData().putUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG,residentTicket);residentInitial=residentBody.position();residentPrevious=residentInitial;
            residentReceipt.put("resident",resident.id());residentReceipt.put("ticket",residentTicket);residentReceipt.put("route",residentRoute.id());residentReceipt.put("route_manifest",residentRoute.roadEdges());
            residentReceipt.put("origin",source.id());residentReceipt.put("destination",target.id());residentReceipt.put("start_tick",level.getGameTime());residentReceipt.put("initial_position",vector(residentInitial));
            residentReceipt.put("initial_wallet",resident.gold());residentReceipt.put("fare",0);residentReceipt.put("people_before",originalPeople);
        }
        private void observeResident() {
            if(residentArrived)return;var ticket=TransportService.trip(level.getServer(),residentTicket);
            helper.assertTrue(ticket!=null&&ticket.actor().equals(new Actor(ActorKind.CIVILIAN,resident.id()))&&CityLifeService.transitBody(level,resident.id())==residentBody
                    &&residentBody.isAlive()&&!residentBody.isPassenger()&&!residentBody.isNoAi()&&!residentBody.isNoGravity()&&ticket.paid()==0&&ticket.refundable()==0,
                    "The same original resident, body and ticket retain native walking authority without fare or vehicle invention");
            double moved=residentBody.position().distanceTo(residentPrevious);residentWalked+=moved;residentLargest=Math.max(residentLargest,moved);
            helper.assertTrue(moved<=1.5,"Each resident position change belongs to bounded ordinary native navigation");
            residentMovement.add(Map.of("tick",level.getGameTime(),"position",vector(residentBody.position()),"previous_position",vector(residentPrevious),"distance",moved,"walked",residentWalked,"status",ticket.status().name(),"elapsed",ticket.elapsed()));residentPrevious=residentBody.position();
            if(ticket.status()!=Status.ARRIVED){helper.assertTrue(resident.location().equals(source.id())&&residentTicket.equals(resident.trip())&&ticket.elapsed()<residentRoute.duration(),"No progress estimate credits the annex before original native arrival");return;}
            var destination=Vec3.atBottomCenterOf(target.entrance());helper.assertTrue(residentBody.distanceToSqr(destination)<=16&&residentWalked>=residentInitial.distanceTo(destination)-4.5
                    &&resident.location().equals(target.id())&&resident.trip()==null&&resident.destination().isEmpty()&&GrowthWalking.ready(level,residentRoute)
                    &&!TransportService.completeWalk(level.getServer(),ticket.actor(),residentTicket),"Only one actual native arrival settles the commissioned annex and cannot settle twice");
            residentArrived=true;residentReceipt.put("arrived_tick",level.getGameTime());residentReceipt.put("status",ticket.status().name());residentReceipt.put("position",vector(residentBody.position()));
            residentReceipt.put("entrance",position(target.entrance()));residentReceipt.put("location",resident.location());residentReceipt.put("remaining_trip",resident.trip()==null?"":resident.trip().toString());
            residentReceipt.put("walked",residentWalked);residentReceipt.put("largest_tick_step",residentLargest);residentReceipt.put("final_wallet",resident.gold());residentReceipt.put("people_after",state.civilians().size());
            residentReceipt.put("elapsed",ticket.elapsed());residentReceipt.put("duration",residentRoute.duration());
        }
        private boolean verifyCapacityHold() throws ReflectiveOperationException {
            var current=infrastructure.plan();var power=MunicipalPowerService.reading(level.getServer(),target.id());var water=MunicipalWaterService.reading(level.getServer(),target.id());
            var land=secondLandObservation(current);boolean admissible=Boolean.TRUE.equals(land.get("admissible"));
            capacityHold.put("tick",level.getGameTime());capacityHold.put("held_ticks",level.getGameTime()-useStarted);
            capacityHold.put("power_status",power.status().name());capacityHold.put("power_available",power.available());
            capacityHold.put("power_capacity",power.capacity());capacityHold.put("power_allocated",power.allocated());capacityHold.put("next_power_demand",1);
            capacityHold.put("water_status",water.status().name());capacityHold.put("water_available",water.available());
            capacityHold.put("water_capacity",water.capacity());capacityHold.put("water_allocated",water.allocated());
            capacityHold.put("land_admissible",admissible);capacityHold.put("final_land_observation",land);
            helper.assertTrue(power.available()&&power.capacity()==6&&power.allocated()==6&&water.available(),
                    "The intact six-unit service remains fully allocated during every capacity observation");
            helper.assertTrue(current.growthReservations().equals(List.of(fixture.proposal))&&state.development(secondProposal.facility().id())==null&&state.property(secondProposal.facility().id())==null
                    &&current.growthFingerprint().equals(capacityHold.get("growth_fingerprint_before"))&&realizedSales()>=project.observedSales()+128,
                    "Waiting for an unoccupied site cannot reserve land, create another project or property, or lose the actual paid demand");
            var check=CityDevelopment.class.getDeclaredMethod("spareUtilities",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,InfrastructurePlan.Facility.class);check.setAccessible(true);
            boolean spare=(Boolean)check.invoke(null,level,state,current.withGrowthReservation(secondProposal),secondProposal.facility());
            helper.assertTrue(!spare&&current.growthReservations().equals(List.of(fixture.proposal))&&state.development(secondProposal.facility().id())==null&&state.property(secondProposal.facility().id())==null
                    &&current.growthFingerprint().equals(capacityHold.get("growth_fingerprint_before"))&&realizedSales()>=project.observedSales()+128,
                    "Real subsequent paid demand cannot fund or reserve a seventh utility unit from the same six physical units");
            capacityHold.put("spare_utilities",spare);capacityHold.put("reservations_after",current.growthReservations().size());
            capacityHold.put("growth_fingerprint_after",current.growthFingerprint());capacityHold.put("next_project",false);capacityHold.put("next_property",false);
            if(!admissible) {
                helper.assertTrue(((Number)land.get("occupant_count")).intValue()>0
                        &&Boolean.TRUE.equals(land.get("same_city_state"))&&Boolean.TRUE.equals(land.get("bound_infrastructure"))&&Boolean.TRUE.equals(land.get("same_road"))
                        &&Boolean.TRUE.equals(land.get("geometry_available"))&&Boolean.TRUE.equals(land.get("source_public_ready"))&&Boolean.TRUE.equals(land.get("road_reached"))
                        &&((Number)land.get("invalid_support_count")).intValue()==0&&((Number)land.get("invalid_cell_count")).intValue()==0
                        &&((Number)land.get("road_cells_inside_footprint")).intValue()==0,
                        "Only an observed native occupant may defer the unchanged capacity proof; all other original land conditions must remain intact");
                // Wait for native occupancy to clear without changing any body. The existing
                // per-step build and overall gameplay deadlines still apply.
                capacityHold.putIfAbsent("occupancy_wait_started_tick",level.getGameTime());
                capacityHold.putIfAbsent("first_occupied_land_observation",land);capacityHold.put("last_occupied_land_observation",land);
                capacityHold.put("occupied_checks",((Number)capacityHold.getOrDefault("occupied_checks",0)).intValue()+1);
                capacityHold.put("occupancy_wait_ticks",level.getGameTime()-((Number)capacityHold.get("occupancy_wait_started_tick")).longValue());return false;
            }
            if(capacityHold.containsKey("occupancy_wait_started_tick"))
                capacityHold.put("occupancy_wait_ticks",level.getGameTime()-((Number)capacityHold.get("occupancy_wait_started_tick")).longValue());
            helper.assertTrue(power.available()&&power.capacity()==6&&power.allocated()==6&&water.available()&&admissible,
                    "The intact six-unit service is fully allocated while another actual supported original-road site remains admissible");
            return true;
        }
        /** Bounded observations of the unchanged original admission checks.
         * No block, entity, chunk ticket, policy or scheduler state is changed. */
        private Map<String,Object> secondLandObservation(InfrastructurePlan current) throws ReflectiveOperationException {
            var row=new LinkedHashMap<String,Object>();var next=secondProposal.facility();var box=next.footprint();
            row.put("tick",level.getGameTime());row.put("footprint",List.of(box.minX(),box.minZ(),box.maxX(),box.maxZ()));
            row.put("ground_y",next.groundY());row.put("frontage",position(secondProposal.frontage()));
            row.put("same_city_state",CityLifeService.state(level.getServer())==state);
            row.put("bound_infrastructure",current.fingerprint().equals(state.infrastructureFingerprint()));
            var activeRoad=RoadConstructionServer.planFor(level).orElse(null);row.put("same_road",activeRoad==road);
            row.put("admissible",InfrastructureGrowthPlanner.admissible(level,current,secondProposal));
            var geometry=InfrastructureGrowthPlanner.class.getDeclaredMethod("geometryAvailable",ServerLevel.class,InfrastructurePlan.class,RoadConstructionPlan.class,InfrastructurePlan.GrowthReservation.class);geometry.setAccessible(true);
            row.put("geometry_available",activeRoad!=null&&Boolean.TRUE.equals(geometry.invoke(null,level,current,activeRoad,secondProposal)));
            row.put("facility_already_reserved",current.facility(next.id()).isPresent());
            row.put("anchor_distance_squared",source.entrance().distSqr(next.entrance()));
            row.put("overlapping_facilities",current.facilities().stream().filter(f->f.footprint().intersects(box,f.kind()==FacilityKind.PORT?128:2)).limit(16).map(InfrastructurePlan.Facility::id).toList());
            var countries=com.huntersandgates.country.CountryServer.data(level.getServer());var country=countries.healthy()?countries.state().countries().stream().filter(c->c.id()==next.countryId()).findFirst().orElse(null):null;
            row.put("countries_healthy",countries.healthy());row.put("inside_country",country!=null&&country.bounds().contains(box.minX(),box.minZ())&&country.bounds().contains(box.maxX(),box.maxZ()));
            var cities=com.huntersandgates.worldgen.WorldCityServer.planFor(level).orElse(null);row.put("city_plan_present",cities!=null);
            row.put("overlapping_cities",cities==null?List.of():cities.sites().stream().filter(city->box.minX()<=city.maxChunkX()*16+23&&box.maxX()>=city.minChunkX()*16-8
                    &&box.minZ()<=city.maxChunkZ()*16+23&&box.maxZ()>=city.minChunkZ()*16-8).limit(16).map(city->List.of(city.minChunkX(),city.minChunkZ(),city.maxChunkX(),city.maxChunkZ())).toList());
            var shoulder=next.entrance().relative(next.facing()).below();var shoulderChunk=level.getChunkSource().getChunkNow(shoulder.getX()>>4,shoulder.getZ()>>4);
            var shoulderColumn=activeRoad==null?null:activeRoad.surface(shoulder.getX(),shoulder.getZ()).orElse(null);
            row.put("frontage_column",activeRoad==null?"":activeRoad.surface(secondProposal.frontage().getX(),secondProposal.frontage().getZ()).map(Object::toString).orElse(""));
            row.put("shoulder_column",shoulderColumn==null?"":shoulderColumn.toString());row.put("shoulder_loaded",shoulderChunk!=null);
            row.put("shoulder_checkpoint",RoadConstructionServer.checkpointFor(level).filter(saved->saved.completed(shoulder.getX()>>4,shoulder.getZ()>>4)).isPresent());
            row.put("shoulder_proof_matches",activeRoad!=null&&shoulderChunk!=null&&shoulderChunk.hasData(RoadConstructionServer.CHUNK_PROOF)&&activeRoad.fingerprint().equals(shoulderChunk.getData(RoadConstructionServer.CHUNK_PROOF)));
            row.put("shoulder_traversable",shoulderColumn!=null&&shoulderChunk!=null&&RoadConstruction.traversableColumn(shoulderChunk,shoulder.getX(),shoulder.getZ(),shoulderColumn));
            var publicAnchor=InfrastructureGrowthPlanner.class.getDeclaredMethod("publicAnchor",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class);publicAnchor.setAccessible(true);
            row.put("source_public_ready",publicAnchor.invoke(null,level,state,source));
            var loadedRoads=InfrastructureGrowthPlanner.class.getDeclaredMethod("loadedRoads",ServerLevel.class,InfrastructurePlan.Facility.class,BlockPos.class,int.class);loadedRoads.setAccessible(true);
            var observed=loadedRoads.invoke(null,level,source,secondProposal.frontage(),InfrastructureGrowthPlanner.MAX_ROAD_VISITS);
            row.put("road_reached",value(observed,"reached"));row.put("road_visits",number(observed,"visits"));
            var occupants=level.getEntities((net.minecraft.world.entity.Entity)null,
                    new net.minecraft.world.phys.AABB(box.minX(),next.minimumY(),box.minZ(),box.maxX()+1,next.maximumY()+1,box.maxZ()+1),
                    entity->entity instanceof net.minecraft.world.entity.LivingEntity||entity.canBeCollidedWith());
            row.put("occupant_count",occupants.size());row.put("occupants",occupants.stream().limit(16).map(this::occupantObservation).toList());
            row.put("occupant_snapshots_omitted",Math.max(0,occupants.size()-16));
            int invalidSupports=0,invalidCells=0,roadCells=0;var supports=new ArrayList<Map<String,Object>>();var cells=new ArrayList<Map<String,Object>>();
            for(int z=box.minZ();z<=box.maxZ();z++)for(int x=box.minX();x<=box.maxX();x++) {
                var support=new BlockPos(x,next.groundY()-1,z);var chunk=level.getChunkSource().getChunkNow(x>>4,z>>4);
                if(activeRoad!=null&&activeRoad.surface(x,z).isPresent())roadCells++;
                if(chunk==null) {
                    invalidSupports++;if(supports.size()<16)supports.add(Map.of("position",position(support),"loaded",false));continue;
                }
                var ground=chunk.getBlockState(support);boolean supportEntity=chunk.getBlockEntities().containsKey(support),supportPending=chunk.getBlockEntityNbt(support)!=null;
                boolean soil=(ground.is(Blocks.GRASS_BLOCK)||ground.is(Blocks.DIRT)||ground.is(Blocks.COARSE_DIRT)||ground.is(Blocks.ROOTED_DIRT)
                        ||ground.is(Blocks.PODZOL)||ground.is(Blocks.MYCELIUM))&&ground.isFaceSturdy(level,support,Direction.UP)&&ground.getFluidState().isEmpty();
                if(!level.getWorldBorder().isWithinBounds(support)||!soil||supportEntity||supportPending) {
                    invalidSupports++;if(supports.size()<16)supports.add(Map.of("position",position(support),"loaded",true,
                            "inside_border",level.getWorldBorder().isWithinBounds(support),"state",ground.toString(),"block_entity",supportEntity,"pending_block_entity",supportPending));
                }
                for(int y=next.minimumY();y<=next.maximumY();y++) {
                    var p=new BlockPos(x,y,z);var actual=chunk.getBlockState(p);boolean entity=chunk.getBlockEntities().containsKey(p),pending=chunk.getBlockEntityNbt(p)!=null;
                    boolean training=TrainingService.blocksAt(level,p),tournament=com.huntersandgates.tournament.TournamentService.protectedBlock(level,p);
                    if(!actual.isAir()||entity||pending||training||tournament) {
                        invalidCells++;if(cells.size()<16)cells.add(Map.of("position",position(p),"state",actual.toString(),
                                "block_entity",entity,"pending_block_entity",pending,"training",training,"tournament",tournament));
                    }
                }
            }
            row.put("invalid_support_count",invalidSupports);row.put("invalid_supports",supports);
            row.put("invalid_cell_count",invalidCells);row.put("invalid_cells",cells);row.put("road_cells_inside_footprint",roadCells);
            row.put("clear_loaded_land_observed",occupants.isEmpty()&&invalidSupports==0&&invalidCells==0);return row;
        }
        /** Enrich only bodies returned by the original land query. No extra
         * entity search, native policy call, tag creation or movement occurs;
         * the existing first/latest land receipts retain these bounded rows. */
        private Map<String,Object> occupantObservation(net.minecraft.world.entity.Entity entity) {
            var row=new LinkedHashMap<String,Object>();
            row.put("uuid",entity.getUUID());row.put("type",BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
            row.put("position",vector(entity.position()));row.put("box",box(entity.getBoundingBox()));row.put("alive",entity.isAlive());
            row.put("registered_civilian",state.civilian(entity.getUUID())!=null);
            try {
                row.put("class",entity.getClass().getName());row.put("identity",System.identityHashCode(entity));
                row.put("same_level",entity.level()==level);row.put("added_to_level",entity.isAddedToLevel());
                row.put("observed_by_original_loaded_query",true);row.put("removed",entity.isRemoved());
                row.put("removal_reason",String.valueOf(entity.getRemovalReason()));row.put("entity_tick",entity.tickCount);
                row.put("grounded",entity.onGround());row.put("velocity",vector(entity.getDeltaMovement()));
                row.put("passenger",entity.isPassenger());row.put("vehicle",entity.getVehicle()==null?"":entity.getVehicle().getUUID().toString());
                var raw=diagnosticField(entity,"persistentData");
                row.put("persistent_tag_state",raw instanceof net.minecraft.nbt.CompoundTag?"present":String.valueOf(raw));
                if(raw instanceof net.minecraft.nbt.CompoundTag tag) {
                    String id=tag.getString(com.nexshey.huntersociety.presence.HunterPresenceManager.TAG_PROFILE_ID);
                    row.put("native_profile_tag",id.length()<=128?id:id.substring(0,128));
                    row.put("native_profile_tag_truncated",id.length()>128);
                    if(id.length()==36) {
                      try {
                        // This is the fixture's existing native data owner and
                        // its pure profile-map getter, never enrollment/profileFor.
                        var profile=society.data.getHunterProfile(UUID.fromString(id));
                        var nativeRow=new LinkedHashMap<String,Object>();nativeRow.put("present",profile!=null);
                        if(profile!=null) {
                            nativeRow.put("id",profile.hunterId);nativeRow.put("status",String.valueOf(profile.status));
                            nativeRow.put("operation",String.valueOf(profile.operationalState));
                            nativeRow.put("view",String.valueOf(profile.presenceEntityId));nativeRow.put("view_is_occupant",entity.getUUID().equals(profile.presenceEntityId));
                            nativeRow.put("anchored",profile.presenceAnchored);nativeRow.put("ambient",profile.presenceAmbient);
                            nativeRow.put("anchor",List.of(profile.presenceX,profile.presenceY,profile.presenceZ));
                            nativeRow.put("group",String.valueOf(profile.presenceGroupId));nativeRow.put("last_seen_tick",profile.presenceLastSeenTick);
                            nativeRow.put("expires_tick",profile.presenceExpiresTick);
                        }
                        row.put("native_profile",nativeRow);
                      }catch(IllegalArgumentException malformed){row.put("native_profile",Map.of("unavailable","invalid original profile tag"));}
                    }else row.put("native_profile",Map.of("unavailable",id.isEmpty()?"no original profile tag":"noncanonical original profile tag"));
                }else row.put("native_profile",Map.of("unavailable","no readable existing persistent tag"));
                if(entity instanceof net.minecraft.world.entity.Mob mob) {
                    row.put("no_ai",mob.isNoAi());row.put("spawn_type_raw",diagnosticField(mob,"spawnType"));
                    row.put("no_action_time",diagnosticField(mob,"noActionTime"));row.put("persistence_required",diagnosticField(mob,"persistenceRequired"));
                    var rawTarget=diagnosticField(mob,"target");row.put("attack_target",rawTarget instanceof net.minecraft.world.entity.LivingEntity target
                            ?Map.of("present",true,"uuid",target.getUUID(),"type",BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString(),"position",vector(target.position()))
                            :Map.of("present",false,"raw_state",String.valueOf(rawTarget)));
                    // Native public navigation/control accessors may delegate to
                    // a controlled mount. Record this exact queried body's fields.
                    var rawNavigation=diagnosticField(mob,"navigation");row.put("navigation",rawNavigation instanceof net.minecraft.world.entity.ai.navigation.PathNavigation navigation
                            ?occupantPath(navigation.getPath()):Map.of("unavailable",String.valueOf(rawNavigation)));
                    var rawMove=diagnosticField(mob,"moveControl");row.put("move_control",rawMove instanceof net.minecraft.world.entity.ai.control.MoveControl move
                            ?Map.of("wanted",move.hasWanted(),"target",List.of(move.getWantedX(),move.getWantedY(),move.getWantedZ()),"operation",diagnosticField(move,"operation"))
                            :Map.of("unavailable",String.valueOf(rawMove)));
                    for(String selector:List.of("goalSelector","targetSelector")) {
                        var value=diagnosticField(mob,selector);
                        if(value instanceof net.minecraft.world.entity.ai.goal.GoalSelector goals) {
                            var available=goals.getAvailableGoals();
                            row.put(selector,available.stream().limit(16).map(goal->Map.of("class",goal.getGoal().getClass().getName(),
                                    "priority",goal.getPriority(),"running",goal.isRunning())).toList());
                            row.put(selector+"_omitted",Math.max(0,available.size()-16));
                        }else row.put(selector,String.valueOf(value));
                    }
                    var brain=mob.getBrain();var activities=brain.getActiveActivities();
                    row.put("brain_activities",activities.stream().limit(8).map(Object::toString).sorted().toList());
                    row.put("brain_activities_count",activities.size());row.put("brain_activities_omitted",Math.max(0,activities.size()-8));
                    boolean walkRegistered=brain.checkMemory(MemoryModuleType.WALK_TARGET,net.minecraft.world.entity.ai.memory.MemoryStatus.REGISTERED);
                    row.put("brain_walk_registered",walkRegistered);row.put("brain_walk_target",walkRegistered?brain.getMemory(MemoryModuleType.WALK_TARGET)
                            .map(walk->vector(walk.getTarget().currentPosition())).orElse(List.of()):List.of());
                    boolean pathRegistered=brain.checkMemory(MemoryModuleType.PATH,net.minecraft.world.entity.ai.memory.MemoryStatus.REGISTERED);
                    row.put("brain_path_registered",pathRegistered);row.put("brain_path",occupantPath(pathRegistered?brain.getMemory(MemoryModuleType.PATH).orElse(null):null));
                }
            }catch(RuntimeException unavailable){row.put("observation_unavailable",unavailable.getClass().getName());}
            return row;
        }
        private static Map<String,Object> occupantPath(net.minecraft.world.level.pathfinder.Path path) {
            if(path==null)return Map.of("present",false);
            return Map.of("present",true,"identity",System.identityHashCode(path),"target",position(path.getTarget()),
                    "end",path.getEndNode()==null?List.of():position(path.getEndNode().asBlockPos()),"can_reach",path.canReach(),
                    "done",path.isDone(),"node_count",path.getNodeCount(),"next_node_index",path.getNextNodeIndex());
        }
        private void observeWages() throws ReflectiveOperationException {
            long wages=company.totalWages(),paidCycle=number(worker,"lastPaidCycle");
            if(wages!=precedingWages) {
                helper.assertTrue(wages-precedingWages==45&&paidCycle==CityLifeService.cycle(level.getServer())
                                &&paidCycle>precedingPaidCycle&&paidWorkCycles.add(paidCycle),
                        "Each actual original engineer work day transfers exactly45 gold once from its existing employer");
                if(project==null||!project.commissioned()||completion.isEmpty())helper.assertTrue(worker.gold()-precedingWorkerGold==45,
                        "The construction worker receives the exact observed employer debit before release");
                var row=new LinkedHashMap<String,Object>();row.put("tick",level.getGameTime());row.put("cycle",paidCycle);row.put("worker",worker.id());
                row.put("worker_before",precedingWorkerGold);row.put("worker_after",worker.gold());row.put("wages_before",precedingWages);row.put("wages_after",wages);
                row.put("previous_paid_cycle",precedingPaidCycle);row.put("paid_cycle",paidCycle);row.put("amount",wages-precedingWages);wageReceipts.add(row);
            }else helper.assertTrue(paidCycle==precedingPaidCycle,"An unchanged wage ledger cannot acquire an invented completed work day");
            precedingWages=wages;precedingWorkerGold=worker.gold();precedingPaidCycle=paidCycle;
        }

        /** The observer invokes these only around the deepest original native
         * runCycle overload. Failure is reported by the next GameTest sample,
         * never by changing the native operation's control flow or result. */
        @Override public void before(boolean firstFlag,boolean secondFlag,boolean metricsNull) {
            if(nativeCycleBefore!=null||!nativeCycles.isEmpty())throw new IllegalStateException("Nested or unbounded native daily operation");
            nativeCycleBefore=cycleBoundary();nativeCycleBuyers=buyerAccounts();
            nativeCycleBefore.put("first_flag",firstFlag);nativeCycleBefore.put("second_flag",secondFlag);nativeCycleBefore.put("metrics_null",metricsNull);
            if(!firstFlag||!secondFlag||!metricsNull
                    ||((Number)nativeCycleBefore.get("cycle")).longValue()!=buildCycle+nativeCycles.size()
                    ||((Number)nativeCycleBefore.get("tick")).longValue()-((Number)nativeCycleBefore.get("last_simulation_tick")).longValue()<NATIVE_CYCLE_TICKS)
                throw new IllegalStateException("Observed operation was not the unchanged normal native daily scheduler");
        }
        @Override public void after(boolean firstFlag,boolean secondFlag,boolean metricsNull,int result) {
            if(nativeCycleBefore==null||nativeCycleBuyers==null)throw new IllegalStateException("Native RETURN has no exact HEAD witness");
            var before=nativeCycleBefore;var after=cycleBoundary();nativeCycleAfter=after;
            var beforeMoney=(MoneyBoundary)before.get("money");var afterMoney=(MoneyBoundary)after.get("money");
            if(!Objects.equals(before.get("first_flag"),firstFlag)||!Objects.equals(before.get("second_flag"),secondFlag)||!Objects.equals(before.get("metrics_null"),metricsNull)
                    ||!Objects.equals(before.get("tick"),after.get("tick"))
                    ||((Number)after.get("cycle")).longValue()!=((Number)before.get("cycle")).longValue()+1
                    ||!Objects.equals(after.get("last_simulation_tick"),after.get("tick"))
                    ||!Objects.equals(before.get("city"),after.get("city"))||!Objects.equals(before.get("construction"),after.get("construction"))
                    ||beforeMoney.cityGold()!=afterMoney.cityGold()||beforeMoney.viewerGold()!=afterMoney.viewerGold()
                    ||beforeMoney.transportHeld()!=afterMoney.transportHeld()||beforeMoney.commerceHeld()!=afterMoney.commerceHeld()
                    ||beforeMoney.settledCountryZero()!=afterMoney.settledCountryZero()
                    ||level.getEntity(worker.id())!=body||state.development(target.id())!=project)
                throw new IllegalStateException("Native cycle crossed original city, construction, body, transport or commerce custody");
            long delta=Math.subtractExact(afterMoney.total(),beforeMoney.total());
            if(delta!=Math.addExact(afterMoney.hunterGold()-beforeMoney.hunterGold(),afterMoney.guildGold()-beforeMoney.guildGold()))
                throw new IllegalStateException("Native cycle delta is not its directly witnessed Hunter/guild change");
            var afterBuyers=buyerAccounts();var identities=new TreeSet<UUID>(nativeCycleBuyers.keySet());identities.addAll(afterBuyers.keySet());
            var buyerDeltas=new TreeMap<String,Long>();
            for(var id:identities) {
                long change=afterBuyers.getOrDefault(id,0L)-nativeCycleBuyers.getOrDefault(id,0L);
                if(change!=0){pendingNativeBuyerDeltas.merge(id,change,Math::addExact);buyerDeltas.put(id.toString(),change);}
            }
            var row=new LinkedHashMap<String,Object>();row.put("sequence",nativeCycles.size()+1);row.put("depth",1);
            row.put("operation","HunterSocietySimulation.runCycle(MinecraftServer,boolean,boolean,SimulationMetrics)");
            row.put("first_flag",firstFlag);row.put("second_flag",secondFlag);row.put("metrics_null",metricsNull);row.put("result",result);row.put("before",before);row.put("after",after);
            row.put("money_delta",delta);row.put("buyer_deltas",buyerDeltas);nativeCycleMoneyDelta=Math.addExact(nativeCycleMoneyDelta,delta);
            row.put("cumulative_money_delta",nativeCycleMoneyDelta);nativeCycles.add(row);nativeCycleBefore=null;nativeCycleAfter=null;nativeCycleBuyers=null;
        }
        @Override public void failed(String boundary,Throwable failure) {
            if(nativeObservationFailure.isEmpty())nativeObservationFailure=boundary+": "+failure;
        }
        private Map<String,Object> cycleBoundary() {
            var row=new LinkedHashMap<String,Object>();row.put("tick",level.getGameTime());row.put("cycle",CityLifeService.cycle(level.getServer()));
            row.put("last_simulation_tick",society.data.getLastSimulationTick());row.put("money",moneyBoundary());
            var hunters=new TreeMap<String,Long>();for(var profile:society.data.allHunterProfiles())if(profile!=null&&profile.hunterId!=null)
                if(hunters.put(profile.hunterId.toString(),profile.marketGold)!=null)throw new IllegalStateException("Duplicate original native wallet");
            var guilds=new TreeMap<String,Long>();for(var guild:net.solocraft.guild.GuildSavedData.get(level).allGuilds())
                guilds.put(guild.id.toString(),com.nexshey.huntersociety.economy.GuildTreasuryManager.balance(guild,society.data));
            var players=new TreeMap<String,Long>();for(var viewer:viewers)players.put(viewer.player.getUUID().toString(),PlayerGuildFunds.balance(viewer.player));
            row.put("hunter_wallets",hunters);row.put("guild_treasuries",guilds);row.put("player_wallets",players);row.put("buyer_accounts",buyerAccounts());
            row.put("city",com.google.gson.JsonParser.parseString(CityLifeCodec.encode(state)));row.put("construction",constructionBoundary());return row;
        }
        private Map<String,Object> constructionBoundary() {
            var row=new LinkedHashMap<String,Object>();var active=state.development(target.id());
            row.put("facility",target.id());row.put("project_present",active!=null);row.put("cursor",active==null?0:active.cursor());
            row.put("escrow",active==null?0:active.escrow());row.put("commissioned",active!=null&&active.commissioned());
            row.put("source_materials",sourceMaterials());row.put("source_slots",java.util.stream.IntStream.range(0,sourceStock.getContainerSize())
                    .mapToObj(i->sourceStock.getItem(i).saveOptional(level.registryAccess()).toString()).toList());
            row.put("infrastructure",infrastructure.plan().fingerprint());row.put("growth",infrastructure.plan().growthFingerprint());row.put("roads",road.fingerprint());
            row.put("body",body.getUUID());row.put("body_position",vector(body.position()));row.put("body_alive",body.isAlive());
            var cells=new StringBuilder();for(var step:steps)for(var cell:step.cells())cells.append(cell.position().toShortString()).append('|').append(level.getBlockState(cell.position())).append('\n');
            row.put("native_cells_sha256",InfrastructurePlan.hash(cells.toString()));return row;
        }

        private void verifyEconomy() {
            long settled=observedMoney.settledCountryZero()-baselineMoney.settledCountryZero();var flow=transportFlow(new Actor(ActorKind.CIVILIAN,worker.id()));
            long paid=flow.paid()-baselineWorkerFlow.paid(),refund=flow.refunded()-baselineWorkerFlow.refunded();
            helper.assertTrue(observedMoney.total()==Math.addExact(baselineMoney.total(),nativeCycleMoneyDelta)&&state.totalGold()==baselineGold+settled+verifiedWorkshopSales+verifiedRetailSales-paid+refund
                    &&state.externalInflow()==baselineInflow+settled+verifiedWorkshopSales+verifiedRetailSales+refund&&state.externalOutflow()==baselineOutflow+paid,
                    "Every native tick reconciles original owners; only the exact witnessed native daily operation may change aggregate native money");
            long commitment=project==null?0:EXPECTED_COMMITMENT;
            helper.assertTrue(state.publicBalance(0)==baselinePublic+stockValue()-baselineStockValue+verifiedWorkshopCost+verifiedRetailCost+settled-commitment,
                    "Observed public funds reconcile actual paid stock, witnessed native receipts and the exact single annex commitment");
            if(project==null||!project.commissioned())helper.assertTrue(paid==0&&refund==0,"Local construction invents no paid route or refund");
        }
        private Map<String,Object> economy() {
            var row=new LinkedHashMap<String,Object>();var money=moneyBoundary();row.put("tick",level.getGameTime());row.put("public",state.publicBalance(0));
            row.put("stock_value",stockValue());row.put("settled",money.settledCountryZero());row.put("workshop_sales",verifiedWorkshopSales);row.put("workshop_cost",verifiedWorkshopCost);
            row.put("retail_sales",verifiedRetailSales);row.put("retail_cost",verifiedRetailCost);row.put("supplier_cash",company.cash());row.put("supplier_wages",company.totalWages());row.put("supplier_stock_value",stockValue(company));
            row.put("city_gold",state.totalGold());row.put("external_inflow",state.externalInflow());row.put("external_outflow",state.externalOutflow());row.put("worker_gold",worker.gold());row.put("whole_money",money.total());row.put("owners",money);
            row.put("native_cycle_delta",nativeCycleMoneyDelta);row.put("observed_native_cycles",nativeCycles.size());row.put("native_cycle",CityLifeService.cycle(level.getServer()));return row;
        }
        private void rememberEconomy(){precedingPublic=state.publicBalance(0);precedingStockValue=stockValue();precedingSettled=moneyBoundary().settledCountryZero();precedingWorkshopCost=verifiedWorkshopCost;precedingEconomy=economy();}
        private void purchase(TestHunters buyer,InfrastructurePlan.Facility facility,CityLifeState.Good good,int quantity,String stage) {
            var business=state.business(facility.id());var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(good.item()));long cost=good.price()*quantity;
            long wallet=PlayerGuildFunds.balance(buyer.player),total=state.totalGold(),cash=business.cash(),sales=business.totalSales(),inflow=state.externalInflow(),outflow=state.externalOutflow(),whole=moneyBoundary().total();
            int stock=business.stock().getOrDefault(good,0),inventory=inventoryCount(buyer,item);
            helper.assertTrue(stock>=quantity&&wallet>=cost&&MunicipalPowerService.reading(level.getServer(),facility.id()).available()&&MunicipalWaterService.reading(level.getServer(),facility.id()).available(),
                    "Actual finite original stock, customer funds and intact physical utility fixtures admit each real purchase");
            helper.assertTrue(CityLifeService.buyGoods(buyer.player,facility.id(),good.name().toLowerCase(Locale.ROOT),quantity).ok()&&PlayerGuildFunds.balance(buyer.player)==wallet-cost
                    &&inventoryCount(buyer,item)==inventory+quantity&&business.stock().getOrDefault(good,0)==stock-quantity&&business.cash()==cash+cost&&business.totalSales()==sales+cost
                    &&state.totalGold()==total+cost&&state.externalInflow()==inflow+cost&&state.externalOutflow()==outflow&&moneyBoundary().total()==whole,
                    "Each native demand/use purchase exchanges actual wallet and inventory against exact finite company stock and cash");
            var row=new LinkedHashMap<String,Object>();row.put("stage",stage);row.put("tick",level.getGameTime());row.put("buyer",buyer.player.getUUID());row.put("facility",facility.id());row.put("item",good.item());
            row.put("quantity",quantity);row.put("unit_price",good.price());row.put("price",cost);row.put("wallet_before",wallet);row.put("wallet_after",PlayerGuildFunds.balance(buyer.player));
            row.put("inventory_before",inventory);row.put("inventory_after",inventoryCount(buyer,item));row.put("stock_before",stock);row.put("stock_after",business.stock().getOrDefault(good,0));
            row.put("cash_before",cash);row.put("cash_after",business.cash());row.put("sales_before",sales);row.put("sales_after",business.totalSales());row.put("city_before",total);row.put("city_after",state.totalGold());
            row.put("inflow_before",inflow);row.put("inflow_after",state.externalInflow());row.put("outflow_before",outflow);row.put("outflow_after",state.externalOutflow());row.put("whole_before",whole);row.put("whole_after",moneyBoundary().total());purchases.add(row);
            if(started>=0){verifiedRetailSales+=cost;verifiedRetailCost+=good.supplierPrice()*quantity;}
        }

        private void assertMaterials(int cursor, String carriedItem, int carried) {
            var remaining = sourceMaterials(); var consumed = new TreeMap<String, Integer>();
            helper.assertTrue(remaining.keySet().equals(initialMaterials.keySet()), "No undeclared native stock enters the finite supplier fixture");
            for (int i = 0; i < cursor; i++) consumed.merge(itemKey(steps.get(i).item()), 1, Integer::sum);
            for (var input : initialMaterials.entrySet()) helper.assertTrue(input.getValue()
                    == remaining.get(input.getKey()) + consumed.getOrDefault(input.getKey(), 0)
                        + (input.getKey().equals(carriedItem) ? carried : 0),
                    "Each native tick conserves exact source + sole carried custody + installed item count for " + input.getKey());
            helper.assertTrue(carried >= 0 && carried <= 64 && (carried == 0) == carriedItem.isEmpty(),
                    "Persisted native cargo remains bounded and empty custody has no phantom item");
        }

        private Map<String, Integer> blueprintMaterials() {
            var result = new TreeMap<String, Integer>();
            for (var step : steps) result.merge(itemKey(step.item()), 1, Integer::sum);
            return result;
        }

        private Map<String, Integer> sourceMaterials() {
            var result = new TreeMap<String, Integer>();
            initialMaterials.keySet().forEach(item -> result.put(item, 0));
            if (sourceStock == null) return result;
            for (int i = 0; i < sourceStock.getContainerSize(); i++) {
                ItemStack stack = sourceStock.getItem(i); if (stack.isEmpty()) continue;
                result.merge(itemKey(stack.getItem()), stack.getCount(), Integer::sum);
            }
            return result;
        }

        private boolean visibleFrom(Vec3 feet, BlockPos target) {
            if (feet.distanceToSqr(Vec3.atCenterOf(target)) > 36) return false;
            var hit = level.clip(new ClipContext(feet.add(0, body.getEyeHeight(), 0), Vec3.atCenterOf(target),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body));
            return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(target);
        }

        private int cargoCount() throws ReflectiveOperationException { return project == null ? 0 : (int)number(project, "cargoCount"); }
        private String cargoItem() throws ReflectiveOperationException { return project == null ? "" : (String)value(project, "cargoItem"); }
        private boolean cargoReturn() throws ReflectiveOperationException { return project != null && (boolean)value(project, "cargoReturn"); }

        /** This fixture has exactly one registered workshop. The original
         * shipment has no supplier-id field, so attribution requires a unique
         * native-tick join of its actual input lot, original payer account,
         * finite workshop Goods inventory and sale counters. Ambiguous evidence
         * fails rather than normalizing externalInflow from a counter alone. */
        private void observeWorkshopTransactions() throws ReflectiveOperationException {
            var commerce = SocietyServices.state(level.getServer()).commerce();
            long currentCycle=CityLifeService.cycle(level.getServer());
            var buyers = buyerAccounts();
            long sale = company.totalSales() - precedingSourceSales;
            helper.assertTrue(sale >= 0 && state.businesses().stream()
                    .filter(b -> state.property(b.facility()).kind().equals("WORKSHOP")).count() == 1,
                    "Observed source sales have one original public workshop owner");
            var supplied = new EnumMap<CityLifeState.Good, Integer>(CityLifeState.Good.class);
            var payerAmounts = new TreeMap<UUID, Long>();
            var receipts = new ArrayList<Map<String, Object>>();
            long observedPrice = 0, observedCost = 0;
            if (sale > 0) for (var lot : commerce.lots()) {
                if (knownLots.contains(lot.id) || lot.owner.kind() != CommerceState.Kind.HUNTER
                        || lot.status != CommerceState.LotStatus.STORED || lot.createdCycle != currentCycle
                        || lot.lastActionCycle != currentCycle || lot.reserve != 0 || lot.bid != 0 || lot.bidder != null || lot.equipped) continue;
                ItemStack stack = ItemStack.parseOptional(level.registryAccess(), lot.stack);
                CityLifeState.Good good = stack.is(Items.IRON_INGOT) ? CityLifeState.Good.IRON_INGOT
                        : stack.is(Items.STICK) ? CityLifeState.Good.STICK : null;
                if (good == null || stack.getCount() < 1 || stack.getCount() > 8 || !stack.getComponentsPatch().isEmpty()) continue;
                var person = SocietyServices.state(level.getServer()).life().person(lot.owner.id());
                helper.assertTrue(person != null && person.career() == com.huntersandgates.society.life.LifeState.Career.BLACKSMITH
                        && person.country() == source.countryId() && lot.stockCountry == source.countryId(),
                        "Each attributed shipment is the actual local original blacksmith's plain material custody");
                long price = good.price() * stack.getCount(), cost = good.supplierPrice() * stack.getCount();
                observedPrice = Math.addExact(observedPrice, price); observedCost = Math.addExact(observedCost, cost);
                supplied.merge(good, stack.getCount(), Integer::sum); payerAmounts.merge(lot.owner.id(), price, Math::addExact);
                receipts.add(Map.of("tick", level.getGameTime(), "lot", lot.id, "payer", lot.owner.id(),
                        "item", good.item(), "count", stack.getCount(), "price", price, "supplier_cost", cost,
                        "plain_stack_nbt", lot.stack.copy().toString()));
            }
            helper.assertTrue(observedPrice == sale,
                    "A source sales increase requires exact newly observed original shipment lots; absent or ambiguous ownership never authorizes a credit");
            for (var entry : payerAmounts.entrySet()) {
                Long before = precedingBuyerAccounts.get(entry.getKey()), after = buyers.get(entry.getKey());
                long nativeDelta=pendingNativeBuyerDeltas.getOrDefault(entry.getKey(),0L);
                helper.assertTrue((before != null || pendingNativeBuyerDeltas.containsKey(entry.getKey())) && after != null
                                && (before==null?0:before)+nativeDelta-after == entry.getValue(),
                        "The exact original blacksmith funds its shipment after individually witnessed native-cycle changes and original transport/payment custody");
            }
            long restock = number(company, "lastRestockCycle");
            for (var good : List.of(CityLifeState.Good.IRON_INGOT, CityLifeState.Good.STICK)) {
                int before = precedingGoods.getOrDefault(good, 0), after = company.stock().getOrDefault(good, 0);
                int delivered = after - before + supplied.getOrDefault(good, 0);
                helper.assertTrue(restock == precedingRestockCycle ? delivered == 0 : restock == currentCycle && delivered >= 0 && delivered <= 8,
                        "Original finite workshop stock moves only into witnessed shipments or its once-per-cycle paid original restock");
                if (supplied.containsKey(good)) soldWorkshopGoods.merge(good.item(), supplied.get(good), Integer::sum);
            }
            verifiedWorkshopSales = Math.addExact(verifiedWorkshopSales, observedPrice);
            verifiedWorkshopCost = Math.addExact(verifiedWorkshopCost, observedCost); workshopReceipts.addAll(receipts);
            commerce.lots().forEach(lot -> knownLots.add(lot.id));
            precedingBuyerAccounts = buyers; precedingGoods = Map.copyOf(company.stock());
            precedingSourceSales = company.totalSales(); precedingRestockCycle = restock;
            pendingNativeBuyerDeltas.clear();
        }

        private record MoneyBoundary(long tick, long cityGold, long hunterGold, long viewerGold,
                                     long guildGold, long transportHeld, long commerceHeld, long settledCountryZero) {
            long total() {
                return Math.addExact(Math.addExact(Math.addExact(cityGold, hunterGold), Math.addExact(viewerGold, guildGold)),
                        Math.addExact(transportHeld, commerceHeld));
            }
        }

        /** Monetary custody, never item appraisals or reserve quote values.
         * Native daily changes are measured only around their exact owner. */
        private MoneyBoundary moneyBoundary() {
            long hunters = 0, players = 0, guilds = 0, transportHeld = 0, commerceHeld = 0, earnedCountryZero = 0;
            var identities = new HashSet<UUID>();
            for (var profile : society.data.allHunterProfiles()) if (profile != null && profile.hunterId != null) {
                if (!identities.add(profile.hunterId) || profile.marketGold < 0) throw new IllegalStateException("Invalid or duplicate native Hunter wallet");
                hunters = Math.addExact(hunters, profile.marketGold);
            }
            var playerIds = new HashSet<UUID>();
            for (var viewer : viewers) {
                if (!playerIds.add(viewer.player.getUUID())) throw new IllegalStateException("Duplicate native fixture customer wallet");
                players = Math.addExact(players, PlayerGuildFunds.balance(viewer.player));
            }
            for (var guild : net.solocraft.guild.GuildSavedData.get(level).allGuilds())
                guilds = Math.addExact(guilds, com.nexshey.huntersociety.economy.GuildTreasuryManager.balance(guild, society.data));
            var transport = TransportService.state(level.getServer());
            if (transport == null) throw new IllegalStateException("Original transport account disappeared");
            for (var ticket : transport.trips()) {
                transportHeld = Math.addExact(transportHeld, ticket.refundable());
                long remainingPaid = ticket.paid();
                int completedLegs = ticket.leg() + (ticket.status() == Status.ARRIVED ? 1 : 0);
                for (int leg = 0; leg < completedLegs; leg++) {
                    var route = transport.route(ticket.routes().get(leg));
                    if (route == null) throw new IllegalStateException("A paid route leg lost its original route");
                    long earned = Math.min(remainingPaid, route.fare()); remainingPaid -= earned;
                    if (route.country() == 0) earnedCountryZero = Math.addExact(earnedCountryZero, earned);
                }
            }
            var encoded = TransportCodec.encode(transport);
            for (String account : List.of("revenue", "refunds"))
                for (var raw : encoded.getList(account, net.minecraft.nbt.Tag.TAG_COMPOUND))
                    transportHeld = Math.addExact(transportHeld, ((net.minecraft.nbt.CompoundTag)raw).getLong("amount"));
            var commerce = SocietyServices.state(level.getServer()).commerce();
            for (var lot : commerce.lots()) {
                if (lot.status == CommerceState.LotStatus.AUCTION && lot.bidder != null) commerceHeld = Math.addExact(commerceHeld, lot.bid);
                else if (lot.bid != 0 || lot.bidder != null) throw new IllegalStateException("Closed original lot retains money custody");
            }
            for (var payment : commerce.payments()) commerceHeld = Math.addExact(commerceHeld, payment.amount);
            for (var order : commerce.orders()) if (order.status == CommerceState.OrderStatus.WORKING) commerceHeld = Math.addExact(commerceHeld, order.fee);
            for (var contract : commerce.contracts()) commerceHeld = Math.addExact(commerceHeld, contract.escrow);
            commerceHeld = Math.addExact(commerceHeld, commerce.insuranceReserve());
            return new MoneyBoundary(level.getGameTime(), state.totalGold(), hunters, players, guilds, transportHeld, commerceHeld,
                    earnedCountryZero - transport.revenue(0));
        }

        /** A payer's real wallet plus its original unpaid receivables and bid
         * custody, adjusted only for exact original trip payments/refunds.
         * Any other same-tick change makes the shipment join fail explicitly. */
        private Map<UUID, Long> buyerAccounts() {
            var result = new TreeMap<UUID, Long>();
            for (var profile : society.data.allHunterProfiles()) if (profile != null && profile.hunterId != null)
                if (result.put(profile.hunterId, profile.marketGold) != null) throw new IllegalStateException("Duplicate original Hunter account");
            var commerce = SocietyServices.state(level.getServer()).commerce();
            for (var payment : commerce.payments()) if (payment.owner.kind() == CommerceState.Kind.HUNTER)
                result.merge(payment.owner.id(), payment.amount, Math::addExact);
            for (var lot : commerce.lots()) if (lot.bidder != null && lot.bidder.kind() == CommerceState.Kind.HUNTER)
                result.merge(lot.bidder.id(), lot.bid, Math::addExact);
            for (var contract : commerce.contracts()) if (contract.customer.kind() == CommerceState.Kind.HUNTER)
                result.merge(contract.customer.id(), contract.escrow, Math::addExact);
            for (var entry : transportFlows().entrySet()) if (entry.getKey().kind() == ActorKind.HUNTER) {
                if (!result.containsKey(entry.getKey().id())) throw new IllegalStateException("Original trip payer lost its native wallet identity");
                result.merge(entry.getKey().id(), entry.getValue().paid() - entry.getValue().refunded(), Math::addExact);
            }
            return Collections.unmodifiableMap(result);
        }

        private record TransportFlow(long paid, long refunded) {}
        /** Original cancelled tickets retain paid fare and completed route
         * index. Only the unused paid portion, less its still-held original
         * refund balance, has actually returned to the actor wallet. */
        private TransportFlow transportFlow(Actor actor) { return transportFlows().getOrDefault(actor, new TransportFlow(0, 0)); }
        private Map<Actor, TransportFlow> transportFlows() {
            var transport = TransportService.state(level.getServer());
            var paid = new HashMap<Actor, Long>(); var refundDue = new HashMap<Actor, Long>();
            for (var ticket : transport.trips()) {
                paid.merge(ticket.actor(), ticket.paid(), Math::addExact);
                if (ticket.status() != Status.CANCELLED) continue;
                long unused = ticket.paid();
                for (int leg = 0; leg < ticket.leg(); leg++) {
                    var route = transport.route(ticket.routes().get(leg));
                    if (route == null) throw new IllegalStateException("Original cancelled journey lost its earned fare receipt");
                    unused -= Math.min(unused, route.fare());
                }
                refundDue.merge(ticket.actor(), unused, Math::addExact);
            }
            var result = new HashMap<Actor, TransportFlow>();
            for (var entry : paid.entrySet()) {
                long refunded = refundDue.getOrDefault(entry.getKey(), 0L) - transport.refund(entry.getKey());
                if (refunded < 0 || refunded > entry.getValue()) throw new IllegalStateException("Original actor refund cannot be joined to its retained paid tickets");
                result.put(entry.getKey(), new TransportFlow(entry.getValue(), refunded));
            }
            return result;
        }

        /** Read-only native observations. These inspect the already active
         * path and existing Brain memories; they never request a new path,
         * choose a stance, change AI or movement, or write terrain. */
        private void observeMovement() {
            if (body == null || project == null) return;
            var row = new LinkedHashMap<String, Object>();
            row.put("tick", level.getGameTime()); row.put("entity_tick", body.tickCount);
            row.put("position", vector(body.position())); row.put("preceding_observed_position", previousPosition == null ? List.of() : vector(previousPosition));
            row.put("observed_tick_displacement", previousPosition == null ? 0 : body.position().distanceTo(previousPosition));
            row.put("delta_movement", vector(body.getDeltaMovement())); row.put("on_ground", body.onGround());
            row.put("alive", body.isAlive()); row.put("removed", body.isRemoved()); row.put("passenger", body.isPassenger());
            row.put("yaw", body.getYRot()); row.put("pitch", body.getXRot()); row.put("head_yaw", body.getYHeadRot());
            row.put("body_box", box(body.getBoundingBox())); row.put("native_speed", body.getSpeed());
            row.put("jumping", diagnosticField(body, "jumping")); row.put("jump_control_requested", diagnosticField(body.getJumpControl(), "jump"));
            row.put("forward_input", diagnosticField(body, "zza")); row.put("strafe_input", diagnosticField(body, "xxa"));
            row.put("vertical_input", diagnosticField(body, "yya")); row.put("fall_distance", diagnosticField(body, "fallDistance"));
            row.put("horizontal_collision", diagnosticField(body, "horizontalCollision"));
            row.put("vertical_collision", diagnosticField(body, "verticalCollision"));
            row.put("vertical_collision_below", diagnosticField(body, "verticalCollisionBelow"));
            row.put("native_profession", String.valueOf(BuiltInRegistries.VILLAGER_PROFESSION.getKey(body.getVillagerData().getProfession())));
            row.put("job", worker.job().name()); row.put("routine", worker.routine().name());
            row.put("location", worker.location()); row.put("destination", worker.destination());
            row.put("trip", worker.trip() == null ? "" : worker.trip().toString());
            row.put("cursor", project.cursor()); row.put("project_worker", String.valueOf(project.worker()));
            row.put("commissioned", project.commissioned());
            if (project.cursor() < steps.size()) row.put("work_target", position(steps.get(project.cursor()).position()));
            try { row.put("cargo_item", cargoItem()); row.put("cargo_count", cargoCount()); }
            catch (ReflectiveOperationException failure) { row.put("cargo_read_error", failure.toString()); }
            var navigation = body.getNavigation(); var active = navigation.getPath(); var movement = body.getMoveControl();
            row.put("navigation_done", navigation.isDone()); row.put("native_cache_target", String.valueOf(navigation.getTargetPos()));
            row.put("navigation_path", pathObservation(active));
            row.put("move_control", Map.of("has_wanted", movement.hasWanted(), "operation", diagnosticField(movement, "operation"),
                    "wanted", List.of(movement.getWantedX(), movement.getWantedY(), movement.getWantedZ()), "speed_modifier", movement.getSpeedModifier()));
            var brain = body.getBrain(); var walk = brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
            row.put("brain_walk_target", walk == null ? Map.of("present", false) : Map.of("present", true,
                    "tracker", walk.getTarget().getClass().getName(), "position", vector(walk.getTarget().currentPosition()),
                    "block", position(walk.getTarget().currentBlockPosition()), "speed_modifier", walk.getSpeedModifier(), "close_enough", walk.getCloseEnoughDist()));
            var brainPath = brain.getMemory(MemoryModuleType.PATH).orElse(null);
            row.put("brain_path", pathObservation(brainPath)); row.put("brain_path_is_navigation_path", brainPath != null && brainPath == active);
            var look = brain.getMemory(MemoryModuleType.LOOK_TARGET).orElse(null);
            row.put("brain_look_target", look == null ? Map.of("present", false) : Map.of("present", true,
                    "tracker", look.getClass().getName(), "position", vector(look.currentPosition()), "block", position(look.currentBlockPosition())));
            row.put("brain_cannot_reach_since", brain.getMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).orElse(-1L));
            var jobSite = brain.getMemory(MemoryModuleType.JOB_SITE).orElse(null);
            row.put("brain_job_site", jobSite == null ? Map.of("present", false) : Map.of("present", true,
                    "dimension", jobSite.dimension().location().toString(), "block", position(jobSite.pos())));
            var feet = body.blockPosition();
            row.put("underfoot", blockObservation(feet.below())); row.put("feet_cell", blockObservation(feet));
            var edge = new ArrayList<Map<String, Object>>();
            for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
                var at = new BlockPos(feet.getX() + dx, target.groundY(), feet.getZ() + dz);
                edge.add(Map.of("ground", blockObservation(at), "feet", blockObservation(at.above()), "head", blockObservation(at.above(2))));
            }
            row.put("loaded_grade_neighborhood", edge);
            var area = body.getBoundingBox().inflate(2.5); boolean loaded = true;
            for (int x = Math.floorDiv((int)Math.floor(area.minX), 16); loaded && x <= Math.floorDiv((int)Math.floor(area.maxX), 16); x++)
                for (int z = Math.floorDiv((int)Math.floor(area.minZ), 16); z <= Math.floorDiv((int)Math.floor(area.maxZ), 16); z++)
                    if (!level.hasChunk(x, z)) { loaded = false; break; }
            row.put("collision_neighborhood_loaded", loaded);
            if (loaded) {
                var entities = level.getEntities(body, area, entity -> entity instanceof net.minecraft.world.entity.LivingEntity || entity.canBeCollidedWith());
                row.put("nearby_collision_entity_count", entities.size());
                row.put("nearby_collision_entities", entities.stream().sorted(Comparator.comparing(net.minecraft.world.entity.Entity::getUUID)).limit(16)
                        .map(e -> Map.of("id", e.getUUID(), "type", String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())),
                                "position", vector(e.position()), "delta", vector(e.getDeltaMovement()), "box", box(e.getBoundingBox()),
                                "alive", e.isAlive(), "collidable", e.canBeCollidedWith(), "passenger", e.isPassenger())).toList());
            }
            movementTail.addLast(row); while (movementTail.size() > 256) movementTail.removeFirst();
        }

        private Map<String, Object> blockObservation(BlockPos at) {
            var row = new LinkedHashMap<String, Object>(); row.put("position", position(at));
            var chunk = level.getChunkSource().getChunkNow(Math.floorDiv(at.getX(), 16), Math.floorDiv(at.getZ(), 16));
            boolean loaded = chunk != null; row.put("loaded", loaded); if (!loaded) return row;
            var block = chunk.getBlockState(at); row.put("state", block.toString());
            row.put("sturdy_up", block.isFaceSturdy(level, at, Direction.UP));
            // Native Level.getBlockEntity can promote pending NBT and create
            // an entity. Inspect only the already instantiated loaded map.
            row.put("state_has_block_entity", block.hasBlockEntity());
            row.put("block_entity", chunk.getBlockEntities().containsKey(at));
            return row;
        }
        private static Map<String, Object> pathObservation(net.minecraft.world.level.pathfinder.Path path) {
            var row = new LinkedHashMap<String, Object>(); row.put("present", path != null); if (path == null) return row;
            row.put("identity", System.identityHashCode(path)); row.put("target", position(path.getTarget()));
            row.put("can_reach", path.canReach()); row.put("done", path.isDone()); row.put("node_count", path.getNodeCount());
            row.put("next_node_index", path.getNextNodeIndex()); row.put("end", path.getEndNode() == null ? List.of() : position(path.getEndNode().asBlockPos()));
            var nodes = new ArrayList<Map<String, Object>>();
            for (int i = 0; i < Math.min(512, path.getNodeCount()); i++) {
                var node = path.getNode(i); nodes.add(Map.of("position", position(node.asBlockPos()), "type", String.valueOf(node.type), "cost_malus", node.costMalus));
            }
            row.put("nodes", nodes); row.put("all_nodes_recorded", path.getNodeCount() <= 512); return row;
        }
        private static Object diagnosticField(Object target, String name) {
            for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
                try {
                    var field = type.getDeclaredField(name); field.setAccessible(true); var value = field.get(target);
                    return value == null ? "null" : value instanceof Enum<?> ? value.toString() : value;
                } catch (NoSuchFieldException next) { /* Inspect the original declaring superclass only. */ }
                catch (ReflectiveOperationException | RuntimeException unreadable) { return "unreadable: " + unreadable; }
            }
            return "unavailable field: " + name;
        }
        private static List<Double> vector(Vec3 point) { return List.of(point.x, point.y, point.z); }
        private static List<Integer> position(BlockPos point) { return List.of(point.getX(), point.getY(), point.getZ()); }
        private static List<Double> box(net.minecraft.world.phys.AABB box) { return List.of(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ); }

        private void capture(String stage) {
            lastStage = stage;
            var row = new LinkedHashMap<String, Object>();
            row.put("stage", stage); row.put("tick", level.getGameTime()); row.put("native_cycle", CityLifeService.cycle(level.getServer()));
            row.put("position", body == null ? List.of() : List.of(body.getX(), body.getY(), body.getZ()));
            row.put("location", worker == null ? "" : worker.location()); row.put("destination", worker == null ? "" : worker.destination());
            row.put("trip", worker == null || worker.trip() == null ? "" : worker.trip().toString());
            row.put("cursor", (target == null || state.development(target.id()) == null) ? 0 : state.development(target.id()).cursor());
            row.put("escrow", (target == null || state.development(target.id()) == null) ? 0 : state.development(target.id()).escrow());
            row.put("commissioned", target != null && state.development(target.id()) != null && state.development(target.id()).commissioned());
            row.put("source_native_materials", sourceMaterials()); row.put("actual_pickups", pickups);
            try { row.put("carried_item", cargoItem()); row.put("carried_count", cargoCount()); row.put("cargo_return", cargoReturn()); }
            catch (ReflectiveOperationException failure) { row.put("cargo_read_error", failure.toString()); }
            row.put("treasury", state.publicBalance(0)); row.put("total_city_gold", state.totalGold());
            row.put("city_initial_capital", state.initialCapital()); row.put("city_external_inflow", state.externalInflow());
            row.put("city_external_outflow", state.externalOutflow()); row.put("verified_workshop_sales", verifiedWorkshopSales);
            row.put("verified_workshop_supplier_cost", verifiedWorkshopCost);
            row.put("supplier_cash", company == null ? 0 : company.cash()); row.put("supplier_sales", company == null ? 0 : company.totalSales());
            row.put("supplier_wages", company == null ? 0 : company.totalWages()); row.put("supplier_goods", company == null ? Map.of() : Map.copyOf(company.stock()));
            row.put("walked", walked); row.put("largest_tick_step", largestStep); row.put("last_paid_placement_tick", lastPlacement);
            if (observedMoney != null) row.put("last_money_boundary", observedMoney);
            row.put("native_hunter_wallet_observations", hunterWalletObservations());
            row.put("viewer_wallets", viewers.stream().map(v -> Map.of("id", v.player.getUUID(), "gold", PlayerGuildFunds.balance(v.player))).toList());
            var path = body == null ? null : body.getNavigation().getPath();
            row.put("path_target", path == null ? "" : path.getTarget().toShortString());
            row.put("path_end", path == null || path.getEndNode() == null ? "" : path.getEndNode().asBlockPos().toShortString());
            row.put("path_can_reach", path != null && path.canReach()); row.put("path_done", body == null || body.getNavigation().isDone());
            trace.add(row);
        }

        private Map<String, Object> hunterWalletObservations() {
            var profiles = society.data.allHunterProfiles();
            int limit = CommerceState.MAX_ACTORS;
            var observations = new ArrayList<Map<String, Object>>(); var current = new TreeMap<UUID, Long>();
            for (var profile : profiles.stream().filter(p -> p != null && p.hunterId != null)
                    .sorted(Comparator.comparing(p -> p.hunterId)).limit(limit).toList()) {
                current.put(profile.hunterId, profile.marketGold);
                Long previous = observedHunterWallets.get(profile.hunterId);
                if (previous != null && previous.longValue() == profile.marketGold) continue;
                var value = new LinkedHashMap<String, Object>(); value.put("id", profile.hunterId); value.put("observed_gold", profile.marketGold);
                if (previous != null) value.put("previous_observed_gold", previous); observations.add(value);
            }
            var removed = observedHunterWallets.keySet().stream().filter(id -> !current.containsKey(id)).sorted().toList();
            observedHunterWallets.clear(); observedHunterWallets.putAll(current);
            return Map.of("native_profile_count", profiles.size(), "observed_profile_count", current.size(), "owner_limit", limit,
                    "changed_values", observations, "no_longer_observed", removed);
        }

        private Map<String, Object> transportAccounts() {
            var transport = TransportService.state(level.getServer());
            if (transport == null) return Map.of("available", false);
            var accounts = new LinkedHashMap<String, Object>();
            accounts.put("available", true); accounts.put("changes", transport.changes());
            accounts.put("routes", transport.routes()); accounts.put("trips", transport.trips());
            try {
                var encoded = TransportCodec.encode(transport);
                var revenue = new ArrayList<Map<String, Object>>(); var refunds = new ArrayList<Map<String, Object>>();
                for (var raw : encoded.getList("revenue", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                    var entry = (net.minecraft.nbt.CompoundTag)raw; revenue.add(Map.of("country", entry.getInt("country"), "amount", entry.getLong("amount")));
                }
                for (var raw : encoded.getList("refunds", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                    var entry = (net.minecraft.nbt.CompoundTag)raw; var owner = entry.getCompound("owner");
                    refunds.add(Map.of("kind", owner.getString("kind"), "id", owner.getUUID("id"), "amount", entry.getLong("amount")));
                }
                accounts.put("unsettled_revenue", revenue); accounts.put("refunds", refunds);
            } catch (RuntimeException failure) { accounts.put("codec_read_error", failure.toString()); }
            return accounts;
        }

        private Map<String, Object> allAccounts() {
            var result = new LinkedHashMap<String, Object>(); var publicBalances = new TreeMap<Integer, Long>();
            for (int country = 0; country < 32; country++) publicBalances.put(country, state.publicBalance(country));
            result.put("public_balances", publicBalances);
            result.put("civilian_accounts", state.civilians().stream().map(p -> Map.of("id", p.id(), "gold", p.gold(), "routine", p.routine().name())).toList());
            result.put("business_accounts", state.businesses().stream().map(b -> Map.of("facility", b.facility(), "cash", b.cash(),
                    "sales", b.totalSales(), "wages", b.totalWages(), "stock", Map.copyOf(b.stock()))).toList());
            result.put("transport", transportAccounts());
            var commerce = SocietyServices.state(level.getServer()).commerce();
            result.put("commerce_lots", commerce.lots().stream().map(lot -> {
                var row = new LinkedHashMap<String, Object>(); row.put("id", lot.id); row.put("owner", lot.owner);
                row.put("status", lot.status); row.put("stack_nbt", lot.stack.copy().toString()); row.put("bid", lot.bid);
                row.put("bidder", lot.bidder); row.put("created_cycle", lot.createdCycle); row.put("last_action_cycle", lot.lastActionCycle);
                row.put("stock_country", lot.stockCountry); return row;
            }).toList());
            result.put("commerce_payments", commerce.payments().stream().map(p -> Map.of("id", p.id, "owner", p.owner, "amount", p.amount, "reason", p.reason)).toList());
            result.put("commerce_orders", commerce.orders().stream().map(o -> Map.of("id", o.id, "player", o.player, "specialist", o.specialist,
                    "status", o.status, "fee", o.fee)).toList());
            result.put("commerce_contracts", commerce.contracts().stream().map(c -> Map.of("id", c.id, "customer", c.customer,
                    "status", c.status, "escrow", c.escrow)).toList());
            result.put("commerce_insurance_reserve", commerce.insuranceReserve());
            result.put("native_guild_treasuries", net.solocraft.guild.GuildSavedData.get(level).allGuilds().stream()
                    .map(g -> Map.of("id", g.id, "gold", com.nexshey.huntersociety.economy.GuildTreasuryManager.balance(g, society.data))).toList());
            return result;
        }

        private String diagnostics() {
            var current = target == null ? null : state.development(target.id()); var navigation = body == null ? null : body.getNavigation().getPath();
            BlockPos next = current == null || steps == null || current.cursor() >= steps.size() ? null : steps.get(current.cursor()).position();
            return NativeFixtureReadiness.describe(level, chunks, source == null ? 72 : source.groundY() + 1, preparationStarted)
                    + "/stage=" + lastStage + "/demand_cycle=" + demandCycle + "/build_cycle=" + buildCycle
                    + "/native_cycle=" + CityLifeService.cycle(level.getServer()) + "/last_simulation_tick=" + society.data.getLastSimulationTick()
                    + "/cursor=" + (current == null ? "none" : current.cursor()) + "/pickups=" + pickups
                    + "/target=" + next + "/body=" + (body == null ? "none" : body.position())
                    + "/lookup=" + (body != null && worker != null && level.getEntity(worker.id()) == body)
                    + "/on_ground=" + (body != null && body.onGround())
                    + "/distance_squared=" + (body == null || next == null ? "none" : body.distanceToSqr(Vec3.atCenterOf(next)))
                    + "/path_target=" + (navigation == null ? "none" : navigation.getTarget())
                    + "/path_end=" + (navigation == null ? "none" : navigation.getEndNode())
                    + "/path_done=" + (body == null ? "none" : body.getNavigation().isDone())
                    + "/build_elapsed=" + (started < 0 ? -1 : level.getGameTime() - started)
                    + "/last_placement=" + lastPlacement + "/walked=" + walked;
        }

        @Override public void close() {
            if(closed)return;closed=true;RuntimeException receiptFailure=null;var cleanupFailures=new ArrayList<Throwable>();
            if(cycleObserverInstalled)cleanup(cleanupFailures,()->{NativeGrowthCycleObservation.end(level.getServer(),this);cycleObserverInstalled=false;});
            try {
                capture(passed?"passed_before_cleanup":"stopped_before_cleanup");var evidence=new LinkedHashMap<String,Object>();evidence.put("schema",1);evidence.put("passed",passed);
                evidence.put("selector","NativeSocietyGrowthJourneyGameTests.originalEngineerAutomaticallyReservesBuildsAndOpensAnAdditionalShopFromNewSales");
                evidence.put("scope","Authored original road/facilities, paid SHOP/0 starting checkpoint and finite inputs; native automatic reservation, entire annex build and real use. No generated-world, upstream production, restart or sustained growth acceptance.");
                evidence.put("infrastructure",plan==null?"":plan.fingerprint());evidence.put("roads",road==null?"":road.fingerprint());evidence.put("target",target==null?"":target.id());
                evidence.put("supplier",source==null?"":source.id());evidence.put("anchor",source==null?"":source.id());evidence.put("target_facing",target==null?"":target.facing().name());evidence.put("native_ticks_per_second",20);
                evidence.put("expected_steps",EXPECTED_STEPS);evidence.put("expected_cells",EXPECTED_CELLS);evidence.put("expected_pickups",EXPECTED_PICKUPS);evidence.put("expected_commitment",EXPECTED_COMMITMENT);evidence.put("declared_native_materials",initialMaterials);
                evidence.put("native_cycle_wait_limit",NATIVE_CYCLE_TICKS);evidence.put("build_tick_limit",BUILD_TICKS);evidence.put("actual_cycle_wait_ticks",started<0||cycleWaitStarted<0?-1:started-cycleWaitStarted);
                evidence.put("actual_build_ticks",started<0?-1:level.getGameTime()-started);evidence.put("demand_cycle",demandCycle);evidence.put("build_cycle",buildCycle);evidence.put("final_cycle",CityLifeService.cycle(level.getServer()));
                evidence.put("worker",worker==null?"":worker.id());evidence.put("initial_native_worker_gold",200);evidence.put("ordinary_daily_worker_wage",45);evidence.put("original_people",originalPeople);
                evidence.put("native_cycles",nativeCycles);evidence.put("native_cycle_money_delta",nativeCycleMoneyDelta);evidence.put("native_cycle_observation_failure",nativeObservationFailure);
                if(nativeCycleBefore!=null)evidence.put("incomplete_native_cycle_before",nativeCycleBefore);if(nativeCycleAfter!=null)evidence.put("incomplete_native_cycle_after",nativeCycleAfter);
                evidence.put("wage_receipts",wageReceipts);evidence.put("paid_work_cycles",List.copyOf(paidWorkCycles));evidence.put("placement_cycles",List.copyOf(placementCycles));
                evidence.put("prerequisite",prerequisite);evidence.put("demand",demand);evidence.put("reservation",reservation);evidence.put("reservation_observation",reservationObservation);evidence.put("opening",opening);evidence.put("completion",completion);
                evidence.put("first_use",firstUse);evidence.put("resident",residentReceipt);evidence.put("capacity_hold",capacityHold);evidence.put("purchases",purchases);evidence.put("events",events);evidence.put("resident_movement",residentMovement);
                evidence.put("baseline_money",baselineMoney);evidence.put("last_observed_money",observedMoney);evidence.put("actual_workshop_shipments",workshopReceipts);evidence.put("original_accounts_before_cleanup",allAccounts());
                try{evidence.put("city_checkpoint_before_cleanup",com.google.gson.JsonParser.parseString(CityLifeCodec.encode(state)));}
                catch(RuntimeException invalid){evidence.put("city_checkpoint_error",invalid.toString());if(passed){evidence.put("passed",false);receiptFailure=new IllegalStateException("Completed annex checkpoint failed original codec validation",invalid);}}
                evidence.put("diagnostic",diagnostics());evidence.put("trace",trace);evidence.put("last_native_movement_ticks",List.copyOf(movementTail));
                var folder=Path.of("growth-journey-evidence");Files.createDirectories(folder);Files.writeString(folder.resolve("automatic-annex-development.json"),new GsonBuilder().setPrettyPrinting().create().toJson(evidence));
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Could not preserve automatic annex native evidence",failure);if(passed)receiptFailure=new IllegalStateException("A successful automatic annex journey requires its promised exact receipt",failure);}
            finally {
                cleanup(cleanupFailures,()->{if(body!=null)body.discard();});cleanup(cleanupFailures,()->{if(residentBody!=null)residentBody.discard();});cleanup(cleanupFailures,()->TransportService.stopped(level.getServer()));
                for(var viewer:viewers)cleanup(cleanupFailures,viewer::close);cleanup(cleanupFailures,fixture::close);
                for(long key:forced)cleanup(cleanupFailures,()->level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false));
            }
            if(!cleanupFailures.isEmpty()){if(receiptFailure==null)receiptFailure=new IllegalStateException("Automatic annex fixture cleanup failed");for(var failure:cleanupFailures)receiptFailure.addSuppressed(failure);}
            if(receiptFailure!=null)throw receiptFailure;
        }


        private static void cleanup(List<Throwable> failures, Runnable action) {
            try { action.run(); } catch (RuntimeException | Error failure) { failures.add(failure); }
        }
        private long stockValue() { return state.businesses().stream().mapToLong(Journey::stockValue).sum(); }
        private static long stockValue(CityLifeState.Business business) {
            return business.stock().entrySet().stream().mapToLong(e -> e.getKey().supplierPrice() * e.getValue()).sum();
        }
    }

    private static Map<String,Integer> materials(){
        var result=new TreeMap<String,Integer>();result.put("minecraft:white_concrete",97);result.put("minecraft:light_blue_stained_glass",70);
        result.put("minecraft:smooth_quartz",244);result.put("minecraft:gray_concrete",44);result.put("minecraft:smooth_quartz_slab",44);result.put("minecraft:iron_bars",13);
        result.put("minecraft:sea_lantern",9);result.put("minecraft:smooth_stone_slab",5);result.put("minecraft:iron_door",3);result.put("minecraft:copper_block",2);
        result.put("minecraft:iron_block",1);result.put("minecraft:barrel",2);result.put("minecraft:crafting_table",1);result.put("minecraft:lectern",2);
        result.put("minecraft:smoker",1);result.put("minecraft:smooth_quartz_stairs",1);result.put("minecraft:smooth_stone",112);return Collections.unmodifiableMap(result);
    }
    private static String itemKey(Item item) { return BuiltInRegistries.ITEM.getKey(item).toString(); }
    private static int inventoryCount(TestHunters player, Item item) {
        int total = 0;
        for (int slot = 0; slot < player.player.getInventory().getContainerSize(); slot++) {
            var stack = player.player.getInventory().getItem(slot); if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }
    private static Object value(Object target, String name) throws ReflectiveOperationException {
        var field = target.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(target);
    }
    private static long number(Object target, String name) throws ReflectiveOperationException { return ((Number)value(target, name)).longValue(); }
    private static void field(Object target, String name, Object value) throws ReflectiveOperationException {
        var field = target.getClass().getDeclaredField(name); field.setAccessible(true); field.set(target, value);
    }
}
