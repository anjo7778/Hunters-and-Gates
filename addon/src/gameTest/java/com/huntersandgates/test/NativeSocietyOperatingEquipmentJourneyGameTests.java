package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.country.CountryModel.*;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored v5 district and original admitted native road. One barrel and one
 * furnace are actual supplier items; the original engineer and transport owners
 * must carry them, rebuild an empty stock locker, then repair the empty plant.
 * Only the initial body publication sets its position. This is component travel
 * evidence, not natural generation, restart or upstream resource production. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyOperatingEquipmentJourneyGameTests {
    private static final int NATIVE_CYCLE_TICKS=24_000,JOURNEY_TICKS=2_400;
    @GameTest(template="empty",batch="huntersgates_operating_equipment_journey",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+NATIVE_CYCLE_TICKS+JOURNEY_TICKS+122)
    public static void districtEngineerWalksRealMachinesAndReopensFiniteNativeGeneration(GameTestHelper helper)throws Exception{
        new Journey(helper).start();
    }
    private static final class Journey implements AutoCloseable {
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture society;
        final ServerLevel level;final CityLifeState state;
        final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();
        final List<TestHunters> viewers=new ArrayList<>();
        final List<Map<String,Object>> trace=new ArrayList<>();
        final Set<String> observedCargo=new HashSet<>();
        final Set<UUID> tickets=new HashSet<>();
        InfrastructurePlan plan;RoadConstructionPlan road;RoadVehicleRoute.Path path;
        InfrastructurePlan.Facility source,civic,shop;
        CityLifeState.Civilian worker;CityLifeState.RepairJob job;CityLifeState.Business company;
        BarrelBlockEntity sourceStock;BlockPos locker,furnace;
        Map<ServerLevel,Object> activeRoads;Object previousRoads;
        TestHunters observer;Villager body;Vec3 previousPosition;
        long cycleWaitStarted=-1,started=-1,repaired=-1,initialPayrollCycle=-1;
        long initialLastSimulationTick=-1,initialCycleRemaining=-1;
        long originalAccountGold,originalGold,originalExternalInflow,originalExternalOutflow,originalTransportSettlement;
        long treasury,supplierValue,allStockValue,sales;
        double walked,largestStep;int roadSamples;
        boolean closed,passed,roadsInstalled;
        Journey(GameTestHelper helper)throws Exception{
            this.helper=helper;society=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=society.level;state=society.state;
            try{
                state.density(0);createPlans();buildOriginalGeometry();state.bind(plan.fingerprint());
                // Declared finite initial water keeps unrelated daily refill
                // jobs from competing with this exact equipment journey.
                for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++)
                    level.setBlock(MunicipalWaterFixtures.cistern(civic,i),MunicipalWaterFixtures.contents(3),18);
                for(var f:plan.facilities())state.registerFacility(f.id(),f.kind().name(),f.countryId(),f.cityId(),f.address());
                for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
                worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED
                        &&c.workplace().isEmpty()).findFirst().orElseThrow();
                helper.assertTrue(state.employ(worker.id(),source.id()),"The added district uses an existing household engineer and public local workshop");
                field(worker,"location",source.id());
                company=state.business(source.id());locker=MunicipalRepairSupply.locker(civic);furnace=MunicipalPlantFixtures.furnace(civic,0);
                sourceStock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));sourceStock.clearContent();
                sourceStock.setItem(0,new ItemStack(Items.BARREL));sourceStock.setItem(1,new ItemStack(Items.FURNACE));
                sourceStock.setItem(4,new ItemStack(Items.GOLD_INGOT,5));
                ((BarrelBlockEntity)level.getBlockEntity(locker)).setItem(0,new ItemStack(Items.DIAMOND,3));
                addViewer(source.entrance().offset(-8,0,0));addViewer(civic.entrance().offset(-8,0,0));observer=addViewer(shop.entrance().offset(-2,0,0));
                // These two declared physical items are held by a separate
                // initial fixture observer, never created by repair payment.
                observer.player.getInventory().setItem(8,new ItemStack(Items.COBBLESTONE));
                observer.player.getInventory().setItem(9,new ItemStack(Items.COAL));
                capture("prepared");
            }catch(Exception|Error failure){close();throw failure;}
        }
        private void createPlans() throws ReflectiveOperationException {
            int x = 1_300_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(), 128) * 1_024;
            int z = 650_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(), 128) * 1_024;
            var countries = List.of(new Country(0, "Municipal journey fixture", "Council", "Association",
                    new Bounds(x - 1_024, z - 1_024, x + 1_024, z + 1_024),
                    List.of(new City(0,"Declared capital",x-512,z-512,64,true),
                            new City(1,"Declared component street",x+8,z+8,64,false)),Policy.defaults()));
            var terrain = CityTerrainSurvey.survey(23, countries, (px, pz) -> new CityTerrainSurvey.Heights(72, 72));
            var cities = CitySitePlan.of(23, terrain.countries());
            var graph = RoadNetworkPlan.create(23, terrain.countries(), cities, terrain);
            int front = (cities.sites().stream().filter(s->s.cityId()==1).findFirst().orElseThrow().maxChunkZ() + 1) * 16 + 48;
            int grade = InfrastructurePlan.initialCityGrade(terrain.decisions().stream().filter(d->d.cityId()==1).findFirst().orElseThrow());
            var facilities = new ArrayList<InfrastructurePlan.Facility>();
            // These two original templates face the same existing east-west
            // arm. The unchanged access planner admits a 108-block route;
            // nearby buildings on separate outer spurs need not be walkable.
            facilities.add(facility(FacilityKind.GOVERNMENT, x + 24, z + 24, grade));
            facilities.add(facility(FacilityKind.WORKSHOP, x - 48, z + 24, grade));
            facilities.add(facility(FacilityKind.SHOP, x - 64, front, grade));
            facilities.add(facility(FacilityKind.SUPERMARKET, x - 128, front, grade));
            facilities.add(facility(FacilityKind.RESTAURANT, x + 128, front, grade));
            facilities.add(facility(FacilityKind.APARTMENT, x + 192, front, grade));
            facilities.sort(Comparator.comparing(InfrastructurePlan.Facility::id));
            var constructor = InfrastructurePlan.class.getDeclaredConstructor(long.class, String.class, String.class, List.class, List.class, List.class);
            constructor.setAccessible(true);
            plan = (InfrastructurePlan)constructor.newInstance(23L, cities.fingerprint(), graph.fingerprint(), facilities, List.of(), List.of());
            plan = RoadGradeAdmission.fit(plan, graph, cities, terrain, List.of(), terrain.countries());
            var access = RoadAccessPlanner.create(graph, List.of(), plan, terrain.countries(), terrain);
            road = RoadConstructionPlan.create(graph, cities, terrain, access, List.of(), (px, pz) -> new CityTerrainSurvey.Heights(70, 70));
            source = plan.repairSupplierAt(new SiteKey(0,1)).orElseThrow();
            civic = plan.facilities().stream().filter(f -> f.kind() == FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            shop = plan.facilities().stream().filter(f -> f.kind() == FacilityKind.SHOP).findFirst().orElseThrow();
            path = new RoadVehicleRoute(road).route(point(source), point(civic)).orElseThrow();
            helper.assertTrue(path.distance() > 32 && path.distance() <= 192,
                    "Original road admission produces a nontrivial route within the existing WALK service limit: distance="
                            + path.distance() + "/points=" + path.points());
        }

        @SuppressWarnings("unchecked") private void buildOriginalGeometry() throws ReflectiveOperationException {
            chunks.addAll(RoadConstructionServer.requiredChunks(path.points()));
            for (var facility : plan.facilities()) {
                var box = facility.footprint();
                for (int x = Math.floorDiv(box.minX(), 16); x <= Math.floorDiv(box.maxX(), 16); x++)
                    for (int z = Math.floorDiv(box.minZ(), 16); z <= Math.floorDiv(box.maxZ(), 16); z++) chunks.add(ChunkPos.asLong(x, z));
            }
            // Loaded native pathfinding neighbors are an explicit fixture
            // prerequisite, not a production force-load or extra path surface.
            for (long key : List.copyOf(chunks)) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                chunks.add(ChunkPos.asLong(ChunkPos.getX(key) + dx, ChunkPos.getZ(key) + dz));
            var infrastructure = InfrastructureSavedData.create(plan);
            var roads = RoadConstructionSavedData.create(road);
            int top = plan.facilities().stream().mapToInt(InfrastructurePlan.Facility::maximumY).max().orElseThrow();
            for (long key : chunks) {
                var position = new ChunkPos(key);
                if (!level.getForcedChunks().contains(key)) { level.setChunkForced(position.x, position.z, true); forced.add(key); }
                var chunk = RoadFurnitureGameTests.chunk(level, position);
                for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++)
                    for (int y = 64; y < 70; y++) chunk.setBlockState(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState(), false);
                RoadConstruction.build(chunk, road); InfrastructureGeneration.build(chunk, plan);
                for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++) {
                    final int px = x, pz = z;
                    if (road.surface(x, z).isEmpty() && plan.facilities().stream().noneMatch(f -> f.footprint().contains(px, pz))) continue;
                    for (int y = 64; y <= top; y++) {
                        var at = new BlockPos(x, y, z); level.setBlock(at, chunk.getBlockState(at), 2);
                        var original = chunk.getBlockEntity(at); var live = level.getBlockEntity(at);
                        if (original != null && live != null) live.loadWithComponents(original.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
                    }
                }
                if (road.reservesChunk(position.x, position.z)) {
                    roads.markComplete(position.x, position.z, road);
                    level.getChunk(position.x, position.z).setData(RoadConstructionServer.CHUNK_PROOF, road.fingerprint());
                }
                if (plan.reservesChunk(position.x, position.z)) infrastructure.markComplete(position.x, position.z);
            }
            society.active.put(level, infrastructure);
            var field = RoadConstructionServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
            activeRoads = (Map<ServerLevel, Object>)field.get(null);
            var constructor = Class.forName(RoadConstructionServer.class.getName() + "$Active").getDeclaredConstructor(
                    RoadConstructionPlan.class, RoadConstructionSavedData.class, RoadConstructionServer.Diagnostics.class, RoadSurfacePalette.class);
            constructor.setAccessible(true);
            previousRoads = activeRoads.put(level, constructor.newInstance(road, roads, new RoadConstructionServer.Diagnostics(true, 0, 0), RoadSurfacePalette.legacy()));
            roadsInstalled = true;
            TransportService.stopped(level.getServer());
            helper.assertTrue(RoadConstructionServer.isReady(level, path.points()), "Original physical road writes and exact chunk proofs satisfy ordinary route readiness");
        }

        private TestHunters addViewer(BlockPos position) throws Exception {
            var viewer = TestHunters.unawakened(helper); viewers.add(viewer);
            viewer.player.setPos(Vec3.atBottomCenterOf(position));
            level.addNewPlayer(viewer.player); society.registerPlayer(viewer.player);
            return viewer;
        }

        void start(){NativeFixtureReadiness.run(helper,"operating_equipment_walking_journey",
                ()->NativeFixtureReadiness.ready(level,chunks,source.groundY()+1)
                        &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(level.getServer())&&society.data.isWorldAgeInitialized(),
                NATIVE_CYCLE_TICKS+JOURNEY_TICKS+121,
                ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);}
        long cycleRemaining(){
            long now=level.getGameTime(),last=society.data.getLastSimulationTick();
            return last<0||last>now?0:Math.max(0,NATIVE_CYCLE_TICKS-(now-last));
        }
        void publish()throws ReflectiveOperationException{
            // Freshly observed damage matures on the next actual native cycle.
            // Check that original movement/service window before publishing
            // duty or settling its initial wage; do not add another wait.
            initialLastSimulationTick=society.data.getLastSimulationTick();initialCycleRemaining=cycleRemaining();
            if(initialCycleRemaining<=JOURNEY_TICKS+120)
                com.mojang.logging.LogUtils.getLogger().error("HG_EQUIPMENT_JOURNEY_INITIAL_CYCLE_WINDOW {}",diagnostics());
            helper.assertTrue(initialCycleRemaining>JOURNEY_TICKS+120,
                    "Original damage maturity leaves the complete existing movement/service window inside its next native Society cycle");
            field(worker,"routine",CityLifeState.Routine.WORKING);field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
            // This authored WALK scenario declares its initial fare budget only
            // after settling the employee's real current-cycle wage. Declaring
            // it before the native maturity wait leaves an unpaid wage that can
            // legitimately make a TAXI affordable during the return journey.
            // Use the original payroll owner once; do not forge its checkpoint,
            // suppress later wages, drain the wallet during work or alter routing.
            initialPayrollCycle=CityLifeService.cycle(level.getServer());
            long before=state.totalGold(),goldBeforeWage=worker.gold(),cashBeforeWage=company.cash(),wagesBefore=company.totalWages();
            helper.assertTrue(state.payWork(worker.id(),initialPayrollCycle)
                            &&worker.gold()==goldBeforeWage+45&&company.cash()==cashBeforeWage-45
                            &&company.totalWages()==wagesBefore+45&&state.totalGold()==before,
                    "Declared initial duty settles exactly one finite employer wage through its original current-cycle owner");
            long gold=worker.gold();
            helper.assertTrue(CityLifeService.spendCivilian(level.getServer(),worker.id(),gold)
                            &&CityLifeService.creditPublic(level.getServer(),0,gold)&&state.totalGold()==before&&worker.gold()==0,
                    "The one initial zero-fare budget, including the settled wage, moves to the original treasury without creating money");
            var quote=TransportService.quote(level.getServer(),source.id(),civic.id(),worker.gold(),Set.of(Mode.WALK));
            helper.assertTrue(quote.available()&&quote.fare()==0&&quote.legs().size()==1
                            &&quote.legs().getFirst().mode()==Mode.WALK&&quote.legs().getFirst().verification().equals(path.fingerprint()),
                    "Existing native itinerary quotes the actually built district corridor");
            CityReconstruction.advance(level,state,CityLifeService.cycle(level.getServer()),8);
            helper.assertTrue(worker.id().equals(job.repairWorker()),"Mature damage reserves the existing local engineer despite its missing destination locker");
            state.density(1);body=EntityType.VILLAGER.create(level);body.setUUID(worker.id());body.setPersistenceRequired();
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            body.setPos(Vec3.atBottomCenterOf(source.entrance()));
            helper.assertTrue(level.addFreshEntity(body),"The sole initial engineer publication uses the actual supplier entrance");
            previousPosition=body.position();started=level.getGameTime();
            var boundary=moneyBoundary();originalAccountGold=boundary.total();originalGold=state.totalGold();
            originalExternalInflow=state.externalInflow();originalExternalOutflow=state.externalOutflow();originalTransportSettlement=boundary.settledCountryZero();
            treasury=state.publicBalance(0);supplierValue=company.cash()+company.totalWages()+stockValue(company);allStockValue=stockValue();sales=company.totalSales();
            capture("published");
        }
        void step()throws ReflectiveOperationException{
            long now=level.getGameTime();
            if(job==null){
                CityReconstruction.observe(level,List.of(locker,furnace));
                job=state.repairs().stream().filter(j->j.facility().equals(civic.id())&&j.work()==CityLifeState.RepairWork.RESTORE_BLOCK).findFirst().orElseThrow();
                helper.assertTrue(job.blocks().size()==2,"The original destruction observer records exactly the v5 locker and generator shells");
                level.setBlock(locker,Blocks.AIR.defaultBlockState(),18);level.setBlock(furnace,Blocks.AIR.defaultBlockState(),18);
                helper.assertTrue(!MunicipalPowerService.reading(level.getServer(),civic.id()).available(),"Destroyed and unfueled native banks supply no service");
                cycleWaitStarted=now;capture("observed_damage");
            }
            if(body==null){
                if(CityLifeService.cycle(level.getServer())<=job.observedCycle()){
                    helper.assertTrue(now-cycleWaitStarted<NATIVE_CYCLE_TICKS,"Original native damage maturity must advance without an accelerated clock");return;
                }
                publish();return;
            }
            helper.assertTrue(now-started<JOURNEY_TICKS+120,"Actual engineer work exceeds its declared movement/service window: "+diagnostics());
            helper.assertTrue(CityLifeService.cycle(level.getServer())==initialPayrollCycle,
                    "The bounded movement journey remains inside its actual initial paid native cycle");
            helper.assertTrue(level.getEntity(worker.id())==body&&body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&!body.isNoAi()&&!body.isNoGravity(),
                    "One native engineer keeps normal movement, AI and gravity throughout work");
            double moved=body.position().distanceTo(previousPosition);walked+=moved;largestStep=Math.max(largestStep,moved);
            helper.assertTrue(moved<=1.5,"Every-tick movement rejects teleporting or synthetic arrival: "+moved);
            previousPosition=body.position();
            if(road.surface(body.getBlockX(),body.getBlockZ()).isPresent())roadSamples++;
            if(job.repairCargo()!=null){
                var cargo=job.repairCargo();observedCargo.add(cargo.item());
                helper.assertTrue(cargo.carrier().equals(worker.id())&&cargo.supplier().equals(source.id())
                                &&Set.of("minecraft:barrel","minecraft:furnace").contains(cargo.item()),
                        "Only actual finite supplier equipment enters the original carrier's saved custody");
                var decoded=CityLifeCodec.decode(CityLifeCodec.encode(state));
                helper.assertTrue(decoded.repairs().stream().filter(j->j.id().equals(job.id())).findFirst().orElseThrow().repairCargo().equals(cargo),
                        "Existing repair cargo codec preserves the actual machine and carrier while walking");
            }
            if(worker.trip()!=null){
                tickets.add(worker.trip());var ticket=TransportService.trip(level.getServer(),worker.trip());
                helper.assertTrue(ticket!=null,"Every saved engineer trip retains its original ticket: "+worker.trip());
                var route=TransportService.state(level.getServer()).route(ticket.currentRoute());
                helper.assertTrue(route!=null,"Every original engineer ticket retains its actual route: "+ticket.currentRoute());
                var nativePath=TransportService.roadPath(level,route);
                boolean offscreen=CityLifeService.mayAdvanceOffscreen(level.getServer(),ticket.id());
                String travel="ticket="+ticket.id()+"/actor="+ticket.actor()+"/status="+ticket.status()
                        +"/route="+route.id()+"/mode="+route.mode()+"/readiness="+route.status()
                        +"/nativePath="+(nativePath==null?"missing":nativePath.fingerprint())+"/offscreen="+offscreen
                        +"/paid="+ticket.paid()+"/workerGold="+worker.gold()+"/position="+body.position()
                        +"/location="+worker.location()+"/destination="+worker.destination()+"/elapsed="+(now-started);
                helper.assertTrue(ticket.actor().id().equals(worker.id())&&route.mode()==Mode.WALK&&route.status()==ServiceStatus.READY
                                &&nativePath!=null&&!offscreen,
                        "Every attended journey uses actual original WALK geometry, ticket ownership and local native advancement: "+travel);
            }
            int carriedBarrel=job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:barrel")?1:0;
            int carriedFurnace=job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:furnace")?1:0;
            var destination=level.getBlockEntity(locker) instanceof BarrelBlockEntity b?b:null;
            int barrelPresent=level.getBlockState(locker).is(Blocks.BARREL)?1:0;
            int furnacePresent=level.getBlockState(furnace).is(Blocks.FURNACE)?1:0;
            helper.assertTrue(count(sourceStock,Items.BARREL)+carriedBarrel+barrelPresent==1
                            &&count(sourceStock,Items.FURNACE)+carriedFurnace+count(destination,Items.FURNACE)+furnacePresent==1,
                    "Every tick conserves the declared shells across supplier, saved custody, local storage and repaired world cells");
            helper.assertTrue(sourceStock.getItem(4).is(Items.GOLD_INGOT)&&sourceStock.getItem(4).getCount()==5,
                    "Unrelated supplier inventory is preserved during actual equipment deliveries");
            long payment=company.totalSales()-sales;var boundary=moneyBoundary();long fares=boundary.settledCountryZero()-originalTransportSettlement;
            helper.assertTrue(boundary.total()==originalAccountGold&&state.totalGold()==originalGold+fares
                            &&state.externalInflow()==originalExternalInflow+fares&&state.externalOutflow()==originalExternalOutflow,
                    "Real city, viewer, hunter and transport accounts conserve joined money during repair");
            helper.assertTrue(state.publicBalance(0)==treasury+stockValue()-allStockValue-payment-job.restored()+fares
                            &&company.cash()+company.totalWages()+stockValue(company)==supplierValue+payment+job.restored(),
                    "Only delivered actual equipment and completed native work settle their original treasury/company prices");
            if((now-started)%20==0)capture(job.complete()?"repaired":carriedFurnace+carriedBarrel>0?"carrying":"working");
            if(!job.complete()){
                helper.assertTrue(now-started<JOURNEY_TICKS,"The two actual deliveries and native repairs must finish within 2,400 ticks");return;
            }
            if(repaired<0){
                helper.assertTrue(job.restored()==2&&job.repairCargo()==null&&job.repairWorker()==null&&destination!=null&&destination.isEmpty()
                                &&observedCargo.equals(Set.of("minecraft:barrel","minecraft:furnace"))&&tickets.size()>=3&&walked>64&&roadSamples>20
                                &&payment==16&&company.totalSales()==sales+16,
                        "One engineer really traveled to bootstrap an empty locker and later consumed one delivered furnace, with two delivery prices and two work fees");
                var nativeFurnace=(FurnaceBlockEntity)level.getBlockEntity(furnace);
                helper.assertTrue(nativeFurnace!=null&&nativeFurnace.isEmpty()&&nativeFurnace.saveWithoutMetadata(level.registryAccess()).getInt("BurnTime")==0
                                &&!MunicipalGeneration.burning(level,furnace),"Repair restores an empty machine and does not recreate lost inventory or energy");
                var input=observer.player.getInventory().removeItem(8,1);var fuel=observer.player.getInventory().removeItem(9,1);
                helper.assertTrue(input.is(Items.COBBLESTONE)&&fuel.is(Items.COAL),"Separate initial observer custody supplies the two actual post-repair operating inputs");
                nativeFurnace.setItem(0,input);nativeFurnace.setItem(1,fuel);nativeFurnace.setChanged();repaired=now;capture("awaiting_native_ignition");return;
            }
            if(!MunicipalGeneration.burning(level,furnace))return;
            var residence=plan.facilities().stream().filter(f->f.kind()==FacilityKind.APARTMENT).findFirst().orElseThrow();
            if(!MunicipalPlantFixtures.residentialLamps(residence).stream().allMatch(p->level.getBlockState(p).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)))return;
            helper.assertTrue(now>repaired&&MunicipalPowerService.reading(level.getServer(),civic.id()).capacity()>=8
                            &&MunicipalPowerService.reading(level.getServer(),residence.id()).available()
                            &&observer.player.getInventory().getItem(8).isEmpty()&&observer.player.getInventory().getItem(9).isEmpty(),
                    "Ordinary native fuel ticking after actual repair restores residential electrical service and physical ceiling lights");
            passed=true;capture("service_reopened");close();helper.succeed();
        }
        private record MoneyBoundary(long tick, long cityGold, long hunterGold, long viewerGold,
                                     long transportHeld, long settledCountryZero) {
            long total() { return Math.addExact(Math.addExact(cityGold, hunterGold), Math.addExact(viewerGold, transportHeld)); }
        }

        /** The city is an open account: original native Hunters can buy trips
         * while this engineer works. Count their real wallets and the original
         * transport escrow/refund/revenue owner, then independently derive the
         * public receipt from actually completed paid route legs. No external
         * counter alone authorizes an unexplained credit. */
        private MoneyBoundary moneyBoundary() {
            long hunters = 0, players = 0, held = 0, earnedCountryZero = 0;
            for (var profile : society.data.allHunterProfiles()) {
                if (profile != null && profile.hunterId != null) hunters = Math.addExact(hunters, profile.marketGold);
            }
            for (var viewer : viewers) players = Math.addExact(players, PlayerGuildFunds.balance(viewer.player));
            var transport = TransportService.state(level.getServer());
            if (transport == null) throw new IllegalStateException("Original transport account disappeared during the journey");
            for (var ticket : transport.trips()) {
                held = Math.addExact(held, ticket.refundable());
                long remainingPaid = ticket.paid();
                int completedLegs = ticket.leg() + (ticket.status() == Status.ARRIVED ? 1 : 0);
                for (int leg = 0; leg < completedLegs; leg++) {
                    var route = transport.route(ticket.routes().get(leg));
                    if (route == null) throw new IllegalStateException("A paid completed leg lost its original route");
                    long earned = Math.min(remainingPaid, route.fare());
                    remainingPaid -= earned;
                    if (route.country() == 0) earnedCountryZero = Math.addExact(earnedCountryZero, earned);
                }
            }
            // Strict codec validation is part of this assertion boundary. The
            // separate diagnostic reader still preserves evidence if it fails.
            var encoded = TransportCodec.encode(transport);
            for (String account : List.of("revenue", "refunds"))
                for (var raw : encoded.getList(account, net.minecraft.nbt.Tag.TAG_COMPOUND))
                    held = Math.addExact(held, ((net.minecraft.nbt.CompoundTag)raw).getLong("amount"));
            return new MoneyBoundary(level.getGameTime(), state.totalGold(), hunters, players, held,
                    earnedCountryZero - transport.revenue(0));
        }

        private void capture(String stage){
            var row=new LinkedHashMap<String,Object>();row.put("stage",stage);row.put("tick",level.getGameTime());row.put("cycle",CityLifeService.cycle(level.getServer()));
            row.put("position",body==null?List.of():List.of(body.getX(),body.getY(),body.getZ()));row.put("walked",walked);row.put("largest_step",largestStep);
            row.put("cursor",job==null?-1:job.cursor());row.put("restored",job==null?0:job.restored());row.put("cargo",job==null||job.repairCargo()==null?"":job.repairCargo().item());
            row.put("trip",worker==null||worker.trip()==null?"":worker.trip().toString());row.put("location",worker==null?"":worker.location());
            row.put("treasury",state.publicBalance(0));row.put("sales",company==null?0:company.totalSales());row.put("company_cash",company==null?0:company.cash());
            row.put("worker_gold",worker==null?0:worker.gold());row.put("company_wages",company==null?0:company.totalWages());row.put("initial_payroll_cycle",initialPayrollCycle);
            row.put("initial_last_simulation_tick",initialLastSimulationTick);row.put("initial_cycle_remaining",initialCycleRemaining);
            row.put("last_simulation_tick",society.data.getLastSimulationTick());row.put("cycle_remaining",cycleRemaining());
            row.put("source_barrels",count(sourceStock,Items.BARREL));row.put("source_furnaces",count(sourceStock,Items.FURNACE));trace.add(row);
        }
        private String diagnostics(){return "body="+(body==null?"none":body.position())+"/job="+(job==null?"none":job.cursor()+"/"+job.restored())
                +"/startedTick="+started+"/tick="+level.getGameTime()+"/initialCycle="+initialPayrollCycle+"/cycle="+CityLifeService.cycle(level.getServer())
                +"/initialLastSimulationTick="+initialLastSimulationTick+"/initialCycleRemaining="+initialCycleRemaining
                +"/lastSimulationTick="+society.data.getLastSimulationTick()+"/cycleRemaining="+cycleRemaining()
                +"/cargo="+(job==null?"none":job.repairCargo())+"/walked="+walked+"/recent="+trace.subList(Math.max(0,trace.size()-3),trace.size());}
        @Override public void close(){
            if(closed)return;closed=true;
            try{
                capture(passed?"passed":"stopped");var report=new LinkedHashMap<String,Object>();report.put("passed",passed);
                report.put("scope","Authored v5 district, actual native engineer walking, finite shell custody, empty native machine reconstruction and separately supplied real-fuel service reopening; no natural generation, upstream production or restart claim");
                report.put("infrastructure",plan==null?"":plan.fingerprint());report.put("roads",road==null?"":road.fingerprint());report.put("route",path==null?"":path.fingerprint());
                report.put("route_distance",path==null?0:path.distance());report.put("observed_cargo",observedCargo);report.put("tickets",tickets);report.put("trace",trace);
                report.put("city_checkpoint",com.google.gson.JsonParser.parseString(CityLifeCodec.encode(state)));
                var folder=Path.of("municipal-journey-evidence");Files.createDirectories(folder);
                Files.writeString(folder.resolve("operating-equipment-journey.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));
            }catch(Exception failure){if(passed)throw new IllegalStateException("Successful operating equipment journey requires its evidence",failure);}
            finally{
                if(body!=null)body.discard();if(roadsInstalled){if(previousRoads==null)activeRoads.remove(level);else activeRoads.put(level,previousRoads);}
                TransportService.stopped(level.getServer());for(long key:forced)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);
                for(var viewer:viewers)viewer.close();society.close();
            }
        }
        private long stockValue() { return state.businesses().stream().mapToLong(Journey::stockValue).sum(); }
        private static long stockValue(CityLifeState.Business business) {
            return business.stock().entrySet().stream().mapToLong(e -> e.getKey().supplierPrice() * e.getValue()).sum();
        }
    }

    private static Point point(InfrastructurePlan.Facility facility) { return new Point(facility.entrance().getX(), facility.entrance().getZ()); }
    private static InfrastructurePlan.Facility facility(FacilityKind kind, int x, int z, int grade) {
        var box = new InfrastructurePlan.Footprint(x, z, x + kind.width() - 1, z + kind.depth() - 1);
        String template = MunicipalPowerFixtures.operatingSupported(kind) ? InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY
                : kind == FacilityKind.WORKSHOP ? InfrastructurePlan.OPERATING_SUPPLIER_TEMPLATE_POLICY : InfrastructurePlan.TEMPLATE_POLICY;
        return new InfrastructurePlan.Facility("f/0/1/" + kind.name().toLowerCase(Locale.ROOT) + "/0", new SiteKey(0, 1), kind,
                box, grade, Direction.NORTH, template, InfrastructurePlan.rooms(kind, box, grade));
    }
    private static int count(BarrelBlockEntity barrel, Item item) {
        if (barrel == null) return 0;
        int count = 0; for (int i = 0; i < barrel.getContainerSize(); i++) if (barrel.getItem(i).is(item)) count += barrel.getItem(i).getCount();
        return count;
    }
    private static void field(Object target, String name, Object value) throws ReflectiveOperationException {
        var field = target.getClass().getDeclaredField(name); field.setAccessible(true); field.set(target, value);
    }
}
