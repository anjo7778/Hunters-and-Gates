package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored local-worksite components. The engineer starts on duty at this
 * plant; native AI must perform every subsequent stock/machine movement. This
 * is not a generated district commute or upstream economy acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalPlantOperationsGameTests {
    private NativeSocietyMunicipalPlantOperationsGameTests(){}

    /** Declared fixture input only. Repeated helper coordinates must not reuse
     * or erase a prior scene's finite native stock. No gameplay delivery claim. */
    @GameTest(template="empty",batch="huntersgates_plant_fresh_stock_ownership",timeoutTicks=80)
    public static void freshPlantFixturesKeepPriorFiniteNativeStockInItsOriginalBarrel(GameTestHelper h)throws Exception{
        try(var first=new PlantFixture(h)){
            first.stock.setItem(0,new ItemStack(Items.COAL,1));first.stock.setChanged();
            var original=first.stock;var position=original.getBlockPos();
            try(var second=new PlantFixture(h)){
                h.assertTrue(!position.equals(second.stock.getBlockPos())&&second.stock.isEmpty(),
                        "The next authored plant owns distinct initially empty native stock even for the same helper coordinates");
                h.assertTrue(first.level.getBlockEntity(position)==original&&original.getItem(0).is(Items.COAL)
                                &&original.getItem(0).getCount()==1,
                        "The first scene's one declared finite item remains in its exact original native barrel, without deletion or copying");
            }
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_plant_operation_journey",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+1201)
    public static void engineerWalksRealFuelInputOutputAndFilterStockThroughNativeOwners(GameTestHelper helper)throws Exception{
        new Journey(helper).start();
    }

    @GameTest(template="empty",batch="huntersgates_plant_operation_guards",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+81)
    public static void plantCustodyRequiresPublicReadyOwnersCapacityAndActualAttendance(GameTestHelper helper)throws Exception{
        new Guards(helper).start();
    }

    @GameTest(template="empty",batch="huntersgates_plant_operation_callbacks",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void nativeExtractionCallbackCannotReenterOrRefundAnUnknownInventoryOwner(GameTestHelper helper)throws Exception{
        new Callback(helper).start();
    }

    @GameTest(template="empty",batch="huntersgates_plant_max_site_observation",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+761)
    public static void all288ReservedSitesObserveOneLoadedDistrictWithoutLoadingDistantChunks(GameTestHelper helper)throws Exception{
        new MaxSites(helper).start();
    }

    @GameTest(template="empty",batch="huntersgates_plant_affordable_pickup",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+21)
    public static void nativeSupplierPickupUsesTheLargestActuallyAffordableBatch(GameTestHelper helper)throws Exception{
        new Affordability(helper,false).start();
    }

    @GameTest(template="empty",batch="huntersgates_plant_unfunded_pickup",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+21)
    public static void lostFundingBeforeNativePickupReleasesTheUnladenOperator(GameTestHelper helper)throws Exception{
        new Affordability(helper,true).start();
    }

    @GameTest(template="empty",batch="huntersgates_plant_dead_unladen",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+81)
    public static void deadUnladenOperatorReleasesOnlyItsReservationForAnotherExistingEngineer(GameTestHelper helper)throws Exception{
        new WorkerReplacement(helper,false).start();
    }

    @GameTest(template="empty",batch="huntersgates_plant_dead_custody",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+81)
    public static void deadLoadedOperatorCannotTransferOrDuplicateItsRetainedCargo(GameTestHelper helper)throws Exception{
        new WorkerReplacement(helper,true).start();
    }

    /** A controlled native death, not a generated-city completion proof. Both
     * employees come from the original declared component population. */
    private static final class WorkerReplacement {
        final GameTestHelper h;final PlantFixture f;final CityLifeState.Civilian replacement;final boolean loaded;
        boolean prepared;int initialNativeTick;MunicipalPlantCustody.Job original;CityLifeState.Business company;
        Set<UUID> employees;long total,treasury,sales,wages;
        WorkerReplacement(GameTestHelper h,boolean loaded)throws Exception{
            this.h=h;this.loaded=loaded;f=new PlantFixture(h);
            try{
                replacement=f.state.civilians().stream().filter(c->!c.id().equals(f.worker.id())
                        &&c.country()==f.source.countryId()&&c.city()==f.source.cityId()
                        &&c.job()!=CityLifeState.Job.STUDENT&&c.workplace().isEmpty())
                        .min(Comparator.comparing(CityLifeState.Civilian::id)).orElseThrow();
                h.assertTrue(f.state.employ(replacement.id(),f.employer.id()),"The original employer hires one existing local replacement");
            }catch(Exception|Error failure){f.close();throw failure;}
        }
        void start(){NativeFixtureReadiness.run(h,"plant_dead_operator_"+loaded,
                ()->NativeFixtureReadiness.ready(f.level,f.chunks,81),40,
                ()->{try{prove();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},
                f::close,()->"loaded="+loaded+"/worker="+f.worker.id()+"/health="+f.worker.health()
                        +"/job="+(f.job()==null?"none":f.job().worker()+":"+f.job().phase()+":"+f.job().count()));}
        void prove()throws ReflectiveOperationException{
            if(!prepared){
            f.onDutyAt(MunicipalRepairSupply.locker(f.source),false);f.watch(h);
            field(replacement,"location",f.source.id());field(replacement,"destination","");
            field(replacement,"routine",CityLifeState.Routine.WORKING);
            field(replacement,"lastRoutineSlot",f.level.getGameTime()/6_000);
            // Declared finite component stock; this never qualifies generated
            // procurement. No item is supplied after the native death.
            f.stock.setItem(0,new ItemStack(Items.OAK_LOG,loaded?24:12));f.stock.setChanged();
            company=f.state.business(f.employer.id());employees=Set.copyOf(company.employees());
            total=f.state.totalGold();treasury=f.state.publicBalance(f.source.countryId());sales=company.totalSales();wages=company.totalWages();
            f.advance();original=f.job();
            h.assertTrue(original!=null&&original.worker().equals(f.worker.id())
                            &&original.phase()==MunicipalPlantCustody.Phase.PICKUP&&original.count()==0,
                    "The original living engineer exclusively reserves an unladen pickup");
            prepared=true;initialNativeTick=f.body.tickCount;
            }
            // A freshly registered body has not necessarily entered native
            // entity ticking. Wait within this same unchanged 40-tick window;
            // never manufacture a pickup or bypass physical attendance.
            if(loaded&&f.body.tickCount<=initialNativeTick)return;
            if(loaded){MunicipalPlantOperations.duty(f.level,f.state,f.worker);
                if(f.job()==original&&original.phase()==MunicipalPlantCustody.Phase.PICKUP&&original.count()==0){
                    h.assertTrue(count(f.stock,Items.OAK_LOG)==24,"An unconfirmed native pickup cannot remove source stock");return;
                }
                h.assertTrue(f.job()==original&&original.phase()==MunicipalPlantCustody.Phase.CARRY&&original.count()==8
                                &&count(f.stock,Items.OAK_LOG)==16,"Only an actual attended native pickup creates the eight-item cargo");}
            h.assertTrue(f.body.hurt(f.level.damageSources().genericKill(),Float.MAX_VALUE)&&!f.body.isAlive()
                            &&f.worker.health()==0&&f.worker.routine()==CityLifeState.Routine.DECEASED,
                    "Ordinary native damage and the registered death owner mark this exact original employee deceased");
            // The ordinary civilian scheduler returns early for deceased people.
            // The bounded plant owner must clean only an empty reservation.
            f.advance();var current=f.job();
            if(loaded){
                h.assertTrue(current==original&&current.worker().equals(f.worker.id())&&current.count()==8
                                &&current.phase()==MunicipalPlantCustody.Phase.CARRY&&count(f.stock,Items.OAK_LOG)==16,
                        "A deceased carrier retains its exact conserved cargo; another employee cannot inherit, refund or duplicate it");
            }else{
                h.assertTrue(current!=null&&current!=original&&current.worker().equals(replacement.id())
                                &&current.phase()==MunicipalPlantCustody.Phase.PICKUP&&current.count()==0,
                        "The next ordinary plant pass releases only the deceased unladen reservation and admits the existing replacement");
                h.assertTrue(count(f.stock,Items.OAK_LOG)==12,"Replacement reservation neither withdraws nor manufactures stock");
            }
            h.assertTrue(PlantFixture.jobs(f.state).size()==1&&Set.copyOf(company.employees()).equals(employees)
                            &&f.state.totalGold()==total&&f.state.publicBalance(f.source.countryId())==treasury
                            &&company.totalSales()==sales&&company.totalWages()==wages,
                    "Death and replacement preserve the original employee set, one reservation, all money, sales and wages");
            var restored=PlantFixture.jobs(CityLifeCodec.decode(CityLifeCodec.encode(f.state)));
            h.assertTrue(restored.size()==1&&restored.getFirst().worker().equals(current.worker())
                            &&restored.getFirst().phase()==current.phase()&&restored.getFirst().count()==current.count(),
                    "The original exact codec retains the replacement or stranded original cargo without a duplicate reservation");
            com.mojang.logging.LogUtils.getLogger().info("HG_MUNICIPAL_OPERATOR_REPLACEMENT loaded={} dead={} replacement={} retained_worker={} count={} stock={} total_gold={}",
                    loaded,f.worker.id(),replacement.id(),current.worker(),current.count(),count(f.stock,Items.OAK_LOG),total);
            f.close();h.succeed();
        }
    }

    /** Fresh-only shared setup. Restarts must load the original native saves;
     * this constructor never belongs on the resume path. No stock is seeded. */
    static final class PlantFixture implements AutoCloseable {
        final NativeSocietyMunicipalGenerationGameTests.OperatingFixture utilities;
        final ServerLevel level;
        final CityLifeState state;
        final InfrastructurePlan plan;
        final InfrastructurePlan.Facility source,employer;
        final Set<Long> chunks,forced;
        final BarrelBlockEntity stock,filter,workshopStock;
        CityLifeState.Civilian worker,crossCityWorker;
        Villager body;
        TestHunters observer;
        private boolean closed;
        PlantFixture(GameTestHelper helper)throws Exception{this(helper,false);}
        PlantFixture(GameTestHelper helper,boolean crossCityEmployee)throws Exception{
            utilities=new NativeSocietyMunicipalGenerationGameTests.OperatingFixture(helper,true);
            level=utilities.level;state=utilities.state;source=utilities.source;
            chunks=new LinkedHashSet<>(utilities.chunks);forced=utilities.forced;
            try{
                employer=NativeSocietyMunicipalGenerationGameTests.OperatingFixture.facility(FacilityKind.WORKSHOP,source.cityId(),
                        source.footprint().minX(),source.footprint().minZ()+64,InfrastructurePlan.OPERATING_SUPPLIER_TEMPLATE_POLICY);
                var all=new ArrayList<>(utilities.plan.facilities());all.add(employer);
                InfrastructurePlan.Facility otherHome=null;
                if(crossCityEmployee){
                    var home=NativeSocietyMunicipalGenerationGameTests.OperatingFixture.facility(FacilityKind.HOUSE,0,
                            source.footprint().minX()+128,source.footprint().minZ()-96,InfrastructurePlan.TEMPLATE_POLICY);
                    otherHome=new InfrastructurePlan.Facility("f/0/0/house/1",home.site(),home.kind(),home.footprint(),
                            home.groundY(),home.facing(),home.templateId(),home.rooms());
                    all.add(otherHome);
                }
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
                constructor.setAccessible(true);plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),all,List.of(),List.of());
                // The shared base has not run gameplay. Complete this fresh
                // authored reservation before any job or custody is admitted.
                field(state,"infrastructureFingerprint",plan.fingerprint());
                var saved=InfrastructureSavedData.create(plan);
                for(var facility:all){var box=facility.footprint();
                    for(int cx=Math.floorDiv(box.minX(),16);cx<=Math.floorDiv(box.maxX(),16);cx++)
                        for(int cz=Math.floorDiv(box.minZ(),16);cz<=Math.floorDiv(box.maxZ(),16);cz++){
                            long key=ChunkPos.asLong(cx,cz);chunks.add(key);
                            if(!level.getForcedChunks().contains(key)){level.setChunkForced(cx,cz,true);forced.add(key);}
                            level.getChunk(cx,cz);saved.markComplete(cx,cz);
                        }
                }
                state.registerFacility(employer.id(),employer.kind().name(),employer.countryId(),employer.cityId(),employer.address());
                if(otherHome!=null)state.registerFacility(otherHome.id(),otherHome.kind().name(),otherHome.countryId(),otherHome.cityId(),otherHome.address());
                utilities.original.active.put(level,saved);
                // Keep original workroom walls, equipment and obstacles. The
                // authored ground floor is enough for this local walking test.
                var furnished=new ArrayList<>(List.of(source,employer));if(otherHome!=null)furnished.add(otherHome);
                for(var facility:furnished){
                    var box=facility.footprint();
                    for(int y=facility.groundY();y<=facility.groundY()+4;y++)
                        for(int x=box.minX();x<=box.maxX();x++)for(int z=box.minZ();z<=box.maxZ();z++){
                            var block=ModernFacilityTemplates.block(facility,x,y,z);
                            if(block!=null)level.setBlock(new BlockPos(x,y,z),block,3);
                        }
                }
                stock=barrel(MunicipalRepairSupply.locker(source));filter=barrel(MunicipalWaterFixtures.filterStorage(source));
                workshopStock=barrel(MunicipalRepairSupply.locker(employer));
                if(!stock.isEmpty()||!filter.isEmpty()||!workshopStock.isEmpty())throw new IllegalStateException("Fresh plant stock must be empty");
                // Select this declared component employee synchronously before
                // ordinary staffing runs during native chunk readiness.
                employ();
                if(otherHome!=null){
                    String homeId=otherHome.id();
                    crossCityWorker=state.civilians().stream().filter(c->c.home().equals(homeId)
                            &&c.job()!=CityLifeState.Job.STUDENT&&c.workplace().isEmpty()).findFirst().orElseThrow();
                    if(!state.employ(crossCityWorker.id(),employer.id()))throw new IllegalStateException("Original cross-city workshop employment failed");
                    field(crossCityWorker,"location",source.id());field(crossCityWorker,"routine",CityLifeState.Routine.WORKING);
                    field(crossCityWorker,"lastRoutineSlot",level.getGameTime()/6_000);
                }
            }catch(Exception|Error failure){close();throw failure;}
        }
        private BarrelBlockEntity barrel(BlockPos pos){
            if(!(level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel))throw new IllegalStateException("Missing original barrel "+pos);
            return barrel;
        }
        FurnaceBlockEntity furnace(int bank){return utilities.furnace(bank);}
        void employ()throws ReflectiveOperationException{
            if(worker!=null)return;
            worker=state.civilians().stream().filter(c->c.country()==source.countryId()&&c.city()==source.cityId()
                    &&c.job()!=CityLifeState.Job.STUDENT&&c.workplace().isEmpty()).min(Comparator.comparing(CityLifeState.Civilian::id)).orElseThrow();
            if(!state.employ(worker.id(),employer.id()))throw new IllegalStateException("Original workshop employment failed");
            field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);
            field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
        }
        void onDutyAt(BlockPos endpoint,boolean nativeMovement)throws ReflectiveOperationException{
            onDutyAt(source,endpoint,nativeMovement);
        }
        void declareDutyAt(InfrastructurePlan.Facility facility)throws ReflectiveOperationException{
            employ();
            if(body!=null||worker.trip()!=null)throw new IllegalStateException("Fresh duty cannot replace a native body or transport trip");
            field(worker,"location",facility.id());field(worker,"destination","");field(worker,"routine",CityLifeState.Routine.WORKING);
            field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
        }
        void onDutyAt(InfrastructurePlan.Facility facility,BlockPos endpoint,boolean nativeMovement)throws ReflectiveOperationException{
            declareDutyAt(facility);
            body=EntityType.VILLAGER.create(level);if(body==null)throw new IllegalStateException("Missing native villager");
            var stance=stance(facility,endpoint);
            body.setUUID(worker.id());body.setPersistenceRequired();body.setCanPickUpLoot(false);body.setNoAi(!nativeMovement);
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);body.setHealth(worker.health());
            body.setPos(Vec3.atBottomCenterOf(stance));
            field(worker,"position",new CityLifeState.Position(stance.getX(),stance.getY(),stance.getZ()));
            if(!level.addFreshEntity(body))throw new IllegalStateException("Native employee body failed to spawn");
        }
        BlockPos stance(BlockPos endpoint){
            return stance(source,endpoint);
        }
        BlockPos stance(InfrastructurePlan.Facility facility,BlockPos endpoint){
            for(var direction:List.of(Direction.SOUTH,Direction.NORTH,Direction.EAST,Direction.WEST))for(int distance=2;distance<=4;distance++){
                var pos=endpoint.relative(direction,distance);
                if(!facility.usableBounds().contains(Vec3.atBottomCenterOf(pos))||!level.getBlockState(pos).isAir()
                        ||!level.getBlockState(pos.above()).isAir()||level.getBlockState(pos.below()).getCollisionShape(level,pos.below()).isEmpty())continue;
                // Air with a floor on the outer forecourt can still sit behind
                // the original rear wall. Use the same native sight test as
                // real attendance instead of relocating a worker after spawn.
                var hit=level.clip(new ClipContext(Vec3.atBottomCenterOf(pos).add(0,body.getEyeHeight(),0),Vec3.atCenterOf(endpoint),
                        ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
                if(hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(endpoint))return pos;
            }
            throw new IllegalStateException("No original safe plant stance for "+endpoint);
        }
        void watch(GameTestHelper helper){
            if(observer!=null)return;observer=TestHunters.unawakened(helper);
            observer.player.setPos(Vec3.atBottomCenterOf(stance(MunicipalRepairSupply.locker(source))));
            observer.observeNativePresences();state.density(1);
        }
        void advance(){MunicipalPlantOperations.advance(level,state,plan,CityLifeService.cycle(level.getServer()));}
        void tick(){advance();if(worker!=null){MunicipalPlantOperations.duty(level,state,worker);
            if(body!=null&&body.isAlive())MunicipalPlantOperations.physicalResponse(level,state,worker,body);}}
        MunicipalPlantCustody.Job job(){return jobs(state).stream().filter(j->j.facility().equals(source.id())).findFirst().orElse(null);}
        static List<MunicipalPlantCustody.Job> jobs(CityLifeState state){
            try{var field=CityLifeState.class.getDeclaredField("plantOperations");field.setAccessible(true);
                @SuppressWarnings("unchecked") var jobs=(Map<String,MunicipalPlantCustody.Job>)field.get(state);return List.copyOf(jobs.values());
            }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
        }
        @Override public void close(){if(closed)return;closed=true;if(observer!=null)observer.close();utilities.close();}
    }
    private static void field(Object object,String name,Object value)throws ReflectiveOperationException{
        NativeSocietyMunicipalGenerationGameTests.OperatingFixture.field(object,name,value);
    }
    private static int count(Container inventory,Item item){int count=0;for(int i=0;i<inventory.getContainerSize();i++){
        var stack=inventory.getItem(i);if(stack.is(item))count+=stack.getCount();}return count;}
    private static long routineSlot(CityLifeState.Civilian worker){
        try{var field=CityLifeState.Civilian.class.getDeclaredField("lastRoutineSlot");field.setAccessible(true);return field.getLong(worker);}
        catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
    }

    private static final class Journey {
        private static final int GAMEPLAY_TICKS=1_200,ROUTINE_SLOT_TICKS=6_000,NATIVE_CYCLE_TICKS=24_000;
        final GameTestHelper helper;final PlantFixture f;
        long started=-1,treasury,total,workerGold,companyCash,sales,wages,declaredSlot;Vec3 previous;double walked,largestStep;
        long initialCycle=-1,initialLastSimulationTick=-1,initialCycleRemaining=-1;
        boolean firstFilterCompleted;
        final EnumSet<MunicipalPlantCustody.Work> carried=EnumSet.noneOf(MunicipalPlantCustody.Work.class);
        final Set<MunicipalPlantCustody.Job> deliveries=Collections.newSetFromMap(new IdentityHashMap<>());
        final Set<Integer> burningBanks=new HashSet<>();
        Journey(GameTestHelper helper)throws Exception{this.helper=helper;f=new PlantFixture(helper);}
        void start(){NativeFixtureReadiness.run(helper,"finite_plant_operator_walk",
                ()->NativeFixtureReadiness.ready(f.level,f.chunks,81)
                        &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(f.level.getServer())
                        &&f.utilities.original.data.isWorldAgeInitialized()&&slotRemaining()>GAMEPLAY_TICKS
                        &&cycleRemaining()>GAMEPLAY_TICKS,GAMEPLAY_TICKS,
                ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},f::close,
                this::diagnostic);}
        // This component declares an initial on-duty engineer at the plant,
        // without an inter-property commute fixture. Admit that publication
        // after the original bootstrap initializes payroll's native cycle and
        // its unchanged local-work window fits in both the observed routine
        // slot and the actual native Society cycle. Their boundaries need not
        // align. Waiting remains inside the original 30-second
        // readiness bound and setup backstop; no clock or active duty is reset.
        long slotRemaining(){return ROUTINE_SLOT_TICKS-Math.floorMod(f.level.getGameTime(),ROUTINE_SLOT_TICKS);}
        long cycleRemaining(){
            long now=f.level.getGameTime(),last=f.utilities.original.data.getLastSimulationTick();
            return last<0||last>now?0:Math.max(0,NATIVE_CYCLE_TICKS-(now-last));
        }
        String diagnostic(){
            var banks=new ArrayList<String>();for(int bank=0;bank<3;bank++){
                var furnace=f.furnace(bank);var nativeState=furnace.saveWithoutMetadata(f.level.registryAccess());
                banks.add(bank+":"+furnace.getItem(0)+","+furnace.getItem(1)+","+furnace.getItem(2)+",burn="+nativeState.getShort("BurnTime"));
            }
            return "elapsed="+(started<0?-1:f.level.getGameTime()-started)+"/job="+(f.job()==null?"none":f.job().work()+":"+f.job().phase())
                    +"/walked="+walked+"/worker="+(f.body==null?"none":f.body.position())
                    +"/routine="+f.worker.routine()+"/location="+f.worker.location()+"/destination="+f.worker.destination()
                    +"/trip="+f.worker.trip()+"/slot="+routineSlot(f.worker)+"/declaredSlot="+declaredSlot
                    +"/bootstrap="+com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(f.level.getServer())
                    +"/worldAgeInitialized="+f.utilities.original.data.isWorldAgeInitialized()+"/cycle="+CityLifeService.cycle(f.level.getServer())
                    +"/initialCycle="+initialCycle+"/initialLastSimulationTick="+initialLastSimulationTick+"/initialCycleRemaining="+initialCycleRemaining
                    +"/lastSimulationTick="+f.utilities.original.data.getLastSimulationTick()+"/cycleRemaining="+cycleRemaining()
                    +"/startedTick="+started+"/slotRemaining="+slotRemaining()+"/stock="+count(f.stock,Items.OAK_LOG)+","+count(f.stock,Items.COAL)+","+count(f.stock,Items.CHARCOAL)
                    +"/filter="+count(f.filter,Items.CHARCOAL)+"/banks="+banks+"/burningSeen="+burningBanks
                    +"/deliveries="+deliveries.size()+"/treasury="+f.state.publicBalance(0)+"/workerGold="+f.worker.gold()
                    +"/companyCash="+f.state.business(f.employer.id()).cash()+"/wages="+f.state.business(f.employer.id()).totalWages();
        }
        void step()throws ReflectiveOperationException{
            if(started<0){
                helper.assertTrue(slotRemaining()>GAMEPLAY_TICKS,
                        "Initial local-duty publication retains the full original gameplay window before the next native routine boundary");
                helper.assertTrue(cycleRemaining()>GAMEPLAY_TICKS,
                        "Initial local-duty publication retains the full original one-wage window before the next native Society cycle");
                initialCycle=CityLifeService.cycle(f.level.getServer());initialLastSimulationTick=f.utilities.original.data.getLastSimulationTick();
                initialCycleRemaining=cycleRemaining();
                // These declared finite inputs are the only local stock.
                f.stock.setItem(0,new ItemStack(Items.OAK_LOG,3));f.stock.setItem(1,new ItemStack(Items.COAL,3));
                f.stock.setItem(2,new ItemStack(Items.CHARCOAL));f.stock.setChanged();
                f.onDutyAt(MunicipalRepairSupply.locker(f.source),true);f.watch(helper);
                for(var company:f.state.businesses())f.state.restock(company.facility(),CityLifeService.cycle(f.level.getServer()));
                started=f.level.getGameTime();declaredSlot=routineSlot(f.worker);previous=f.body.position();treasury=f.state.publicBalance(0);total=f.state.totalGold();
                workerGold=f.worker.gold();var company=f.state.business(f.employer.id());companyCash=company.cash();sales=company.totalSales();
                wages=company.totalWages();com.mojang.logging.LogUtils.getLogger().info("HG_PLANT_JOURNEY_START {}",diagnostic());return;
            }
            boolean sameCycle=CityLifeService.cycle(f.level.getServer())==initialCycle;
            if(!sameCycle)com.mojang.logging.LogUtils.getLogger().error("HG_PLANT_JOURNEY_CYCLE_MISMATCH {}",diagnostic());
            helper.assertTrue(sameCycle,"The original one-wage local plant window remains inside its initially observed native Society cycle");
            helper.assertTrue(f.body.isAlive()&&f.level.getEntity(f.worker.id())==f.body,"The original engineer remains the unique native worker");
            double distance=f.body.position().distanceTo(previous);walked+=distance;largestStep=Math.max(largestStep,distance);previous=f.body.position();
            remember(f.job());f.tick();var job=f.job();remember(job);
            if(!firstFilterCompleted&&deliveries.stream().anyMatch(j->j.work()==MunicipalPlantCustody.Work.FILTER
                    &&j.phase()==MunicipalPlantCustody.Phase.HOLD&&j.count()==0&&j!=job)){
                helper.assertTrue(routineSlot(f.worker)!=-1,"A confirmed local filter delivery never artificially invalidates the ordinary routine slot");
                if(f.level.getGameTime()/6_000==declaredSlot)helper.assertTrue(routineSlot(f.worker)==declaredSlot
                                &&f.worker.routine()==CityLifeState.Routine.WORKING&&f.worker.trip()==null&&f.worker.destination().isEmpty(),
                        "The first completed filter handoff leaves the current on-duty engineer available for the next real material leg");
                firstFilterCompleted=true;
            }
            for(int bank=0;bank<3;bank++)if(MunicipalGeneration.burning(f.level,MunicipalPlantFixtures.furnace(f.source,bank)))burningBanks.add(bank);
            if((f.level.getGameTime()-started)%200==0)com.mojang.logging.LogUtils.getLogger().info("HG_PLANT_JOURNEY_PROGRESS {}",diagnostic());
            helper.assertTrue(f.state.totalGold()==total&&f.state.externalInflow()==0&&f.state.externalOutflow()==0,
                    "Native plant work transfers existing treasury, employer and wage funds without minting gold");
            if(count(f.filter,Items.CHARCOAL)!=4||job!=null)return;
            for(int bank=0;bank<3;bank++)if(!f.furnace(bank).getItem(0).isEmpty()||!f.furnace(bank).getItem(2).isEmpty())return;
            helper.assertTrue(carried.equals(EnumSet.allOf(MunicipalPlantCustody.Work.class)),
                    "The same employee actually carried input, fuel, native output and filter charcoal");
            helper.assertTrue(burningBanks.size()==3&&count(f.stock,Items.OAK_LOG)==0&&count(f.stock,Items.COAL)==0&&count(f.stock,Items.CHARCOAL)==0,
                    "Three finite logs actually start all three banks; their native products plus the one initial charcoal are the only four filter items");
            for(int bank=0;bank<3;bank++)helper.assertTrue(f.furnace(bank).getItem(1).isEmpty(),"Minecraft consumed each bank's actual declared coal");
            helper.assertTrue(walked>20&&largestStep<2.5,"Native AI walked between separate original endpoints without fixture teleportation");
            var company=f.state.business(f.employer.id());
            long completed=deliveries.stream().filter(j->j.phase()==MunicipalPlantCustody.Phase.HOLD&&j.count()==0).count();
            helper.assertTrue(completed>=11&&f.state.publicBalance(0)==treasury-completed&&f.worker.gold()==workerGold+45
                            &&company.cash()==companyCash+completed-45&&company.totalSales()==sales&&company.totalWages()==wages+45,
                    "Every observed native delivery pays exactly one work fee, and the existing employer pays only one actual daily engineer wage");
            f.close();helper.succeed();
        }
        void remember(MunicipalPlantCustody.Job job){if(job!=null&&job.phase()==MunicipalPlantCustody.Phase.CARRY){carried.add(job.work());deliveries.add(job);}}
    }
    private static final class Guards {
        final GameTestHelper h;final PlantFixture f;int stage;long treasury,total;
        Guards(GameTestHelper h)throws Exception{this.h=h;f=new PlantFixture(h,true);}
        void start(){NativeFixtureReadiness.run(h,"plant_owner_capacity_guards",()->NativeFixtureReadiness.ready(f.level,f.chunks,81),80,
                ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},f::close,
                ()->"stage="+stage+"/routine="+f.worker.routine()+"/location="+f.worker.location()+"/destination="+f.worker.destination()
                        +"/trip="+f.worker.trip()+"/slot="+routineSlot(f.worker)+"/job="+(f.job()==null?"none":f.job().work()+":"+f.job().phase()));}
        void step()throws ReflectiveOperationException{
            if(stage==0){
                f.declareDutyAt(f.source);f.stock.setItem(0,new ItemStack(Items.OAK_LOG,12));f.stock.setChanged();
                for(var cell:MunicipalPlantFixtures.cells(f.source))if(cell.bit()>0&&cell.block()==Blocks.IRON_BLOCK)
                    f.level.setBlock(cell.position(),Blocks.AIR.defaultBlockState(),3);
                treasury=f.state.publicBalance(0);total=f.state.totalGold();var p=f.state.property(f.source.id());var owner=p.owner();
                var remote=f.crossCityWorker;var company=f.state.business(f.employer.id());
                h.assertTrue(remote.trip()==null&&f.level.getEntity(remote.id())==null,
                        "Fresh cross-city duty cannot replace an existing native body or travel owner");
                // Native readiness may cross a schedule boundary. Declare this
                // bodyless component duty here, just as for the local worker.
                field(remote,"location",f.source.id());field(remote,"destination","");field(remote,"routine",CityLifeState.Routine.WORKING);
                field(remote,"lastRoutineSlot",f.level.getGameTime()/6_000);
                h.assertTrue(remote.country()==f.source.countryId()&&remote.city()!=f.source.cityId()
                                &&remote.job()==CityLifeState.Job.ENGINEER&&company.employees().contains(remote.id())
                                &&remote.workplace().equals(f.employer.id())&&remote.health()>=16
                                &&remote.routine()==CityLifeState.Routine.WORKING&&remote.location().equals(f.source.id())
                                &&remote.trip()==null&&remote.destination().isEmpty()&&routineSlot(remote)==f.level.getGameTime()/6_000,
                        "The legitimate other-city employee is otherwise ready for a current original plant duty");
                long remoteGold=remote.gold(),companyCash=company.cash(),sales=company.totalSales(),wages=company.totalWages();
                // Isolate this legitimate employee while the existing local
                // employee is ineligible; their native clocks remain intact.
                var routine=f.worker.routine();field(f.worker,"routine",CityLifeState.Routine.HOME);f.advance();
                h.assertTrue(f.job()==null&&!MunicipalPlantOperations.duty(f.level,f.state,remote)
                                &&count(f.stock,Items.OAK_LOG)==12&&f.state.publicBalance(0)==treasury
                                &&remote.gold()==remoteGold&&company.cash()==companyCash
                                &&company.totalSales()==sales&&company.totalWages()==wages&&f.state.totalGold()==total,
                        "Cross-city employment cannot create unsavable plant custody, withdraw native stock or receive a plant payment");
                var crossCitySaved=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
                h.assertTrue(PlantFixture.jobs(crossCitySaved).isEmpty()
                                &&crossCitySaved.civilian(remote.id()).workplace().equals(f.employer.id())
                                &&crossCitySaved.civilian(remote.id()).city()==remote.city(),
                        "Ordinary cross-city employment remains saveable without a foreign-city plant assignment");
                field(f.worker,"routine",routine);
                var clean=f.stock.saveWithoutMetadata(f.level.registryAccess());var named=clean.copy();
                named.putString("CustomName","{\"text\":\"Player-labelled stock\"}");f.stock.loadWithComponents(named,f.level.registryAccess());f.advance();
                h.assertTrue(f.job()==null,"A named native stock container is not municipal operating inventory");
                // Native NBT loading leaves an existing name unchanged when
                // CustomName is absent. Remove the actual implicit component,
                // retaining this same barrel and its exact finite contents.
                f.stock.applyComponents(f.stock.collectComponents(),DataComponentPatch.builder().remove(DataComponents.CUSTOM_NAME).build());
                h.assertTrue(f.stock.saveWithoutMetadata(f.level.registryAccess()).equals(clean),
                        "The metadata-negative fixture restores the exact original plain native barrel and inventory");
                var locked=clean.copy();locked.putString("Lock","declared-test-lock");
                f.stock.loadWithComponents(locked,f.level.registryAccess());f.advance();
                h.assertTrue(f.job()==null,"A native locked stock barrel is never consumed by automatic work");f.stock.loadWithComponents(clean,f.level.registryAccess());
                h.assertTrue(f.stock.saveWithoutMetadata(f.level.registryAccess()).equals(clean),
                        "The lock-negative fixture restores clean metadata without replacing native stock");
                long currentSlot=routineSlot(f.worker);field(f.worker,"lastRoutineSlot",currentSlot-1);f.advance();
                h.assertTrue(f.job()==null&&count(f.stock,Items.OAK_LOG)==12,
                        "An expired original routine slot cannot reserve another task before the ordinary scheduler owns the new shift");
                field(f.worker,"lastRoutineSlot",currentSlot);
                field(p,"owner",CityLifeState.Owner.player(UUID.randomUUID()));f.advance();
                h.assertTrue(f.job()==null&&count(f.stock,Items.OAK_LOG)==12,"Private source ownership admits no plant reservation or stock extraction");
                field(p,"owner",owner);field(f.worker,"health",8);f.advance();
                h.assertTrue(f.job()==null,"An injured engineer cannot be reserved as a new plant operator");field(f.worker,"health",20);
                f.advance();h.assertTrue(f.job()!=null&&f.job().phase()==MunicipalPlantCustody.Phase.PICKUP,"Existing eligible employment reserves one bounded duty");
                MunicipalPlantOperations.duty(f.level,f.state,f.worker);
                h.assertTrue(count(f.stock,Items.OAK_LOG)==12&&f.job().count()==0,"A saved worksite location without an actual native body cannot collect stock");
                f.onDutyAt(MunicipalRepairSupply.locker(f.source),false);f.watch(h);stage++;return;
            }
            if(stage==1){
                MunicipalPlantOperations.duty(f.level,f.state,f.worker);var job=f.job();
                h.assertTrue(job!=null&&job.phase()==MunicipalPlantCustody.Phase.CARRY&&job.count()==8&&count(f.stock,Items.OAK_LOG)==4,
                        "Real attended extraction moves at most eight plain items into original saved custody");
                MunicipalPlantOperations.duty(f.level,f.state,f.worker);
                h.assertTrue(job.count()==8&&count(f.stock,Items.OAK_LOG)==4&&f.state.publicBalance(0)==treasury,
                        "Repeated same-tick work cannot extract again or pay for pickup");
                var saved=CityLifeCodec.decode(CityLifeCodec.encode(f.state));var retained=PlantFixture.jobs(saved).getFirst();
                h.assertTrue(retained.count()==8&&retained.worker().equals(f.worker.id())&&retained.phase()==MunicipalPlantCustody.Phase.CARRY,
                        "The existing exact Society codec retains original plain cargo and employee identity");stage++;return;
            }
            if(stage==2){
                field(f.worker,"health",8);
                h.assertTrue(!MunicipalPlantOperations.duty(f.level,f.state,f.worker)&&f.job().count()==8,
                        "An injured carrier retains actual cargo while ordinary care routines remain available");
                field(f.worker,"health",20);f.furnace(0).setItem(0,new ItemStack(Items.COBBLESTONE,64));
                MunicipalPlantOperations.duty(f.level,f.state,f.worker);
                h.assertTrue(f.job().phase()==MunicipalPlantCustody.Phase.RETURN&&f.job().count()==8&&f.state.publicBalance(0)==treasury,
                        "A foreign occupied input cancels delivery and directs the same real cargo to its original stock");stage++;return;
            }
            long beforeReturnSlot=routineSlot(f.worker);MunicipalPlantOperations.duty(f.level,f.state,f.worker);
            h.assertTrue(f.job()==null&&count(f.stock,Items.OAK_LOG)==12&&f.furnace(0).getItem(0).getCount()==64
                            &&f.state.publicBalance(0)==treasury&&f.state.totalGold()==total,
                    "Attended return restores only the held eight logs, preserves the occupied machine and grants no fee");
            h.assertTrue(routineSlot(f.worker)==beforeReturnSlot,"A confirmed native return preserves the original schedule slot without advancing it");
            // Every bank is now explicitly foreign; the native automatic duty
            // must leave named inventory alone, even at an authored position.
            for(int bank=0;bank<3;bank++){var foreign=new ItemStack(Items.COBBLESTONE);foreign.set(DataComponents.CUSTOM_NAME,Component.literal("Player input"));
                f.furnace(bank).setItem(0,foreign);}
            f.advance();h.assertTrue(f.job()==null&&count(f.stock,Items.OAK_LOG)==12,"Component-bearing native stacks are never acquired by plant automation");
            f.stock.setItem(1,new ItemStack(Items.CHARCOAL));var loot=f.filter.saveWithoutMetadata(f.level.registryAccess());
            loot.putString("LootTable","minecraft:chests/simple_dungeon");loot.putLong("LootTableSeed",1);f.filter.loadWithComponents(loot,f.level.registryAccess());f.advance();
            var treatmentFilter=MunicipalWaterWorks.class.getDeclaredMethod("filter",ServerLevel.class,InfrastructurePlan.Facility.class);
            treatmentFilter.setAccessible(true);
            h.assertTrue(f.job()==null&&f.filter.saveWithoutMetadata(f.level.registryAccess()).contains("LootTable")&&count(f.stock,Items.CHARCOAL)==1,
                    "A foreign loot-bearing filter is rejected before any inventory read can unpack its native loot");
            h.assertTrue(treatmentFilter.invoke(null,f.level,f.source)==null
                            &&f.filter.saveWithoutMetadata(f.level.registryAccess()).contains("LootTable"),
                    "The actual scheduled treatment filter reader also rejects foreign loot metadata without unpacking it");
            f.close();h.succeed();
        }
    }
    private static final class HookBarrel extends BarrelBlockEntity {
        Runnable callback;
        HookBarrel(BlockPos pos,BlockState state){super(pos,state);}
        @Override public void setItem(int slot,ItemStack stack){super.setItem(slot,stack);var once=callback;if(once!=null){callback=null;once.run();}}
    }
    private static final class Callback {
        final GameTestHelper h;final PlantFixture f;boolean ran;
        Callback(GameTestHelper h)throws Exception{this.h=h;f=new PlantFixture(h);}
        void start(){NativeFixtureReadiness.run(h,"plant_native_callback_guard",()->NativeFixtureReadiness.ready(f.level,f.chunks,81),40,
                ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},f::close,()->"ran="+ran);}
        void step()throws ReflectiveOperationException{
            if(ran)return;ran=true;f.onDutyAt(MunicipalRepairSupply.locker(f.source),false);f.watch(h);
            var pos=MunicipalRepairSupply.locker(f.source);var original=f.level.getBlockState(pos);
            var callback=new HookBarrel(pos,original);callback.setItem(0,new ItemStack(Items.OAK_LOG,8));f.level.setBlockEntity(callback);
            long treasury=f.state.publicBalance(0),gold=f.state.totalGold();f.advance();
            h.assertTrue(f.job()!=null,"The original declared stock admits a real local task");
            callback.callback=()->{
                MunicipalPlantOperations.duty(f.level,f.state,f.worker);f.advance();
                h.assertTrue(f.job().count()==0&&f.furnace(0).getItem(0).isEmpty(),"Native extraction callbacks cannot reenter the current cargo reservation");
                f.level.setBlock(pos,Blocks.STONE.defaultBlockState(),3);
            };
            MunicipalPlantOperations.duty(f.level,f.state,f.worker);
            h.assertTrue(f.job()!=null&&f.job().phase()==MunicipalPlantCustody.Phase.HOLD&&f.job().count()==0
                            &&!MunicipalPlantOperations.assigned(f.state,f.worker)&&!MunicipalPlantOperations.duty(f.level,f.state,f.worker)
                            &&f.furnace(0).getItem(0).isEmpty()&&f.state.publicBalance(0)==treasury&&f.state.totalGold()==gold,
                    "An unknown removed inventory produces neither reusable cargo nor work payment and releases the engineer");
            f.advance();h.assertTrue(f.job()!=null&&f.level.getBlockState(pos).is(Blocks.STONE),
                    "Reinspection preserves a foreign replacement and cannot invent a missing original stock barrel");
            f.close();h.succeed();
        }
    }
    private static final class Affordability {
        final GameTestHelper h;final PlantFixture f;final boolean loseFunding;boolean ran;
        Affordability(GameTestHelper h,boolean loseFunding)throws Exception{this.h=h;this.loseFunding=loseFunding;f=new PlantFixture(h);}
        void start(){NativeFixtureReadiness.run(h,"plant_supplier_affordability_"+loseFunding,
                ()->NativeFixtureReadiness.ready(f.level,f.chunks,81),20,
                ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},f::close,()->"ran="+ran);}
        void treasury(long balance)throws ReflectiveOperationException{
            var field=CityLifeState.class.getDeclaredField("publicFunds");field.setAccessible(true);
            @SuppressWarnings("unchecked") var funds=(Map<Integer,Long>)field.get(f.state);
            long moved=f.state.publicBalance(0)-balance;var company=f.state.business(f.employer.id());
            field(company,"cash",company.cash()+moved);funds.put(0,balance);
        }
        void step()throws ReflectiveOperationException{
            if(ran)return;ran=true;
            for(var cell:MunicipalPlantFixtures.cells(f.source))if(cell.bit()>0&&cell.block()==Blocks.IRON_BLOCK)
                f.level.setBlock(cell.position(),Blocks.AIR.defaultBlockState(),3);
            f.workshopStock.setItem(0,new ItemStack(Items.OAK_LOG,8));f.workshopStock.setChanged();
            f.onDutyAt(f.employer,MunicipalRepairSupply.locker(f.employer),false);f.watch(h);
            long gold=f.state.totalGold();treasury(5);h.assertTrue(f.state.totalGold()==gold,"Declared small-budget setup transfers existing funds without a grant");
            f.advance();h.assertTrue(f.job()!=null&&f.job().supplier().equals(f.employer.id())&&f.job().phase()==MunicipalPlantCustody.Phase.PICKUP,
                    "A real funded one-item demand reserves the existing supplier employee");
            if(loseFunding)treasury(0);
            MunicipalPlantOperations.duty(f.level,f.state,f.worker);
            if(loseFunding)h.assertTrue(f.job()==null&&!MunicipalPlantOperations.assigned(f.state,f.worker)
                            &&count(f.workshopStock,Items.OAK_LOG)==8&&f.state.publicBalance(0)==0,
                    "Lost funding releases an unladen reservation without extracting native stock or pinning the employee");
            else h.assertTrue(f.job()!=null&&f.job().phase()==MunicipalPlantCustody.Phase.CARRY&&f.job().count()==1
                            &&count(f.workshopStock,Items.OAK_LOG)==7&&f.state.publicBalance(0)==5,
                    "Five real gold admit one four-gold log plus the work fee; pickup does not wait for an unaffordable eight-item batch or settle early");
            h.assertTrue(f.state.totalGold()==gold&&f.furnace(0).getItem(0).isEmpty(),"Pickup preserves existing money and cannot deliver from the supplier location");
            f.close();h.succeed();
        }
    }
    /** Maximum reservation bound with one explicitly loaded district. This
     * measures observation/scheduling only; it does not stand in for hundreds
     * of loaded plants, rendered cities, workers or transport journeys. */
    private static final class MaxSites {
        final GameTestHelper h;final PlantFixture f;final InfrastructurePlan plan;
        final Set<Long> distant=new HashSet<>();final List<Long> samples=new ArrayList<>();
        final Method power,water,processing,maintenance;
        long started=-1,lastPass=-1,heapBefore,maxHeap;int initialChunks;
        MaxSites(GameTestHelper h)throws Exception{
            this.h=h;f=new PlantFixture(h);
            try{
                var all=new ArrayList<InfrastructurePlan.Facility>();
                var kinds=List.of(FacilityKind.GOVERNMENT,FacilityKind.HOSPITAL,FacilityKind.CLINIC,FacilityKind.FIRE_STATION,
                        FacilityKind.POLICE,FacilityKind.SUPERMARKET,FacilityKind.APARTMENT,FacilityKind.RESTAURANT,FacilityKind.SHOP,
                        FacilityKind.HOUSE,FacilityKind.HOTEL,FacilityKind.PENTHOUSE,FacilityKind.MANSION,FacilityKind.HOUSE);
                for(int country=0;country<32;country++)for(int city=0;city<9;city++){
                    if(country==f.source.countryId()&&city==f.source.cityId()){
                        all.addAll(f.plan.powerGridAt(f.source.site()));continue;
                    }
                    int originX=-1_900_000+country*8_192,originZ=-1_900_000+city*2_048;
                    for(int n=0;n<kinds.size();n++){
                        var kind=kinds.get(n);int ordinal=n==kinds.size()-1?1:0;
                        var box=new InfrastructurePlan.Footprint(originX+n*64,originZ,originX+n*64+kind.width()-1,originZ+kind.depth()-1);
                        var facility=new InfrastructurePlan.Facility("f/"+country+"/"+city+"/"+kind.name().toLowerCase(Locale.ROOT)+"/"+ordinal,
                                new SiteKey(country,city),kind,box,80,Direction.NORTH,InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY,
                                InfrastructurePlan.rooms(kind,box,80));all.add(facility);
                        for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++)
                            for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)distant.add(ChunkPos.asLong(x,z));
                    }
                }
                all.add(f.employer);
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
                constructor.setAccessible(true);plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),all,List.of(),List.of());
                field(f.state,"infrastructureFingerprint",plan.fingerprint());var saved=InfrastructureSavedData.create(plan);
                // Only the original loaded component reservations are ready.
                // Distant reservations remain entirely uncommissioned.
                for(long key:f.chunks){int x=ChunkPos.getX(key),z=ChunkPos.getZ(key);
                    if(plan.reservesChunk(x,z))saved.markComplete(x,z);}
                f.utilities.original.active.put(f.level,saved);
                power=method(MunicipalPowerService.class,"refresh",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class);
                water=method(MunicipalWaterService.class,"refresh",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class);
                processing=method(MunicipalWaterWorks.class,"advance",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class);
                maintenance=method(MunicipalWaterMaintenance.class,"observe",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,long.class);
            }catch(Exception|Error failure){f.close();throw failure;}
        }
        private static Method method(Class<?> type,String name,Class<?>...arguments)throws ReflectiveOperationException{
            var method=type.getDeclaredMethod(name,arguments);method.setAccessible(true);return method;
        }
        void start(){NativeFixtureReadiness.run(h,"maximum_municipal_reservation_observation",()->NativeFixtureReadiness.ready(f.level,f.chunks,81),760,
                ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},f::close,
                ()->"passes="+samples.size()+"/endpoints="+plan.allPowerFacilities().size()+"/loaded_chunks="+f.level.getChunkSource().getLoadedChunksCount());}
        private void absent(){for(long key:distant)h.assertTrue(!f.level.hasChunk(ChunkPos.getX(key),ChunkPos.getZ(key)),
                "A distant maximum-bound reservation remains unloaded throughout observation");}
        private long heap(){var runtime=Runtime.getRuntime();return runtime.totalMemory()-runtime.freeMemory();}
        void step()throws ReflectiveOperationException{
            if(started<0){
                h.assertTrue(plan.allPowerFacilities().size()==4032&&plan.allWaterFacilities().size()==4032
                                &&plan.allPowerFacilities().stream().map(InfrastructurePlan.Facility::site).distinct().count()==288,
                        "The exact maximum bound contains 288 independent sites and fourteen utility endpoints per site");
                absent();initialChunks=f.level.getChunkSource().getLoadedChunksCount();heapBefore=heap();maxHeap=heapBefore;
                for(int bank=0;bank<3;bank++){f.furnace(bank).setItem(0,new ItemStack(Items.COBBLESTONE,8));
                    f.furnace(bank).setItem(1,new ItemStack(Items.COAL));f.furnace(bank).setChanged();}
                started=f.level.getGameTime();return;
            }
            long tick=f.level.getGameTime();if(tick%20!=0||lastPass==tick)return;lastPass=tick;
            int before=f.level.getChunkSource().getLoadedChunksCount();long begin=System.nanoTime();
            power.invoke(null,f.level,f.state,plan);water.invoke(null,f.level,f.state,plan);
            processing.invoke(null,f.level,f.state,plan);
            MunicipalPlantOperations.advance(f.level,f.state,plan,CityLifeService.cycle(f.level.getServer()));
            maintenance.invoke(null,f.level,f.state,plan,CityLifeService.cycle(f.level.getServer()));
            samples.add(System.nanoTime()-begin);int after=f.level.getChunkSource().getLoadedChunksCount();maxHeap=Math.max(maxHeap,heap());
            h.assertTrue(before==after,"Each complete synchronous utility observation pass preserves the actual loaded-chunk count");absent();
            if(samples.size()<36)return;
            h.assertTrue(tick-started>=700&&samples.size()==36,"Thirty-six passes run across ordinary native ticks without advancing the clock");
            h.assertTrue(MunicipalGeneration.reading(f.level,f.source).activeMask()==7,
                    "The small loaded subset includes three genuinely burning native banks during the bounded observation run");
            var sorted=new ArrayList<>(samples);sorted.sort(Long::compareTo);var receipt=new com.google.gson.JsonObject();
            receipt.addProperty("status","passed");receipt.addProperty("scope","288 reserved sites; one loaded district; observation and scheduling only");
            receipt.addProperty("sites",288);receipt.addProperty("utility_endpoints",4032);receipt.addProperty("passes",samples.size());
            receipt.addProperty("native_elapsed_ticks",tick-started);receipt.addProperty("median_pass_ns",(sorted.get(17)+sorted.get(18))/2);
            receipt.addProperty("max_pass_ns",sorted.getLast());receipt.addProperty("heap_before_bytes",heapBefore);receipt.addProperty("max_observed_heap_bytes",maxHeap);
            receipt.addProperty("initial_loaded_chunks",initialChunks);receipt.addProperty("final_loaded_chunks",after);
            receipt.addProperty("distant_reserved_chunks",distant.size());receipt.addProperty("distant_chunks_loaded",0);
            com.mojang.logging.LogUtils.getLogger().info("HG_MUNICIPAL_MAX_SITE_OBSERVATION {}",receipt);
            f.close();h.succeed();
        }
    }
}
